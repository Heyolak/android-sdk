package app.heyolak.sdk

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class BridgeTest {
    private val install = Install()
    private val sdk = install.launch()

    private suspend fun call(method: String, arguments: String = "{}"): Triple<String?, String?, String?> {
        val done = CompletableDeferred<Triple<String?, String?, String?>>()
        HeyolakBridge.call(sdk, method, JSONObject(arguments)) { result, code, message -> done.complete(Triple(result, code, message)) }
        return done.await()
    }

    @Test
    fun `gives the server's JSON and stable error codes`() = runTest {
        val none = Triple(null, null, null)
        assertEquals(none, call("cachedEntitlements"))
        assertEquals(none, call("identify", """{"userId":"sam"}"""))
        val fresh = JSONObject(call("entitlements").first!!)
        assertEquals("sam", fresh.getString("externalUserId"))
        assertEquals(false, fresh.getBoolean("isFromCache"))
        assertTrue(JSONObject(call("cachedEntitlements").first!!).getBoolean("isFromCache"))
        assertEquals("""{"token":"t1"}""", call("accessToken").first)
        assertEquals("u", JSONObject(call("registerPush", """{"token":"x","metadata":{"a":"b"}}""").first!!).getString("appUserId"))
        assertEquals(none, call("screen", """{"name":"Home"}"""))
        assertEquals(none, call("flush"))
        assertEquals(1, install.server.calls("analytics/events").size)
        assertEquals("invalid_argument", call("screen").second)
        assertEquals("invalid_argument", call("nothing").second)
        install.server.isOffline = true
        assertEquals("network", call("deleteAnalytics").second)
    }
}
