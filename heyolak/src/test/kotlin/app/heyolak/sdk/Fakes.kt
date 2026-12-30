package app.heyolak.sdk

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.yield
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Answers as the Heyolak API does, for the calls the SDK makes. */
internal class FakeServer : Transport {
    class Call(val path: String, val token: String?, val body: JSONObject)

    val calls: MutableList<Call> = Collections.synchronizedList(mutableListOf())
    val refused = mutableSetOf<String>()
    val failures = mutableMapOf<String, HeyolakException>()
    val devices = mutableListOf<String>()
    var isOffline = false
    var link: String? = null
    var authMethod = "PlayIntegrity"
    var lifetimeSeconds = 3600L
    private var issued = 0

    fun calls(path: String): List<Call> = calls.filter { it.path == path }

    override suspend fun send(request: Request, token: String?): String {
        yield()
        if (isOffline) throw HeyolakException.Network("offline")
        val path = request.path.removePrefix("api/v1/")
        val body = request.body ?: JSONObject()
        calls += Call(path, token, body)
        failures[path]?.let { throw it }
        when (path) {
            "auth/methods" -> return """{"applicationId":"app","platform":"Android","authMethods":["$authMethod"],"allowDevelopment":false}"""
            "auth/android/challenge" -> return """{"challenge":"abc"}"""
            "auth/android/verify" -> {
                check(body.getString("integrityToken") == "signed abc")
                devices += body.getString("deviceId")
                val expires = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                    .apply { timeZone = TimeZone.getTimeZone("UTC") }
                    .format(Date(System.currentTimeMillis() + lifetimeSeconds * 1000))
                return """{"token":"t${++issued}","expiresAt":"$expires.1234567Z"}"""
            }
        }
        if (token == null || token in refused) throw HeyolakException.Server(401, null, "Unauthorized")
        return when (path) {
            "me/link" -> "{}".also { link = body.text("externalUserId") }
            "me/entitlements" -> """
                {"appUserId":"u","externalUserId":${link?.let { "\"$it\"" }},"entitlements":[{"key":"pro","isActive":${link != null},
                "expiresAt":"2030-09-01T10:00:00.0000000Z","autoRenews":true,"remainingQuantity":null,"source":"Purchase",
                "environment":"Production","productIds":["pro_monthly"],"platforms":["Android"]}]}"""
            "offerings" -> """
                {"applicationId":"app","platform":"Android","products":[{"productId":"pro_yearly","displayName":"Pro","description":null,
                "type":"AutoRenewableSubscription","entitlementKey":"pro","basePrice":39.99,"baseCurrency":"USD","baseRegion":"US",
                "subscriptionDurationDays":365,"freeTrialDurationDays":null,"subscriptionGroup":null,"subscriptionGroupLevel":null,
                "localizations":[{"locale":"en-US","name":"Pro","description":null,"isDefault":true}]}]}"""
            "devices/register" -> """{"deviceId":"d","appUserId":"u"}"""
            "analytics/events" -> """{"accepted":1,"dropped":[]}"""
            "me/analytics" -> ""
            else -> throw HeyolakException.Server(404, null, path)
        }
    }
}

/** One install. [launch] starts the app again with what it had stored. */
internal class Install(private val options: HeyolakOptions = HeyolakOptions()) {
    val server = FakeServer()
    val store = InstallStore(null)
    val queue = EventQueue(null)
    var integrity = IntegrityService { "signed $it" }

    init {
        Log.write = { _, _ -> }
    }

    fun launch() = Heyolak(
        options, server, integrity, "com.test", store, queue,
        device = { DeviceInfo("Google Pixel 11", "17", null, "en-US") },
        scope = CoroutineScope(Dispatchers.Default),
    )
}

internal inline fun <reified E : Throwable> failsWith(block: () -> Unit): E {
    try {
        block()
    } catch (e: Throwable) {
        if (e is E) return e
        throw e
    }
    throw AssertionError("Expected ${E::class.simpleName}")
}
