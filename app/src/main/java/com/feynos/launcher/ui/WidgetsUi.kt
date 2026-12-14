package com.feynos.launcher.ui

import android.app.ActivityManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.feynos.launcher.DesktopItem
import com.feynos.launcher.LauncherWidgetView
import com.feynos.launcher.LayoutStore
import com.feynos.launcher.MediaState
import com.feynos.launcher.Overlay
import com.feynos.launcher.Ui
import com.feynos.launcher.WidgetHost
import com.feynos.launcher.prefs
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class BuiltinDef(val type: String, val name: String, val desc: String, val w: Int, val h: Int)

val builtinWidgets = listOf(
    BuiltinDef("clock", "Digital Clock", "Large time and date", 4, 2),
    BuiltinDef("analog", "Analog Clock", "A classic clock face", 2, 2),
    BuiltinDef("calendar", "Calendar", "Month view with today highlighted", 3, 3),
    BuiltinDef("sysmon", "System Monitor", "Memory, storage, battery and uptime", 3, 2),
    BuiltinDef("media", "Media Player", "Controls for what's playing", 4, 1),
    BuiltinDef("note", "Notes", "A sticky note on your desktop", 2, 2),
    BuiltinDef("search", "Search (KRunner)", "Search apps, the web and more", 4, 1),
)

fun widgetName(item: DesktopItem): String = when (item.type) {
    "appwidget" -> item.key.toIntOrNull()?.let { WidgetHost.info(it)?.provider?.packageName } ?: "Widget"
    "folder" -> item.label.ifEmpty { "Folder" }
    "shortcut" -> item.label
    else -> builtinWidgets.firstOrNull { it.type == item.type }?.name ?: "Widget"
}

private val shadowText = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 2f), 8f)

@Composable
fun WidgetCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val b = LocalBreeze.current
    Box(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(b.window.copy(alpha = 0.82f))
            .border(1.dp, b.border, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) { content() }
}

@Composable
fun BuiltinWidget(item: DesktopItem, preview: Boolean) {
    when (item.type) {
        "clock" -> ClockWidget()
        "analog" -> AnalogClockWidget()
        "calendar" -> WidgetCard { CalendarMonth(compact = true) }
        "sysmon" -> SysMonWidget()
        "media" -> WidgetCard { MediaControls(compact = true) }
        "note" -> NoteWidget(item, preview)
        "search" -> SearchWidget()
        else -> WidgetCard { Text("Unknown widget", color = LocalBreeze.current.dim) }
    }
}

@Composable
fun ClockWidget() {
    val s = prefs
    val now by rememberNow(s.clockSeconds)
    val time = now.format(DateTimeFormatter.ofPattern(if (s.clock24) (if (s.clockSeconds) "HH:mm:ss" else "HH:mm") else (if (s.clockSeconds) "h:mm:ss" else "h:mm")))
    val ampm = if (!s.clock24) now.format(DateTimeFormatter.ofPattern("a")) else ""
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val big = (maxHeight.value * 0.42f).coerceIn(28f, 120f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(time, style = TextStyle(color = Color.White, fontSize = big.sp, fontWeight = FontWeight.Light, shadow = shadowText))
                if (ampm.isNotEmpty()) Text(" $ampm", style = TextStyle(color = Color.White, fontSize = (big * 0.3f).sp, shadow = shadowText), modifier = Modifier.padding(bottom = (big * 0.18f).dp))
            }
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")),
                style = TextStyle(color = Color.White.copy(alpha = 0.92f), fontSize = (big * 0.26f).coerceAtLeast(12f).sp, shadow = shadowText)
            )
        }
    }
}

