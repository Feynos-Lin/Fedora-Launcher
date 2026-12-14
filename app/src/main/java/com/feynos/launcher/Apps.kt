package com.feynos.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

data class AppInfo(
    val key: String,
    val label: String,
    val originalLabel: String,
    val pkg: String,
    val component: ComponentName,
    val user: UserHandle,
    val category: String,
    val icon: ImageBitmap,
    val installed: Long,
    val isWork: Boolean,
    val isSystem: Boolean,
)

object AppRepo {
    val apps = mutableStateOf<List<AppInfo>>(emptyList())
    @Volatile private var map: Map<String, AppInfo> = emptyMap()
    lateinit var launcherApps: LauncherApps
    private lateinit var ctx: Context
    private val scope = MainScope()
    private var job: Job? = null
    private val iconCache = HashMap<String, ImageBitmap>()
    private var started = false
    var onLoaded: (() -> Unit)? = null

    fun init(c: Context) {
        if (started) return
        started = true
        ctx = c.applicationContext
        launcherApps = ctx.getSystemService(LauncherApps::class.java)
        launcherApps.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = reload()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = reload()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = reload()
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload()
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload()
        }, Handler(Looper.getMainLooper()))
        reload()
    }

    fun reload(clearIcons: Boolean = false) {
        if (!started) return
        if (clearIcons) synchronized(iconCache) { iconCache.clear() }
        job?.cancel()
        job = scope.launch {
            delay(120)
            val list = withContext(Dispatchers.IO) { loadAll() }
            map = list.associateBy { it.key }
            apps.value = list
            onLoaded?.invoke()
        }
    }

    fun get(key: String): AppInfo? = map[key]
    fun byPackage(pkg: String): AppInfo? = apps.value.firstOrNull { it.pkg == pkg && !it.isWork }
    fun visible(): List<AppInfo> {
        val h = prefs.hidden
        return apps.value.filter { it.key !in h }
    }

    private fun loadAll(): List<AppInfo> {
        val um = ctx.getSystemService(UserManager::class.java)
        val me = Process.myUserHandle()
        val packName = prefs.iconPack
        val pack = IconPack.load(ctx, packName)
        val shape = prefs.iconShape
        val labels = prefs.customLabels
        val out = ArrayList<AppInfo>()
        for (user in um.userProfiles) {
            val list = try { launcherApps.getActivityList(null, user) } catch (e: Exception) { emptyList() }
            val serial = um.getSerialNumberForUser(user)
            val work = user != me
            for (a in list) {
                val cn = a.componentName
                val key = if (!work) cn.flattenToString() else "${cn.flattenToString()}#$serial"
                val orig = a.label?.toString() ?: cn.packageName
                val ai = a.applicationInfo
                val ckey = "$key|${ai.sourceDir}|$packName|$shape"
                val cached = synchronized(iconCache) { iconCache[ckey] }
                val icon = cached ?: run {
                    val bmp = try { makeIcon(a, pack, shape, work, user) } catch (e: Exception) {
                        Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
                    }
                    bmp.asImageBitmap().also { synchronized(iconCache) { iconCache[ckey] = it } }
                }
                out.add(
                    AppInfo(
                        key, labels[key] ?: orig, orig, cn.packageName, cn, user, category(ai),
                        icon, a.firstInstallTime, work, (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    )
                )
            }
        }
        out.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        return out
    }

    private fun makeIcon(a: LauncherActivityInfo, pack: IconPack?, shape: String, work: Boolean, user: UserHandle): Bitmap {
        val dens = ctx.resources.displayMetrics.densityDpi
        val packed = pack?.drawableFor(a.componentName, dens)
        val d: Drawable = packed ?: a.getIcon(dens)
        var bmp = renderIcon(d, 192, if (packed != null) "system" else shape)
        if (work) {
            val badged = ctx.packageManager.getUserBadgedIcon(BitmapDrawable(ctx.resources, bmp), user)
            bmp = drawableToBitmap(badged, 192)
        }
        return bmp
    }

    private val keywordCategories = listOf(
        listOf("browser", "chrome", "firefox", "brave", "mail", "gmail", "outlook", "telegram", "whatsapp", "discord", "messag", "reddit", "twitter", "vpn") to "Internet",
        listOf("camera", "gallery", "photo", "paint", "draw", "lens") to "Graphics",
        listOf("music", "spotify", "youtube", "video", "player", "podcast", "radio", "plex", "jellyfin", "navidrome", "netflix", "tv") to "Multimedia",
        listOf("termux", "github", "code", "dev", "terminal", "ssh", "adb") to "Development",
        listOf("docs", "sheets", "slides", "office", "word", "excel", "pdf", "notes", "keep", "calendar", "drive") to "Office",
        listOf("learn", "duolingo", "school", "classroom", "dictionary", "translate") to "Education",
        listOf("calculator", "clock", "files", "filemanager", "weather", "contacts", "dialer", "phone", "maps") to "Utilities",
    )

    fun category(ai: ApplicationInfo): String {
        val p = ai.packageName.lowercase()
        if (p == "com.android.settings" || p.endsWith(".settings")) return "Settings"
        when (ai.category) {
            ApplicationInfo.CATEGORY_GAME -> return "Games"
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return "Multimedia"
            ApplicationInfo.CATEGORY_IMAGE -> return "Graphics"
            ApplicationInfo.CATEGORY_SOCIAL, ApplicationInfo.CATEGORY_NEWS -> return "Internet"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return "Office"
            ApplicationInfo.CATEGORY_MAPS -> return "Utilities"
        }
        if ((ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return "Games"
        for ((words, cat) in keywordCategories) if (words.any { p.contains(it) }) return cat
        return if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "System" else "Utilities"
    }

    fun launch(c: Context, app: AppInfo) {
        try {
            launcherApps.startMainActivity(app.component, app.user, null, null)
            prefs.recordLaunch(app.key)
        } catch (e: Exception) {
            Toast.makeText(c, "Couldn't open ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchKey(c: Context, key: String) { get(key)?.let { launch(c, it) } }

    fun appInfo(c: Context, app: AppInfo) {
        try { launcherApps.startAppDetailsActivity(app.component, app.user, null, null) } catch (e: Exception) {
            Toast.makeText(c, "Couldn't open app info", Toast.LENGTH_SHORT).show()
        }
    }

    fun uninstall(c: Context, app: AppInfo) {
        try {
            c.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}"))
                    .putExtra(Intent.EXTRA_USER, app.user)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            Toast.makeText(c, "Couldn't uninstall", Toast.LENGTH_SHORT).show()
        }
    }

    fun shortcuts(app: AppInfo): List<ShortcutInfo> = try {
        if (!launcherApps.hasShortcutHostPermission()) emptyList() else {
            val q = LauncherApps.ShortcutQuery()
                .setPackage(app.pkg)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
                )
            (launcherApps.getShortcuts(q, app.user) ?: emptyList())
                .filter { it.activity == null || it.activity == app.component }
                .filter { !it.isPinned || it.isDeclaredInManifest || it.isDynamic }
                .sortedBy { it.rank }
                .take(6)
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun startShortcut(c: Context, s: ShortcutInfo) {
        try { launcherApps.startShortcut(s, null, null) } catch (e: Exception) {
            Toast.makeText(c, "Couldn't open shortcut", Toast.LENGTH_SHORT).show()
        }
    }

    fun startShortcut(c: Context, pkg: String, id: String, user: UserHandle) {
        try { launcherApps.startShortcut(pkg, id, null, null, user) } catch (e: Exception) {
            Toast.makeText(c, "Shortcut is no longer available", Toast.LENGTH_SHORT).show()
        }
    }

    fun shortcutIcon(s: ShortcutInfo): ImageBitmap? = try {
        launcherApps.getShortcutIconDrawable(s, ctx.resources.displayMetrics.densityDpi)
            ?.let { drawableToBitmap(it, 128).asImageBitmap() }
    } catch (e: Exception) {
        null
    }

    fun userForSerial(serial: Long): UserHandle? =
        ctx.getSystemService(UserManager::class.java).getUserForSerialNumber(serial)

    fun serialFor(user: UserHandle): Long = ctx.getSystemService(UserManager::class.java).getSerialNumberForUser(user)

    @Suppress("DEPRECATION")
    fun defaultKeys(c: Context): List<String> {
        val pm = c.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MARKET),
            Intent(Settings.ACTION_SETTINGS),
        )
        return intents.mapNotNull { i ->
            try { pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName } catch (e: Exception) { null }
        }.filter { it != "android" }.distinct().mapNotNull { byPackage(it)?.key }
    }
}

fun drawableToBitmap(d: Drawable, size: Int): Bitmap {
    if (d is BitmapDrawable && d.bitmap != null && d.bitmap.width == size) return d.bitmap
    val w = if (d.intrinsicWidth > 0) d.intrinsicWidth else size
    val h = if (d.intrinsicHeight > 0) d.intrinsicHeight else size
    val scale = size.toFloat() / maxOf(w, h)
    val bw = (w * scale).toInt().coerceAtLeast(1)
    val bh = (h * scale).toInt().coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    d.setBounds(0, 0, bw, bh)
    d.draw(c)
    return bmp
}

fun shapePath(shape: String, size: Int): Path {
    val s = size.toFloat()
    val p = Path()
    when (shape) {
        "circle" -> p.addOval(RectF(0f, 0f, s, s), Path.Direction.CW)
        "square" -> p.addRoundRect(RectF(0f, 0f, s, s), s * 0.08f, s * 0.08f, Path.Direction.CW)
        "rounded" -> p.addRoundRect(RectF(0f, 0f, s, s), s * 0.24f, s * 0.24f, Path.Direction.CW)
        else -> { // squircle (superellipse n=4)
            val r = s / 2f
            val steps = 96
            for (i in 0..steps) {
                val t = 2.0 * Math.PI * i / steps
                val c = cos(t)
                val sn = sin(t)
                val x = r + r * sign(c) * abs(c).pow(0.5)
                val y = r + r * sign(sn) * abs(sn).pow(0.5)
                if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
            }
            p.close()
        }
    }
    return p
}

fun renderIcon(d: Drawable, size: Int, shape: String): Bitmap {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    if (shape != "system" && d is AdaptiveIconDrawable) {
        c.clipPath(shapePath(shape, size))
        val inset = size / 4
        d.background?.let { it.setBounds(-inset, -inset, size + inset, size + inset); it.draw(c) }
        d.foreground?.let { it.setBounds(-inset, -inset, size + inset, size + inset); it.draw(c) }
    } else {
        d.setBounds(0, 0, size, size)
        d.draw(c)
    }
    return bmp
}

class IconPack(private val pkg: String, private val res: Resources, private val map: Map<String, String>) {
    fun drawableFor(cn: ComponentName, dens: Int): Drawable? {
        val name = map[cn.flattenToString()] ?: map[cn.packageName] ?: return null
        @Suppress("DiscouragedApi")
        val id = res.getIdentifier(name, "drawable", pkg)
        if (id == 0) return null
        return try { res.getDrawableForDensity(id, dens, null) } catch (e: Exception) { null }
    }

    companion object {
        @Suppress("DEPRECATION")
        fun installed(c: Context): List<Pair<String, String>> {
            val pm = c.packageManager
            val found = LinkedHashMap<String, String>()
            for (action in listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme")) {
                try {
                    pm.queryIntentActivities(Intent(action), 0).forEach { ri ->
                        val p = ri.activityInfo.packageName
                        if (p !in found) found[p] = ri.loadLabel(pm).toString()
                    }
                } catch (_: Exception) {}
            }
            return found.map { it.key to it.value }.sortedBy { it.second.lowercase() }
        }

        @Suppress("DiscouragedApi")
        fun load(c: Context, pkg: String): IconPack? {
            if (pkg.isEmpty()) return null
            return try {
                val res = c.packageManager.getResourcesForApplication(pkg)
                val xmlId = res.getIdentifier("appfilter", "xml", pkg)
                val parser: XmlPullParser = if (xmlId != 0) res.getXml(xmlId) else {
                    XmlPullParserFactory.newInstance().newPullParser().also { it.setInput(res.assets.open("appfilter.xml"), "utf-8") }
                }
                val m = HashMap<String, String>()
                var ev = parser.eventType
                while (ev != XmlPullParser.END_DOCUMENT) {
                    if (ev == XmlPullParser.START_TAG && parser.name == "item") {
                        val comp = parser.getAttributeValue(null, "component")
                        val dr = parser.getAttributeValue(null, "drawable")
                        if (comp != null && dr != null && comp.startsWith("ComponentInfo{")) {
                            val cn = ComponentName.unflattenFromString(comp.removePrefix("ComponentInfo{").removeSuffix("}"))
                            if (cn != null) {
                                m[cn.flattenToString()] = dr
                                if (!m.containsKey(cn.packageName)) m[cn.packageName] = dr
                            }
                        }
                    }
                    ev = parser.next()
                }
                IconPack(pkg, res, m)
            } catch (e: Exception) {
                null
            }
        }
    }
}
