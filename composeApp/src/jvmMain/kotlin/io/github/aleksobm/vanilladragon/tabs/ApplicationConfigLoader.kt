/**
 * Loads embedded defaults and optional application.yaml overrides.
 */
package io.github.aleksobm.vanilladragon.tabs

import io.github.aleksobm.vanilladragon.recording.RadioRecordingConfig
import io.github.aleksobm.vanilladragon.theme.ThemeConfig
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.error.YAMLException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

object ApplicationConfigLoader {
    private const val EXTERNAL_CONFIG_NAME = "application.yaml"
    private const val EXTERNAL_CONFIG_DIRECTORY = "resources"
    private const val DEFAULT_CONFIG_RESOURCE = "/application-defaults.yaml"

    fun load(): ApplicationConfig {
        val defaults = loadYamlResource(DEFAULT_CONFIG_RESOURCE)
        val externalPath = resolveExternalConfigPath()
        if (!Files.isRegularFile(externalPath)) {
            return defaults.toApplicationConfig()
        }

        return try {
            val external = Files.newInputStream(externalPath).use { input ->
                Yaml().load<Any?>(input).asStringMap()
            }
            defaults.toApplicationConfig().withOverrides(external)
        } catch (exception: IOException) {
            warnFallback(externalPath, exception)
            defaults.toApplicationConfig()
        } catch (exception: YAMLException) {
            warnFallback(externalPath, exception)
            defaults.toApplicationConfig()
        } catch (exception: IllegalArgumentException) {
            warnFallback(externalPath, exception)
            defaults.toApplicationConfig()
        }
    }

    private fun loadYamlResource(resourceName: String): Map<String, Any?> {
        val input = ApplicationConfigLoader::class.java.getResourceAsStream(resourceName)
            ?: error("Embedded configuration resource is missing: $resourceName")
        return input.use { Yaml().load<Any?>(it).asStringMap() }
    }

    private fun resolveExternalConfigPath(): Path {
        val codeSource = ApplicationConfigLoader::class.java.protectionDomain.codeSource
        val location = Paths.get(codeSource.location.toURI())
        val directory = if (Files.isRegularFile(location)) {
            location.parent
        } else {
            Paths.get(System.getProperty("user.dir"))
        }
        // Native installers place appResourcesRootDir under the application directory.
        val candidates = listOf(
            directory.resolve(EXTERNAL_CONFIG_DIRECTORY).resolve(EXTERNAL_CONFIG_NAME),
            directory.resolve(EXTERNAL_CONFIG_NAME)
        )
        return candidates.firstOrNull(Files::isRegularFile) ?: candidates.first()
    }

    private fun warnFallback(path: Path, exception: Exception) {
        System.err.println(
            "Unable to load $path: ${exception.message}. Using embedded defaults."
        )
    }

    private fun Any?.asStringMap(): Map<String, Any?> {
        val map = this as? Map<*, *> ?: return emptyMap()
        return map.entries.associate { entry ->
            entry.key.toString() to entry.value
        }
    }

    private fun Map<String, Any?>.tabs(): Map<String, Any?> =
        this["tabs"].asStringMap()

    private fun Map<String, Any?>.logging(): Map<String, Any?> =
        this["logging"].asStringMap()

    private fun Map<String, Any?>.recording(): Map<String, Any?> =
        this["recording"].asStringMap()

    private fun Map<String, Any?>.radio(): Map<String, Any?> =
        this["radio"].asStringMap()

    private fun Map<String, Any?>.toApplicationConfig(): ApplicationConfig {
        val values = tabs()
        val logging = logging()
        val radio = radio()
        val recording = recording()
        return ApplicationConfig(
            theme = ThemeConfig.fromYaml(this["theme"] ?: "system"),
            tabMovementLoggingEnabled = logging.boolean("tabMovement", true),
            trackDragLoggingEnabled = logging.boolean("trackDrag", false),
            trackPlaybackLoggingEnabled = logging.boolean("trackPlayback", false),
            audioPlaybackErrorLoggingEnabled = logging.boolean("audioPlaybackErrors", false),
            radioStreamDiagnosticsEnabled = logging.boolean("radioStreamDiagnostics", false),
            radio = RadioStreamConfig(
                cacheDuration = radio.long("streamCacheSeconds", 3)
                    .coerceAtLeast(0)
                    .seconds
            ),
            tabMovement = TabMovementConfig(
                allowMoveLeft = values.boolean("allowMoveLeft", true),
                allowMoveRight = values.boolean("allowMoveRight", true),
                maxTabWidthDp = values.int("maxTabWidthDp", 280),
                leftCompensationPx = values.int("leftCompensationPx", 0),
                rightCompensationPx = values.int("rightCompensationPx", 0),
                autoScrollEdgePx = values.int("autoScrollEdgePx", 48),
                autoScrollHiddenThreshold = values.float("autoScrollHiddenThreshold", 0.3f),
                reorderOverlapPx = values.int("reorderOverlapPx", 10),
                placementAnimationDurationMillis = values.int(
                    "placementAnimationDurationMillis",
                    600
                ),
                reorderPause = values.long("reorderPause", 1080).milliseconds,
                scrollWheelStepPx = values.float("scrollWheelStepPx", 50f)
            ),
            recording = RadioRecordingConfig(
                directory = recording.string(
                    "directory",
                    "~/Music/Vanilla Dragon/Recordings"
                ),
                ffmpegPath = recording.string("ffmpegPath", "ffmpeg"),
                format = recording.string("format", "flac")
            )
        )
    }

