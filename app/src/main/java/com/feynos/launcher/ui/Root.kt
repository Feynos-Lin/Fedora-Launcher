package com.feynos.launcher.ui

import android.app.Activity
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.feynos.launcher.AppRepo
import com.feynos.launcher.DialogState
import com.feynos.launcher.LayoutStore
import com.feynos.launcher.Overlay
import com.feynos.launcher.SystemActions
import com.feynos.launcher.Ui
import com.feynos.launcher.Updater
import com.feynos.launcher.prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LauncherRoot() {
    BreezeTheme {
        val s = prefs
        val ctx = LocalContext.current
        val view = LocalView.current
        LaunchedEffect(s.hideStatusBar) {
            val w = (ctx as? Activity)?.window ?: return@LaunchedEffect
            val c = WindowCompat.getInsetsController(w, view)
            if (s.hideStatusBar) {
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(WindowInsetsCompat.Type.statusBars())
            } else c.show(WindowInsetsCompat.Type.statusBars())
        }
        val b = LocalBreeze.current
        LaunchedEffect(b.dark) {
            val w = (ctx as? Activity)?.window ?: return@LaunchedEffect
            // Wallpaper is usually dark, so keep light status bar icons.
            WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = false
        }

        val conf = androidx.compose.ui.platform.LocalConfiguration.current
        val wantUnfolded = s.separateLayouts && conf.smallestScreenWidthDp >= 600
        LaunchedEffect(wantUnfolded) {
            val (c, r) = estimateGrid(conf.screenWidthDp, conf.screenHeightDp)
            LayoutStore.useProfile(if (wantUnfolded) "unfolded" else "folded", c, r)
        }

        val pagerState = rememberPagerState(pageCount = { prefs.desktopCount.coerceIn(1, 12) })
        LaunchedEffect(Ui.pageRequest) {
            Ui.pageRequest?.let {
                pagerState.animateScrollToPage(it.coerceIn(0, prefs.desktopCount - 1))
                Ui.pageRequest = null
            }
        }
        LaunchedEffect(pagerState.currentPage) { Ui.currentPage = pagerState.currentPage }
        BackHandler(enabled = Ui.overlay != Overlay.None || Ui.editMode) { Ui.back() }

        Box(Modifier.fillMaxSize()) {
            Wallpaper()
            val top = s.panelPosition == "top"
            val floatPad = if (s.panelFloating) 12.dp else 0.dp
            val panelTotal = s.panelHeight.dp + floatPad
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))) {
                Desktop(
                    pagerState,
                    Modifier.fillMaxSize().padding(
                        top = if (top) panelTotal else (if (Ui.editMode) 56.dp else 0.dp),
                        bottom = if (top) 0.dp else panelTotal,
                    )
                )
                if (Ui.editMode) EditToolbar(Modifier.align(if (top) Alignment.BottomCenter else Alignment.TopCenter))
                Panel(pagerState, Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter))

                when (val o = Ui.overlay) {
                    Overlay.Kickoff -> if (s.launcherStyle == "dashboard") Dashboard() else PopupHost(start = true, panelTotal) { Kickoff() }
                    Overlay.Calendar -> PopupHost(start = false, panelTotal) { CalendarPopup() }
                    Overlay.Tray -> PopupHost(start = false, panelTotal) { TrayPopup() }
                    Overlay.Notifications -> PopupHost(start = false, panelTotal) { NotificationsPopup() }
                    Overlay.Runner -> Runner()
                    Overlay.Overview -> Overview(pagerState)
                    Overlay.WidgetPicker -> WidgetPicker()
                    is Overlay.Folder -> FolderPopup(o.id)
                    Overlay.Settings, Overlay.None -> {}
                }
            }
            if (Ui.overlay == Overlay.Settings) SettingsScreen()
            Dialogs()
        }
    }
}

@Composable
fun PopupHost(start: Boolean, panelTotal: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    val top = prefs.panelPosition == "top"
    Box(Modifier.fillMaxSize().plainClick { Ui.close() }) {
        val align = when {
            top && start -> Alignment.TopStart
            top -> Alignment.TopEnd
            start -> Alignment.BottomStart
            else -> Alignment.BottomEnd
        }
        Box(
            Modifier
                .align(align)
                .padding(
                    start = 6.dp, end = 6.dp,
                    top = if (top) panelTotal + 2.dp else 6.dp,
                    bottom = if (top) 6.dp else panelTotal + 2.dp,
                )
                .plainClick { }
        ) { PopIn(fromBottom = !top) { SwipeToDismiss(down = !top) { content() } } }
    }
}

