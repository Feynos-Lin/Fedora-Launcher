package com.feynos.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import org.json.JSONObject
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class Pref<T>(private val state: MutableState<T>, private val save: (T) -> Unit) : ReadWriteProperty<Any?, T> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): T = state.value
    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        state.value = value
        save(value)
    }
}

lateinit var prefs: LauncherPrefs
    private set

fun initPrefs(ctx: Context) {
    if (!::prefs.isInitialized) {
        prefs = LauncherPrefs(ctx.applicationContext.getSharedPreferences("launcher", Context.MODE_PRIVATE))
    }
}

class LauncherPrefs(val sp: SharedPreferences) {
    private fun bool(k: String, d: Boolean) =
        Pref(mutableStateOf(sp.getBoolean(k, d))) { v: Boolean -> sp.edit().putBoolean(k, v).apply() }

    private fun int(k: String, d: Int) =
        Pref(mutableStateOf(sp.getInt(k, d))) { v: Int -> sp.edit().putInt(k, v).apply() }

    private fun long(k: String, d: Long) =
        Pref(mutableStateOf(sp.getLong(k, d))) { v: Long -> sp.edit().putLong(k, v).apply() }

    private fun float(k: String, d: Float) =
        Pref(mutableStateOf(sp.getFloat(k, d))) { v: Float -> sp.edit().putFloat(k, v).apply() }

    private fun str(k: String, d: String) =
        Pref(mutableStateOf(sp.getString(k, d) ?: d)) { v: String -> sp.edit().putString(k, v).apply() }

    private fun list(k: String) =
        Pref(mutableStateOf((sp.getString(k, "") ?: "").split("\n").filter { it.isNotEmpty() })) { v: List<String> ->
            sp.edit().putString(k, v.joinToString("\n")).apply()
        }

    private fun map(k: String) =
        Pref(mutableStateOf(readMap(sp.getString(k, "{}") ?: "{}"))) { v: Map<String, String> ->
            sp.edit().putString(k, JSONObject(v).toString()).apply()
        }

    private fun readMap(s: String): Map<String, String> = try {
        val o = JSONObject(s)
        o.keys().asSequence().associateWith { o.getString(it) }
    } catch (e: Exception) {
        emptyMap()
    }

    // Appearance
    var themeMode by str("themeMode", "dark") // dark, light, system
    var accentColor by int("accentColor", 0xFF3DAEE9.toInt())
    var dynamicAccent by bool("dynamicAccent", false)
    var iconShape by str("iconShape", "squircle") // system, circle, squircle, rounded, square
    var iconPack by str("iconPack", "")
    var iconSize by int("iconSize", 52)
    var showLabels by bool("showLabels", true)

    // Desktop
    var columns by int("columns", 0) // 0 = auto
    var rows by int("rows", 0)
    private var desktopCountFolded by int("desktopCount", 2)
    private var desktopCountUnfolded by int("desktopCountUnfolded", 2)
    var desktopCount: Int
        get() = if (LayoutStore.unfolded) desktopCountUnfolded else desktopCountFolded
        set(v) { if (LayoutStore.unfolded) desktopCountUnfolded = v else desktopCountFolded = v }
    var separateLayouts by bool("separateLayouts", true)
    var lockDesktop by bool("lockDesktop", false)
    var hideStatusBar by bool("hideStatusBar", false)

    // Panel
    var panelPosition by str("panelPosition", "bottom") // bottom, top
    var panelHeight by int("panelHeight", 48)
    var panelOpacity by float("panelOpacity", 0.92f)
    var panelFloating by bool("panelFloating", true)
    var showPager by bool("showPager", true)
    var clock24 by bool("clock24", false)
    var clockSeconds by bool("clockSeconds", false)
    var clockDate by bool("clockDate", true)
    var showBatteryPercent by bool("showBatteryPercent", true)

    // Wallpaper
    var wallpaperMode by str("wallpaperMode", "breeze") // breeze, fedora, system, solid, image
    var wallpaperUri by str("wallpaperUri", "")
    var wallpaperColor by int("wallpaperColor", 0xFF1B1E20.toInt())
    var wallpaperDim by float("wallpaperDim", 0f)

    // Gestures
    var swipeUp by str("swipeUp", "launcher")
    var swipeDown by str("swipeDown", "notifications")
    var doubleTap by str("doubleTap", "lock")

    // Launcher / search
    var launcherStyle by str("launcherStyle", "kickoff") // kickoff, dashboard
    var kickoffGrid by bool("kickoffGrid", false)
    var kickoffFocusSearch by bool("kickoffFocusSearch", false)
    var searchEngine by str("searchEngine", "https://duckduckgo.com/?q=%s")

    // Apps
    var hidden by list("hidden")
    var favorites by list("favorites")
    private var pinnedFolded by list("pinned")
    private var pinnedUnfolded by list("pinnedUnfolded")
    var pinned: List<String>
        get() = if (LayoutStore.unfolded) pinnedUnfolded else pinnedFolded
        set(v) { if (LayoutStore.unfolded) pinnedUnfolded = v else pinnedFolded = v }
    var recent by list("recent")
    var launchCounts by map("launchCounts")
    var customLabels by map("customLabels")

    // Misc
    var badges by bool("badges", true)
    var autoUpdate by bool("autoUpdate", true)
    var lastUpdateCheck by long("lastUpdateCheck", 0L)
    var firstRun by bool("firstRun", true)

    fun recordLaunch(key: String) {
        val c = launchCounts.toMutableMap()
        c[key] = ((c[key]?.toIntOrNull() ?: 0) + 1).toString()
        launchCounts = c
        recent = (listOf(key) + recent.filter { it != key }).take(24)
    }

    fun count(key: String): Int = launchCounts[key]?.toIntOrNull() ?: 0
}

fun List<String>.toggled(key: String): List<String> = if (key in this) this - key else this + key
