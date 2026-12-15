package com.feynos.launcher.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feynos.launcher.AppRepo
import com.feynos.launcher.BuildConfig
import com.feynos.launcher.DialogState
import com.feynos.launcher.IconPack
import com.feynos.launcher.MainActivity
import com.feynos.launcher.SystemActions
import com.feynos.launcher.Ui
import com.feynos.launcher.Updater
import com.feynos.launcher.gestureActions
import com.feynos.launcher.prefs
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class Page(val id: String, val title: String, val icon: ImageVector, val desc: String)

private val pages = listOf(
    Page("appearance", "Appearance", Icons.Filled.Palette, "Theme, accent colour, icons"),
    Page("wallpaper", "Wallpaper", Icons.Filled.Wallpaper, "Desktop background"),
    Page("desktop", "Desktop", Icons.Filled.GridView, "Grid, labels, desktops"),
    Page("panel", "Panel", Icons.Filled.ViewDay, "Position, size, clock, tray"),
    Page("launcher", "Application Launcher", Icons.Filled.Dashboard, "Kickoff or Dashboard, search"),
    Page("gestures", "Gestures", Icons.Filled.Gesture, "Swipes and double-tap"),
    Page("apps", "Applications", Icons.Filled.Apps, "Hidden and renamed apps"),
    Page("notifications", "Notifications & Media", Icons.Filled.Notifications, "Badges, notification centre"),
    Page("power", "Lock & Power", Icons.Filled.Lock, "Screen lock, power menu"),
    Page("backup", "Backup & Restore", Icons.Filled.Backup, "Export or import your setup"),
    Page("about", "About & Updates", Icons.Filled.Info, "Version, updates, default launcher"),
)

@Composable
fun SettingsScreen() {
    val b = LocalBreeze.current
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    var page by remember { mutableStateOf(Ui.settingsPage ?: if (wide) "appearance" else null) }
    BackHandler(enabled = !wide && page != null) { page = null }

    Box(Modifier.fillMaxSize().background(b.view).plainClick { }) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Title bar
            Row(Modifier.fillMaxWidth().background(b.header).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!wide && page != null) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = b.text, modifier = Modifier.padding(end = 8.dp).size(26.dp).clickable { page = null })
                }
                Text(
                    if (!wide && page != null) pages.first { it.id == page }.title else "Feynos Launcher Settings",
                    color = b.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                )
                Icon(Icons.Filled.Close, "Close", tint = b.text, modifier = Modifier.size(26.dp).clickable { Ui.close() })
            }
            Row(Modifier.weight(1f)) {
                if (wide || page == null) {
                    LazyColumn(Modifier.then(if (wide) Modifier.width(260.dp) else Modifier.fillMaxWidth()).fillMaxHeight().background(b.window)) {
                        item {
                            Box(Modifier.padding(10.dp)) {
                                Text("Quick settings: long-press the desktop for more.", color = b.dim, fontSize = 12.sp)
                            }
                        }
                        items(pages) { p ->
                            val sel = wide && p.id == page
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp).clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) b.hover else Color.Transparent)
                                    .clickable { page = p.id }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(p.icon, null, tint = b.text, modifier = Modifier.size(24.dp))
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(p.title, color = b.text, fontSize = 15.sp)
                                    if (!wide) Text(p.desc, color = b.dim, fontSize = 12.sp)
                                }
                                if (!wide) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = b.dim)
                            }
                        }
                    }
                    if (wide) VerticalDivider(color = b.border)
                }
                val cur = page
                if (cur != null) {
                    Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        if (wide) {
                            Text(pages.first { it.id == cur }.title, color = b.text, fontSize = 22.sp, fontWeight = FontWeight.Light)
                            Spacer(Modifier.height(12.dp))
                        }
                        when (cur) {
                            "appearance" -> AppearancePage()
                            "wallpaper" -> WallpaperPage()
                            "desktop" -> DesktopPageSettings()
                            "panel" -> PanelPage()
                            "launcher" -> LauncherPage()
                            "gestures" -> GesturesPage()
                            "apps" -> AppsPage()
                            "notifications" -> NotificationsPage()
                            "power" -> PowerPage()
                            "backup" -> BackupPage()
                            "about" -> AboutPage()
                        }
                        Spacer(Modifier.height(40.dp))
                    }
                }
            }
        }
    }
}