@Composable
fun AnalogClockWidget() {
    val b = LocalBreeze.current
    val now by rememberNow(true)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxHeight().aspectRatio(1f).padding(4.dp)) {
            val r = size.minDimension / 2f
            val c = center
            drawCircle(b.window.copy(alpha = 0.85f), r)
            drawCircle(b.border, r, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            for (i in 0 until 12) {
                val a = i * PI / 6
                val inner = if (i % 3 == 0) r * 0.78f else r * 0.86f
                drawLine(
                    b.text.copy(alpha = 0.7f),
                    Offset(c.x + (inner * sin(a)).toFloat(), c.y - (inner * cos(a)).toFloat()),
                    Offset(c.x + (r * 0.93f * sin(a)).toFloat(), c.y - (r * 0.93f * cos(a)).toFloat()),
                    strokeWidth = if (i % 3 == 0) 4f else 2f, cap = StrokeCap.Round,
                )
            }
            fun hand(angle: Double, len: Float, width: Float, color: Color) = drawLine(
                color, c, Offset(c.x + (len * sin(angle)).toFloat(), c.y - (len * cos(angle)).toFloat()),
                strokeWidth = width, cap = StrokeCap.Round,
            )
            val h = (now.hour % 12) + now.minute / 60.0
            val m = now.minute + now.second / 60.0
            hand(h * PI / 6, r * 0.5f, 7f, b.text)
            hand(m * PI / 30, r * 0.72f, 5f, b.text)
            hand(now.second * PI / 30, r * 0.8f, 2.5f, b.accent)
            drawCircle(b.accent, 6f, c)
        }
    }
}