    private fun ApplicationConfig.withOverrides(
        overrides: Map<String, Any?>
    ): ApplicationConfig {
        val values = overrides.tabs()
        val logging = overrides.logging()
        val radio = overrides.radio()
        val recording = overrides.recording()
        return copy(
            theme = overrides["theme"]?.let(ThemeConfig::fromYaml) ?: theme,
            tabMovementLoggingEnabled = logging.boolean(
                "tabMovement",
                tabMovementLoggingEnabled
            ),
            trackDragLoggingEnabled = logging.boolean(
                "trackDrag",
                trackDragLoggingEnabled
            ),
            trackPlaybackLoggingEnabled = logging.boolean(
                "trackPlayback",
                trackPlaybackLoggingEnabled
            ),
            audioPlaybackErrorLoggingEnabled = logging.boolean(
                "audioPlaybackErrors",
                audioPlaybackErrorLoggingEnabled
            ),
            // Radio diagnostics are admin-controlled and cannot be enabled by user YAML.
            radioStreamDiagnosticsEnabled = radioStreamDiagnosticsEnabled,
            radio = RadioStreamConfig(
                cacheDuration = radio.long(
                    "streamCacheSeconds",
                    this@withOverrides.radio.cacheDuration.inWholeSeconds
                ).coerceAtLeast(0).seconds
            ),
            tabMovement = tabMovement.copy(
                allowMoveLeft = values.boolean("allowMoveLeft", tabMovement.allowMoveLeft),
                allowMoveRight = values.boolean("allowMoveRight", tabMovement.allowMoveRight),
                maxTabWidthDp = values.int("maxTabWidthDp", tabMovement.maxTabWidthDp),
                leftCompensationPx = values.int(
                    "leftCompensationPx",
                    tabMovement.leftCompensationPx
                ),
                rightCompensationPx = values.int(
                    "rightCompensationPx",
                    tabMovement.rightCompensationPx
                ),
                autoScrollEdgePx = values.int(
                    "autoScrollEdgePx",
                    tabMovement.autoScrollEdgePx
                ),
                autoScrollHiddenThreshold = values.float(
                    "autoScrollHiddenThreshold",
                    tabMovement.autoScrollHiddenThreshold
                ),
                reorderOverlapPx = values.int(
                    "reorderOverlapPx",
                    tabMovement.reorderOverlapPx
                ),
                placementAnimationDurationMillis = values.int(
                    "placementAnimationDurationMillis",
                    tabMovement.placementAnimationDurationMillis
                ),
                reorderPause = values.long(
                    "reorderPause",
                    tabMovement.reorderPause.inWholeMilliseconds
                ).milliseconds,
                scrollWheelStepPx = values.float(
                    "scrollWheelStepPx",
                    tabMovement.scrollWheelStepPx
                )
            ),
            recording = recording.let {
                this@withOverrides.recording.copy(
                    directory = it.string(
                        "directory",
                        this@withOverrides.recording.directory
                    ),
                    ffmpegPath = it.string(
                        "ffmpegPath",
                        this@withOverrides.recording.ffmpegPath
                    ),
                    format = it.string(
                        "format",
                        this@withOverrides.recording.format
                    )
                )
            }
        )
    }

    private fun Map<String, Any?>.int(key: String, default: Int): Int =
        this[key].numberValue()?.toInt() ?: default

    private fun Map<String, Any?>.long(key: String, default: Long): Long =
        this[key].numberValue()?.toLong() ?: default

    private fun Map<String, Any?>.float(key: String, default: Float): Float =
        this[key].numberValue()?.toFloat() ?: default

    private fun Map<String, Any?>.boolean(key: String, default: Boolean): Boolean =
        when (val value = this[key]) {
            is Boolean -> value
            is String -> value.toBooleanStrictOrNull() ?: default
            else -> default
        }

    private fun Map<String, Any?>.string(key: String, default: String): String =
        (this[key] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: default

    private fun Any?.numberValue(): Number? =
        this as? Number ?: (this as? String)?.toDoubleOrNull()
}
