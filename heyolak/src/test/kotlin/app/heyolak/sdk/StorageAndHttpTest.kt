package app.heyolak.sdk

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

internal class StorageAndHttpTest {
    @Test
    fun `an install is read back as it was written`() {
        val file = File.createTempFile("heyolak", ".json")
        file.delete()
        val saved = InstallStore(file).update {
            it.copy(credential = Credential("t", 5, "app"), userId = "sam", entitlements = "{}", analyticsEnabled = false)
        }
        assertEquals(saved, InstallStore(file).current)
        file.writeText("{broken")
        assertNotEquals(saved.deviceId, InstallStore(file).current.deviceId)
        file.delete()
    }

    @Test
    fun `talks HTTP`() = runTest {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var seen = ""
        server.createContext("/api/v1/ok") { exchange ->
            seen = "${exchange.requestMethod} ${exchange.requestURI} ${exchange.requestHeaders.getFirst("Authorization")} " +
                exchange.requestBody.readBytes().decodeToString()
            exchange.sendResponseHeaders(200, 2)
            exchange.responseBody.use { it.write("ok".toByteArray()) }
        }
        server.createContext("/api/v1/no") { exchange ->
            val body = """{"status":400,"detail":"Why","code":"unknown_key"}""".toByteArray()
            exchange.sendResponseHeaders(400, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.createContext("/api/v1/empty") { exchange ->
            exchange.sendResponseHeaders(204, -1)
            exchange.close()
        }
        server.start()
        try {
            val http = HttpTransport("http://127.0.0.1:${server.address.port}/")
            assertEquals("ok", http.send(Request("POST", "api/v1/ok", mapOf("a" to "b c"), JSONObject().put("x", 1)), "t"))
            assertEquals("""POST /api/v1/ok?a=b+c Bearer t {"x":1}""", seen)
            assertEquals("", http.send(Request.delete("api/v1/empty"), "t"))
            val error = failsWith<HeyolakException.Server> { http.send(Request.get("api/v1/no"), null) }
            assertEquals(listOf(400, "unknown_key", "The server answered 400: Why"), listOf(error.status, error.serverCode, error.message))
        } finally {
            server.stop(0)
        }
        failsWith<HeyolakException.Network> { HttpTransport("http://127.0.0.1:9").send(Request.get("x"), null) }
    }
}
