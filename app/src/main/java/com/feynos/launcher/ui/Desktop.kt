package com.feynos.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import android.graphics.BitmapFactory
import com.feynos.launcher.AppInfo
import com.feynos.launcher.AppRepo
import com.feynos.launcher.DesktopItem
import com.feynos.launcher.DialogState
import com.feynos.launcher.LayoutStore
import com.feynos.launcher.MainActivity
import com.feynos.launcher.Overlay
import com.feynos.launcher.Ui
import com.feynos.launcher.WidgetHost
import com.feynos.launcher.prefs
import com.feynos.launcher.runAction
import java.io.File
import kotlin.math.roundToInt

private class Wrapped(val e: PointerEvent?)

/**
 * Tap, long-press, and drag (after long-press, or immediately when [immediate] is true).
 * A plain swipe without long-press is left for the pager / desktop gestures.
 */
suspend fun PointerInputScope.itemGestures(
    immediate: () -> Boolean,
    canDrag: () -> Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val id = down.id
        val lp = viewConfiguration.longPressTimeoutMillis
        val slop = viewConfiguration.touchSlop
        var longPressed = false
        var dragging = false
        var lastTime = down.uptimeMillis
        while (true) {
            val event: PointerEvent = if (!longPressed && !dragging) {
                val remaining = (lp - (lastTime - down.uptimeMillis)).coerceAtLeast(1L)
                val ev = withTimeoutOrNull(remaining) { Wrapped(awaitPointerEvent()) }?.e
                if (ev == null) {
                    longPressed = true
                    onLongPress()
                    continue
                }
                ev
            } else awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == id } ?: break
            lastTime = change.uptimeMillis
            if (change.changedToUpIgnoreConsumed()) {
                if (dragging) onDragEnd() else if (!longPressed && !change.isConsumed) onTap()
                if (dragging || longPressed) change.consume()
                break
            }
            if (!dragging) {
                if (change.isConsumed) break
                val dist = (change.position - down.position).getDistance()
                if (dist > slop) {
                    if ((longPressed || immediate()) && canDrag()) {
                        dragging = true
                        onDragStart()
                    } else if (!longPressed) break
                }
            }
            if (dragging) {
                onDrag(change.positionChange())
                change.consume()
            } else if (longPressed) change.consume()
        }
    }
}

@Composable
fun Desktop(pagerState: PagerState, modifier: Modifier = Modifier) {
    val s = prefs
    BoxWithConstraints(modifier) {
        val cols = if (s.columns > 0) s.columns else (maxWidth.value / 92f).toInt().coerceIn(4, 12)
        val rows = if (s.rows > 0) s.rows else (maxHeight.value / 108f).toInt().coerceIn(4, 12)
        val w = maxWidth.value
        val h = maxHeight.value
        SideEffect {
            Ui.cols = cols; Ui.rows = rows
            Ui.cellWDp = (w - 16f) / cols; Ui.cellHDp = (h - 16f) / rows
            Ui.deskWDp = w; Ui.deskHDp = h
        }
        val scale by animateFloatAsState(if (Ui.editMode) 0.9f else 1f, label = "editScale")
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale },
            beyondViewportPageCount = 1,
        ) { page ->
            DesktopPage(page, cols, rows, preview = false)
        }
    }
}

@Composable
fun DesktopPage(page: Int, cols: Int, rows: Int, preview: Boolean) {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    val gestureMod = if (preview) Modifier else Modifier
        .pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = { if (!Ui.editMode) runAction(ctx, prefs.doubleTap) },
                onLongPress = { menuAt = it },
                onTap = { if (Ui.editMode) Ui.editMode = false },
            )
        }
        .pointerInput(Unit) {
            var total = 0f
            val threshold = 56.dp.toPx()
            detectVerticalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (!Ui.editMode) {
                        if (total < -threshold) runAction(ctx, prefs.swipeUp)
                        else if (total > threshold) runAction(ctx, prefs.swipeDown)
                    }
                },
            ) { change, dy ->
                total += dy
                change.consume()
            }
        }
    BoxWithConstraints(Modifier.fillMaxSize().then(gestureMod).padding(8.dp)) {
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows
        if (Ui.editMode && !preview) {
            Canvas(Modifier.fillMaxSize()) {
                val cw = size.width / cols
                val ch = size.height / rows
                for (x in 0 until cols) for (y in 0 until rows) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.18f),
                        topLeft = Offset(x * cw + 3, y * ch + 3),
                        size = androidx.compose.ui.geometry.Size(cw - 6, ch - 6),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                        style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
                    )
                }
            }
        }
        LayoutStore.items.filter { it.page == page }.forEach { item ->
            key(item.id) { DesktopItemView(item, cellW, cellH, cols, rows, preview) }
        }
        menuAt?.let { off ->
            Box(Modifier.offset { IntOffset(off.x.roundToInt(), off.y.roundToInt()) }) {
                DesktopMenu { menuAt = null }
            }
        }
    }
}

