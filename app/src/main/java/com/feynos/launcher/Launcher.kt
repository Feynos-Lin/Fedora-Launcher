package com.feynos.launcher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

sealed interface Overlay {
    data object None : Overlay
    data object Kickoff : Overlay
    data object Runner : Overlay
    data object Overview : Overlay
    data object Settings : Overlay
    data object WidgetPicker : Overlay
    data object Calendar : Overlay
    data object Tray : Overlay
    data object Notifications : Overlay
    data class Folder(val id: Long) : Overlay
}

sealed interface DialogState {
    data class RenameApp(val key: String) : DialogState
    data class RenameFolder(val id: Long) : DialogState
    data class ChooseFolder(val itemId: Long) : DialogState
    data class Update(val release: Updater.Release) : DialogState
    data object Welcome : DialogState
    data object OneUiImport : DialogState
}

object Ui {
    var overlay by mutableStateOf<Overlay>(Overlay.None)
    var editMode by mutableStateOf(false)
    var dialog by mutableStateOf<DialogState?>(null)
    var settingsPage by mutableStateOf<String?>(null)
    var currentPage by mutableIntStateOf(0)
    var pageRequest by mutableStateOf<Int?>(null)
    var resumeTick by mutableIntStateOf(0)

    // Grid metrics published by the desktop
    var cols = 5
    var rows = 6
    var cellWDp = 80f
    var cellHDp = 100f
    var deskWDp = 400f
    var deskHDp = 700f

    fun toggle(o: Overlay) {
        overlay = if (overlay == o) Overlay.None else o
    }

    fun close() { overlay = Overlay.None }

    fun back() {
        if (overlay != Overlay.None) overlay = Overlay.None else editMode = false
    }

    fun openSettings(page: String? = null) {
        settingsPage = page
        overlay = Overlay.Settings
    }
}

val gestureActions = listOf(
    "launcher" to "Open application launcher",
    "runner" to "Open KRunner search",
    "overview" to "Overview (desktops)",
    "notifications" to "Show notifications",
    "quicksettings" to "Show quick settings",
    "lock" to "Lock screen",
    "recents" to "Recent apps",
    "edit" to "Enter edit mode",
    "none" to "Do nothing",
)

fun runAction(ctx: Context, action: String) {
    when (action) {
        "launcher" -> Ui.overlay = Overlay.Kickoff
        "runner" -> Ui.overlay = Overlay.Runner
        "overview" -> Ui.overlay = Overlay.Overview
        "notifications" -> SystemActions.notifications(ctx)
        "quicksettings" -> SystemActions.quickSettings(ctx)
        "lock" -> SystemActions.lock(ctx)
        "recents" -> SystemActions.recents(ctx)
        "edit" -> Ui.editMode = true
    }
}

object Launcher {
    private var done = false

    fun init(ctx: Context) {
        initPrefs(ctx)
        if (done) return
        done = true
        LayoutStore.init(ctx)
        WidgetHost.init(ctx)
        TorchState.init(ctx)
        AppRepo.onLoaded = {
            firstRunSetup(ctx)
            cleanup()
        }
        AppRepo.init(ctx)
    }

    private fun firstRunSetup(ctx: Context) {
        val p = prefs
        if (!p.firstRun || AppRepo.apps.value.isEmpty()) return
        p.firstRun = false
        val d = AppRepo.defaultKeys(ctx)
        if (p.favorites.isEmpty()) p.favorites = d
        if (p.pinned.isEmpty()) p.pinned = d.take(5)
        if (LayoutStore.items.isEmpty()) {
            LayoutStore.add(DesktopItem(LayoutStore.newId(), 0, 0, 0, 4, 2, "clock"))
            LayoutStore.add(DesktopItem(LayoutStore.newId(), 0, 0, 2, 4, 1, "search"))
            d.take(4).forEachIndexed { i, k ->
                LayoutStore.add(DesktopItem(LayoutStore.newId(), 0, i, 4, 1, 1, "app", k))
            }
            LayoutStore.add(DesktopItem(LayoutStore.newId(), 1, 0, 0, 3, 2, "sysmon"))
            LayoutStore.add(DesktopItem(LayoutStore.newId(), 1, 0, 2, 3, 3, "calendar"))
        }
        Ui.dialog = DialogState.Welcome
    }

    /** Drop desktop entries for apps that were uninstalled. */
    private fun cleanup() {
        val apps = AppRepo.apps.value
        if (apps.isEmpty()) return
        val keys = apps.map { it.key }.toHashSet()
        val stale = LayoutStore.items.filter { it.type == "app" && it.key !in keys }
        stale.forEach { LayoutStore.remove(it.id) }
        LayoutStore.items.filter { it.type == "folder" && it.apps.any { k -> k !in keys } }.forEach {
            LayoutStore.update(it.copy(apps = it.apps.filter { k -> k in keys }))
        }
    }
}
