package io.github.aleksobm.vnmusic.tabs

import io.github.aleksobm.vnmusic.theme.ThemeConfig
import io.github.aleksobm.vnmusic.recording.RadioRecordingConfig

data class ApplicationConfig(
    val theme: ThemeConfig = ThemeConfig(),
    val tabMovementLoggingEnabled: Boolean = true,
    val tabMovement: TabMovementConfig = TabMovementConfig(),
    val recording: RadioRecordingConfig = RadioRecordingConfig()
)