@Composable
fun DesktopMenu(onDismiss: () -> Unit) {
    val s = prefs
    BreezeMenu(true, onDismiss) {
        MenuHeader("Desktop")
        MenuItem("Add Widgets…", Icons.Filled.Widgets) { Ui.overlay = Overlay.WidgetPicker; onDismiss() }
        MenuItem(if (Ui.editMode) "Exit Edit Mode" else "Enter Edit Mode", Icons.Filled.Edit) { Ui.editMode = !Ui.editMode; onDismiss() }
        MenuItem("Manage Desktops (Overview)", Icons.Filled.Dashboard) { Ui.overlay = Overlay.Overview; onDismiss() }
        MenuItem("Run Command (KRunner)", Icons.Filled.Search) { Ui.overlay = Overlay.Runner; onDismiss() }
        MenuItem(if (s.lockDesktop) "Unlock Widgets" else "Lock Widgets", if (s.lockDesktop) Icons.Filled.LockOpen else Icons.Filled.Lock) {
            s.lockDesktop = !s.lockDesktop; onDismiss()
        }
        MenuItem("Configure Desktop and Wallpaper…", Icons.Filled.Wallpaper) { Ui.openSettings("wallpaper"); onDismiss() }
        MenuItem("Launcher Settings", Icons.Filled.Settings) { Ui.openSettings(null); onDismiss() }
    }
}

private val labelStyle = TextStyle(
    color = Color.White,
    fontSize = 12.sp,
    textAlign = TextAlign.Center,
    shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1f), 5f),
)

