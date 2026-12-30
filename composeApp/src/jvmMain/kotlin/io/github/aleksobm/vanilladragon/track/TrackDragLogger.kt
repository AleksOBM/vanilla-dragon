/**
 * @fileName TrackDragLogger.kt
 */
package io.github.aleksobm.vanilladragon.track

import androidx.compose.ui.geometry.Offset
import java.io.File

internal object TrackDragLogger {
    private val logFile = File(System.getProperty("user.home"), "Vanilla Dragon/track-drag.log")

    @Volatile
    private var enabled = false

    fun configure(enabled: Boolean) {
        this.enabled = enabled
    }

    fun logStart(track: Track, position: Offset, boundsCount: Int) {
        log(
            "START path=${track.path}, name=${track.name}, " +
                    "position=${position.x},${position.y}, boundsCount=$boundsCount"
        )
    }

    fun logMove(track: Track, position: Offset) {
        log("MOVE path=${track.path}, position=${position.x},${position.y}")
    }

    fun logEnd(track: Track, position: Offset, targetIndex: Int?, boundsCount: Int) {
        log(
            "END path=${track.path}, position=${position.x},${position.y}, " +
                    "targetIndex=$targetIndex, boundsCount=$boundsCount"
        )
    }

    fun logCopy(
        track: Track,
        targetIndex: Int?,
        targetFound: Boolean,
        copied: Boolean,
        reason: String
    ) {
        log(
            "COPY path=${track.path}, targetIndex=$targetIndex, " +
                    "targetFound=$targetFound, copied=$copied, reason=$reason"
        )
    }

    @Synchronized
    private fun log(message: String) {
        if (!enabled) return
        runCatching {
            logFile.parentFile?.mkdirs()
            logFile.appendText("${System.currentTimeMillis()} $message\n")
        }.onFailure { error ->
            System.err.println("Unable to write track drag log: ${error.message}")
        }
    }
}