@Composable
fun CalendarMonth(compact: Boolean) {
    val b = LocalBreeze.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${month.month.getDisplayName(JTextStyle.FULL, Locale.getDefault())} ${month.year}",
                color = b.text, fontSize = if (compact) 14.sp else 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).clickable { month = YearMonth.now() },
            )
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous", tint = b.text, modifier = Modifier.size(26.dp).clip(CircleShape).clickable { month = month.minusMonths(1) })
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = b.text, modifier = Modifier.size(26.dp).clip(CircleShape).clickable { month = month.plusMonths(1) })
        }
        Spacer(Modifier.height(6.dp))
        val days = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
        Row(Modifier.fillMaxWidth()) {
            days.forEach { Text(it, color = b.dim, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        val first = month.atDay(1)
        val offset = first.dayOfWeek.value - 1
        val total = month.lengthOfMonth()
        val cells = ((offset + total + 6) / 7) * 7
        for (week in 0 until cells / 7) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                for (d in 0..6) {
                    val dayNum = week * 7 + d - offset + 1
                    val inMonth = dayNum in 1..total
                    val isToday = inMonth && month.atDay(dayNum) == today
                    Box(
                        Modifier.weight(1f).aspectRatio(if (compact) 1.25f else 1.1f).padding(1.dp)
                            .then(if (isToday) Modifier.background(b.accent, RoundedCornerShape(6.dp)) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (inMonth) Text(
                            "$dayNum", fontSize = if (compact) 11.sp else 13.sp,
                            color = if (isToday) Color.White else if (d >= 5) b.dim else b.text,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SysMonWidget() {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    val battery by rememberBattery()
    val stats by produceState(Triple(0f, 0f, ""), Unit) {
        while (true) {
            val am = ctx.getSystemService(ActivityManager::class.java)
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            val ram = 1f - mi.availMem.toFloat() / mi.totalMem
            val st = StatFs(Environment.getDataDirectory().path)
            val disk = 1f - st.availableBytes.toFloat() / st.totalBytes
            val up = SystemClock.elapsedRealtime() / 1000
            val upS = "${up / 86400}d ${(up % 86400) / 3600}h ${(up % 3600) / 60}m"
            value = Triple(ram, disk, "RAM ${fmtGb(mi.totalMem - mi.availMem)} / ${fmtGb(mi.totalMem)} · up $upS")
            delay(3000)
        }
    }
    WidgetCard {
        Column(verticalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxSize()) {
            Text("System Monitor", color = b.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Meter("Memory", stats.first, b.accent)
            Meter("Storage", stats.second, Color(0xFF1ABC9C))
            Meter("Battery${if (battery.charging) " ⚡" else ""}", battery.level / 100f, if (battery.level < 20) Color(0xFFDA4453) else Color(0xFF27AE60))
            Text(stats.third, color = b.dim, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun fmtGb(bytes: Long) = String.format(Locale.US, "%.1f GB", bytes / 1_073_741_824.0)

@Composable
private fun Meter(label: String, frac: Float, color: Color) {
    val b = LocalBreeze.current
    Column {
        Row {
            Text(label, color = b.text, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("${(frac * 100).toInt()}%", color = b.dim, fontSize = 11.sp)
        }
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(b.border)) {
            Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight().background(color))
        }
    }
}

@Composable
fun MediaControls(compact: Boolean) {
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    val info = MediaState.info.value
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.size(if (compact) 40.dp else 64.dp).clip(RoundedCornerShape(6.dp)).background(b.header)
                .clickable { MediaState.openApp(ctx) },
            contentAlignment = Alignment.Center,
        ) {
            val art = info?.art
            if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Filled.MusicNote, null, tint = b.dim)
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(info?.title?.ifEmpty { "Unknown" } ?: "Nothing playing", color = b.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                info?.artist ?: if (com.feynos.launcher.NotifState.connected.value) "Start music in any app" else "Needs notification access",
                color = b.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (info != null) {
            Icon(Icons.Filled.SkipPrevious, "Previous", tint = b.text, modifier = Modifier.size(32.dp).clip(CircleShape).clickable { MediaState.previous() }.padding(4.dp))
            Icon(
                if (info.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "Play/Pause", tint = Color.White,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(b.accent).clickable { MediaState.playPause() }.padding(6.dp)
            )
            Icon(Icons.Filled.SkipNext, "Next", tint = b.text, modifier = Modifier.size(32.dp).clip(CircleShape).clickable { MediaState.next() }.padding(4.dp))
        }
    }
}

@Composable
fun NoteWidget(item: DesktopItem, preview: Boolean) {
    var text by remember(item.id) { mutableStateOf(item.extra) }
    val cur by rememberUpdatedState(item)
    LaunchedEffect(text) {
        delay(600)
        val i = LayoutStore.get(cur.id)
        if (i != null && i.extra != text) LayoutStore.update(i.copy(extra = text))
    }
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Color(0xFFFDF6B5))
            .border(1.dp, Color(0x33000000), RoundedCornerShape(10.dp))
    ) {
        Box(Modifier.fillMaxWidth().height(22.dp).background(Color(0xFFF7E97A)))
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            enabled = !preview && !Ui.editMode,
            textStyle = TextStyle(color = Color(0xFF3A3520), fontSize = 14.sp),
            cursorBrush = SolidColor(Color(0xFF3A3520)),
            modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 8.dp),
            decorationBox = { inner ->
                if (text.isEmpty()) Text("Write a note…", color = Color(0x883A3520), fontSize = 14.sp)
                inner()
            },
        )
    }
}

@Composable
fun SearchWidget() {
    val b = LocalBreeze.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(22.dp)).background(b.window.copy(alpha = 0.85f))
                .border(1.dp, b.border, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = b.dim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Search apps, web, calculator…", color = b.dim, fontSize = 15.sp, maxLines = 1)
        }
    }
}

@Composable
fun AppWidgetBox(id: Int, preview: Boolean, onLongPress: () -> Unit) {
    val b = LocalBreeze.current
    val density = LocalDensity.current
    val cb by rememberUpdatedState(onLongPress)
    val info = remember(id) { WidgetHost.info(id) }
    if (preview || info == null) {
        Box(
            Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).background(b.window.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center,
        ) {
            if (info == null && !preview) Text("Widget unavailable", color = b.dim, fontSize = 12.sp)
            else Icon(Icons.Filled.Widgets, null, tint = b.dim)
        }
        return
    }
    AndroidView(
        factory = { c ->
            FrameLayout(c).also { fl ->
                WidgetHost.view(c, id)?.let { v ->
                    fl.addView(v, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            }
        },
        modifier = Modifier.fillMaxSize().onSizeChanged { sz ->
            with(density) { WidgetHost.updateSize(id, sz.width.toDp().value, sz.height.toDp().value) }
        },
        update = { fl -> (fl.getChildAt(0) as? LauncherWidgetView)?.onLongPress = { cb() } },
    )
}

fun openRunnerFromWidget() { Ui.overlay = Overlay.Runner }
