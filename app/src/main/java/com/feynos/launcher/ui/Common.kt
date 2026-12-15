package com.feynos.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feynos.launcher.AppInfo
import com.feynos.launcher.AppRepo
import com.feynos.launcher.DialogState
import com.feynos.launcher.LayoutStore
import com.feynos.launcher.NotifState
import com.feynos.launcher.Overlay
import com.feynos.launcher.Ui
import com.feynos.launcher.prefs
import com.feynos.launcher.toggled
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@Composable
fun Modifier.plainClick(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)

@Composable
fun PlasmaSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val b = LocalBreeze.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = b.window,
        contentColor = b.text,
        shadowElevation = 18.dp,
        border = BorderStroke(1.dp, b.border),
    ) { content() }
}

/** Small enter animation for popups (fade + slide from the panel). */
@Composable
fun PopIn(fromBottom: Boolean = true, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(160)) }
    Box(Modifier.graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * (if (fromBottom) 24f else -24f) * density
    }) { content() }
}

@Composable
fun BreezeField(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leading: ImageVector? = Icons.Filled.Search,
    singleLine: Boolean = true,
    onDone: () -> Unit = {},
) {
    val b = LocalBreeze.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValue,
        modifier = modifier,
        singleLine = singleLine,
        interactionSource = interaction,
        textStyle = TextStyle(color = b.text, fontSize = 15.sp),
        cursorBrush = SolidColor(b.accent),
        keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Go else ImeAction.Default),
        keyboardActions = KeyboardActions(onGo = { onDone() }),
        decorationBox = { inner ->
            Row(
                Modifier
                    .background(b.view, RoundedCornerShape(6.dp))
                    .border(1.dp, if (focused) b.accent else b.border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leading != null) {
                    Icon(leading, null, tint = b.dim, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, color = b.dim, fontSize = 15.sp, maxLines = 1)
                    inner()
                }
                if (value.isNotEmpty() && singleLine) {
                    Icon(
                        Icons.Filled.Close, "Clear", tint = b.dim,
                        modifier = Modifier.size(18.dp).clickable { onValue("") }
                    )
                }
            }
        },
    )
}

@Composable
fun BreezeMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val b = LocalBreeze.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(8.dp),
        containerColor = b.window,
        border = BorderStroke(1.dp, b.border),
        shadowElevation = 12.dp,
    ) { content() }
}

@Composable
fun MenuItem(label: String, icon: ImageVector? = null, bitmap: ImageBitmap? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val b = LocalBreeze.current
    DropdownMenuItem(
        text = { Text(label, color = if (enabled) b.text else b.dim, fontSize = 14.sp) },
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
        leadingIcon = if (bitmap != null || icon != null) {
            {
                if (bitmap != null) Image(bitmap, null, Modifier.size(20.dp))
                else if (icon != null) Icon(icon, null, tint = b.text, modifier = Modifier.size(20.dp))
            }
        } else null,
    )
}

@Composable
fun MenuHeader(text: String) {
    val b = LocalBreeze.current
    Text(text, color = b.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}

@Composable
fun AppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    Image(app.icon, app.label, modifier.size(size), filterQuality = FilterQuality.High)
}

@Composable
fun BadgedAppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    val b = LocalBreeze.current
    val count = if (prefs.badges) NotifState.counts.value[app.pkg] ?: 0 else 0
    Box(modifier) {
        AppIcon(app, size)
        if (count > 0) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-2).dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .background(b.accent, CircleShape)
                    .border(1.5.dp, b.window, CircleShape)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (count > 9) "9+" else "$count", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Original launcher glyph used for the application-launcher button. */
@Composable
fun LauncherGlyph(size: Dp, active: Boolean) {
    val b = LocalBreeze.current
    Canvas(Modifier.size(size)) {
        val s = this.size.width
        drawCircle(if (active) Color.White else b.accent, radius = s / 2f)
        val fg = if (active) b.accent else Color.White
        val g = s * 0.13f
        val cell = s * 0.2f
        val start = (s - (cell * 2 + g * 0.6f)) / 2f
        for (i in 0..1) for (j in 0..1) {
            drawRoundRect(
                fg,
                topLeft = Offset(start + i * (cell + g * 0.6f), start + j * (cell + g * 0.6f)),
                size = Size(cell, cell),
                cornerRadius = CornerRadius(cell * 0.28f),
            )
        }
    }
}

