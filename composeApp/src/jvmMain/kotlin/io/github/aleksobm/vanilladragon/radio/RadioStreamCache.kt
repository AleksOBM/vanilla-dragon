package io.github.aleksobm.vanilladragon.radio

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.URI
import java.util.ArrayDeque
import java.util.concurrent.Executors
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Keeps a small live window in front of the native player and exposes it to all consumers.
 */
class RadioStreamCache(
    private val duration: Duration,
    private val onDiscontinuity: () -> Unit = {}
) : AutoCloseable {
    private data class Chunk(val receivedAtNanos: Long, val bytes: ByteArray)

    private val lock = Object()
    private val chunks = ArrayDeque<Chunk>()
    private var firstChunkIndex = 0L
    private var ready = false
    private var activeClients = 0
    @Volatile
    private var streamGeneration = 0L
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val executor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "radio-cache-client").apply { isDaemon = true }
    }
    private val cacheUrl = "http://127.0.0.1:${server.address.port}/stream"

    @Volatile
    private var active = false

    @Volatile
    private var session = 0L

    @Volatile
    private var upstreamConnection: HttpURLConnection? = null

    @Volatile
    private var upstreamThread: Thread? = null

    init {
        server.createContext("/stream", ::handleClient)
        server.executor = executor
        server.start()
    }

    fun start(url: String) {
        RadioStreamLogger.log("CACHE_START", "host=${runCatching { URI(url).host }.getOrNull()}")
        stop()
        val currentSession = synchronized(lock) {
            session++
            firstChunkIndex = 0L
            ready = false
            session
        }
        synchronized(lock) {
            active = true
            lock.notifyAll()
        }
        upstreamThread = Thread({ readUpstream(url, currentSession) }, "radio-cache-upstream").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        RadioStreamLogger.log("CACHE_STOP")
        synchronized(lock) {
            active = false
            session++
            chunks.clear()
            firstChunkIndex = 0L
            ready = false
            streamGeneration++
            lock.notifyAll()
        }
        upstreamConnection?.disconnect()
        upstreamThread?.interrupt()
        upstreamThread = null
    }

    suspend fun awaitReady() {
        val requiredNanos = duration.inWholeNanoseconds.coerceAtLeast(0L)
        while (active) {
            val isReady = synchronized(lock) {
                chunks.isNotEmpty() && (requiredNanos == 0L || this@RadioStreamCache.ready)
            }
            if (isReady) return
            delay(100.milliseconds)
        }
    }

    fun url(): String = cacheUrl

    override fun close() {
        stop()
        server.stop(0)
        executor.shutdownNow()
    }

    private fun readUpstream(url: String, currentSession: Long) {
        var retryDelayMillis = 250L
        while (active && session == currentSession) {
            var connection: HttpURLConnection? = null
            try {
                connection = URI(url).toURL().openConnection() as HttpURLConnection
                connection.connectTimeout = 5_000
                // Do not reconnect on a normal sparse radio stream; the cache covers short outages.
                connection.readTimeout = duration.inWholeMilliseconds
                    .plus(2_000L)
                    .coerceAtLeast(5_000L)
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()
                connection.instanceFollowRedirects = true
                upstreamConnection = connection
                connection.connect()
                RadioStreamLogger.log(
                    "UPSTREAM_CONNECTED",
                    "session=$currentSession response=${connection.responseCode}"
                )
                if (connection.responseCode !in 200..399) {
                    throw IOException("Radio stream returned HTTP ${connection.responseCode}")
                }

                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    while (active && session == currentSession) {
                        val size = input.read(buffer)
                        if (size < 0) break
                        if (size == 0) continue
                        append(buffer.copyOf(size), currentSession)
                    }
                }
                retryDelayMillis = 250L
            } catch (exception: IOException) {
                RadioStreamLogger.log(
                    "UPSTREAM_ERROR",
                    "session=$currentSession type=${exception::class.simpleName} message=${exception.message}"
                )
            } finally {
                if (active && session == currentSession) {
                    resetAfterUpstreamDisconnect(currentSession)
                }
                connection?.disconnect()
                if (upstreamConnection === connection) {
                    upstreamConnection = null
                }
            }

            if (active && session == currentSession) {
                try {
                    Thread.sleep(retryDelayMillis)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return
                }
                retryDelayMillis = (retryDelayMillis * 2).coerceAtMost(10_000L)
            }
        }
    }

    private fun resetAfterUpstreamDisconnect(currentSession: Long) {
        RadioStreamLogger.log("UPSTREAM_RESET", "session=$currentSession")
        var notifyDiscontinuity = false
        synchronized(lock) {
            if (!active || session != currentSession) return
            // Never append bytes from a new AAC connection to the previous decoder session.
            notifyDiscontinuity = activeClients > 0
            chunks.clear()
            firstChunkIndex = 0L
            ready = false
            streamGeneration++
            lock.notifyAll()
        }
        if (notifyDiscontinuity) onDiscontinuity()
    }

    private fun append(bytes: ByteArray, currentSession: Long) {
        val now = System.nanoTime()
        synchronized(lock) {
            if (!active || session != currentSession) return
            chunks.addLast(Chunk(now, bytes))
            val maxAge = duration.inWholeNanoseconds.coerceAtLeast(0L)
            if (maxAge == 0L ||
                now - chunks.first.receivedAtNanos >= maxAge
            ) {
                ready = true
            }
            while (chunks.size > 1 &&
                now - chunks.first.receivedAtNanos > maxAge
            ) {
                chunks.removeFirst()
                firstChunkIndex++
            }
            lock.notifyAll()
        }
    }

    private fun handleClient(exchange: HttpExchange) {
        if (!active) {
            exchange.sendResponseHeaders(503, -1)
            exchange.close()
            return
        }

        try {
            RadioStreamLogger.log("CLIENT_OPEN")
            exchange.responseHeaders["Content-Type"] = "application/octet-stream"
            exchange.responseHeaders["Cache-Control"] = "no-cache"
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { output ->
                var clientGeneration: Long
                var index: Long
                synchronized(lock) {
                    clientGeneration = streamGeneration
                    index = firstChunkIndex
                    activeClients++
                }
                while (active && clientGeneration == streamGeneration) {
                    var overflowed = false
                    val chunk = synchronized(lock) {
                        while (active &&
                            clientGeneration == streamGeneration &&
                            index >= firstChunkIndex + chunks.size
                        ) {
                            lock.wait(500L)
                        }
                        if (!active || clientGeneration != streamGeneration) {
                            null
                        } else if (index < firstChunkIndex) {
                            // Never jump into the middle of a compressed AAC frame.
                            overflowed = true
                            null
                        } else {
                            chunks.elementAtOrNull((index - firstChunkIndex).toInt())
                                ?.also { index++ }
                        }
                    }
                    if (overflowed) {
                        RadioStreamLogger.log("CLIENT_OVERFLOW", "generation=$clientGeneration")
                        requestReconnect(clientGeneration)
                        break
                    }
                    if (chunk == null) continue
                    output.write(chunk.bytes)
                    output.flush()
                }
            }
        } catch (_: IOException) {
            // A player or recorder may close its HTTP connection during a track switch.
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            synchronized(lock) {
                activeClients = (activeClients - 1).coerceAtLeast(0)
            }
            RadioStreamLogger.log("CLIENT_CLOSE")
            exchange.close()
        }
    }

    private fun requestReconnect(clientGeneration: Long) {
        RadioStreamLogger.log("CACHE_RECONNECT", "generation=$clientGeneration")
        var notifyDiscontinuity = false
        synchronized(lock) {
            if (!active || clientGeneration != streamGeneration) return
            notifyDiscontinuity = activeClients > 0
            chunks.clear()
            firstChunkIndex = 0L
            ready = false
            streamGeneration++
            lock.notifyAll()
        }
        // Force the upstream loop to open a fresh decoder-aligned connection.
        upstreamConnection?.disconnect()
        if (notifyDiscontinuity) onDiscontinuity()
    }
}
