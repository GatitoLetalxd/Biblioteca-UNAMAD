package com.example.biblioteca.data.remote

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

enum class RealtimeScope {
    LIBROS,
    SOLICITUDES,
    PRESTAMOS,
    MULTAS,
    ALL
}

data class RealtimeSyncEvent(
    val scope: RealtimeScope,
    val action: String,
    val entityId: Int? = null
)

/**
 * Cliente Server-Sent Events (SSE) ligero sobre OkHttp sin dependencias adicionales.
 * Se mantiene conectado únicamente en primer plano con sesión activa y realiza fallback
 * silencioso por sondeo espaciado si el servidor aún no expone `/api/v1/events` (404).
 */
class RealtimeEventClient(
    private val clientProvider: () -> OkHttpClient = { ApiClient.getRealtimeOkHttpClient() },
    private val eventsUrl: String = "${ApiClient.BASE_URL}events"
) {

    private data class RawPayload(
        val scope: String? = null,
        val action: String? = null,
        val entityId: Int? = null
    )

    fun observeEvents(tokenProvider: () -> String?): Flow<RealtimeSyncEvent> = flow {
        var attempt = 0

        while (currentCoroutineContext().isActive) {
            val token = tokenProvider()?.trim()
            if (token.isNullOrBlank()) {
                return@flow
            }

            val request = Request.Builder()
                .url(eventsUrl)
                .header("Authorization", "Bearer $token")
                .header("Accept", "text/event-stream")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "BibliotecaUNAMAD-Android/2.0")
                .build()

            val call = clientProvider().newCall(request)
            val completionHandle = currentCoroutineContext().job.invokeOnCompletion {
                call.cancel()
            }

            try {
                val response = call.execute()
                response.use { res ->
                    when {
                        res.code == 401 || res.code == 403 -> {
                            Log.w(TAG, "Canal SSE detenido por estado de autorización (${res.code})")
                            return@flow
                        }
                        res.code == 404 -> {
                            attempt = 0
                            Log.i(TAG, "Endpoint SSE aún no disponible (404); activando respaldo silencioso")
                            for (cycle in 1..FALLBACK_RETRY_EVERY_CYCLES) {
                                if (!currentCoroutineContext().isActive) return@flow
                                delay(FALLBACK_POLL_MS)
                                emit(RealtimeSyncEvent(RealtimeScope.ALL, "fallback_poll"))
                            }
                            return@use
                        }
                        !res.isSuccessful -> {
                            throw IOException("HTTP ${res.code} al abrir canal SSE")
                        }
                        else -> {
                            attempt = 0
                            Log.d(TAG, "Canal SSE conectado a $eventsUrl")
                            val source = res.body?.source() ?: throw IOException("Stream SSE vacío")
                            var currentEvent = ""
                            val dataLines = mutableListOf<String>()

                            while (currentCoroutineContext().isActive) {
                                val line = source.readUtf8Line() ?: break
                                when {
                                    line.isEmpty() -> {
                                        if (dataLines.isNotEmpty()) {
                                            val rawData = dataLines.joinToString("\n")
                                            if (currentEvent != "connected" && currentEvent != "ping") {
                                                parseEventData(rawData)?.let { emit(it) }
                                            }
                                        }
                                        currentEvent = ""
                                        dataLines.clear()
                                    }
                                    line.startsWith(":") -> Unit
                                    line.startsWith("event:") -> {
                                        currentEvent = line.removePrefix("event:").trim().lowercase(Locale.ROOT)
                                    }
                                    line.startsWith("data:") -> {
                                        dataLines.add(line.removePrefix("data:").trimStart())
                                    }
                                }
                            }
                            if (currentCoroutineContext().isActive) {
                                throw IOException("Stream SSE cerrado por el servidor")
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (!currentCoroutineContext().isActive) return@flow
                val waitMs = calculateBackoffMs(attempt)
                attempt++
                Log.d(TAG, "Reconexión SSE en ${waitMs}ms: ${e.message}")
                delay(waitMs)
            } finally {
                completionHandle.dispose()
            }
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        private const val TAG = "RealtimeEventClient"
        private const val FALLBACK_POLL_MS = 20_000L
        private const val FALLBACK_RETRY_EVERY_CYCLES = 3
        private val gson = Gson()

        fun parseEventData(rawJson: String): RealtimeSyncEvent? {
            if (rawJson.isBlank()) return null
            return try {
                val payload = gson.fromJson(rawJson, RawPayload::class.java) ?: return null
                val rawScope = payload.scope?.trim()?.lowercase(Locale.ROOT) ?: return null
                val parsedScope = when (rawScope) {
                    "libros" -> RealtimeScope.LIBROS
                    "solicitudes" -> RealtimeScope.SOLICITUDES
                    "prestamos" -> RealtimeScope.PRESTAMOS
                    "multas" -> RealtimeScope.MULTAS
                    "all" -> RealtimeScope.ALL
                    else -> return null
                }
                val action = payload.action?.trim()?.takeIf { it.isNotEmpty() } ?: "sync"
                RealtimeSyncEvent(
                    scope = parsedScope,
                    action = action,
                    entityId = payload.entityId
                )
            } catch (_: Exception) {
                null
            }
        }

        fun calculateBackoffMs(attempt: Int): Long {
            return when (attempt.coerceAtLeast(0)) {
                0 -> 2_000L
                1 -> 4_000L
                2 -> 8_000L
                3 -> 15_000L
                else -> 30_000L
            }
        }
    }
}