// ---------------- App context menu ----------------

sealed interface MenuSource {
    data object Launcher : MenuSource
    data object Panel : MenuSource
    data class Desktop(val itemId: Long) : MenuSource
    data class Folder(val folderId: Long) : MenuSource
}

@Composable
fun AppMenu(app: AppInfo, expanded: Boolean, onDismiss: () -> Unit, source: MenuSource) {
    val ctx = LocalContext.current
    val s = prefs
    val shortcuts = remember(app.key, expanded) { if (expanded) AppRepo.shortcuts(app) else emptyList() }
    fun done() { onDismiss() }
    BreezeMenu(expanded, onDismiss) {
        MenuHeader(app.label)
        shortcuts.forEach { sc ->
            val icon = remember(sc.id) { AppRepo.shortcutIcon(sc) }
            MenuItem(sc.shortLabel?.toString() ?: sc.id, bitmap = icon) {
                AppRepo.startShortcut(ctx, sc); done(); Ui.close()
            }
        }
        if (shortcuts.isNotEmpty()) HorizontalDivider(color = LocalBreeze.current.border)
        when (source) {
            is MenuSource.Panel -> {
                val idx = s.pinned.indexOf(app.key)
                if (idx > 0) MenuItem("Move Left", Icons.AutoMirrored.Filled.KeyboardArrowLeft) {
                    s.pinned = s.pinned.toMutableList().apply { add(idx - 1, removeAt(idx)) }; done()
                }
                if (idx >= 0 && idx < s.pinned.size - 1) MenuItem("Move Right", Icons.AutoMirrored.Filled.KeyboardArrowRight) {
                    s.pinned = s.pinned.toMutableList().apply { add(idx + 1, removeAt(idx)) }; done()
                }
                MenuItem("Unpin from Panel", Icons.Filled.PushPin) { s.pinned = s.pinned - app.key; done() }
            }
            is MenuSource.Desktop -> {
                MenuItem("Remove from Desktop", Icons.Filled.Close) { LayoutStore.remove(source.itemId); done() }
                MenuItem("Move to Folder…", Icons.Filled.Folder) { Ui.dialog = DialogState.ChooseFolder(source.itemId); done() }
                val item = LayoutStore.get(source.itemId)
                if (item != null && s.desktopCount > 1) {
                    for (p in 0 until s.desktopCount) if (p != item.page) {
                        MenuItem("Move to Desktop ${p + 1}", Icons.Filled.DesktopWindows) {
                            val spot = LayoutStore.findFree(p, item.w, item.h, Ui.cols, Ui.rows)
                            if (spot != null) LayoutStore.update(item.copy(page = p, x = spot.first, y = spot.second))
                            done()
                        }
                    }
                }
            }
            is MenuSource.Folder -> {
                MenuItem("Remove from Folder", Icons.Filled.Close) {
                    val f = LayoutStore.get(source.folderId)
                    if (f != null) {
                        val rest = f.apps - app.key
                        when (rest.size) {
                            0 -> LayoutStore.remove(f.id)
                            1 -> LayoutStore.update(f.copy(type = "app", key = rest[0], apps = emptyList(), label = ""))
                            else -> LayoutStore.update(f.copy(apps = rest))
                        }
                        if (rest.size <= 1) Ui.close()
                        LayoutStore.place("app", app.key, startPage = f.page)
                    }
                    done()
                }
            }
            MenuSource.Launcher -> {}
        }
        val fav = app.key in s.favorites
        MenuItem(if (fav) "Remove from Favorites" else "Add to Favorites", if (fav) Icons.Filled.StarBorder else Icons.Filled.Star) {
            s.favorites = s.favorites.toggled(app.key); done()
        }
        if (source !is MenuSource.Panel) {
            val pinned = app.key in s.pinned
            MenuItem(if (pinned) "Unpin from Panel" else "Pin to Panel", Icons.Filled.PushPin) {
                s.pinned = s.pinned.toggled(app.key); done()
            }
        }
        if (source !is MenuSource.Desktop) {
            MenuItem("Add to Desktop", Icons.AutoMirrored.Filled.AddToHomeScreen) {
                LayoutStore.place("app", app.key); done()
            }
        }
        MenuItem("Edit Application…", Icons.Filled.Edit) { Ui.dialog = DialogState.RenameApp(app.key); done() }
        val hidden = app.key in s.hidden
        MenuItem(if (hidden) "Show Application" else "Hide Application", if (hidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff) {
            s.hidden = s.hidden.toggled(app.key); done()
        }
        MenuItem("Application Info", Icons.Filled.Info) { AppRepo.appInfo(ctx, app); done() }
        if (!app.isSystem) MenuItem("Uninstall", Icons.Filled.Delete) { AppRepo.uninstall(ctx, app); done() }
    }
}

// ---------------- System state helpers ----------------

@Composable
fun rememberNow(seconds: Boolean): State<LocalDateTime> = produceState(LocalDateTime.now(), seconds) {
    while (true) {
        value = LocalDateTime.now()
        val now = System.currentTimeMillis()
        val wait = if (seconds) 1000 - now % 1000 else 60_000 - now % 60_000
        delay(wait + 10)
    }
}

data class BatteryInfo(val level: Int, val charging: Boolean)

@Composable
fun rememberBattery(): State<BatteryInfo> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf(BatteryInfo(100, false)) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                if (i == null) return
                val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                state.value = BatteryInfo(
                    if (lvl >= 0) lvl * 100 / scale.coerceAtLeast(1) else 100,
                    st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
                )
            }
        }
        ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { try { ctx.unregisterReceiver(r) } catch (_: Exception) {} }
    }
    return state
}

