package io.github.aleksobm.vanilladragon.tabs

import io.github.aleksobm.vanilladragon.theme.ThemeConfig
import io.github.aleksobm.vanilladragon.recording.RadioRecordingConfig
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class RadioStreamConfig(
    val cacheDuration: Duration = 3.seconds
)

data class ApplicationConfig(
    val theme: ThemeConfig = ThemeConfig(),
    val tabMovementLoggingEnabled: Boolean = true,
    val trackDragLoggingEnabled: Boolean = false,
    val trackPlaybackLoggingEnabled: Boolean = false,
    val audioPlaybackErrorLoggingEnabled: Boolean = false,
    val radioStreamDiagnosticsEnabled: Boolean = false,
    val tabMovement: TabMovementConfig = TabMovementConfig(),
    val radio: RadioStreamConfig = RadioStreamConfig(),
    val recording: RadioRecordingConfig = RadioRecordingConfig()
)
