package com.feynos.launcher

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri

/**
 * Best-effort import of the Samsung One UI Home layout (and other Launcher3-style launchers).
 * Works only if the launcher lets other apps read its layout provider; many builds block it.
 */
object OneUiImport {
    data class Row(
        val id: Long, val title: String, val intent: String?, val container: Long, val screen: Long,
        val x: Int, val y: Int, val spanX: Int, val spanY: Int, val type: Int, val rank: Int,
    )

    data class Scan(val source: String?, val rows: List<Row>, val log: List<String>)

    data class Result(val apps: Int, val folders: Int, val dock: Int, val widgets: Int, val missing: Int, val pages: Int)

    private const val CONTAINER_DESKTOP = -100L
    private const val CONTAINER_HOTSEAT = -101L
    private const val TYPE_APP = 0
    private const val TYPE_SHORTCUT = 1
    private const val TYPE_FOLDER = 2
    private const val TYPE_DEEP_SHORTCUT = 6

    private val authorities = listOf(
        "com.sec.android.app.launcher.settings" to "One UI Home",
        "com.sec.android.app.twlauncher.settings" to "TouchWiz",
        "com.android.launcher3.settings" to "Launcher3",
        "com.google.android.apps.nexuslauncher.settings" to "Pixel Launcher",
    )
    private val tables = listOf("favorites", "favorites_homeOnly", "favorites_standard", "favorites_front", "favorites_main")

    fun scan(ctx: Context): Scan {
        val log = ArrayList<String>()
        val pm = ctx.packageManager
        val found = ArrayList<Triple<String, String, List<Row>>>()
        for ((auth, name) in authorities) {
            val info = try { pm.resolveContentProvider(auth, 0) } catch (e: Exception) { null }
            if (info == null) {
                if (auth.contains("sec.android.app.launcher")) log.add("$name: layout provider not found")
                continue
            }
            log.add("$name: provider found (read permission: ${info.readPermission ?: "none"})")
            for (t in tables) {
                val uri = Uri.parse("content://$auth/$t")
                try {
                    val rows = ctx.contentResolver.query(uri, null, null, null, null)?.use { read(it) }
                    if (rows == null) {
                        log.add("  $t: no data")
                    } else {
                        log.add("  $t: ${rows.size} items")
                        if (rows.isNotEmpty()) found.add(Triple(name, t, rows))
                    }
                } catch (e: SecurityException) {
                    log.add("  $t: blocked by ${name} (${e.message?.take(80) ?: "permission denied"})")
                } catch (e: Exception) {
                    log.add("  $t: ${e.javaClass.simpleName}")
                }
            }
            if (found.isNotEmpty()) break
        }
        if (log.isEmpty()) log.add("No supported launcher layout found on this phone")
        val best = found.firstOrNull { it.second == "favorites" } ?: found.maxByOrNull { it.third.size }
        return Scan(best?.let { "${it.first} (${it.second})" }, best?.third ?: emptyList(), log)
    }

    private fun read(c: Cursor): List<Row> {
        fun idx(n: String) = c.getColumnIndex(n)
        val iId = idx("_id"); val iTitle = idx("title"); val iIntent = idx("intent"); val iCont = idx("container")
        val iScreen = idx("screen"); val iX = idx("cellX"); val iY = idx("cellY"); val iSX = idx("spanX"); val iSY = idx("spanY")
        val iType = idx("itemType"); val iRank = idx("rank")
        fun long(i: Int) = if (i >= 0 && !c.isNull(i)) c.getLong(i) else 0L
        fun int(i: Int, d: Int = 0) = if (i >= 0 && !c.isNull(i)) c.getInt(i) else d
        fun str(i: Int) = if (i >= 0 && !c.isNull(i)) c.getString(i) else null
        val out = ArrayList<Row>()
        while (c.moveToNext()) {
            out.add(
                Row(
                    long(iId), str(iTitle) ?: "", str(iIntent), long(iCont), long(iScreen),
                    int(iX), int(iY), int(iSX, 1), int(iSY, 1), int(iType), int(iRank),
                )
            )
        }
        return out
    }

    private fun resolve(intent: String?): String? {
        if (intent.isNullOrEmpty()) return null
        return try {
            val i = Intent.parseUri(intent, 0)
            val cn = i.component
            when {
                cn != null -> AppRepo.get(cn.flattenToString())?.key ?: AppRepo.byPackage(cn.packageName)?.key
                i.`package` != null -> AppRepo.byPackage(i.`package`!!)?.key
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Replaces desktop icons, folders and panel pins with the imported layout. Widgets already on the desktop are kept. */
    fun apply(rows: List<Row>): Result {
        val cols = Ui.cols
        val gridRows = Ui.rows
        val desktop = rows.filter { it.container == CONTAINER_DESKTOP }
        val screens = desktop.map { it.screen }.distinct().sorted()
        val pageOf = screens.withIndex().associate { it.value to it.index }

        LayoutStore.items.filter { it.type == "app" || it.type == "folder" || it.type == "shortcut" }
            .map { it.id }.forEach { LayoutStore.remove(it) }
        if (screens.size > prefs.desktopCount) prefs.desktopCount = screens.size.coerceAtMost(12)

        var apps = 0
        var folders = 0
        var widgets = 0
        var missing = 0

        fun put(page: Int, r: Row, type: String, key: String, label: String = "", list: List<String> = emptyList()) {
            val x = r.x.coerceIn(0, cols - 1)
            val y = r.y.coerceIn(0, gridRows - 1)
            if (page < prefs.desktopCount && LayoutStore.fits(page, x, y, 1, 1, cols, gridRows)) {
                LayoutStore.add(DesktopItem(LayoutStore.newId(), page, x, y, 1, 1, type, key, label, list))
            } else {
                LayoutStore.place(type, key, 1, 1, page.coerceAtMost(prefs.desktopCount - 1), label, list)
            }
        }

        fun folderApps(folderId: Long) = rows.filter { it.container == folderId }
            .sortedWith(compareBy({ it.rank }, { it.y }, { it.x }))
            .mapNotNull { resolve(it.intent) ?: run { missing++; null } }
            .distinct()

        for (r in desktop.sortedWith(compareBy({ pageOf[it.screen] ?: 0 }, { it.y }, { it.x }))) {
            val page = pageOf[r.screen] ?: 0
            when (r.type) {
                TYPE_APP, TYPE_SHORTCUT, TYPE_DEEP_SHORTCUT -> {
                    val key = resolve(r.intent)
                    if (key != null) { put(page, r, "app", key); apps++ } else missing++
                }
                TYPE_FOLDER -> {
                    val list = folderApps(r.id)
                    when {
                        list.size >= 2 -> { put(page, r, "folder", "", r.title.ifEmpty { "Folder" }, list); folders++ }
                        list.size == 1 -> { put(page, r, "app", list[0]); apps++ }
                    }
                }
                else -> widgets++
            }
        }

        val dock = rows.filter { it.container == CONTAINER_HOTSEAT }
            .sortedWith(compareBy({ it.screen }, { it.x }, { it.y }))
            .flatMap { r -> if (r.type == TYPE_FOLDER) folderApps(r.id) else listOfNotNull(resolve(r.intent)) }
            .distinct()
        if (dock.isNotEmpty()) prefs.pinned = dock

        LayoutStore.save()
        return Result(apps, folders, dock.size, widgets, missing, screens.size)
    }
}
