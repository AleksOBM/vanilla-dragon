/**
 * @fileName Main.kt
 */
package io.github.aleksobm.vanilladragon

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.aleksobm.vanilladragon.linux.StatusNotifierService
import io.github.aleksobm.vanilladragon.linux.TrayController
import io.github.aleksobm.vanilladragon.radio.RadioStreamLogger
import io.github.aleksobm.vanilladragon.tabs.ApplicationConfigLoader
import io.github.aleksobm.vanilladragon.tabs.TabMovementLogger
import io.github.aleksobm.vanilladragon.theme.isSystemDarkTheme
import io.github.aleksobm.vanilladragon.theme.ThemeMode
import io.github.aleksobm.vanilladragon.track.TrackDragLogger
import io.github.aleksobm.vanilladragon.track.TrackPlaybackLogger
import io.github.aleksobm.vanilladragon.track.AudioPlaybackErrorLogger
import io.github.aleksobm.vanilladragon.tray.AwtTrayController
import io.github.aleksobm.vanilladragon.tray.FallbackTrayController
import io.github.aleksobm.vanilladragon.tray.TrayPlaybackActions
import io.github.aleksobm.vanilladragon.tray.createDefaultMusicTrayImage
import io.github.aleksobm.vanilladragon.tray.loadTrayImageResource
import io.github.aleksobm.vanilladragon.tray.prepareTrayImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import vanilladragon.composeapp.generated.resources.Res
import vanilladragon.composeapp.generated.resources.app_icon
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Window as AwtWindow
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.io.File
import java.util.prefs.Preferences
import kotlin.time.Duration.Companion.milliseconds

private val trayStartupDiagnostic = runCatching {
    val startupLog = File(System.getProperty("java.io.tmpdir"), "vanilladragon-startup.log")
    startupLog.appendText(
        "${System.currentTimeMillis()} MainKt loaded; Java ${System.getProperty("java.version")}\n"
    )
}

private val windowsAwtConfigured = Unit.apply {
    if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
        System.setProperty("java.awt.headless", "false")
    }
}

private object WindowPositionStore {
    private val preferences = Preferences.userRoot().node("io/github/aleksobm/vanilladragon/window")

    fun load(): Point? {
        if (!preferences.getBoolean("hasPosition", false)) return null
        return Point(
            preferences.getInt("x", 0),
            preferences.getInt("y", 0)
        )
    }

    fun save(position: Point) {
        preferences.putBoolean("hasPosition", true)
        preferences.putInt("x", position.x)
        preferences.putInt("y", position.y)
    }
}

private fun screenBounds(): List<Rectangle> =
    GraphicsEnvironment.getLocalGraphicsEnvironment()
        .screenDevices
        .map { it.defaultConfiguration.bounds }

private fun placeWindow(window: AwtWindow) {
    val screens = screenBounds()
    if (screens.isEmpty()) return

    val savedPosition = WindowPositionStore.load()
    val savedBounds = savedPosition?.let {
        Rectangle(it.x, it.y, window.width.coerceAtLeast(1), window.height.coerceAtLeast(1))
    }
    val savedScreen = savedBounds?.let { bounds ->
        screens.firstOrNull { it.intersects(bounds) }
    }
    val targetScreen = savedScreen ?: runCatching {
        val pointer = MouseInfo.getPointerInfo()?.location
        screens.firstOrNull { pointer != null && it.contains(pointer) }
    }.getOrNull() ?: screens.first()
    val targetPosition = savedPosition?.takeIf { savedScreen != null } ?: Point(
        targetScreen.x + (targetScreen.width - window.width) / 2,
        targetScreen.y + (targetScreen.height - window.height) / 2
    )
    val maxX = targetScreen.x + targetScreen.width - window.width
    val maxY = targetScreen.y + targetScreen.height - window.height
    window.setLocation(
        targetPosition.x.coerceIn(targetScreen.x, maxX.coerceAtLeast(targetScreen.x)),
        targetPosition.y.coerceIn(targetScreen.y, maxY.coerceAtLeast(targetScreen.y))
    )
}

