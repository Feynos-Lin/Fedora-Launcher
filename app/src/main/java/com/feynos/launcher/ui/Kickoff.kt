package com.feynos.launcher.ui

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feynos.launcher.AppInfo
import com.feynos.launcher.AppRepo
import com.feynos.launcher.Calc
import com.feynos.launcher.Overlay
import com.feynos.launcher.SystemActions
import com.feynos.launcher.Ui
import com.feynos.launcher.prefs
import kotlinx.coroutines.delay
import kotlin.math.min

// ---------------- Search (shared by Kickoff, KRunner, Overview, Dashboard) ----------------

data class RunResult(
    val title: String,
    val subtitle: String,
    val group: String,
    val app: AppInfo? = null,
    val vector: ImageVector? = null,
    val action: (Context) -> Unit,
)

private data class SettingEntry(val words: List<String>, val title: String, val icon: ImageVector, val action: String)

private val settingEntries = listOf(
    SettingEntry(listOf("wifi", "wi-fi", "wireless", "network", "internet"), "Wi-Fi", Icons.Filled.Wifi, Settings.ACTION_WIFI_SETTINGS),
    SettingEntry(listOf("bluetooth", "pair"), "Bluetooth", Icons.Filled.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
    SettingEntry(listOf("display", "brightness", "screen", "dark mode"), "Display", Icons.Filled.BrightnessMedium, Settings.ACTION_DISPLAY_SETTINGS),
    SettingEntry(listOf("sound", "volume", "ringtone", "vibrat"), "Sound", Icons.AutoMirrored.Filled.VolumeUp, Settings.ACTION_SOUND_SETTINGS),
    SettingEntry(listOf("battery", "power saving"), "Battery", Icons.Filled.BatteryStd, Intent.ACTION_POWER_USAGE_SUMMARY),
    SettingEntry(listOf("storage", "space", "disk"), "Storage", Icons.Filled.Storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
    SettingEntry(listOf("apps", "applications", "default apps"), "Apps", Icons.Filled.Apps, Settings.ACTION_APPLICATION_SETTINGS),
    SettingEntry(listOf("notification"), "Notifications", Icons.Filled.Notifications, "android.settings.NOTIFICATION_SETTINGS"),
    SettingEntry(listOf("security", "lock screen", "fingerprint", "password"), "Security", Icons.Filled.Lock, Settings.ACTION_SECURITY_SETTINGS),
    SettingEntry(listOf("location", "gps"), "Location", Icons.Filled.Language, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
    SettingEntry(listOf("developer", "adb", "usb debugging"), "Developer options", Icons.Filled.Code, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
    SettingEntry(listOf("accessibility"), "Accessibility", Icons.Filled.Person, Settings.ACTION_ACCESSIBILITY_SETTINGS),
    SettingEntry(listOf("date", "time", "timezone"), "Date & time", Icons.Filled.Settings, Settings.ACTION_DATE_SETTINGS),
    SettingEntry(listOf("language", "keyboard", "input"), "Languages & input", Icons.Filled.Language, Settings.ACTION_INPUT_METHOD_SETTINGS),
    SettingEntry(listOf("about", "phone info", "android version"), "About phone", Icons.Filled.Computer, Settings.ACTION_DEVICE_INFO_SETTINGS),
    SettingEntry(listOf("settings", "system settings"), "System Settings", Icons.Filled.SettingsApplications, Settings.ACTION_SETTINGS),
)

private data class LauncherCmd(val words: List<String>, val title: String, val icon: ImageVector, val run: (Context) -> Unit)

private val launcherCmds = listOf(
    LauncherCmd(listOf("lock", "sleep"), "Lock Screen", Icons.Filled.Lock) { SystemActions.lock(it) },
    LauncherCmd(listOf("power", "shutdown", "shut down", "restart", "reboot"), "Power Menu…", Icons.Filled.PowerSettingsNew) { SystemActions.powerMenu(it) },
    LauncherCmd(listOf("overview", "desktops"), "Overview", Icons.Filled.Dashboard) { Ui.overlay = Overlay.Overview },
    LauncherCmd(listOf("widgets", "add widget"), "Add Widgets…", Icons.Filled.Widgets) { Ui.overlay = Overlay.WidgetPicker },
    LauncherCmd(listOf("wallpaper", "background"), "Configure Wallpaper", Icons.Filled.Wallpaper) { Ui.openSettings("wallpaper") },
    LauncherCmd(listOf("launcher settings", "configure", "plasma", "kde", "theme"), "Launcher Settings", Icons.Filled.Settings) { Ui.openSettings(null) },
    LauncherCmd(listOf("edit mode"), "Enter Edit Mode", Icons.Filled.Dashboard) { Ui.editMode = true },
    LauncherCmd(listOf("screenshot"), "Take Screenshot", Icons.Filled.Image) { SystemActions.screenshot(it) },
    LauncherCmd(listOf("import", "one ui", "oneui", "samsung"), "Import from One UI Home…", Icons.Filled.Download) { Ui.dialog = com.feynos.launcher.DialogState.OneUiImport },
)

private val webShortcuts = mapOf(
    "gg" to ("Google" to "https://www.google.com/search?q=%s"),
    "ddg" to ("DuckDuckGo" to "https://duckduckgo.com/?q=%s"),
    "wp" to ("Wikipedia" to "https://en.wikipedia.org/wiki/Special:Search?search=%s"),
    "yt" to ("YouTube" to "https://www.youtube.com/results?search_query=%s"),
    "gh" to ("GitHub" to "https://github.com/search?q=%s"),
    "maps" to ("Maps" to "https://www.google.com/maps/search/%s"),
    "aur" to ("Arch Wiki" to "https://wiki.archlinux.org/index.php?search=%s"),
    "fp" to ("Fedora Packages" to "https://packages.fedoraproject.org/search?query=%s"),
)

private fun fuzzy(q: String, s: String): Boolean {
    var i = 0
    for (c in s) if (i < q.length && c == q[i]) i++
    return i == q.length
}

fun searchApps(q: String): List<AppInfo> {
    val ql = q.trim().lowercase()
    if (ql.isEmpty()) return emptyList()
    val s = prefs
    return AppRepo.visible().mapNotNull { a ->
        val l = a.label.lowercase()
        val score = when {
            l == ql -> 0
            l.startsWith(ql) -> 1
            l.split(' ', '-', '_').any { it.startsWith(ql) } -> 2
            l.contains(ql) -> 3
            a.originalLabel.lowercase().contains(ql) || a.pkg.contains(ql) -> 4
            ql.length >= 2 && fuzzy(ql, l) -> 5
            else -> -1
        }
        if (score < 0) null else Triple(score, -s.count(a.key), a)
    }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
}

fun runnerResults(raw: String): List<RunResult> {
    val q = raw.trim()
    if (q.isEmpty()) return emptyList()
    val ql = q.lowercase()
    val out = ArrayList<RunResult>()

    // Web shortcuts, KDE style: gg:query
    val m = Regex("^([a-z]+)[: ](.+)$").find(ql)
    if (m != null) {
        val ws = webShortcuts[m.groupValues[1]]
        if (ws != null) {
            val term = q.substring(m.groupValues[1].length + 1).trim()
            out.add(RunResult("Search ${ws.first} for \"$term\"", "Web shortcut ${m.groupValues[1]}:", "Web Shortcuts", vector = Icons.Filled.Language) {
                SystemActions.openUrl(it, ws.second.replace("%s", android.net.Uri.encode(term)))
            })
        }
    }

    if (Calc.looksLikeMath(q)) {
        Calc.eval(q.removePrefix("="))?.let { v ->
            val r = Calc.format(v)
            out.add(RunResult(r, "$q = $r · tap to copy", "Calculator", vector = Icons.Filled.Calculate) { SystemActions.copy(it, r) })
        }
    }

    searchApps(q).take(10).forEach { a ->
        out.add(RunResult(a.label, a.category + if (a.isWork) " · Work" else "", "Applications", app = a) { AppRepo.launch(it, a) })
    }

    launcherCmds.filter { c -> c.words.any { it.startsWith(ql) || ql.startsWith(it) } }.forEach { c ->
        out.add(RunResult(c.title, "Feynos Launcher", "Launcher", vector = c.icon) { ctx -> c.run(ctx) })
    }

    settingEntries.filter { e -> ql.length >= 2 && (e.words.any { it.startsWith(ql) || it.contains(ql) } || e.title.lowercase().contains(ql)) }
        .take(4).forEach { e ->
            out.add(RunResult(e.title, "System Settings", "Settings", vector = e.icon) { SystemActions.start(it, Intent(e.action)) })
        }

    if (Regex("^(https?://)?[\\w-]+(\\.[\\w-]+)+(/\\S*)?$").matches(q) && !q.contains(" ")) {
        out.add(RunResult("Open $q", "Web address", "Locations", vector = Icons.AutoMirrored.Filled.OpenInNew) { SystemActions.openUrl(it, q) })
    }

    val host = try { android.net.Uri.parse(prefs.searchEngine.replace("%s", "x")).host ?: "the web" } catch (e: Exception) { "the web" }
    out.add(RunResult("Search the web for \"$q\"", host, "Web Search", vector = Icons.Filled.Search) { SystemActions.webSearch(it, q) })
    return out
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RunnerResultsList(query: String, modifier: Modifier = Modifier, onRun: () -> Unit = { Ui.close() }) {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    val results = remember(query, AppRepo.apps.value) { runnerResults(query) }
    LazyColumn(modifier) {
        var lastGroup = ""
        results.forEachIndexed { i, r ->
            if (r.group != lastGroup) {
                lastGroup = r.group
                item(key = "h_${r.group}_$i") {
                    Text(r.group, color = b.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp))
                }
            }
            item(key = "r_$i") {
                var menu by remember { mutableStateOf(false) }
                Box {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (i == 0) b.hover else Color.Transparent)
                            .combinedClickable(onLongClick = { if (r.app != null) menu = true }) { r.action(ctx); onRun() }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (r.app != null) BadgedAppIcon(r.app, 32.dp)
                        else Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                            Icon(r.vector ?: Icons.Filled.Search, null, tint = b.text, modifier = Modifier.size(24.dp))
                        }
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(r.title, color = b.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (r.subtitle.isNotEmpty()) Text(r.subtitle, color = b.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (r.app != null) AppMenu(r.app, menu, { menu = false }, MenuSource.Launcher)
                }
            }
        }
    }
}

fun runFirst(ctx: Context, q: String) {
    runnerResults(q).firstOrNull()?.let { it.action(ctx); Ui.close() }
}

// ---------------- Kickoff ----------------

private fun catIcon(c: String): ImageVector = when (c) {
    "Favorites" -> Icons.Filled.Star
    "All Applications" -> Icons.Filled.Apps
    "Development" -> Icons.Filled.Code
    "Education" -> Icons.Filled.School
    "Games" -> Icons.Filled.SportsEsports
    "Graphics" -> Icons.Filled.Brush
    "Internet" -> Icons.Filled.Language
    "Multimedia" -> Icons.Filled.Movie
    "Office" -> Icons.Filled.Business
    "Settings" -> Icons.Filled.Settings
    "System" -> Icons.Filled.Computer
    "Utilities" -> Icons.Filled.Build
    "Work" -> Icons.Filled.Work
    "Recent" -> Icons.Filled.History
    "Frequently Used" -> Icons.Filled.Whatshot
    "Recently Installed" -> Icons.Filled.Download
    else -> Icons.Filled.Category
}

fun appsFor(cat: String): List<AppInfo> {
    val s = prefs
    val all = AppRepo.visible()
    return when (cat) {
        "Favorites" -> s.favorites.mapNotNull { AppRepo.get(it) }
        "All Applications" -> all
        "Recent" -> s.recent.mapNotNull { AppRepo.get(it) }.filter { it.key !in s.hidden }
        "Frequently Used" -> all.filter { s.count(it.key) > 0 }.sortedByDescending { s.count(it.key) }.take(30)
        "Recently Installed" -> all.sortedByDescending { it.installed }.take(20)
        "Work" -> all.filter { it.isWork }
        else -> all.filter { it.category == cat }
    }
}

fun appCategories(): List<String> {
    val all = AppRepo.visible()
    val cats = all.map { it.category }.distinct().sorted()
    return listOf("Favorites", "All Applications") + cats + (if (all.any { it.isWork }) listOf("Work") else emptyList())
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppEntry(app: AppInfo, grid: Boolean, iconSize: Int = if (grid) 48 else 32, source: MenuSource = MenuSource.Launcher, onLaunched: () -> Unit = { Ui.close() }) {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    var menu by remember { mutableStateOf(false) }
    Box {
        if (grid) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .combinedClickable(onLongClick = { menu = true }) { AppRepo.launch(ctx, app); onLaunched() }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BadgedAppIcon(app, iconSize.dp)
                Text(app.label, color = b.text, fontSize = 12.sp, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .combinedClickable(onLongClick = { menu = true }) { AppRepo.launch(ctx, app); onLaunched() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BadgedAppIcon(app, iconSize.dp)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(app.label, color = b.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.category, color = b.dim, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        AppMenu(app, menu, { menu = false }, source)
    }
}

@Composable
private fun SideEntry(label: String, icon: ImageVector, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) b.hover else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, b.accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = b.text, modifier = Modifier.size(20.dp))
        if (!compact) Text(label, color = b.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp))
    }
}

private data class Place(val label: String, val icon: ImageVector, val run: (Context) -> Unit)

private val places = listOf(
    Place("Downloads", Icons.Filled.Download) { SystemActions.start(it, Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) },
    Place("Pictures", Icons.Filled.Image) {
        SystemActions.start(it, Intent(Intent.ACTION_VIEW, MediaStore.Images.Media.EXTERNAL_CONTENT_URI))
    },
    Place("Files", Icons.Filled.Folder) {
        if (!SystemActions.start(it, Intent(Intent.ACTION_VIEW).setType("resource/folder")))
            SystemActions.start(it, Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
    },
    Place("Storage", Icons.Filled.Storage) { SystemActions.start(it, Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) },
    Place("System Settings", Icons.Filled.SettingsApplications) { SystemActions.systemSettings(it) },
)

@Composable
fun Kickoff() {
    val b = LocalBreeze.current
    val s = prefs
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("apps") }
    var cat by remember { mutableStateOf(if (s.favorites.isEmpty()) "All Applications" else "Favorites") }
    val focus = remember { FocusRequester() }
    val conf = LocalConfiguration.current
    val wide = conf.screenWidthDp >= 700
    val w = min(conf.screenWidthDp - 12, if (wide) 680 else 480)
    val h = min((conf.screenHeightDp * 0.72f).toInt(), 640)
    val compactSide = conf.screenWidthDp < 380
    LaunchedEffect(Unit) { if (s.kickoffFocusSearch) { delay(50); focus.requestFocus() } }

    PlasmaSurface(Modifier.width(w.dp).height(h.dp).imePadding()) {
        Column {
            // Header: user + search
            Row(Modifier.fillMaxWidth().background(b.header).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(b.accent), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Person, null, tint = Color.White)
                }
                if (wide) Text(deviceName(ctx), color = b.text, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 10.dp), maxLines = 1)
                Spacer(Modifier.width(8.dp))
                BreezeField(query, { query = it }, "Search…", Modifier.weight(1f).focusRequester(focus), onDone = { runFirst(ctx, query) })
                Icon(
                    Icons.Filled.Settings, "Configure", tint = b.text,
                    modifier = Modifier.padding(start = 8.dp).size(24.dp).clickable { Ui.openSettings("launcher") }
                )
            }
            if (query.isNotBlank()) {
                RunnerResultsList(query, Modifier.weight(1f).fillMaxWidth())
            } else {
                Row(Modifier.weight(1f)) {
                    val sideW = if (compactSide) 52.dp else 150.dp
                    LazyColumn(Modifier.width(sideW).fillMaxHeight().padding(vertical = 4.dp)) {
                        if (tab == "apps") {
                            items(appCategories()) { c -> SideEntry(c, catIcon(c), cat == c, compactSide) { cat = c } }
                        } else {
                            items(listOf("Recent", "Frequently Used", "Recently Installed")) { c ->
                                SideEntry(c, catIcon(c), cat == c, compactSide) { cat = c }
                            }
                        }
                    }
                    VerticalDivider(color = b.border)
                    Column(Modifier.weight(1f)) {
                        if (tab == "places" && cat == "Places") {
                            LazyColumn {
                                items(places) { p ->
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable { p.run(ctx); Ui.close() }.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(p.icon, null, tint = b.text)
                                        Text(p.label, color = b.text, modifier = Modifier.padding(start = 12.dp))
                                    }
                                }
                            }
                        } else {
                            val list = appsFor(cat)
                            if (tab == "places") {
                                LazyRow(Modifier.padding(6.dp)) {
                                    items(places) { p ->
                                        Row(
                                            Modifier.padding(end = 6.dp).clip(RoundedCornerShape(14.dp)).background(b.header)
                                                .clickable { p.run(ctx); Ui.close() }.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(p.icon, null, tint = b.text, modifier = Modifier.size(16.dp))
                                            Text(p.label, color = b.text, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                                        }
                                    }
                                }
                            }
                            if (list.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        if (cat == "Favorites") "Long-press any app and choose\n\"Add to Favorites\"" else "Nothing here yet",
                                        color = b.dim, textAlign = TextAlign.Center
                                    )
                                }
                            } else if (s.kickoffGrid) {
                                LazyVerticalGrid(GridCells.Adaptive(88.dp), Modifier.fillMaxSize().padding(4.dp)) {
                                    items(list, key = { it.key }) { a -> AppEntry(a, true) }
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxSize().padding(4.dp)) {
                                    items(list, key = { it.key }) { a -> AppEntry(a, false) }
                                }
                            }
                        }
                    }
                }
            }
            // Footer: tabs + session buttons
            Row(
                Modifier.fillMaxWidth().background(b.header).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FooterTab("Applications", Icons.Filled.Apps, tab == "apps") {
                    tab = "apps"; cat = if (s.favorites.isEmpty()) "All Applications" else "Favorites"
                }
                FooterTab("Places", Icons.Filled.Folder, tab == "places") { tab = "places"; cat = "Recent" }
                Spacer(Modifier.weight(1f))
                FooterButton(Icons.Filled.Lock, if (compactSide) null else "Sleep") { Ui.close(); SystemActions.lock(ctx) }
                FooterButton(Icons.Filled.PowerSettingsNew, null) { Ui.close(); SystemActions.powerMenu(ctx) }
            }
        }
    }
}

