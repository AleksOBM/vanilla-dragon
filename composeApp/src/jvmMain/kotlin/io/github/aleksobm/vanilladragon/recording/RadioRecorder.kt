package io.github.aleksobm.vanilladragon.recording

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds

data class RadioRecordingConfig(
    val directory: String = "~/Music/Vanilla Dragon/Recordings",
    val ffmpegPath: String = "ffmpeg",
    val format: String = "flac"
)

class RadioRecorder(private val config: RadioRecordingConfig) {
    private companion object {
        const val FFMPEG = "ffmpeg"
        const val SAMPLE_RATE = 44_100
        const val CHANNELS = 2
        const val BYTES_PER_SAMPLE = 2
        const val NO_DATA_TIMEOUT_MILLIS = 8_000L
        const val SILENCE_CHUNK_MILLIS = 1_000L
        val FILE_TIME_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    }

    @Volatile
    private var decoderProcess: Process? = null

    @Volatile
    private var encoderProcess: Process? = null

    suspend fun record(url: String, stationName: String): Path = withContext(Dispatchers.IO) {
        require(config.format.equals("flac", ignoreCase = true)) {
            "Only FLAC recording is supported"
        }

        val ffmpeg = resolveFfmpegPath()
        val directory = resolveDirectory(config.directory)
        Files.createDirectories(directory)
        val output = directory.resolve(
            "${safeFileName(stationName)}_${LocalDateTime.now().format(FILE_TIME_FORMAT)}.flac"
        )
        val encoder = startEncoder(ffmpeg, output)
        encoderProcess = encoder

        val pcmInput = encoder.outputStream
        var silenceStartNanos: Long? = null
        var silenceWrittenUntilNanos = 0L
        var retryDelayMillis = 1_000L

        fun beginSilence(startNanos: Long) {
            if (silenceStartNanos == null) {
                silenceStartNanos = startNanos
                silenceWrittenUntilNanos = startNanos
            }
        }

        fun appendSilenceUntil(nowNanos: Long) {
            val startNanos = silenceStartNanos ?: return
            val fromNanos = max(startNanos, silenceWrittenUntilNanos)
            val durationMillis = ((nowNanos - fromNanos) / 1_000_000L).coerceAtLeast(0L)
            if (durationMillis > 0) {
                writeSilence(pcmInput, durationMillis)
                silenceWrittenUntilNanos = nowNanos
            }
        }

        try {
            while (currentCoroutineContext().isActive) {
                val decoderResult = runDecoder(url) { data, size, nowNanos ->
                    if (silenceStartNanos != null) {
                        appendSilenceUntil(nowNanos)
                        silenceStartNanos = null
                    }
                    pcmInput.write(data, 0, size)
                }

                if (!currentCoroutineContext().isActive) break

                beginSilence(decoderResult.lastDataNanos)
                appendSilenceUntil(System.nanoTime())
                delayWithSilence(retryDelayMillis) { nowNanos ->
                    appendSilenceUntil(nowNanos)
                }
                retryDelayMillis = min(retryDelayMillis * 2, 10_000L)
            }
        } finally {
            runCatching { pcmInput.close() }
            decoderProcess?.destroyForcibly()
            encoder.destroy()
            encoder.waitFor()
            decoderProcess = null
            encoderProcess = null
        }

        output
    }

    fun stop() {
        decoderProcess?.destroyForcibly()
        encoderProcess?.outputStream?.let { runCatching { it.close() } }
        encoderProcess?.destroy()
    }

    private suspend fun runDecoder(
        url: String,
        onData: (ByteArray, Int, Long) -> Unit
    ): DecoderResult {
        val decoder = withContext(Dispatchers.IO) {
            ProcessBuilder(
                resolveFfmpegPath(),
                "-nostdin",
                "-hide_banner",
                "-loglevel",
                "error",
                "-i",
                url,
                "-vn",
                "-f",
                "s16le",
                "-ar",
                SAMPLE_RATE.toString(),
                "-ac",
                CHANNELS.toString(),
                "pipe:1"
            )
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
        }
        decoderProcess = decoder

        val output = decoder.inputStream
        val buffer = ByteArray(SAMPLE_RATE * CHANNELS * BYTES_PER_SAMPLE / 10)
        val sessionStartNanos = System.nanoTime()
        var lastDataNanos = sessionStartNanos

        try {
            while (currentCoroutineContext().isActive) {
                val available = withContext(Dispatchers.IO) {
                    output.available()
                }
                if (available > 0) {
                    val size = withContext(Dispatchers.IO) {
                        output.read(buffer, 0, min(available, buffer.size))
                    }
                    if (size > 0) {
                        val nowNanos = System.nanoTime()
                        onData(buffer, size, nowNanos)
                        lastDataNanos = nowNanos
                    }
                } else if (!decoder.isAlive) {
                    break
                } else if ((System.nanoTime() - lastDataNanos) / 1_000_000L >= NO_DATA_TIMEOUT_MILLIS) {
                    decoder.destroyForcibly()
                    break
                } else {
                    delay(100.milliseconds)
                }
            }
        } finally {
            withContext(Dispatchers.IO) {
                runCatching { output.close() }
            }
            decoder.destroyForcibly()
            withContext(Dispatchers.IO) {
                decoder.waitFor()
            }
            decoderProcess = null
        }
        return DecoderResult(lastDataNanos)
    }

    private suspend fun delayWithSilence(
        durationMillis: Long,
        onTick: (Long) -> Unit
    ) {
        var remaining = durationMillis
        while (remaining > 0 && currentCoroutineContext().isActive) {
            val tick = min(remaining, SILENCE_CHUNK_MILLIS)
            delay(tick.milliseconds)
            onTick(System.nanoTime())
            remaining -= tick
        }
    }

    private fun startEncoder(ffmpeg: String, output: Path): Process =
        ProcessBuilder(
            ffmpeg,
            "-y",
            "-nostdin",
            "-hide_banner",
            "-loglevel",
            "error",
            "-f",
            "s16le",
            "-ar",
            SAMPLE_RATE.toString(),
            "-ac",
            CHANNELS.toString(),
            "-i",
            "pipe:0",
            "-c:a",
            "flac",
            output.toString()
        )
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()

    private fun resolveFfmpegPath(): String {
        val path = config.ffmpegPath.trim()
        return when {
            path.isEmpty() -> FFMPEG
            path == "~" -> Paths.get(System.getProperty("user.home")).toString()
            path.startsWith("~/") ->
                Paths.get(System.getProperty("user.home"), path.substring(2)).toString()
            else -> path
        }
    }

    private fun writeSilence(output: java.io.OutputStream, durationMillis: Long) {
        val bytesPerSecond = SAMPLE_RATE * CHANNELS * BYTES_PER_SAMPLE
        val byteCount = (durationMillis * bytesPerSecond / 1_000L).toInt()
        val chunk = ByteArray(min(byteCount, bytesPerSecond))
        var remaining = byteCount
        while (remaining > 0) {
            val size = min(remaining, chunk.size)
            output.write(chunk, 0, size)
            remaining -= size
        }
    }

    private fun resolveDirectory(value: String): Path {
        val path = value.trim()
        return if (path == "~") {
            Paths.get(System.getProperty("user.home"))
        } else if (path.startsWith("~/")) {
            Paths.get(System.getProperty("user.home"), path.substring(2))
        } else {
            Paths.get(path)
        }
    }

    private fun safeFileName(value: String): String =
        value.replace(Regex("""[^\p{L}\p{N}._-]+"""), "_")
            .trim('_')
            .ifBlank { "radio" }

    private data class DecoderResult(val lastDataNanos: Long)
}
