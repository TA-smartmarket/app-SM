package id.smartmarket.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

private interface GatewayApi {
    @GET suspend fun get(@Url path: String, @Header("X-Session-Token") token: String?): JsonObject
    @POST suspend fun post(@Url path: String, @Header("X-Session-Token") token: String?, @Body body: JsonObject): JsonObject
}

/** Development simulator only. This client has no raw motor or dashboard control methods. */
class GatewayClient(private val baseUrl: String) {
    companion object {
        private val http by lazy { OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build() }
        fun validUrl(value: String): Boolean {
            if (!value.trim().startsWith("http://") && !value.trim().startsWith("https://")) return false
            val url = value.trim().toHttpUrlOrNull() ?: return false
            return url.username.isEmpty() && url.password.isEmpty() &&
                url.encodedPath == "/" && url.query == null && url.fragment == null
        }
    }
    private val json = Json { ignoreUnknownKeys = true }
    private val api = Retrofit.Builder().baseUrl(baseUrl.trimEnd('/') + "/").client(http)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build().create(GatewayApi::class.java)
    @Volatile private var socket: WebSocket? = null
    @Volatile private var streamGeneration = 0
    var sessionId: String = ""
        private set
    private var token: String = ""
    init { require(validUrl(baseUrl)) { "URL harus HTTP(S)" } }

    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
        val auth = token.takeIf { it.isNotEmpty() }
        val result = if (method == "GET") api.get(path, auth)
            else api.post(path, auth, json.parseToJsonElement((body ?: JSONObject()).toString()).jsonObject)
        JSONObject(result.toString())
    }
    suspend fun connect(): JSONObject {
        val result = call("POST", "/api/v1/sessions", JSONObject().put("trolley_id", "TROLLEY_SIM_01"))
        sessionId = result.getString("session_id")
        token = result.getString("session_token")
        return result
    }
    suspend fun snapshot() = call("GET", "/api/v1/sessions/$sessionId")
    suspend fun preview(stops: List<Int>, mapId: String, version: Int) = call("POST", "/api/v1/sessions/$sessionId/navigation/preview",
        JSONObject().put("node_ids", org.json.JSONArray(stops)).put("map_id", mapId).put("map_version", version))
    suspend fun reorder(stops: List<Int>, mapId: String, version: Int) = call("POST", "/api/v1/sessions/$sessionId/navigation/reorder",
        JSONObject().put("node_ids", org.json.JSONArray(stops)).put("map_id", mapId).put("map_version", version))
    suspend fun command(action: String, missionId: String? = null): JSONObject {
        require(action in setOf("start", "next", "stop", "resume", "cancel", "estop", "skip"))
        return call("POST", "/api/v1/sessions/$sessionId/navigation/$action",
            JSONObject().apply { if (missionId != null) put("mission_id", missionId) })
    }
    fun stream(onSnapshot: (JSONObject) -> Unit, onError: (String) -> Unit) {
        val generation = ++streamGeneration
        socket?.cancel()
        val url = baseUrl.trimEnd('/').replaceFirst("http://", "ws://").replaceFirst("https://", "wss://") +
            "/api/v1/sessions/$sessionId/stream?token=$token"
        socket = http.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (generation != streamGeneration) return
                try { onSnapshot(JSONObject(text)) } catch (e: Exception) { onError("Telemetri tidak valid: ${e.message}") }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (generation == streamGeneration) onError("Koneksi terputus: ${t.message}")
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (generation == streamGeneration) onError("Stream ditutup ($code)")
            }
        })
    }
    fun close() { streamGeneration++; socket?.cancel(); socket = null }
}