@Composable
fun DesktopItemView(item: DesktopItem, cellW: Dp, cellH: Dp, cols: Int, rows: Int, preview: Boolean) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val b = LocalBreeze.current
    val cur by rememberUpdatedState(item)
    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var resize by remember { mutableStateOf(Offset.Zero) }
    var menu by remember { mutableStateOf(false) }

    val app: AppInfo? = if (item.type == "app") AppRepo.get(item.key) else null
    if (item.type == "app" && app == null) return

    val w = item.w.coerceIn(1, cols)
    val h = item.h.coerceIn(1, rows)
    val x = item.x.coerceIn(0, cols - w)
    val y = item.y.coerceIn(0, rows - h)
    val editing = Ui.editMode && !preview
    val locked = prefs.lockDesktop

    fun drop() {
        val it = cur
        val cw = with(density) { cellW.toPx() }
        val ch = with(density) { cellH.toPx() }
        val nx = (x + (drag.x / cw).roundToInt()).coerceIn(0, cols - w)
        val ny = (y + (drag.y / ch).roundToInt()).coerceIn(0, rows - h)
        if (nx == x && ny == y) return
        val target = LayoutStore.at(it.page, nx, ny, it.id)
        when {
            LayoutStore.fits(it.page, nx, ny, w, h, cols, rows, it.id) -> LayoutStore.update(it.copy(x = nx, y = ny))
            it.type == "app" && target?.type == "folder" -> {
                LayoutStore.update(target.copy(apps = (target.apps + it.key).distinct()))
                LayoutStore.remove(it.id)
            }
            it.type == "app" && target?.type == "app" -> {
                LayoutStore.remove(it.id)
                LayoutStore.update(target.copy(type = "folder", key = "", label = "Folder", apps = listOf(target.key, it.key)))
            }
        }
    }

    val gestureMod = if (preview) Modifier else Modifier.pointerInput(item, editing, locked, cols, rows) {
        itemGestures(
            immediate = { editing },
            canDrag = { editing || !locked },
            onTap = {
                if (!editing) when (cur.type) {
                    "app" -> app?.let { AppRepo.launch(ctx, it) }
                    "folder" -> Ui.overlay = Overlay.Folder(cur.id)
                    "shortcut" -> openShortcut(ctx, cur)
                    "search" -> Ui.overlay = Overlay.Runner
                }
            },
            onLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (!editing) menu = true
            },
            onDragStart = { menu = false; dragging = true },
            onDrag = { d -> drag += d },
            onDragEnd = {
                drop()
                dragging = false
                drag = Offset.Zero
            },
        )
    }

    val resizeW = with(density) { resize.x.toDp() }
    val resizeH = with(density) { resize.y.toDp() }
    Box(
        Modifier
            .offset(cellW * x, cellH * y)
            .offset { IntOffset(drag.x.roundToInt(), drag.y.roundToInt()) }
            .size((cellW * w + resizeW).coerceAtLeast(cellW), (cellH * h + resizeH).coerceAtLeast(cellH))
            .zIndex(if (dragging) 5f else 0f)
            .graphicsLayer {
                if (dragging) { scaleX = 1.06f; scaleY = 1.06f; alpha = 0.92f }
            }
            .padding(3.dp)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (editing) Modifier
                        .background(b.accent.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .border(1.dp, b.accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    else Modifier
                )
                .then(if (item.type != "appwidget" && item.type != "note") gestureMod else Modifier)
        ) {
            when (item.type) {
                "app" -> AppTile(app!!)
                "shortcut" -> ShortcutTile(item)
                "folder" -> FolderTile(item)
                "appwidget" -> AppWidgetBox(item.key.toIntOrNull() ?: -1, preview) { menu = true }
                else -> BuiltinWidget(item, preview)
            }
            // Widgets that take their own touches get an overlay in edit mode, or a long-press strip.
            if ((item.type == "appwidget" || item.type == "note") && !preview) {
                if (editing) Box(Modifier.fillMaxSize().then(gestureMod))
                else if (item.type == "note") Box(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().height(22.dp).then(gestureMod)
                )
            }
        }

        if (editing) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(22.dp)
                    .background(Color(0xFFDA4453), CircleShape)
                    .clickable { LayoutStore.remove(item.id) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, "Remove", tint = Color.White, modifier = Modifier.size(14.dp)) }

            if (item.isWidget) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 6.dp, y = 6.dp)
                        .size(26.dp)
                        .background(b.accent, CircleShape)
                        .pointerInput(item, cols, rows) {
                            detectDragGestures(
                                onDragEnd = {
                                    val it = cur
                                    val cw = cellW.toPx()
                                    val ch = cellH.toPx()
                                    val nw = (w + (resize.x / cw).roundToInt()).coerceIn(1, cols - x)
                                    val nh = (h + (resize.y / ch).roundToInt()).coerceIn(1, rows - y)
                                    if (LayoutStore.fits(it.page, x, y, nw, nh, cols, rows, it.id)) {
                                        LayoutStore.update(it.copy(x = x, y = y, w = nw, h = nh))
                                    }
                                    resize = Offset.Zero
                                },
                                onDragCancel = { resize = Offset.Zero },
                            ) { change, amount ->
                                change.consume()
                                resize += amount
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.OpenInFull, "Resize", tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }

        // Context menus
        when {
            app != null -> AppMenu(app, menu, { menu = false }, MenuSource.Desktop(item.id))
            else -> ItemMenu(item, menu) { menu = false }
        }
    }
}

@Composable
private fun ItemMenu(item: DesktopItem, expanded: Boolean, onDismiss: () -> Unit) {
    val s = prefs
    BreezeMenu(expanded, onDismiss) {
        MenuHeader(widgetName(item))
        if (item.type == "folder") {
            MenuItem("Rename Folder…", Icons.Filled.Edit) { Ui.dialog = DialogState.RenameFolder(item.id); onDismiss() }
            MenuItem("Ungroup", Icons.Filled.Dashboard) {
                LayoutStore.remove(item.id)
                item.apps.forEach { LayoutStore.place("app", it, startPage = item.page) }
                onDismiss()
            }
        }
        if (item.type == "appwidget") {
            val id = item.key.toIntOrNull()
            if (id != null && WidgetHost.info(id)?.configure != null) {
                MenuItem("Configure…", Icons.Filled.Tune) { MainActivity.current?.reconfigureWidget(id); onDismiss() }
            }
        }
        if (item.isWidget) MenuItem("Resize (Edit Mode)", Icons.Filled.OpenInFull) { Ui.editMode = true; onDismiss() }
        if (s.desktopCount > 1) {
            for (p in 0 until s.desktopCount) if (p != item.page) {
                MenuItem("Move to Desktop ${p + 1}", Icons.Filled.DesktopWindows) {
                    LayoutStore.findFree(p, item.w, item.h, Ui.cols, Ui.rows)?.let {
                        LayoutStore.update(item.copy(page = p, x = it.first, y = it.second))
                    }
                    onDismiss()
                }
            }
        }
        MenuItem("Remove", Icons.Filled.Close) { LayoutStore.remove(item.id); onDismiss() }
    }
}