@Composable
private fun EditToolbar(modifier: Modifier) {
    val b = LocalBreeze.current
    PlasmaSurface(modifier.padding(6.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarButton(Icons.Filled.Widgets, "Add Widgets…") { Ui.overlay = Overlay.WidgetPicker }
            ToolbarButton(Icons.Filled.Dashboard, "Desktops…") { Ui.overlay = Overlay.Overview }
            ToolbarButton(Icons.Filled.Wallpaper, "Configure…") { Ui.openSettings("wallpaper") }
            Box(Modifier.padding(horizontal = 4.dp).clip(RoundedCornerShape(6.dp)).background(b.accent).clickable { Ui.editMode = false }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(" Done", color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ToolbarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = b.text, modifier = Modifier.size(18.dp))
        Text(" $label", color = b.text, fontSize = 13.sp)
    }
}

// ---------------- Wallpapers ----------------

@Composable
fun Wallpaper(thumbnail: Boolean = false) {
    val s = prefs
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        when (s.wallpaperMode) {
            "system" -> if (thumbnail) Box(Modifier.fillMaxSize().background(Color(0xFF2A2E32)))
            "solid" -> Box(Modifier.fillMaxSize().background(Color(s.wallpaperColor)))
            "image" -> {
                val bmp by produceState<ImageBitmap?>(null, s.wallpaperUri) {
                    value = withContext(Dispatchers.IO) { loadScaled(ctx, s.wallpaperUri) }
                }
                val img = bmp
                if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else BreezeShards()
            }
            "fedora" -> FedoraBlue()
            else -> BreezeShards()
        }
        if (s.wallpaperDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = s.wallpaperDim)))
    }
}

private fun loadScaled(ctx: Context, uri: String): ImageBitmap? = try {
    val u = Uri.parse(uri)
    val dm = ctx.resources.displayMetrics
    val target = maxOf(dm.widthPixels, dm.heightPixels)
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, opts) }
    var sample = 1
    while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= target) sample *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
    ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o2) }?.asImageBitmap()
} catch (e: Exception) {
    null
}

/** Original geometric wallpaper in the spirit of Plasma's defaults: layered translucent shards. */
@Composable
fun BreezeShards() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF16222F), Color(0xFF1B2B3C), Color(0xFF0E151D))))
        fun shard(color: Color, vararg pts: Pair<Float, Float>) {
            val p = Path()
            pts.forEachIndexed { i, (x, y) -> if (i == 0) p.moveTo(x * w, y * h) else p.lineTo(x * w, y * h) }
            p.close()
            drawPath(p, color)
        }
        shard(Color(0x553DAEE9), 0f to 0.55f, 0.55f to 0.25f, 0.85f to 1f, 0f to 1f)
        shard(Color(0x332980B9), 0.3f to 0f, 1f to 0f, 1f to 0.45f, 0.62f to 0.32f)
        shard(Color(0x4D1D99F3), 0.55f to 0.25f, 1f to 0.45f, 1f to 1f, 0.85f to 1f)
        shard(Color(0x2693CEE9), 0f to 0.2f, 0.4f to 0.05f, 0.55f to 0.25f, 0f to 0.55f)
        shard(Color(0x33FFFFFF), 0.55f to 0.25f, 0.62f to 0.32f, 0.85f to 1f)
        shard(Color(0x221ABC9C), 0f to 0.78f, 0.35f to 0.62f, 0.5f to 1f, 0f to 1f)
        drawRect(Brush.radialGradient(listOf(Color(0x333DAEE9), Color.Transparent), center = Offset(w * 0.6f, h * 0.35f), radius = maxOf(w, h) * 0.6f))
    }
}

/** Original deep-blue gradient wallpaper with soft rings. */
@Composable
fun FedoraBlue() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFF3C6EB4), Color(0xFF294172), Color(0xFF14203A)), start = Offset(0f, 0f), end = Offset(w, h)))
        drawCircle(Brush.radialGradient(listOf(Color(0x5551A2DA), Color.Transparent), center = Offset(w * 0.8f, h * 0.2f), radius = w * 0.9f), radius = w * 0.9f, center = Offset(w * 0.8f, h * 0.2f))
        val c = Offset(w * 0.15f, h * 0.85f)
        for (i in 1..6) drawCircle(Color.White.copy(alpha = 0.05f), radius = w * 0.18f * i, center = c, style = Stroke(width = 2f + i))
        drawCircle(Color(0x2251A2DA), radius = w * 0.35f, center = Offset(w * 0.9f, h * 0.75f))
    }
}

