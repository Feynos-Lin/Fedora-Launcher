package com.feynos.launcher

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Something on a desktop. type is one of:
 * app, shortcut, folder, appwidget, clock, analog, sysmon, note, calendar, media, search
 */
data class DesktopItem(
    val id: Long,
    val page: Int,
    val x: Int,
    val y: Int,
    val w: Int = 1,
    val h: Int = 1,
    val type: String,
    val key: String = "",
    val label: String = "",
    val apps: List<String> = emptyList(),
    val extra: String = "",
) {
    val isWidget get() = type !in setOf("app", "shortcut", "folder")
}

object LayoutStore {
    val items = mutableStateListOf<DesktopItem>()
    private var file: File? = null
    private var dir: File? = null
    private var lastId = 0L

    /** "folded" (cover screen / normal phone) or "unfolded" (inner screen). */
    val profile = mutableStateOf("folded")
    val unfolded get() = profile.value == "unfolded"

    fun init(ctx: Context) {
        if (file != null) return
        dir = ctx.filesDir
        file = fileFor("folded")
        load()
    }

    fun fileFor(p: String) = File(dir, if (p == "unfolded") "layout_unfolded.json" else "layout.json")

    /**
     * Switches to the layout for [p]. If that screen has never been used, it starts as a copy
     * of the current screen (without Android widgets), re-flowed to fit a [cols] x [rows] grid.
     */
    fun useProfile(p: String, cols: Int, rows: Int) {
        if (p == profile.value || file == null) return
        save()
        val target = fileFor(p)
        val seed = !target.exists()
        val oldItems = items.filter { it.type != "appwidget" }
        val oldCount = prefs.desktopCount
        val oldPinned = prefs.pinned
        profile.value = p
        file = target
        items.clear()
        if (seed) {
            prefs.desktopCount = oldCount
            prefs.pinned = oldPinned
            reflow(oldItems, cols, rows)
            save()
        } else {
            load()
        }
    }

    /** Copies the other screen's layout onto this one (replacing it). */
    fun copyFromOther(cols: Int, rows: Int) {
        val other = fileFor(if (unfolded) "folded" else "unfolded")
        if (!other.exists()) return
        val current = profile.value
        save()
        val src = parse(other.readText()).filter { it.type != "appwidget" }
        items.filter { it.type == "appwidget" }.forEach { it.key.toIntOrNull()?.let(WidgetHost::delete) }
        items.clear()
        profile.value = if (current == "unfolded") "folded" else "unfolded"
        val count = prefs.desktopCount
        val pins = prefs.pinned
        profile.value = current
        prefs.desktopCount = count
        prefs.pinned = pins
        reflow(src, cols, rows)
        save()
    }

    private fun reflow(src: List<DesktopItem>, cols: Int, rows: Int) {
        val pending = ArrayList<DesktopItem>()
        for (it in src.sortedWith(compareBy({ it.page }, { it.y }, { it.x }))) {
            val w = it.w.coerceIn(1, cols)
            val h = it.h.coerceIn(1, rows)
            if (fits(it.page, it.x, it.y, w, h, cols, rows)) items.add(it.copy(w = w, h = h))
            else pending.add(it.copy(w = w, h = h))
        }
        for (it in pending) {
            var placed = false
            var page = it.page
            while (!placed && page < 12) {
                val spot = findFree(page, it.w, it.h, cols, rows)
                if (spot != null) {
                    items.add(it.copy(page = page, x = spot.first, y = spot.second))
                    if (page >= prefs.desktopCount) prefs.desktopCount = page + 1
                    placed = true
                } else page++
            }
        }
    }

    private fun load() {
        val f = file ?: return
        if (!f.exists()) return
        items.addAll(parse(f.readText()))
    }

