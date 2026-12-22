package com.melisma.app.lyrics

import android.content.Context
import android.util.Log
import com.melisma.app.lyrics.provider.Http
import com.melisma.app.lyrics.provider.ProviderCredentials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The corrections the cache server holds, kept on the phone.
 *
 * All of them in one request rather than each with its song's lyrics: lyrics are asked for once a
 * month, so a correction sent with them could take that long to arrive, and one for every song has
 * no lyrics to come with. The server answers "not modified" when nothing has changed, which is
 * nearly always. See `docs/CACHE-SERVER.md`.
 *
 * Kept with the address they came from: another server's corrections are not this one's.
 */
class ServerCorrections(
    context: Context,
    private val credentials: ProviderCredentials,
    private val now: () -> Long = System::currentTimeMillis,
) {

    enum class Outcome { UPDATED, UNCHANGED, NONE, NO_SERVER, NOT_DUE, WRONG_KEY, FAILED }

    /** Corrections and the server that sent them. */
    data class Held(val server: String = "", val corrections: Corrections = Corrections(), val version: String? = null)

    private val file = File(context.filesDir, FILE_NAME)
    private val gate = Mutex()
    private var loaded = false
    private var askedAt = 0L

    private val _held = MutableStateFlow(Held())
    val held: StateFlow<Held> = _held.asStateFlow()

    /** What the server in use now sent; nothing when it is another one, or none. */
    fun current(from: Held = _held.value): Corrections =
        if (from.server.isNotEmpty() && from.server == address()) from.corrections else Corrections()

    private fun address(): String? = credentials.cacheServerUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }

    suspend fun refresh(force: Boolean = false): Outcome = withContext(Dispatchers.IO) {
        gate.withLock {
            load()
            val base = address() ?: return@withLock Outcome.NO_SERVER
            val at = now()
            val sameServer = _held.value.server == base
            if (!force && sameServer && at - askedAt in 0 until INTERVAL_MS) return@withLock Outcome.NOT_DUE

            val headers = buildMap {
                put("Accept", "application/json")
                credentials.cacheServerKey?.trim()?.takeIf { it.isNotEmpty() }?.let { put("Authorization", "Bearer $it") }
                if (sameServer) _held.value.version?.let { put("If-None-Match", it) }
            }
            runCatching {
                Http.execute(Http.client.newCall(Http.request("$base/v1/corrections", headers))) { response ->
                    when {
                        response.code == 304 -> Outcome.UNCHANGED
                        // A server from before there were any.
                        response.code == 404 -> Outcome.NONE
                        response.code == 401 || response.code == 403 -> Outcome.WRONG_KEY
                        !response.isSuccessful -> Outcome.FAILED
                        else -> {
                            val source = response.body?.source()
                            val tooLong = source?.request(MAX_BYTES + 1) == true
                            val read = if (source == null || tooLong) null else Corrections.fromJson(source.readUtf8())
                            if (read == null) {
                                Outcome.FAILED
                            } else {
                                _held.value = Held(base, read, response.header("ETag"))
                                save()
                                Outcome.UPDATED
                            }
                        }
                    }
                }
            }.getOrElse {
                Log.w(TAG, "could not fetch corrections: ${it.javaClass.simpleName}")
                Outcome.FAILED
            }.also { if (it != Outcome.FAILED) askedAt = at }
        }
    }

    private fun load() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!file.exists()) return
            val root = Json.parseToJsonElement(file.readText()).jsonObject
            fun text(key: String) = root[key]?.jsonPrimitive?.contentOrNull
            _held.value = Held(
                server = text("server").orEmpty(),
                corrections = Corrections.fromJson(text("corrections").orEmpty()) ?: return,
                version = text("version"),
            )
        }
    }

    private fun save() {
        val held = _held.value
        val text = buildJsonObject {
            put("server", JsonPrimitive(held.server))
            held.version?.let { put("version", JsonPrimitive(it)) }
            put("corrections", JsonPrimitive(held.corrections.toJson()))
        }.toString()
        runCatching {
            // Beside it and then over it, so a process that dies part-way leaves the last whole copy.
            val next = File(file.path + ".new")
            next.writeText(text)
            next.renameTo(file)
        }
    }

    private companion object {
        const val TAG = "ServerCorrections"
        const val FILE_NAME = "server-corrections.json"
        const val MAX_BYTES = 8L * 1024 * 1024
        val INTERVAL_MS = TimeUnit.HOURS.toMillis(1)
    }
}