// ---------------- Dialogs ----------------

@Composable
private fun Dialogs() {
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    when (val d = Ui.dialog) {
        null -> {}
        is DialogState.RenameApp -> {
            val app = AppRepo.get(d.key)
            var name by remember(d.key) { mutableStateOf(app?.label ?: "") }
            AlertDialog(
                onDismissRequest = { Ui.dialog = null },
                containerColor = b.window,
                title = { Text("Edit Application", color = b.text) },
                text = {
                    Column {
                        Text("Original name: ${app?.originalLabel ?: ""}", color = b.dim, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        BreezeField(name, { name = it }, "Name", leading = null)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val m = prefs.customLabels.toMutableMap()
                        if (name.isBlank() || name == app?.originalLabel) m.remove(d.key) else m[d.key] = name.trim()
                        prefs.customLabels = m
                        AppRepo.reload()
                        Ui.dialog = null
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        prefs.customLabels = prefs.customLabels - d.key
                        AppRepo.reload()
                        Ui.dialog = null
                    }) { Text("Reset") }
                },
            )
        }
        is DialogState.RenameFolder -> {
            val f = LayoutStore.get(d.id)
            var name by remember(d.id) { mutableStateOf(f?.label ?: "Folder") }
            AlertDialog(
                onDismissRequest = { Ui.dialog = null },
                containerColor = b.window,
                title = { Text("Rename Folder", color = b.text) },
                text = { BreezeField(name, { name = it }, "Folder name", leading = null) },
                confirmButton = {
                    TextButton(onClick = {
                        f?.let { LayoutStore.update(it.copy(label = name.trim().ifEmpty { "Folder" })) }
                        Ui.dialog = null
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { Ui.dialog = null }) { Text("Cancel") } },
            )
        }
        is DialogState.ChooseFolder -> {
            val item = LayoutStore.get(d.itemId)
            val folders = LayoutStore.folders()
            AlertDialog(
                onDismissRequest = { Ui.dialog = null },
                containerColor = b.window,
                title = { Text("Move to Folder", color = b.text) },
                text = {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        item {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable {
                                    if (item != null) {
                                        LayoutStore.update(item.copy(type = "folder", key = "", label = "Folder", apps = listOf(item.key)))
                                        Ui.dialog = DialogState.RenameFolder(item.id)
                                    } else Ui.dialog = null
                                }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.CreateNewFolder, null, tint = b.accent)
                                Text("New Folder…", color = b.text, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                        items(folders) { f ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable {
                                    if (item != null) {
                                        LayoutStore.update(f.copy(apps = (f.apps + item.key).distinct()))
                                        LayoutStore.remove(item.id)
                                    }
                                    Ui.dialog = null
                                }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Folder, null, tint = b.text)
                                Text("${f.label.ifEmpty { "Folder" }} · Desktop ${f.page + 1}", color = b.text, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { Ui.dialog = null }) { Text("Cancel") } },
            )
        }
        is DialogState.Update -> {
            val r = d.release
            val p = Updater.progress.value
            AlertDialog(
                onDismissRequest = { Ui.dialog = null },
                containerColor = b.window,
                title = { Text("Update available: ${r.version}", color = b.text) },
                text = {
                    Column {
                        LazyColumn(Modifier.heightIn(max = 280.dp)) {
                            item { Text(r.notes.ifBlank { "No release notes." }, color = b.text, fontSize = 13.sp) }
                        }
                        if (p >= 0f) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                        }
                        val st = Updater.status.value
                        if (st.isNotEmpty()) Text(st, color = b.dim, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                },
                confirmButton = {
                    TextButton(enabled = p < 0f, onClick = { scope.launch { Updater.downloadAndInstall(ctx, r) } }) { Text("Update") }
                },
                dismissButton = { TextButton(onClick = { Ui.dialog = null }) { Text("Later") } },
            )
        }
        DialogState.OneUiImport -> OneUiImportDialog()
        DialogState.Welcome -> {
            AlertDialog(
                onDismissRequest = { Ui.dialog = null },
                containerColor = b.window,
                title = { Text("Welcome to Feynos Launcher", color = b.text, fontWeight = FontWeight.SemiBold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("A Plasma-style desktop for your phone. A few optional steps:", color = b.text, fontSize = 14.sp)
                        WelcomeStep("1. Make it your home app") { SystemActions.requestDefaultLauncher(ctx) }
                        WelcomeStep("2. Allow notification access (badges, notification centre, media)") { SystemActions.requestNotificationAccess(ctx) }
                        WelcomeStep("3. Turn on Lock & Power helper (double-tap to lock)") {
                            SystemActions.start(ctx, android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        WelcomeStep("4. Import my Samsung (One UI) home screen") { Ui.dialog = DialogState.OneUiImport }
                        Text("Tip: long-press the desktop for widgets and edit mode.", color = b.dim, fontSize = 12.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { Ui.dialog = null }) { Text("Get started") } },
            )
        }
    }
}

@Composable
private fun WelcomeStep(text: String, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(b.header).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = b.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.Add, null, tint = b.accent, modifier = Modifier.size(18.dp).width(18.dp))
    }
}

@Composable
private fun OneUiImportDialog() {
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    val scan by produceState<com.feynos.launcher.OneUiImport.Scan?>(null) {
        value = withContext(Dispatchers.IO) { com.feynos.launcher.OneUiImport.scan(ctx) }
    }
    var result by remember { mutableStateOf<com.feynos.launcher.OneUiImport.Result?>(null) }
    var showLog by remember { mutableStateOf(false) }
    val sc = scan
    val r = result
    AlertDialog(
        onDismissRequest = { Ui.dialog = null },
        containerColor = b.window,
        title = { Text("Import from One UI Home", color = b.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    sc == null -> {
                        Text("Reading your Samsung home screen…", color = b.text)
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    r != null -> {
                        Text("Done! Imported ${r.apps} apps and ${r.folders} folders across ${r.pages} pages, plus ${r.dock} dock apps pinned to the panel.", color = b.text)
                        if (r.widgets > 0) Text("${r.widgets} widgets can't be copied between launchers — add them again from Add Widgets.", color = b.dim, fontSize = 13.sp)
                        if (r.missing > 0) Text("${r.missing} items pointed to apps that aren't installed and were skipped.", color = b.dim, fontSize = 13.sp)
                    }
                    sc.rows.isEmpty() -> {
                        Text("Samsung didn't let Feynos Launcher read your home screen layout, so it can't be imported automatically on this phone.", color = b.text)
                        Text("Your current desktop hasn't been changed.", color = b.dim, fontSize = 13.sp)
                    }
                    else -> {
                        val desk = sc.rows.count { it.container == -100L }
                        val dock = sc.rows.count { it.container == -101L }
                        Text("Found your layout in ${sc.source}: $desk desktop items and $dock dock items.", color = b.text)
                        Text("Importing replaces the icons and folders on your desktops and the apps pinned to the panel. Widgets you've added here are kept.", color = b.dim, fontSize = 13.sp)
                    }
                }
                if (sc != null) {
                    Text(if (showLog) "Hide details" else "Show details", color = b.accent, fontSize = 13.sp, modifier = Modifier.clickable { showLog = !showLog })
                    if (showLog) LazyColumn(Modifier.heightIn(max = 180.dp).fillMaxWidth().background(b.view, RoundedCornerShape(6.dp)).padding(8.dp)) {
                        items(sc.log) { Text(it, color = b.dim, fontSize = 11.sp) }
                    }
                }
            }
        },
        confirmButton = {
            if (sc != null && sc.rows.isNotEmpty() && r == null) {
                TextButton(onClick = { result = com.feynos.launcher.OneUiImport.apply(sc.rows) }) { Text("Import") }
            } else {
                TextButton(onClick = { Ui.dialog = null }) { Text(if (r != null) "Done" else "Close") }
            }
        },
        dismissButton = {
            if (sc != null && sc.rows.isNotEmpty() && r == null) TextButton(onClick = { Ui.dialog = null }) { Text("Cancel") }
        },
    )
}

/** Grid size the desktop will use for a screen of this size (same rules as [Desktop]). */
fun estimateGrid(wDp: Int, hDp: Int): Pair<Int, Int> {
    val s = prefs
    val h = hDp - s.panelHeight - 60
    val c = if (s.columns > 0) s.columns else ((wDp - 16) / 92f).toInt().coerceIn(4, 12)
    val r = if (s.rows > 0) s.rows else (h / 108f).toInt().coerceIn(4, 12)
    return c to r
}