private fun saveWindowPosition(window: AwtWindow?) {
    window?.let { WindowPositionStore.save(Point(it.x, it.y)) }
}

fun main() = application {
    val applicationConfig = remember {
        ApplicationConfigLoader.load().also { config ->
            TabMovementLogger.configure(config.tabMovementLoggingEnabled)
            TrackDragLogger.configure(config.trackDragLoggingEnabled)
            TrackPlaybackLogger.configure(config.trackPlaybackLoggingEnabled)
            AudioPlaybackErrorLogger.configure(config.audioPlaybackErrorLoggingEnabled)
            RadioStreamLogger.configure(config.radioStreamDiagnosticsEnabled)
        }
    }
    val windowState = rememberWindowState(
        width = 420.dp,
        height = 700.dp,
        position = WindowPosition(Alignment.Center)
    )
    val useDarkTheme = remember(applicationConfig.theme.themeMode) {
        mutableStateOf(
            when (applicationConfig.theme.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemDarkTheme()
                ThemeMode.BLUE, ThemeMode.SEPIA -> false
                ThemeMode.DRACULA, ThemeMode.NORD, ThemeMode.AMOLED -> true
            }
        )
    }
    val windowRef = remember { mutableStateOf<AwtWindow?>(null) }
    val trayReady = remember { mutableStateOf(false) }
    val trayPlaybackActions = remember { TrayPlaybackActions() }
    val closeScope = rememberCoroutineScope()
    val isLinux = remember {
        System.getProperty("os.name").contains("linux", ignoreCase = true)
    }
    lateinit var trayController: TrayController
    remember {
        runCatching {
            javax.swing.UIManager.setLookAndFeel(
                javax.swing.UIManager.getSystemLookAndFeelClassName()
            )
        }
    }

    fun restoreWindow() {
        windowState.isMinimized = false
        windowRef.value?.let { window ->
            window.isVisible = true
            window.toFront()
            window.requestFocus()
        }
    }

    fun notifyTrayFailure() {
        trayController.showError("Unable to minimize Vanilla Dragon to the system tray.")
    }

    fun closeToTrayOrExit() {
        saveWindowPosition(windowRef.value)
        if (!trayReady.value) {
            notifyTrayFailure()
            exitApplication()
            return
        }

        runCatching {
            val window = windowRef.value ?: error("The application window is not available.")
            window.isVisible = false
            check(!window.isVisible)
        }.onFailure {
            notifyTrayFailure()
            closeScope.launch {
                delay(200.milliseconds)
                exitApplication()
            }
        }
    }

    trayController = remember {
        if (isLinux) {
            FallbackTrayController(
                // KDE handles StatusNotifier events and transparency more reliably than AWT.
                primary = StatusNotifierService(
                    onShow = ::restoreWindow,
                    onExit = ::exitApplication,
                    darkTheme = { useDarkTheme.value },
                    playbackActions = trayPlaybackActions
                ),
                fallback = AwtTrayController(
                    onShow = ::restoreWindow,
                    onExit = ::exitApplication,
                    playbackActions = trayPlaybackActions
                )
            )
        } else {
            AwtTrayController(
                onShow = ::restoreWindow,
                onExit = ::exitApplication,
                playbackActions = trayPlaybackActions
            )
        }
    }
    val darkTheme = useDarkTheme.value
    val trayImage = remember {
        runCatching {
            // Use the supplied tray asset consistently across every platform and theme.
            prepareTrayImage(loadTrayImageResource())
        }.getOrElse {
            createDefaultMusicTrayImage()
        }
    }

    DisposableEffect(trayImage) {
        trayReady.value = trayController.install(trayImage)
        onDispose {
            trayController.dispose()
            trayReady.value = false
        }
    }

    Window(
        visible = true,
        onCloseRequest = ::closeToTrayOrExit,
        title = "Vanilla Dragon",
        state = windowState,
        icon = painterResource(Res.drawable.app_icon)
    ) {
        windowRef.value = window
        window.minimumSize = Dimension(350, 500)
        DisposableEffect(window) {
            placeWindow(window)
            val moveListener = object : ComponentAdapter() {
                override fun componentMoved(event: ComponentEvent?) {
                    saveWindowPosition(window)
                }
            }
            window.addComponentListener(moveListener)
            onDispose {
                saveWindowPosition(window)
                window.removeComponentListener(moveListener)
            }
        }
        LaunchedEffect(windowState.size) {
            TabMovementLogger.logWindowSize(
                widthDp = windowState.size.width.value,
                heightDp = windowState.size.height.value,
                widthPx = window.width,
                heightPx = window.height
            )
        }

        if (applicationConfig.theme.themeMode == ThemeMode.SYSTEM) {
            LaunchedEffect(Unit) {
                while (true) {
                    useDarkTheme.value = withContext(Dispatchers.IO) {
                        isSystemDarkTheme()
                    }
                    delay(1_000.milliseconds)
                }
            }
        }

        MaterialTheme(
            colorScheme = applicationColorScheme(
                mode = applicationConfig.theme.themeMode,
                useDarkTheme = useDarkTheme.value
            )
        ) {
            Surface(modifier = Modifier.fillMaxSize()) {
                App(
                    tabMovementConfig = applicationConfig.tabMovement,
                    radioConfig = applicationConfig.radio,
                    recordingConfig = applicationConfig.recording,
                    trayPlaybackActions = trayPlaybackActions
                )
            }
        }

    }
}

