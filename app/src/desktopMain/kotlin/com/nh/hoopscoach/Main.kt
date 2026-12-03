package com.nh.hoopscoach

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.nh.hoopscoach.ui.App
import com.nh.hoopscoach.ui.GameViewModel
import java.io.File

fun main() {
    val home = File(System.getProperty("user.home"), ".hoopsdynasty").apply { mkdirs() }
    PlatformContext.filesDir = home
    SaveTransfer.host = DesktopTransferHost()
    PlatformContext.versionName = "3.9-pro.292"
    // A Windows app has no console, so errors go to a log beside the saves (the previous run's is kept).
    runCatching {
        val log = File(home, "hoops-log.txt")
        if (log.exists()) log.copyTo(File(home, "hoops-log-previous.txt"), overwrite = true)
        val out = java.io.PrintStream(java.io.FileOutputStream(log), true, "UTF-8")
        out.println("Hoops Dynasty Pro ${PlatformContext.versionName} · ${System.getProperty("os.name")} ${System.getProperty("os.version")} · Java ${System.getProperty("java.version")} · ${java.util.Date()}")
        System.setErr(out)
    }
    CrashReporter.version = PlatformContext.versionName
    CrashReporter.install(home, "${System.getProperty("os.name")} ${System.getProperty("os.version")}; Java ${System.getProperty("java.version")}")
    application {
        // Made once and remembered: if the window recomposes (a display-scaling change can do that on
        // Windows), a fresh game must not be created and send it back to "Building your league". Made
        // inside the application so Compose sets up the windowing system first.
        val vm = androidx.compose.runtime.remember { GameViewModel() }
        Game(vm)
    }
}

private val TAB_KEYS = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)

private data class SavedWindow(
    val width: Int,
    val height: Int,
    val maximized: Boolean,
)

/** Compute a comfortable initial window size, restoring the user's last size/maximized state clamped to screen bounds. */
private fun initialWindowPrefs(): SavedWindow {
    val (availW, availH) = runCatching {
        val gc = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
        val bounds = gc.bounds
        val insets = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
        (bounds.width - insets.left - insets.right).coerceAtLeast(960) to
            (bounds.height - insets.top - insets.bottom).coerceAtLeast(660)
    }.getOrDefault(1440 to 900)
    val defaultW = minOf(1400, (availW * 0.92).toInt())
    val defaultH = minOf(880, (availH * 0.92).toInt())
    val saved = runCatching {
        val f = File(PlatformContext.filesDir, "window-state.txt")
        if (!f.isFile) return@runCatching null
        val parts = f.readText().trim().split(',')
        if (parts.size < 3) return@runCatching null
        val w = parts[0].toIntOrNull()?.coerceIn(640, availW) ?: defaultW
        val h = parts[1].toIntOrNull()?.coerceIn(620, availH) ?: defaultH
        val max = parts[2].equals("true", ignoreCase = true)
        SavedWindow(w, h, max)
    }.getOrNull()
    return saved ?: SavedWindow(defaultW, defaultH, false)
}

private fun saveWindowPrefs(state: androidx.compose.ui.window.WindowState) {
    runCatching {
        val max = state.placement == androidx.compose.ui.window.WindowPlacement.Maximized
        val w = state.size.width.value.toInt().coerceAtLeast(640)
        val h = state.size.height.value.toInt().coerceAtLeast(620)
        File(PlatformContext.filesDir, "window-state.txt").writeText("$w,$h,$max")
    }
}