@Composable
fun rememberNetwork(): State<String> {
    val ctx = LocalContext.current
    val state = remember { mutableStateOf("none") }
    DisposableEffect(Unit) {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        fun classify(c: NetworkCapabilities?): String = when {
            c == null -> "none"
            c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cell"
            c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            else -> "other"
        }
        state.value = classify(cm.getNetworkCapabilities(cm.activeNetwork))
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { state.value = classify(caps) }
            override fun onLost(network: Network) { state.value = "none" }
        }
        try { cm.registerDefaultNetworkCallback(cb) } catch (_: Exception) {}
        onDispose { try { cm.unregisterNetworkCallback(cb) } catch (_: Exception) {} }
    }
    return state
}

fun overlayIs(o: Overlay) = Ui.overlay == o


/**
 * Lets a popup be dismissed by swiping it toward the panel (down for a bottom panel).
 * Works from anywhere on the popup, including after a list inside has been scrolled to its end.
 */
@Composable
fun SwipeToDismiss(down: Boolean = true, onDismiss: () -> Unit = { Ui.close() }, content: @Composable () -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val threshold = with(density) { 96.dp.toPx() }
    val dir = if (down) 1f else -1f
    var offset by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val dismiss by androidx.compose.runtime.rememberUpdatedState(onDismiss)

    fun pull(delta: Float) { offset = (offset + delta).let { if (it * dir < 0f) 0f else it } }
    suspend fun settle(velocity: Float) {
        if (offset * dir > threshold || (offset * dir > 0f && velocity * dir > 1500f)) {
            dismiss()
        } else {
            androidx.compose.animation.core.animate(offset, 0f) { v, _ -> offset = v }
        }
    }

    val conn = remember(down) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                // Already pulled and moving back: shrink the pull before the list scrolls.
                if (offset * dir > 0f && available.y * dir < 0f) {
                    val before = offset
                    pull(available.y)
                    return Offset(0f, offset - before)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
                if (source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y * dir > 0f) {
                    pull(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (offset * dir > 0f) {
                    settle(available.y)
                    return available
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }
    Box(
        Modifier
            .graphicsLayer {
                translationY = offset
                alpha = 1f - (kotlin.math.abs(offset) / (threshold * 4f)).coerceIn(0f, 0.5f)
            }
            .nestedScroll(conn)
            .draggable(
                state = rememberDraggableState { d -> pull(d) },
                orientation = Orientation.Vertical,
                onDragStopped = { v -> settle(v) },
            )
    ) { content() }
}
