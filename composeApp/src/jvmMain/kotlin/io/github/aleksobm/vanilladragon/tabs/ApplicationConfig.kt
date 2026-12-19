package io.github.aleksobm.vanilladragon.tabs

import io.github.aleksobm.vanilladragon.theme.ThemeConfig
import io.github.aleksobm.vanilladragon.recording.RadioRecordingConfig

data class ApplicationConfig(
    val theme: ThemeConfig = ThemeConfig(),
    val tabMovementLoggingEnabled: Boolean = true,
    val tabMovement: TabMovementConfig = TabMovementConfig(),
    val recording: RadioRecordingConfig = RadioRecordingConfig()
)
