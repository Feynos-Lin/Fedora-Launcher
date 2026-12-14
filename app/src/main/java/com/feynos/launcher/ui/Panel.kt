package com.feynos.launcher.ui

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feynos.launcher.AppInfo
import com.feynos.launcher.AppRepo
import com.feynos.launcher.MediaState
import com.feynos.launcher.NotifState
import com.feynos.launcher.Overlay
import com.feynos.launcher.SystemActions
import com.feynos.launcher.TorchState
import com.feynos.launcher.Ui
import com.feynos.launcher.prefs
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Panel(pagerState: PagerState, modifier: Modifier = Modifier) {
    val s = prefs
    val b = LocalBreeze.current
    val floating = s.panelFloating
    val shape = if (floating) RoundedCornerShape(12.dp) else RectangleShape
    val narrow = LocalConfiguration.current.screenWidthDp < 420
    Row(
        modifier
            .fillMaxWidth()
            .padding(if (floating) 6.dp else 0.dp)
            .height(s.panelHeight.dp)
            .shadow(if (floating) 10.dp else 0.dp, shape)
            .clip(shape)
            .background(b.window.copy(alpha = s.panelOpacity))
            .then(if (floating) Modifier.border(1.dp, b.border, shape) else Modifier)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Application launcher button
        val open = Ui.overlay == Overlay.Kickoff
        Box(
            Modifier
                .fillMaxHeight()
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (open) b.hover else Color.Transparent)
                .combinedClickable(onLongClick = { Ui.openSettings("launcher") }) { Ui.toggle(Overlay.Kickoff) }
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) { LauncherGlyph((s.panelHeight * 0.6f).dp, open) }

        if (s.showPager && s.desktopCount > 1 && !narrow) {
            PanelPager(pagerState)
        }
        VerticalDivider(Modifier.fillMaxHeight().padding(vertical = 10.dp, horizontal = 4.dp), color = b.border)

        // Icons-only task manager (pinned apps)
        val pinned = s.pinned.mapNotNull { AppRepo.get(it) }
        LazyRow(
            Modifier.weight(1f).fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) {
            items(pinned, key = { it.key }) { app -> PanelTask(app) }
        }

        Tray()
        PanelClock()
    }
}

@Composable
private fun PanelPager(pagerState: PagerState) {
    val b = LocalBreeze.current
    val scope = rememberCoroutineScope()
    val h = (prefs.panelHeight * 0.5f).dp
    Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (p in 0 until prefs.desktopCount) {
            val cur = pagerState.currentPage == p
            Box(
                Modifier
                    .size(width = h * 1.45f, height = h)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (cur) b.accent.copy(alpha = 0.35f) else b.view.copy(alpha = 0.5f))
                    .border(1.dp, if (cur) b.accent else b.border, RoundedCornerShape(3.dp))
                    .clickable { scope.launch { pagerState.animateScrollToPage(p) } },
                contentAlignment = Alignment.Center,
            ) { Text("${p + 1}", color = b.text, fontSize = 10.sp) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PanelTask(app: AppInfo) {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    var menu by remember { mutableStateOf(false) }
    val size = (prefs.panelHeight * 0.62f).dp
    Box(
        Modifier
            .fillMaxHeight()
            .padding(vertical = 3.dp, horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onLongClick = { menu = true }) { AppRepo.launch(ctx, app) }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BadgedAppIcon(app, size)
        val count = NotifState.counts.value[app.pkg] ?: 0
        if (count > 0) Box(
            Modifier.align(Alignment.BottomCenter).width(size * 0.5f).height(2.dp).background(b.accent, RoundedCornerShape(1.dp))
        )
        AppMenu(app, menu, { menu = false }, MenuSource.Panel)
    }
}

@Composable
private fun TrayIcon(icon: ImageVector, desc: String, tint: Color = LocalBreeze.current.text, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxHeight().clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = tint, modifier = Modifier.size((prefs.panelHeight * 0.42f).dp)) }
}

