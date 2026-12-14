package com.feynos.launcher

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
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
    private var lastId = 0L

    fun init(ctx: Context) {
        if (file != null) return
        file = File(ctx.filesDir, "layout.json")
        load()
    }

    private fun load() {
        val f = file ?: return
        if (!f.exists()) return
        try {
            val arr = JSONArray(f.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val apps = o.optJSONArray("apps")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
                items.add(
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