@androidx.compose.runtime.Composable
private fun androidx.compose.ui.window.ApplicationScope.Game(vm: GameViewModel) {
    val prefs = androidx.compose.runtime.remember { initialWindowPrefs() }
    val state = rememberWindowState(
        width = prefs.width.dp,
        height = prefs.height.dp,
        placement = if (prefs.maximized) androidx.compose.ui.window.WindowPlacement.Maximized else androidx.compose.ui.window.WindowPlacement.Floating,
        position = androidx.compose.ui.window.WindowPosition.Aligned(androidx.compose.ui.Alignment.Center),
    )
    Window(
        onCloseRequest = {
            saveWindowPrefs(state)
            vm.saveSoon()
            exitApplication()
        },
        title = "Hoops Dynasty Pro",
        icon = androidx.compose.runtime.remember { com.nh.hoopscoach.ui.AppIcon.Art() },
        state = state,
        // Keys a text box doesn't take: Esc back, Space/Enter continue, S sim the day, W sim a week,
        // 1-5 tabs, Ctrl+K quick search, Ctrl+S save, Ctrl+D theme, Ctrl+, settings, F11 maximize, F1 shortcuts.
        onKeyEvent = { event ->
            if (event.type != KeyEventType.KeyDown) false
            else when {
                event.key == Key.Escape -> {
                    when {
                        com.nh.hoopscoach.ui.BigScreen.showCommandPalette -> {
                            com.nh.hoopscoach.ui.BigScreen.showCommandPalette = false
                            true
                        }
                        com.nh.hoopscoach.ui.BigScreen.showShortcuts -> {
                            com.nh.hoopscoach.ui.BigScreen.showShortcuts = false
                            true
                        }
                        vm.stack.isNotEmpty() -> vm.back()
                        com.nh.hoopscoach.ui.BigScreen.desktopView != com.nh.hoopscoach.ui.BigScreen.DesktopSubView.NONE -> {
                            com.nh.hoopscoach.ui.BigScreen.desktopView = com.nh.hoopscoach.ui.BigScreen.DesktopSubView.NONE
                            true
                        }
                        else -> vm.back()
                    }
                }
                event.isCtrlPressed && event.key == Key.K -> {
                    if (vm.league != null) {
                        com.nh.hoopscoach.ui.BigScreen.showCommandPalette = !com.nh.hoopscoach.ui.BigScreen.showCommandPalette
                    }
                    true
                }
                event.isCtrlPressed && event.key == Key.S -> { vm.saveSoon(); vm.toast("Saved"); true }
                event.isCtrlPressed && event.key == Key.D -> {
                    val darkNow = com.nh.hoopscoach.ui.ThemePref.mode == com.nh.hoopscoach.ui.ThemePref.Mode.DARK
                    com.nh.hoopscoach.ui.ThemePref.cycle(darkNow)
                    vm.toast("Theme: ${com.nh.hoopscoach.ui.ThemePref.mode.label}")
                    true
                }
                event.isCtrlPressed && event.key == Key.Comma -> {
                    if (vm.league != null && vm.stack.lastOrNull() != com.nh.hoopscoach.ui.Route.Settings) {
                        vm.push(com.nh.hoopscoach.ui.Route.Settings)
                    }
                    true
                }
                event.key == Key.F11 -> {
                    state.placement = if (state.placement == androidx.compose.ui.window.WindowPlacement.Maximized) {
                        androidx.compose.ui.window.WindowPlacement.Floating
                    } else {
                        androidx.compose.ui.window.WindowPlacement.Maximized
                    }
                    true
                }
                event.key == Key.F1 -> {
                    com.nh.hoopscoach.ui.BigScreen.showShortcuts = !com.nh.hoopscoach.ui.BigScreen.showShortcuts
                    true
                }
                com.nh.hoopscoach.ui.BigScreen.showCommandPalette -> false
                vm.busy != null || vm.league == null || event.isCtrlPressed || event.isAltPressed -> false
                event.key == Key.Spacebar || event.key == Key.Enter -> vm.keyPrimary?.let { it(); true } ?: false
                event.key == Key.S -> vm.keySim?.let { it(); true } ?: false
                event.key == Key.W -> if (vm.league?.phase == com.nh.hoopscoach.game.Phase.REGULAR && vm.keySim != null) { vm.simDays(7); true } else false
                event.key in TAB_KEYS -> {
                    com.nh.hoopscoach.ui.BigScreen.desktopView = com.nh.hoopscoach.ui.BigScreen.DesktopSubView.NONE
                    vm.select(com.nh.hoopscoach.ui.Tab.entries[TAB_KEYS.indexOf(event.key)])
                    true
                }
                else -> false
            }
        },
    ) {
        androidx.compose.runtime.LaunchedEffect(Unit) { window.minimumSize = java.awt.Dimension(420, 620) }
        App(vm)
    }
}