@Composable
private fun Tray() {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    val battery by rememberBattery()
    val net by rememberNetwork()
    val narrow = LocalConfiguration.current.screenWidthDp < 420
    Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        TrayIcon(Icons.Filled.ExpandLess, "Show hidden icons") { Ui.toggle(Overlay.Tray) }
        if (MediaState.info.value != null && !narrow) TrayIcon(Icons.Filled.MusicNote, "Media") { Ui.toggle(Overlay.Tray) }
        val n = NotifState.entries.value.size
        Box {
            TrayIcon(if (n > 0) Icons.Filled.Notifications else Icons.Filled.NotificationsNone, "Notifications", if (n > 0) b.accent else b.text) {
                Ui.toggle(Overlay.Notifications)
            }
        }
        if (!narrow) TrayIcon(Icons.AutoMirrored.Filled.VolumeUp, "Volume") { SystemActions.volume(ctx) }
        TrayIcon(networkIcon(net), "Network") { SystemActions.internet(ctx) }
        Row(
            Modifier.fillMaxHeight().clip(RoundedCornerShape(6.dp)).clickable { SystemActions.battery(ctx) }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                when {
                    battery.charging -> Icons.Filled.BatteryChargingFull
                    battery.level < 15 -> Icons.Filled.BatteryAlert
                    battery.level > 90 -> Icons.Filled.BatteryFull
                    else -> Icons.Filled.BatteryStd
                },
                "Battery", tint = if (battery.level < 15 && !battery.charging) Color(0xFFDA4453) else b.text,
                modifier = Modifier.size((prefs.panelHeight * 0.42f).dp),
            )
            if (prefs.showBatteryPercent && !narrow) Text("${battery.level}%", color = b.text, fontSize = 11.sp)
        }
    }
}

fun networkIcon(net: String): ImageVector = when (net) {
    "wifi" -> Icons.Filled.Wifi
    "cell" -> Icons.Filled.SignalCellularAlt
    "ethernet" -> Icons.Filled.SettingsEthernet
    "vpn" -> Icons.Filled.VpnKey
    "none" -> Icons.Filled.WifiOff
    else -> Icons.Filled.Language
}

@Composable
private fun PanelClock() {
    val s = prefs
    val b = LocalBreeze.current
    val now by rememberNow(s.clockSeconds)
    val pattern = if (s.clock24) (if (s.clockSeconds) "HH:mm:ss" else "HH:mm") else (if (s.clockSeconds) "h:mm:ss a" else "h:mm a")
    val showDate = s.clockDate && s.panelHeight >= 40
    Column(
        Modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(6.dp))
            .background(if (Ui.overlay == Overlay.Calendar) b.hover else Color.Transparent)
            .clickable { Ui.toggle(Overlay.Calendar) }
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(now.format(DateTimeFormatter.ofPattern(pattern)), color = b.text, fontSize = if (showDate) 13.sp else 15.sp, maxLines = 1)
        if (showDate) Text(now.format(DateTimeFormatter.ofPattern("M/d/yyyy")), color = b.text, fontSize = 11.sp, maxLines = 1)
    }
}

// ---------------- Popups ----------------