@Composable
fun AppTile(app: AppInfo) {
    val s = prefs
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BadgedAppIcon(app, s.iconSize.dp)
        if (s.showLabels) {
            Text(
                app.label, style = labelStyle, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp, end = 2.dp)
            )
        }
    }
}

private fun openShortcut(ctx: android.content.Context, item: DesktopItem) {
    val parts = item.key.split("|")
    if (parts.size < 3) return
    val user = AppRepo.userForSerial(parts[2].toLongOrNull() ?: 0L) ?: android.os.Process.myUserHandle()
    AppRepo.startShortcut(ctx, parts[0], parts[1], user)
}

@Composable
fun ShortcutTile(item: DesktopItem) {
    val ctx = LocalContext.current
    val s = prefs
    val bmp: ImageBitmap? = remember(item.key) {
        try {
            val f = File(ctx.filesDir, "shortcuts/${item.key.hashCode()}.png")
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.asImageBitmap() else null
        } catch (e: Exception) { null }
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (bmp != null) Image(bmp, item.label, Modifier.size(s.iconSize.dp), filterQuality = FilterQuality.High)
        else Box(Modifier.size(s.iconSize.dp).background(LocalBreeze.current.accent, CircleShape))
        if (s.showLabels) Text(item.label, style = labelStyle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun FolderTile(item: DesktopItem) {
    val s = prefs
    val b = LocalBreeze.current
    val apps = item.apps.mapNotNull { AppRepo.get(it) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier
                .size(s.iconSize.dp)
                .clip(RoundedCornerShape(s.iconSize.dp * 0.26f))
                .background(b.window.copy(alpha = 0.72f))
                .border(1.dp, b.border, RoundedCornerShape(s.iconSize.dp * 0.26f))
                .padding(s.iconSize.dp * 0.12f)
        ) {
            val mini = s.iconSize.dp * 0.34f
            Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                for (r in 0..1) Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    for (c in 0..1) {
                        val a = apps.getOrNull(r * 2 + c)
                        if (a != null) AppIcon(a, mini) else Box(Modifier.size(mini))
                    }
                }
            }
        }
        if (s.showLabels) Text(item.label.ifEmpty { "Folder" }, style = labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun FolderPopup(id: Long) {
    val item = LayoutStore.get(id)
    if (item == null) { Ui.close(); return }
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    val apps = item.apps.mapNotNull { AppRepo.get(it) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).plainClick { Ui.close() }, contentAlignment = Alignment.Center) {
        PopIn { SwipeToDismiss(down = true) {
            PlasmaSurface(Modifier.sizeIn(maxWidth = 420.dp).fillMaxWidth(0.88f).plainClick { }) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(item.label.ifEmpty { "Folder" }, color = b.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.Edit, "Rename", tint = b.dim, modifier = Modifier.size(20.dp).clickable { Ui.dialog = DialogState.RenameFolder(id) })
                    }
                    val perRow = 4
                    apps.chunked(perRow).forEach { row ->
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                            row.forEach { a ->
                                var m by remember { mutableStateOf(false) }
                                Box(Modifier.weight(1f)) {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .pointerInput(a.key) {
                                                detectTapGestures(
                                                    onTap = { AppRepo.launch(ctx, a); Ui.close() },
                                                    onLongPress = { m = true },
                                                )
                                            }
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        BadgedAppIcon(a, 48.dp)
                                        Text(a.label, color = b.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                                    }
                                    AppMenu(a, m, { m = false }, MenuSource.Folder(id))
                                }
                            }
                            repeat(perRow - row.size) { Box(Modifier.weight(1f).aspectRatio(1f)) }
                        }
                    }
                }
            }
        } }
    }
}
