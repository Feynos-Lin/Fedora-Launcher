package com.feynos.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.feynos.launcher.LayoutStore
import com.feynos.launcher.MainActivity
import com.feynos.launcher.Ui
import com.feynos.launcher.WidgetHost
import com.feynos.launcher.drawableToBitmap
import com.feynos.launcher.prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Overview(pagerState: PagerState) {
    val b = LocalBreeze.current
    val s = prefs
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)).plainClick { Ui.close() }) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(16.dp).imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BreezeField(q, { q = it }, "Search…", Modifier.widthIn(max = 520.dp).fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            if (q.isNotBlank()) {
                PlasmaSurface(Modifier.widthIn(max = 620.dp).fillMaxWidth().weight(1f)) { RunnerResultsList(q, Modifier.fillMaxSize()) }
                return@Column
            }
            Text("Desktops", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            val thumbH = 190f
            val ratio = (Ui.deskWDp / Ui.deskHDp).coerceIn(0.3f, 2.5f)
            val thumbW = thumbH * ratio
            val k = thumbH / Ui.deskHDp
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                for (p in 0 until s.desktopCount) {
                    val cur = pagerState.currentPage == p
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(thumbW.dp, thumbH.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(if (cur) 3.dp else 1.dp, if (cur) b.accent else Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                .clickable { scope.launch { pagerState.scrollToPage(p) }; Ui.close() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.requiredSize(Ui.deskWDp.dp, Ui.deskHDp.dp).graphicsLayer { scaleX = k; scaleY = k }) {
                                Wallpaper(thumbnail = true)
                                DesktopPage(p, Ui.cols, Ui.rows, preview = true)
                            }
                            Box(Modifier.fillMaxSize().plainClick { scope.launch { pagerState.scrollToPage(p) }; Ui.close() })
                            if (s.desktopCount > 1) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(24.dp).background(Color(0xFFDA4453), CircleShape)
                                        .clickable {
                                            LayoutStore.removePage(p)
                                            s.desktopCount = s.desktopCount - 1
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Filled.Close, "Remove desktop", tint = Color.White, modifier = Modifier.size(16.dp)) }
                            }
                        }
                        Text("Desktop ${p + 1}", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                if (s.desktopCount < 12) {
                    Box(
                        Modifier.size(thumbW.dp * 0.6f, thumbH.dp).clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                            .clickable { s.desktopCount = s.desktopCount + 1 },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Add, null, tint = Color.White, modifier = Modifier.size(32.dp))
                            Text("Add Desktop", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            val frequent = appsFor("Frequently Used").take(12).ifEmpty { appsFor("Favorites").take(12) }
            if (frequent.isNotEmpty()) {
                Text("Frequently used", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                androidx.compose.runtime.CompositionLocalProvider(LocalBreeze provides b.copy(text = Color.White)) {
                    LazyVerticalGrid(GridCells.Adaptive(92.dp), Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
                        items(frequent, key = { it.key }) { a -> AppEntry(a, true) }
                    }
                }
            }
        }
    }
}

// ---------------- Widget explorer ----------------

private data class ProviderEntry(val info: AppWidgetProviderInfo, val label: String, val appLabel: String)

@Composable
fun WidgetPicker() {
    val b = LocalBreeze.current
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    val providers by produceState<List<ProviderEntry>>(emptyList()) {
        value = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            WidgetHost.providers().map { info ->
                val appLabel = try { pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString() } catch (e: Exception) { info.provider.packageName }
                ProviderEntry(info, info.loadLabel(pm) ?: appLabel, appLabel)
            }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)).plainClick { Ui.close() }) {
        PlasmaSurface(
            Modifier.fillMaxHeight().widthIn(max = 400.dp).fillMaxWidth(0.92f).statusBarsPadding().padding(8.dp).plainClick { }
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Widgets", color = b.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.Close, "Close", tint = b.text, modifier = Modifier.clickable { Ui.close() })
                }
                Spacer(Modifier.height(8.dp))
                BreezeField(q, { q = it }, "Search widgets…", Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                val ql = q.lowercase()
                LazyColumn(Modifier.weight(1f)) {
                    val built = builtinWidgets.filter { ql.isEmpty() || it.name.lowercase().contains(ql) }
                    if (built.isNotEmpty()) item { PickerHeader("Feynos Widgets") }
                    items(built, key = { it.type }) { w ->
                        PickerRow(null, w.name, w.desc, "${w.w}×${w.h}") {
                            LayoutStore.place(w.type, "", w.w, w.h)
                            Ui.close()
                        }
                    }
                    val filtered = providers.filter { ql.isEmpty() || it.label.lowercase().contains(ql) || it.appLabel.lowercase().contains(ql) }
                    var lastApp = ""
                    filtered.forEach { p ->
                        if (p.appLabel != lastApp) {
                            lastApp = p.appLabel
                            item(key = "h_${p.appLabel}_${p.info.provider.flattenToString()}") { PickerHeader(p.appLabel) }
                        }
                        item(key = p.info.provider.flattenToString() + p.info.profile.hashCode()) {
                            val preview by produceState<ImageBitmap?>(null, p.info) {
                                value = withContext(Dispatchers.IO) {
                                    try {
                                        val d: Drawable? = p.info.loadPreviewImage(ctx, 0) ?: p.info.loadIcon(ctx, 0)
                                        d?.let { drawableToBitmap(it, 256).asImageBitmap() }
                                    } catch (e: Exception) { null }
                                }
                            }
                            val dens = ctx.resources.displayMetrics.density
                            val cw = kotlin.math.ceil(p.info.minWidth / dens / Ui.cellWDp).toInt().coerceAtLeast(1)
                            val ch = kotlin.math.ceil(p.info.minHeight / dens / Ui.cellHDp).toInt().coerceAtLeast(1)
                            PickerRow(preview, p.label, p.info.provider.className.substringAfterLast('.'), "${cw}×${ch}") {
                                Ui.close()
                                MainActivity.current?.addAppWidget(p.info)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerHeader(t: String) {
    Text(t, color = LocalBreeze.current.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp, start = 4.dp))
}

@Composable
private fun PickerRow(preview: ImageBitmap?, title: String, sub: String, size: String, onClick: () -> Unit) {
    val b = LocalBreeze.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)).background(b.header), contentAlignment = Alignment.Center) {
            if (preview != null) Image(preview, null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
            else Icon(Icons.Filled.Widgets, null, tint = b.accent, modifier = Modifier.size(30.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = b.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = b.dim, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(size, color = b.dim, fontSize = 12.sp, modifier = Modifier.offset(x = 0.dp).width(36.dp))
    }
}
