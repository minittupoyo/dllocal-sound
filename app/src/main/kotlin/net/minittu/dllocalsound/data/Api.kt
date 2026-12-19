package net.minittu.dllocalsound.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

class ApiException(val status: Int, message: String) : IOException(message)

const val VOICE_TYPE = "ボイス・ASMR"
const val DEFAULT_SERVER = ""

class Api(context: Context) {
    private val prefs = context.getSharedPreferences("dllocal", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile var onUnauthorized: () -> Unit = {}

    var server: String
        get() = prefs.getString("server", DEFAULT_SERVER)!!
        private set(v) = prefs.edit().putString("server", v).apply()

    var token: String?
        get() = prefs.getString("token", null)
        private set(v) = prefs.edit().putString("token", v).apply()

    val loggedIn get() = token != null

    /** 0: すべて表示 / 1: R-18を非表示 / 2: R-18とR-15を非表示 */
    var hideLevel by mutableIntStateOf(
        if (prefs.getBoolean("hide_r15", false)) 2 else if (prefs.getBoolean("hide_r18", false)) 1 else 0,
    )
        private set

    /** ボイス・ASMR以外の作品形式を除く。形式が未取得の作品は残す */
    var voiceOnly by mutableStateOf(prefs.getBoolean("voice_only", true))
        private set

    fun changeVoiceOnly(v: Boolean) {
        voiceOnly = v
        prefs.edit().putBoolean("voice_only", v).apply()
        revision++
    }

    var muteSpeaker by mutableStateOf(prefs.getBoolean("mute_speaker", false))
        private set
    var dummyArt by mutableStateOf(prefs.getBoolean("dummy_art", false))
        private set

    var resumePlayback by mutableStateOf(prefs.getBoolean("resume_playback", true))
        private set

    fun changeResumePlayback(v: Boolean) {
        resumePlayback = v
        prefs.edit().putBoolean("resume_playback", v).apply()
    }

    fun changeMuteSpeaker(v: Boolean) {
        muteSpeaker = v
        prefs.edit().putBoolean("mute_speaker", v).apply()
    }

    fun changeDummyArt(v: Boolean) {
        dummyArt = v
        prefs.edit().putBoolean("dummy_art", v).apply()
    }

    private val hideR18 get() = hideLevel >= 1
    private val hideR15 get() = hideLevel >= 2

    /** 設定変更のたびに増える。一覧系の画面はこれをキーに読み込み直す */
    var revision by mutableIntStateOf(0)
        private set

    fun changeHideLevel(level: Int) {
        hideLevel = level
        prefs.edit().putBoolean("hide_r18", level >= 1).putBoolean("hide_r15", level >= 2).apply()
        revision++
    }

    private val hidingAny get() = hideR18 || hideR15 || voiceOnly

    fun isHidden(w: Work): Boolean {
        if (voiceOnly && w.workType != null && w.workType != VOICE_TYPE) return true
        val a = w.age?.uppercase() ?: return false
        return (hideR18 && "18" in a) || (hideR15 && "15" in a)
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            val t = token
            chain.proceed(
                if (t == null) chain.request()
                else chain.request().newBuilder().header("Authorization", "Bearer $t").build(),
            )
        })
        .build()

    fun url(path: String, query: Map<String, String> = emptyMap()): HttpUrl {
        val b = (server + path).toHttpUrl().newBuilder()
        query.forEach { (k, v) -> b.setQueryParameter(k, v) }
        return b.build()
    }

    fun coverUrl(id: Int, w: Int = 320) = url("/api/works/$id/cover", mapOf("w" to "$w")).toString()