@Composable
private fun FooterTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) b.hover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = b.text, modifier = Modifier.size(18.dp))
        Text(label, color = b.text, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun FooterButton(icon: ImageVector, label: String?, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = b.text, modifier = Modifier.size(20.dp))
        if (label != null) Text(label, color = b.text, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

fun deviceName(ctx: Context): String = try {
    Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME) ?: android.os.Build.MODEL
} catch (e: Exception) {
    android.os.Build.MODEL
}

// ---------------- Application Dashboard (full screen) ----------------

@Composable
fun Dashboard() {
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("All Applications") }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)).plainClick { Ui.close() }) {
      SwipeToDismiss(down = true) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp).imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BreezeField(query, { query = it }, "Type to search…", Modifier.weight(1f).widthIn(max = 600.dp), onDone = { runFirst(ctx, query) })
                Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.padding(start = 12.dp).size(28.dp).clickable { Ui.close() })
            }
            Spacer(Modifier.height(12.dp))
            if (query.isNotBlank()) {
                PlasmaSurface(Modifier.fillMaxWidth().weight(1f)) { RunnerResultsList(query, Modifier.fillMaxSize()) }
            } else {
                LazyRow(Modifier.fillMaxWidth()) {
                    items(appCategories()) { c ->
                        Row(
                            Modifier.padding(end = 6.dp).clip(RoundedCornerShape(16.dp))
                                .background(if (c == cat) b.accent else Color.White.copy(alpha = 0.1f))
                                .clickable { cat = c }.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(catIcon(c), null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(c, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                val list = appsFor(cat)
                LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.fillMaxSize()) {
                    items(list, key = { it.key }) { a ->
                        androidx.compose.runtime.CompositionLocalProvider(LocalBreeze provides b.copy(text = Color.White)) {
                            AppEntry(a, true, iconSize = 56)
                        }
                    }
                }
            }
        }
    }
    }
}

