package app.heyolak.sdk

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class SessionTest {
    private val install = Install()

    @Test
    fun `keeps the token between launches`() = runTest {
        assertEquals("t1", install.launch().accessToken())
        assertEquals("t1", install.launch().accessToken())
    }

    @Test
    fun `signs in again when the token expires, as the same device`() = runTest {
        install.server.lifetimeSeconds = 30
        val sdk = install.launch()
        assertEquals("t1", sdk.accessToken())
        assertEquals("t2", sdk.accessToken())
        assertEquals(1, install.server.devices.toSet().size)
    }

    @Test
    fun `many calls share one sign-in`() = runTest {
        val sdk = install.launch()
        assertEquals(setOf("t1"), List(20) { async { sdk.accessToken() } }.awaitAll().toSet())
        assertEquals(1, install.server.devices.size)
    }

    @Test
    fun `a refused token is replaced only once`() = runTest {
        install.server.refused += listOf("t1", "t2", "t3")
        assertEquals(401, failsWith<HeyolakException.Server> { install.launch().offerings() }.status)
        assertEquals(2, install.server.calls("offerings").size)
    }

    @Test
    fun `says what is missing`() = runTest {
        install.server.authMethod = "None"
        assertEquals("not_configured", failsWith<HeyolakException> { install.launch().accessToken() }.code)
        install.server.failures["auth/methods"] = HeyolakException.Server(404, null, "Application not found.")
        assertEquals(
            "com.test has no active Android platform in the Heyolak Panel.",
            failsWith<HeyolakException.NotConfigured> { install.launch().accessToken() }.message,
        )
    }
}