    private suspend fun call(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        body: JsonObject? = null,
    ): Response = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url(path, query)).method(
            method,
            (body?.toString() ?: if (method == "GET" || method == "DELETE") null else "{}")
                ?.toRequestBody("application/json".toMediaType()),
        ).build()
        val res = client.newCall(req).execute()
        if (!res.isSuccessful) {
            val text = res.use { it.body.string() }
            val msg = runCatching { json.parseToJsonElement(text).jsonObject["detail"]!!.jsonPrimitive.content }
                .getOrDefault(res.message.ifEmpty { "エラー(${res.code})" })
            if (res.code == 401 && path != "/api/login") {
                token = null
                onUnauthorized()
            }
            throw ApiException(res.code, msg)
        }
        res
    }

    private suspend inline fun <reified T> get(
        path: String,
        query: Map<String, String> = emptyMap(),
    ): T = withContext(Dispatchers.IO) {
        call("GET", path, query).use { json.decodeFromString<T>(it.body.string()) }
    }

    private suspend fun send(method: String, path: String, body: JsonObject? = null) {
        call(method, path, body = body).close()
    }

    suspend fun login(server: String, password: String) {
        this.server = server.trim().trimEnd('/')
        val res = call("POST", "/api/login", body = buildJsonObject {
            put("password", password)
            put("issue_token", true)
        })
        val t = res.use { json.parseToJsonElement(it.body.string()).jsonObject["token"]?.jsonPrimitive?.content }
        token = t ?: throw ApiException(0, "トークンを取得できませんでした")
    }

    fun logout() { token = null }

    suspend fun refreshToken() {
        if (!loggedIn) return
        val res = call("POST", "/api/token/refresh")
        token = res.use { json.parseToJsonElement(it.body.string()).jsonObject["token"]!!.jsonPrimitive.content }
    }

    private suspend fun fetchWorks(
        q: String, sort: String, filter: Map<String, String>, collection: Int?, limit: Int?, offset: Int,
    ): WorksPage = withContext(Dispatchers.IO) {
        val query = buildMap {
            if (q.isNotEmpty()) put("q", q)
            put("sort", sort)
            putAll(filter)
            collection?.let { put("collection", "$it") }
            put("brief", "1")
            limit?.let { put("limit", "$it") }
            if (offset > 0) put("offset", "$offset")
        }
        call("GET", "/api/works", query).use {
            val list = json.decodeFromString<List<Work>>(it.body.string())
            WorksPage(list, it.header("X-Total-Count")?.toIntOrNull() ?: list.size, offset + list.size)
        }
    }

    /** 非表示設定に該当する作品を除く。1ページ分がすべて除外された場合は次のページへ進む */
    suspend fun works(
        q: String = "",
        sort: String = "added",
        filter: Map<String, String> = emptyMap(),
        collection: Int? = null,
        limit: Int = 60,
        offset: Int = 0,
    ): WorksPage {
        var off = offset
        val out = mutableListOf<Work>()
        while (true) {
            val p = fetchWorks(q, sort, filter, collection, limit, off)
            out += p.works.filterNot { isHidden(it) }
            off = p.next
            if (out.isNotEmpty() || p.works.isEmpty() || off >= p.total) return WorksPage(out, p.total, off)
        }
    }

    suspend fun work(id: Int): Work = get("/api/works/$id")
    suspend fun setState(id: Int, favorite: Boolean? = null, rating: Int? = null, status: String? = null): Work =
        withContext(Dispatchers.IO) {
            call("PUT", "/api/works/$id/state", body = buildJsonObject {
                favorite?.let { put("favorite", it) }
                rating?.let { put("rating", it) }
                status?.let { put("status", it) }
            }).use { json.decodeFromString<Work>(it.body.string()) }
        }

    suspend fun facets(): Facets {
        if (!hidingAny) return get("/api/facets")
        val all = fetchWorks("", "added", emptyMap(), null, null, 0).works.filterNot { isHidden(it) }
        fun count(names: List<String>) = names.groupingBy { it }.eachCount()
            .map { Facet(it.key, it.value) }.sortedByDescending { it.count }
        return Facets(
            makers = count(all.mapNotNull { it.maker }),
            genres = count(all.flatMap { it.genres }),
            workTypes = count(all.mapNotNull { it.workType }),
            ages = count(all.mapNotNull { it.age }),
            creators = mapOf("voice_by" to count(all.flatMap { it.creators["voice_by"].orEmpty() })),
        )
    }
    suspend fun tracks(id: Int): List<Track> = get("/api/works/$id/tracks")
    suspend fun progress(id: Int): WorkProgress = get("/api/works/$id/progress")
    suspend fun recent(limit: Int = 20): List<Progress> = get("/api/progress", mapOf("limit" to "$limit"))

    suspend fun saveProgress(id: Int, path: String, position: Double, duration: Double?) =
        send("PUT", "/api/works/$id/progress", buildJsonObject {
            put("path", path)
            put("position", position)
            if (duration != null && duration > 0) put("duration", duration)
            put("updated_at", java.time.Instant.now().toString())
        })

    suspend fun collections(): List<Collection> = get("/api/collections")
    suspend fun collection(id: Int): Collection {
        val c = get<Collection>("/api/collections/$id")
        return c.copy(works = c.works?.filterNot { isHidden(it) })
    }
    suspend fun createCollection(name: String) = send("POST", "/api/collections", buildJsonObject { put("name", name) })
    suspend fun renameCollection(id: Int, name: String) =
        send("PATCH", "/api/collections/$id", buildJsonObject { put("name", name) })
    suspend fun deleteCollection(id: Int) = send("DELETE", "/api/collections/$id")
    suspend fun addToCollection(id: Int, workId: Int) =
        send("POST", "/api/collections/$id/works", buildJsonObject { put("work_id", workId) })
    suspend fun removeFromCollection(id: Int, workId: Int) = send("DELETE", "/api/collections/$id/works/$workId")

    suspend fun text(path: String): String = withContext(Dispatchers.IO) {
        call("GET", path).use { it.body.string() }
    }
}
