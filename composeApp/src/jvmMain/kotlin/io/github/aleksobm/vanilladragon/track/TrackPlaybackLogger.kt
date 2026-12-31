/**
 * @fileName TrackPlaybackLogger.kt
 */
package io.github.aleksobm.vanilladragon.track

import java.io.File

internal object TrackPlaybackLogger {
    private val logFile = File(System.getProperty("user.home"), "Vanilla Dragon/track-playback.log")

    @Volatile
    private var enabled = false

    fun configure(enabled: Boolean) {
        this.enabled = enabled
    }

    @Synchronized
    fun log(event: String, details: String = "") {
        if (!enabled) return
        runCatching {
            logFile.parentFile?.mkdirs()
            val suffix = if (details.isBlank()) "" else " $details"
            logFile.appendText("${System.currentTimeMillis()} $event$suffix\n")
        }.onFailure { error ->
            System.err.println("Unable to write track playback log: ${error.message}")
        }
    }
}