// ---------------- KRunner ----------------

@Composable
fun Runner() {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(60)
        focus.requestFocus()
        kb?.show()
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).plainClick { Ui.close() }) {
        Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp).imePadding()) {
            PopIn(fromBottom = false) {
                PlasmaSurface(Modifier.widthIn(max = 620.dp).fillMaxWidth(0.95f).plainClick { }) {
                    Column(Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BreezeField(q, { q = it }, "Search…", Modifier.weight(1f).focusRequester(focus), onDone = { runFirst(ctx, q) })
                            Icon(Icons.Filled.Close, "Close", tint = b.text, modifier = Modifier.padding(start = 8.dp).size(24.dp).clickable { Ui.close() })
                        }
                        if (q.isNotBlank()) {
                            RunnerResultsList(q, Modifier.heightIn(max = 460.dp))
                        } else {
                            Text(
                                "Apps · calculator (12*4+2) · settings (wifi, battery) · lock · power\n" +
                                    "Web shortcuts: gg: ddg: wp: yt: gh: maps: fp:",
                                color = b.dim, fontSize = 12.sp, modifier = Modifier.padding(10.dp)
                            )
                            val recent = prefs.recent.mapNotNull { AppRepo.get(it) }.take(5)
                            if (recent.isNotEmpty()) {
                                Text("Recently used", color = b.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp, top = 4.dp))
                                recent.forEach { a -> AppEntry(a, false) }
                            }
                        }
                    }
                }
            }
        }
    }
}