@Composable
fun CalendarPopup() {
    val s = prefs
    val b = LocalBreeze.current
    val now by rememberNow(true)
    PlasmaSurface(Modifier.width(320.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(
                now.format(DateTimeFormatter.ofPattern(if (s.clock24) "HH:mm:ss" else "h:mm:ss a")),
                color = b.text, fontSize = 30.sp, fontWeight = FontWeight.Light
            )
            Text(now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy")), color = b.dim, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            CalendarMonth(compact = false)
        }
    }
}

@Composable
private fun QuickToggle(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Column(
        Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(if (active) b.accent else b.header),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = if (active) Color.White else b.text, modifier = Modifier.size(22.dp)) }
        Text(label, color = b.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun TrayPopup() {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    val net by rememberNetwork()
    val battery by rememberBattery()
    PlasmaSurface(Modifier.width(380.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("System Tray", color = b.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            if (MediaState.info.value != null) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(b.header).padding(10.dp)) {
                    MediaControls(compact = false)
                }
                Spacer(Modifier.height(10.dp))
            }
            val toggles = listOf<@Composable () -> Unit>(
                { QuickToggle(networkIcon(net), when (net) { "wifi" -> "Wi-Fi"; "cell" -> "Mobile"; "none" -> "Offline"; else -> "Network" }, net != "none") { SystemActions.wifi(ctx) } },
                { QuickToggle(Icons.Filled.Bluetooth, "Bluetooth") { SystemActions.bluetooth(ctx) } },
                { QuickToggle(if (TorchState.on.value) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff, "Flashlight", TorchState.on.value) { TorchState.toggle(ctx) } },
                { QuickToggle(Icons.AutoMirrored.Filled.VolumeUp, "Volume") { SystemActions.volumePanel(ctx) } },
                { QuickToggle(Icons.Filled.BrightnessMedium, "Display") { SystemActions.display(ctx) } },
                { QuickToggle(if (battery.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd, "${battery.level}%") { SystemActions.battery(ctx) } },
                { QuickToggle(Icons.Filled.Tune, "Quick Settings") { Ui.close(); SystemActions.quickSettings(ctx) } },
                { QuickToggle(Icons.Filled.Screenshot, "Screenshot") { Ui.close(); SystemActions.screenshot(ctx) } },
                { QuickToggle(Icons.Filled.AirplanemodeActive, "Connections") { SystemActions.internet(ctx) } },
                { QuickToggle(Icons.Filled.Settings, "Settings") { Ui.close(); SystemActions.systemSettings(ctx) } },
            )
            toggles.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { it() }
                    repeat(4 - row.size) { Spacer(Modifier.width(86.dp)) }
                }
            }
        }
    }
}

@Composable
fun NotificationsPopup() {
    val ctx = LocalContext.current
    val b = LocalBreeze.current
    val entries = NotifState.entries.value
    val access = remember(Ui.resumeTick) { SystemActions.notificationAccess(ctx) }
    PlasmaSurface(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Notifications", color = b.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (entries.any { it.clearable }) {
                    Row(
                        Modifier.clip(RoundedCornerShape(6.dp)).clickable { NotifState.clearAll() }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.ClearAll, null, tint = b.text, modifier = Modifier.size(18.dp))
                        Text(" Clear All", color = b.text, fontSize = 13.sp)
                    }
                }
                Icon(Icons.Filled.Tune, "Show system panel", tint = b.dim, modifier = Modifier.padding(start = 4.dp).size(22.dp).clickable { Ui.close(); SystemActions.notifications(ctx) })
            }
            Spacer(Modifier.height(8.dp))
            when {
                !access -> {
                    Text("Feynos Launcher needs notification access to show notifications, badges and media controls here.", color = b.dim, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(6.dp)).background(b.accent).clickable { SystemActions.requestNotificationAccess(ctx) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { Text("Grant Access", color = Color.White) }
                }
                entries.isEmpty() -> Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.NotificationsNone, null, tint = b.dim, modifier = Modifier.size(40.dp))
                        Text("No unread notifications", color = b.dim)
                    }
                }
                else -> LazyColumn(Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(entries, key = { it.key }) { e ->
                        val app = AppRepo.byPackage(e.pkg)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(b.header)
                                .clickable { NotifState.open(ctx, e); Ui.close() }.padding(10.dp)
                        ) {
                            if (app != null) AppIcon(app, 28.dp) else Box(Modifier.size(28.dp).background(b.accent, CircleShape))
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Row {
                                    Text(app?.label ?: e.pkg, color = b.dim, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text(DateUtils.getRelativeTimeSpanString(e.time).toString(), color = b.dim, fontSize = 11.sp)
                                }
                                if (e.title.isNotEmpty()) Text(e.title, color = b.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (e.text.isNotEmpty()) Text(e.text, color = b.text, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                            if (e.clearable) Icon(Icons.Filled.Close, "Dismiss", tint = b.dim, modifier = Modifier.size(20.dp).clickable { NotifState.dismiss(e) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PanelDivider() { HorizontalDivider(color = LocalBreeze.current.border) }