private fun applicationColorScheme(
    mode: ThemeMode,
    useDarkTheme: Boolean
): ColorScheme =
    when (mode) {
        ThemeMode.BLUE -> lightColorScheme(
            primary = Color(0xFF1565C0),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD6E4FF),
            onPrimaryContainer = Color(0xFF001B3F),
            secondary = Color(0xFF00658A),
            background = Color(0xFFF8FAFF),
            surface = Color(0xFFF8FAFF)
        )

        ThemeMode.SEPIA -> lightColorScheme(
            primary = Color(0xFF795548),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEEDDD2),
            onPrimaryContainer = Color(0xFF2C160D),
            secondary = Color(0xFF8D6E63),
            background = Color(0xFFFFF8EE),
            surface = Color(0xFFFFF8EE)
        )

        ThemeMode.DRACULA -> darkColorScheme(
            primary = Color(0xFFBD93F9),
            onPrimary = Color(0xFF26143F),
            primaryContainer = Color(0xFF4A3670),
            onPrimaryContainer = Color(0xFFF1E7FF),
            secondary = Color(0xFFFF79C6),
            background = Color(0xFF282A36),
            surface = Color(0xFF282A36),
            surfaceVariant = Color(0xFF343746)
        )

        ThemeMode.NORD -> darkColorScheme(
            primary = Color(0xFF88C0D0),
            onPrimary = Color(0xFF003640),
            primaryContainer = Color(0xFF3B606A),
            onPrimaryContainer = Color(0xFFCFF5FF),
            secondary = Color(0xFF81A1C1),
            background = Color(0xFF2E3440),
            surface = Color(0xFF2E3440),
            surfaceVariant = Color(0xFF3B4252)
        )

        ThemeMode.AMOLED -> darkColorScheme(
            primary = Color(0xFF90CAF9),
            onPrimary = Color(0xFF003258),
            primaryContainer = Color(0xFF174A73),
            onPrimaryContainer = Color(0xFFD1E4FF),
            secondary = Color(0xFF80CBC4),
            background = Color.Black,
            surface = Color.Black,
            surfaceVariant = Color(0xFF171717)
        )

        ThemeMode.DARK, ThemeMode.SYSTEM ->
            if (useDarkTheme) darkColorScheme() else lightColorScheme()

        ThemeMode.LIGHT -> lightColorScheme()
    }