// ---------------- Controls ----------------

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    val b = LocalBreeze.current
    Text(title, color = b.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(b.window).border(1.dp, b.border, RoundedCornerShape(8.dp))
    ) { content() }
}

@Composable
private fun SwitchRow(title: String, sub: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val b = LocalBreeze.current
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = b.text, fontSize = 15.sp)
            if (sub != null) Text(sub, color = b.dim, fontSize = 12.sp)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = b.accent, checkedThumbColor = Color.White))
    }
}

@Composable
private fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int = 0, label: (Float) -> String, onChange: (Float) -> Unit) {
    val b = LocalBreeze.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row {
            Text(title, color = b.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(label(value), color = b.dim, fontSize = 13.sp)
        }
        Slider(value, onChange, valueRange = range, steps = steps)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(title: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val b = LocalBreeze.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(title, color = b.text, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (id, label) ->
                val sel = id == selected
                Row(
                    Modifier.clip(RoundedCornerShape(6.dp))
                        .background(if (sel) b.hover else b.view)
                        .border(1.dp, if (sel) b.accent else b.border, RoundedCornerShape(6.dp))
                        .clickable { onSelect(id) }.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sel) Icon(Icons.Filled.Check, null, tint = b.accent, modifier = Modifier.size(16.dp).padding(end = 2.dp))
                    Text(label, color = b.text, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, sub: String? = null, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = b.text, fontSize = 15.sp)
            if (sub != null) Text(sub, color = b.dim, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = b.dim)
    }
}

@Composable
private fun Div() = HorizontalDivider(color = LocalBreeze.current.border)

// ---------------- Pages ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearancePage() {
    val s = prefs
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    Group("Global Theme") {
        ChoiceRow("Colors", listOf("dark" to "Breeze Dark", "light" to "Breeze Light", "system" to "Follow system"), s.themeMode) { s.themeMode = it }
    }
    Group("Accent Color") {
        if (Build.VERSION.SDK_INT >= 31) {
            SwitchRow("Use wallpaper colours (Material You)", "Overrides the accent below", s.dynamicAccent) { s.dynamicAccent = it }
            Div()
        }
        FlowRow(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            accentChoices.forEach { (c, name) ->
                val sel = s.accentColor == c.toInt() && !s.dynamicAccent
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                        .border(if (sel) 3.dp else 1.dp, if (sel) b.text else b.border, CircleShape)
                        .clickable { s.accentColor = c.toInt(); s.dynamicAccent = false },
                    contentAlignment = Alignment.Center,
                ) { if (sel) Icon(Icons.Filled.Check, name, tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }
    }
    Group("Icons") {
        ChoiceRow(
            "Icon shape",
            listOf("system" to "System", "squircle" to "Squircle", "circle" to "Circle", "rounded" to "Rounded", "square" to "Square"),
            s.iconShape,
        ) { s.iconShape = it; AppRepo.reload(true) }
        Div()
        val packs = remember { IconPack.installed(ctx) }
        ChoiceRow("Icon pack", listOf("" to "None") + packs, s.iconPack) { s.iconPack = it; AppRepo.reload(true) }
        if (packs.isEmpty()) Text(
            "Install any ADW/Nova compatible icon pack and it will appear here.",
            color = b.dim, fontSize = 12.sp, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
        )
        Div()
        SliderRow("Icon size", s.iconSize.toFloat(), 36f..80f, 10, { "${it.roundToInt()} dp" }) { s.iconSize = it.roundToInt() }
    }
}

@Composable
private fun WallpaperPage() {
    val s = prefs
    val ctx = LocalContext.current
    Group("Wallpaper") {
        ChoiceRow(
            "Type",
            listOf("breeze" to "Breeze Shards", "fedora" to "Fedora Blue", "system" to "System wallpaper", "solid" to "Plain color", "image" to "Image…"),
            s.wallpaperMode,
        ) {
            if (it == "image") MainActivity.current?.pickWallpaper?.launch(arrayOf("image/*")) else s.wallpaperMode = it
        }
        Div()
        ActionRow("Choose image…", "Pick a picture from your phone") { MainActivity.current?.pickWallpaper?.launch(arrayOf("image/*")) }
        Div()
        ActionRow("Set system wallpaper…", "Also used on the lock screen; choose \"System wallpaper\" above to show it here") { SystemActions.setWallpaper(ctx) }
        Div()
        SliderRow("Dim wallpaper", s.wallpaperDim, 0f..0.7f, 0, { "${(it * 100).roundToInt()}%" }) { s.wallpaperDim = it }
    }
    if (s.wallpaperMode == "solid") {
        Group("Plain color") {
            val colors = listOf(0xFF1B1E20, 0xFF232629, 0xFF294172, 0xFF0B2E4A, 0xFF1D3B2A, 0xFF3B1D3A, 0xFF4A2511, 0xFFEFF0F1)
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colors.forEach { c ->
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(Color(c))
                            .border(if (s.wallpaperColor == c.toInt()) 3.dp else 1.dp, LocalBreeze.current.accent, RoundedCornerShape(6.dp))
                            .clickable { s.wallpaperColor = c.toInt() }
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopPageSettings() {
    val s = prefs
    Group("Layout") {
        SliderRow("Columns", s.columns.toFloat(), 0f..12f, 11, { if (it < 1f) "Auto (${Ui.cols})" else "${it.roundToInt()}" }) {
            s.columns = it.roundToInt().let { v -> if (v in 1..3) 4 else v }
        }
        Div()
        SliderRow("Rows", s.rows.toFloat(), 0f..12f, 11, { if (it < 1f) "Auto (${Ui.rows})" else "${it.roundToInt()}" }) {
            s.rows = it.roundToInt().let { v -> if (v in 1..3) 4 else v }
        }
        Div()
        SliderRow("Number of desktops", s.desktopCount.toFloat(), 1f..8f, 6, { "${it.roundToInt()}" }) { s.desktopCount = it.roundToInt() }
    }
    Group("Folded & unfolded") {
        SwitchRow(
            "Separate home screens for folded and unfolded",
            "Like One UI: the cover screen and the inner screen each keep their own pages, icons, widgets and panel apps",
            s.separateLayouts,
        ) { s.separateLayouts = it }
        if (s.separateLayouts) {
            Div()
            val here = if (com.feynos.launcher.LayoutStore.unfolded) "inner (unfolded) screen" else "cover (folded) screen"
            val other = if (com.feynos.launcher.LayoutStore.unfolded) "cover screen" else "inner screen"
            Text("You're editing the $here layout.", color = LocalBreeze.current.dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
            Div()
            ActionRow("Copy the $other layout here", "Replaces this screen's icons, folders and panel apps. Android widgets aren't copied.") {
                val (c, r) = estimateGrid(Ui.deskWDp.toInt() + 16, Ui.deskHDp.toInt() + s.panelHeight + 60)
                com.feynos.launcher.LayoutStore.copyFromOther(c, r)
            }
        }
    }
    Group("Icons") {
        SwitchRow("Show labels", checked = s.showLabels) { s.showLabels = it }
        Div()
        SwitchRow("Lock widgets", "Prevents moving icons and widgets outside Edit Mode", s.lockDesktop) { s.lockDesktop = it }
    }
    Group("Screen") {
        SwitchRow("Hide status bar", "Full-screen desktop — swipe from the top to peek", s.hideStatusBar) { s.hideStatusBar = it }
    }
    Group("Edit") {
        ActionRow("Enter Edit Mode", "Move, resize and remove items") { Ui.close(); Ui.editMode = true }
        Div()
        ActionRow("Add Widgets…") { Ui.overlay = com.feynos.launcher.Overlay.WidgetPicker }
    }
}

@Composable
private fun PanelPage() {
    val s = prefs
    Group("Panel") {
        ChoiceRow("Position", listOf("bottom" to "Bottom", "top" to "Top"), s.panelPosition) { s.panelPosition = it }
        Div()
        SwitchRow("Floating", "Plasma 6 style floating panel", s.panelFloating) { s.panelFloating = it }
        Div()
        SliderRow("Height", s.panelHeight.toFloat(), 36f..72f, 8, { "${it.roundToInt()} dp" }) { s.panelHeight = it.roundToInt() }
        Div()
        SliderRow("Opacity", s.panelOpacity, 0.3f..1f, 0, { "${(it * 100).roundToInt()}%" }) { s.panelOpacity = it }
        Div()
        SwitchRow("Show virtual desktop pager", checked = s.showPager) { s.showPager = it }
    }
    Group("Digital Clock") {
        SwitchRow("24-hour time", checked = s.clock24) { s.clock24 = it }
        Div()
        SwitchRow("Show seconds", checked = s.clockSeconds) { s.clockSeconds = it }
        Div()
        SwitchRow("Show date", checked = s.clockDate) { s.clockDate = it }
    }
    Group("System Tray") {
        SwitchRow("Show battery percentage", checked = s.showBatteryPercent) { s.showBatteryPercent = it }
    }
}

@Composable
private fun LauncherPage() {
    val s = prefs
    Group("Style") {
        ChoiceRow("Launcher", listOf("kickoff" to "Kickoff (popup)", "dashboard" to "Application Dashboard (full screen)"), s.launcherStyle) { s.launcherStyle = it }
        Div()
        SwitchRow("Show apps as a grid", "Kickoff only", s.kickoffGrid) { s.kickoffGrid = it }
        Div()
        SwitchRow("Focus search when opened", "Opens the keyboard straight away", s.kickoffFocusSearch) { s.kickoffFocusSearch = it }
    }
    Group("Search") {
        ChoiceRow(
            "Web search engine",
            listOf(
                "https://duckduckgo.com/?q=%s" to "DuckDuckGo",
                "https://www.google.com/search?q=%s" to "Google",
                "https://www.bing.com/search?q=%s" to "Bing",
                "https://search.brave.com/search?q=%s" to "Brave",
                "https://www.startpage.com/do/search?q=%s" to "Startpage",
            ),
            s.searchEngine,
        ) { s.searchEngine = it }
    }
    Group("Favorites") {
        ActionRow("Clear favorites") { s.favorites = emptyList() }
        Div()
        ActionRow("Clear recent & frequent history") { s.recent = emptyList(); s.launchCounts = emptyMap() }
    }
}

@Composable
private fun GesturesPage() {
    val s = prefs
    Group("Desktop gestures") {
        ChoiceRow("Swipe up", gestureActions, s.swipeUp) { s.swipeUp = it }
        Div()
        ChoiceRow("Swipe down", gestureActions, s.swipeDown) { s.swipeDown = it }
        Div()
        ChoiceRow("Double-tap", gestureActions, s.doubleTap) { s.doubleTap = it }
    }
}

@Composable
private fun AppsPage() {
    val s = prefs
    val b = LocalBreeze.current
    val all = AppRepo.apps.value
    Group("Hidden applications") {
        val hidden = all.filter { it.key in s.hidden }
        if (hidden.isEmpty()) Text("No hidden apps. Long-press an app → Hide Application.", color = b.dim, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
        hidden.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(a, 32.dp)
                Text(a.label, color = b.text, modifier = Modifier.weight(1f).padding(start = 12.dp))
                Text("Show", color = b.accent, modifier = Modifier.clickable { s.hidden = s.hidden - a.key }.padding(6.dp))
            }
        }
    }
    Group("Renamed applications") {
        val renamed = all.filter { it.key in s.customLabels }
        if (renamed.isEmpty()) Text("Long-press an app → Edit Application… to rename it.", color = b.dim, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
        renamed.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(a, 32.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(a.label, color = b.text)
                    Text(a.originalLabel, color = b.dim, fontSize = 12.sp)
                }
                Text("Edit", color = b.accent, modifier = Modifier.clickable { Ui.dialog = DialogState.RenameApp(a.key) }.padding(6.dp))
            }
        }
    }
    Group("All applications (${all.size})") {
        ActionRow("Refresh app list and icons") { AppRepo.reload(true) }
    }
}

@Composable
private fun NotificationsPage() {
    val s = prefs
    val ctx = LocalContext.current
    val access = remember(Ui.resumeTick) { SystemActions.notificationAccess(ctx) }
    Group("Access") {
        ActionRow(
            if (access) "Notification access: granted" else "Grant notification access",
            "Needed for the notification centre, icon badges and media controls"
        ) { SystemActions.requestNotificationAccess(ctx) }
    }
    Group("Badges") {
        SwitchRow("Show badges on icons", "Unread count on desktop, panel and launcher icons", s.badges) { s.badges = it }
    }
}

@Composable
private fun PowerPage() {
    val ctx = LocalContext.current
    val enabled = remember(Ui.resumeTick) { SystemActions.lockServiceEnabled() }
    Group("Accessibility helper") {
        ActionRow(
            if (enabled) "Lock & Power helper: on" else "Turn on Lock & Power helper",
            "Lets the launcher lock the screen, open the power menu, recent apps and screenshots. It does not read screen content."
        ) { SystemActions.start(ctx, android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }
    Group("Try it") {
        ActionRow("Lock screen now") { SystemActions.lock(ctx) }
        Div()
        ActionRow("Open power menu") { SystemActions.powerMenu(ctx) }
    }
}

@Composable
private fun BackupPage() {
    Group("Import from another launcher") {
        ActionRow("Import from One UI Home…", "Copies your Samsung home screen pages, folders and dock, if Samsung allows it") {
            Ui.dialog = DialogState.OneUiImport
        }
    }
    Group("Backup") {
        ActionRow("Export settings and layout…", "Saves a .json file") {
            MainActivity.current?.exportBackup?.launch("feynos-launcher-backup.json")
        }
        Div()
        ActionRow("Import from file…", "Replaces your current setup and restarts the launcher") {
            MainActivity.current?.importBackup?.launch(arrayOf("application/json", "text/*", "*/*"))
        }
    }
    Text(
        "Android widgets are tied to this device and may need to be added again after restoring on another phone.",
        color = LocalBreeze.current.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)
    )
}

@Composable
private fun AboutPage() {
    val s = prefs
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val isDefault = remember(Ui.resumeTick) { SystemActions.isDefaultLauncher(ctx) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
        LauncherGlyph(56.dp, false)
        Column(Modifier.padding(start = 14.dp)) {
            Text("Feynos Launcher", color = b.text, fontSize = 20.sp)
            Text("Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", color = b.dim, fontSize = 13.sp)
            Text("A Fedora KDE Plasma–inspired desktop for Android", color = b.dim, fontSize = 12.sp)
        }
    }
    Group("Home screen") {
        ActionRow(if (isDefault) "Feynos Launcher is your home app" else "Set as default home app") { SystemActions.requestDefaultLauncher(ctx) }
    }
    Group("Updates") {
        SwitchRow("Check for updates automatically", "Looks at GitHub releases a few times a day", s.autoUpdate) { s.autoUpdate = it }
        Div()
        ActionRow("Check now", Updater.status.value.ifEmpty { null }) {
            scope.launch { Updater.check()?.let { Ui.dialog = DialogState.Update(it) } }
        }
        val p = Updater.progress.value
        if (p >= 0f) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(14.dp))
        Updater.available.value?.let { r ->
            Div()
            ActionRow("Install version ${r.version}", "Downloads the APK from GitHub") {
                scope.launch { Updater.downloadAndInstall(ctx, r) }
            }
        }
        Div()
        ActionRow("Open project on GitHub") { SystemActions.openUrl(ctx, "https://github.com/Feynos-Lin/Fedora-Launcher") }
    }
    Group("Tips") {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "Long-press the desktop for the desktop menu (widgets, edit mode, wallpaper).",
                "Drag an app onto another app to make a folder.",
                "Swipe up for the launcher, down for notifications (change in Gestures).",
                "Type math, gg:term, wifi, lock… in KRunner.",
                "Long-press the launcher button to configure it.",
            ).forEach { Text("• $it", color = b.text, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        }
    }
}
