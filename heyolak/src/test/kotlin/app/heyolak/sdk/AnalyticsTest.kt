package app.heyolak.sdk

import kotlinx.coroutines.test.runTest
import java.io.File
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

internal class AnalyticsTest {
    private val install = Install()

    private fun sent() = install.server.calls("analytics/events").map { it.body.getJSONArray("events").map(Event::of) }

    @Test
    fun `sends in order, without today's date`() = runTest {
        val analytics = install.launch().analytics
        analytics.screen("Home")
        analytics.tap("play", screen = "Home", count = 3)
        analytics.event("login_failed")
        analytics.step("welcome", 1, funnel = "onboarding")
        analytics.flush()
        val expected = listOf(
            Event("screen", screen = "Home"),
            Event("tap", screen = "Home", name = "play", count = 3),
            Event("event", name = "login_failed", count = 1),
            Event("step", funnel = "onboarding", step = "welcome", index = 1),
        )
        assertEquals(listOf(expected), sent())
        assertEquals(0, install.queue.size)
        analytics.flush()
        assertEquals(1, sent().size)
    }

    @Test
    fun `drops events the server would refuse`() {
        val analytics = install.launch().analytics
        analytics.screen("")
        analytics.screen("Café")
        analytics.event("x".repeat(65))
        analytics.event("ok", count = 0)
        analytics.step("first", 0, funnel = "onboarding")
        assertEquals(0, install.queue.size)
    }

    @Test
    fun `splits batches at the server's limits`() = runTest {
        repeat(100) { install.queue.add(Event("event", name = "n$it")) }
        repeat(600) { install.queue.add(Event("open")) }
        install.launch().analytics.flush()
        assertEquals(listOf(80, 500, 120), sent().map { it.size })
    }

    @Test
    fun `keeps events while offline, but not forever`() = runTest {
        install.server.isOffline = true
        val now = Date()
        val recent = Event("event", name = "recent", day = Dates.day(now, 7))
        install.queue.add(Event("event", name = "old", day = Dates.day(now, 8)))
        install.queue.add(recent)
        install.queue.add(Event("event", name = "tomorrow", day = Dates.day(now, -1)))
        val analytics = install.launch().analytics
        analytics.flush()
        assertEquals(2, install.queue.size)
        install.server.isOffline = false
        analytics.flush()
        assertEquals(listOf(listOf(recent, Event("event", name = "tomorrow"))), sent())
    }

    @Test
    fun `a refused batch does not block the queue`() = runTest {
        install.server.failures["analytics/events"] = HeyolakException.Server(400, "invalid_event", "Event 1")
        val analytics = install.launch().analytics
        analytics.screen("Home")
        analytics.flush()
        assertEquals(0, install.queue.size)
    }

    @Test
    fun `respects the user's choice`() = runTest {
        val analytics = install.launch().analytics
        analytics.screen("Home")
        analytics.isEnabled = false
        assertEquals(0, install.queue.size)
        val later = install.launch().analytics
        later.screen("Home")
        assertEquals(0, install.queue.size)
        later.deleteData()
        assertEquals(1, install.server.calls("me/analytics").size)
    }

    @Test
    fun `survives a restart`() {
        val file = File.createTempFile("heyolak", ".json")
        val queue = EventQueue(file)
        repeat(EventQueue.CAPACITY + 5) { queue.add(Event("open")) }
        queue.waitForWrites()
        val again = EventQueue(file)
        assertEquals(EventQueue.CAPACITY, again.size)
        again.add(Event("open"))
        val batch = again.nextBatch(Date())
        assertEquals(batch.size, batch.map { it.id }.toSet().size)
        file.delete()
    }

    @Test
    fun `days are UTC`() {
        assertEquals("2026-02-28", Dates.day(Dates.parse("2026-03-01T00:30:00Z"), 1))
    }
}
