/**
 * @fileName AwtTrayController.kt
 */
package io.github.aleksobm.vanilladragon.tray

import io.github.aleksobm.vanilladragon.linux.TrayController
import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.io.File

internal class AwtTrayController(
    private val onShow: () -> Unit,
    private val onExit: () -> Unit,
    private val playbackActions: TrayPlaybackActions
) : TrayController {
    private var trayIcon: TrayIcon? = null

    override fun install(image: Image): Boolean {
        if (!SystemTray.isSupported()) {
            reportTrayError("SystemTray.isSupported() returned false.")
            return false
        }

        return try {
            val systemTray = SystemTray.getSystemTray()
            val traySize = systemTray.trayIconSize
            val popup = PopupMenu().apply {
                add(MenuItem("Play").also { item ->
                    item.addActionListener { playbackActions.onPlay() }
                })
                add(MenuItem("Pause").also { item ->
                    item.addActionListener { playbackActions.onPause() }
                })
                add(MenuItem("Stop").also { item ->
                    item.addActionListener { playbackActions.onStop() }
                })
                addSeparator()
                add(MenuItem("Show").also { item ->
                    item.addActionListener { onShow() }
                })
                addSeparator()
                add(MenuItem("Exit").also { item ->
                    item.addActionListener { onExit() }
                })
            }
            val icon = TrayIcon(resizeTrayIcon(image, traySize), "Vanilla Dragon").apply {
                isImageAutoSize = false
                popupMenu = popup
                addActionListener { onShow() }
            }

            systemTray.add(icon)
            trayIcon = icon
            writeTrayLog("Tray icon installed successfully.")
            true
        } catch (error: Exception) {
            reportTrayError("Unable to add the icon to the system tray.", error)
            false
        }
    }

    private fun reportTrayError(message: String, error: Exception? = null) {
        val details = buildString {
            appendLine(message)
            error?.let {
                appendLine("${it::class.java.name}: ${it.message}")
                it.stackTrace.forEach { frame -> appendLine("\tat $frame") }
            }
        }
        writeTrayLog(details)
        System.err.println(details)
    }

    private fun writeTrayLog(message: String) {
        val logFiles = listOf(
            File(System.getProperty("user.home"), "Vanilla Dragon/tray-error.log"),
            File(System.getProperty("java.io.tmpdir"), "vanilla-dragon-tray-error.log")
        )
        logFiles.forEach { logFile ->
            runCatching {
                logFile.parentFile?.mkdirs()
                logFile.appendText("${System.currentTimeMillis()} $message\n")
            }
        }
    }

    override fun showError(message: String) {
        runCatching {
            trayIcon?.displayMessage(
                "Vanilla Dragon", message, TrayIcon.MessageType.ERROR
            )
        }
    }

    override fun dispose() {
        trayIcon?.let { icon ->
            runCatching { SystemTray.getSystemTray().remove(icon) }
        }
        trayIcon = null
    }
}

internal class FallbackTrayController(
    private val primary: TrayController,
    private val fallback: TrayController
) : TrayController {
    private var active: TrayController? = null

    override fun install(image: Image): Boolean {
        active = if (primary.install(image)) primary else fallback.takeIf { it.install(image) }
        return active != null
    }

    override fun showError(message: String) {
        active?.showError(message)
    }

    override fun dispose() {
        primary.dispose()
        fallback.dispose()
        active = null
    }
}