    fun parse(text: String): List<DesktopItem> {
        val out = ArrayList<DesktopItem>()
        try {
            val arr = JSONArray(text)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val apps = o.optJSONArray("apps")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                out.add(
                    DesktopItem(
                        o.getLong("id"), o.getInt("page"), o.getInt("x"), o.getInt("y"),
                        o.optInt("w", 1), o.optInt("h", 1), o.getString("type"),
                        o.optString("key"), o.optString("label"), apps, o.optString("extra")
                    )
                )
            }
        } catch (e: Exception) {
            // corrupt layout: start fresh
        }
        return out
    }

    /** JSON for a profile's layout, whether or not it is the one loaded. */
    fun jsonFor(p: String): JSONArray? {
        if (p == profile.value) return toJson()
        val f = fileFor(p)
        return if (f.exists()) try { JSONArray(f.readText()) } catch (e: Exception) { null } else null
    }

    fun toJson(): JSONArray {
        val arr = JSONArray()
        items.forEach { i ->
            arr.put(JSONObject().apply {
                put("id", i.id); put("page", i.page); put("x", i.x); put("y", i.y)
                put("w", i.w); put("h", i.h); put("type", i.type); put("key", i.key)
                put("label", i.label); put("apps", JSONArray(i.apps)); put("extra", i.extra)
            })
        }
        return arr
    }

    fun save() {
        try { file?.writeText(toJson().toString()) } catch (_: Exception) {}
    }

    fun newId(): Long {
        var t = System.currentTimeMillis()
        if (t <= lastId) t = lastId + 1
        lastId = t
        return t
    }

    fun get(id: Long) = items.firstOrNull { it.id == id }

    fun add(item: DesktopItem) { items.add(item); save() }

    fun update(item: DesktopItem) {
        val idx = items.indexOfFirst { it.id == item.id }
        if (idx >= 0) { items[idx] = item; save() }
    }

    fun remove(id: Long) {
        val it = get(id)
        if (it?.type == "appwidget") it.key.toIntOrNull()?.let { wid -> WidgetHost.delete(wid) }
        items.removeAll { x -> x.id == id }
        save()
    }

    fun fits(page: Int, x: Int, y: Int, w: Int, h: Int, cols: Int, rows: Int, except: Long = -1): Boolean {
        if (x < 0 || y < 0 || x + w > cols || y + h > rows) return false
        return items.none {
            it.id != except && it.page == page &&
                it.x < x + w && x < it.x + it.w && it.y < y + h && y < it.y + it.h
        }
    }

    fun at(page: Int, x: Int, y: Int, except: Long = -1): DesktopItem? = items.firstOrNull {
        it.id != except && it.page == page && x >= it.x && x < it.x + it.w && y >= it.y && y < it.y + it.h
    }

    fun findFree(page: Int, w: Int, h: Int, cols: Int, rows: Int): Pair<Int, Int>? {
        for (y in 0..(rows - h)) for (x in 0..(cols - w)) {
            if (fits(page, x, y, w, h, cols, rows)) return x to y
        }
        return null
    }

    /** Places an item on the first desktop with room, starting at [startPage]. Adds a desktop if all are full. */
    fun place(type: String, key: String = "", w: Int = 1, h: Int = 1, startPage: Int = Ui.currentPage,
              label: String = "", apps: List<String> = emptyList(), extra: String = ""): Boolean {
        val cols = Ui.cols
        val rows = Ui.rows
        val ww = w.coerceIn(1, cols)
        val hh = h.coerceIn(1, rows)
        val count = prefs.desktopCount
        val order = (startPage until count) + (0 until startPage)
        for (p in order) {
            val spot = findFree(p, ww, hh, cols, rows) ?: continue
            add(DesktopItem(newId(), p, spot.first, spot.second, ww, hh, type, key, label, apps, extra))
            return true
        }
        if (count < 12) {
            prefs.desktopCount = count + 1
            add(DesktopItem(newId(), count, 0, 0, ww, hh, type, key, label, apps, extra))
            return true
        }
        return false
    }

    fun removePage(page: Int) {
        items.filter { it.page == page && it.type == "appwidget" }.forEach { it.key.toIntOrNull()?.let(WidgetHost::delete) }
        items.removeAll { it.page == page }
        val shifted = items.map { if (it.page > page) it.copy(page = it.page - 1) else it }
        items.clear()
        items.addAll(shifted)
        save()
    }

    fun folders(): List<DesktopItem> = items.filter { it.type == "folder" }
}
