package app.heyolak.sdk

import kotlinx.coroutines.test.runTest
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class CustomerTest {
    private val install = Install()

    @Test
    fun `links once and unlinks`() = runTest {
        val sdk = install.launch()
        sdk.identify(" sam ")
        sdk.identify("sam")
        assertEquals("sam", sdk.userId)
        assertTrue(sdk.entitlements().isActive("pro"))
        assertEquals(1, install.server.calls("me/link").size)
        sdk.signOut()
        assertNull(install.server.link)
        assertFalse(sdk.entitlements().isActive("pro"))
    }

    @Test
    fun `signing out with nobody signed in needs no server`() = runTest {
        install.server.isOffline = true
        install.launch().signOut()
    }

    @Test
    fun `a user identified offline is linked later`() = runTest {
        install.server.isOffline = true
        failsWith<HeyolakException.Network> { install.launch().identify("sam") }
        install.server.isOffline = false
        assertEquals("sam", install.launch().entitlements().externalUserId)
    }

    @Test
    fun `offline gives the last good answer`() = runTest {
        val sdk = install.launch()
        sdk.identify("sam")
        assertNull(sdk.cachedEntitlements)
        assertFalse(sdk.entitlements().isFromCache)
        assertEquals(listOf("pro_yearly"), sdk.offerings().productIds)
        install.server.isOffline = true
        val later = install.launch()
        assertTrue(later.cachedEntitlements!!.isActive("pro"))
        assertTrue(later.entitlements().isFromCache)
        assertTrue(later.offerings().isFromCache)
    }

    @Test
    fun `the next user never sees the last one's purchases`() = runTest {
        val sdk = install.launch()
        sdk.identify("sam")
        sdk.entitlements()
        install.server.isOffline = true
        failsWith<HeyolakException.Network> { sdk.identify("kim") }
        assertNull(sdk.cachedEntitlements)
        failsWith<HeyolakException.Network> { sdk.entitlements() }
    }

    @Test
    fun `reads what the server sends`() = runTest {
        val sdk = install.launch()
        assertEquals(Dates.parse("2030-09-01T10:00:00Z"), sdk.entitlements().entitlements.single().expiresAt)
        assertEquals(BigDecimal("39.99"), sdk.offerings().products.single().basePrice)
        assertEquals("u", sdk.registerPush("fcm", mapOf("theme" to "dark")).appUserId)
        val sent = install.server.calls("devices/register").single().body
        assertEquals("app", sent.getString("applicationId"))
        assertEquals("""{"theme":"dark"}""", sent.getString("metadataJson"))
    }

    @Test
    fun `refuses a bad user id`() = runTest {
        failsWith<HeyolakException.InvalidArgument> { install.launch().identify("  ") }
        failsWith<HeyolakException.InvalidArgument> { install.launch().identify("x".repeat(257)) }
    }
}
