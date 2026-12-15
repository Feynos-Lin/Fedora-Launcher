package com.feynos.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.math.BigDecimal
import java.math.MathContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// ---------------- Calculator (KRunner style) ----------------

object Calc {
    fun eval(input: String): Double? = try {
        val s = input.replace(" ", "").replace("×", "*").replace("÷", "/").replace(",", ".").lowercase()
        val v = Parser(s).parse()
        if (v.isNaN() || v.isInfinite()) null else v
    } catch (e: Exception) {
        null
    }

    fun looksLikeMath(q: String): Boolean {
        val s = q.trim().removePrefix("=")
        if (s.isEmpty() || !s.any { it.isDigit() } && !s.contains("pi")) return false
        return s.any { it in "+-*/^%()×÷" } || Regex("(sqrt|sin|cos|tan|ln|log|abs|exp)\\(").containsMatchIn(s) || q.startsWith("=")
    }

    fun format(v: Double): String =
        BigDecimal(v).round(MathContext(12)).stripTrailingZeros().toPlainString()

    private class Parser(val s: String) {
        var i = 0
        fun parse(): Double {
            val v = expr()
            if (i != s.length) throw IllegalArgumentException("trailing")
            return v
        }

        fun expr(): Double {
            var v = term()
            while (i < s.length) {
                when (s[i]) {
                    '+' -> { i++; v += term() }
                    '-' -> { i++; v -= term() }
                    else -> return v
                }
            }
            return v
        }

        fun term(): Double {
            var v = factor()
            while (i < s.length) {
                when (s[i]) {
                    '*' -> { i++; v *= factor() }
                    '/' -> { i++; v /= factor() }
                    '%' -> { i++; v %= factor() }
                    else -> return v
                }
            }
            return v
        }

        fun factor(): Double {
            val b = unary()
            if (i < s.length && s[i] == '^') {
                i++
                return b.pow(factor())
            }
            return b
        }

        fun unary(): Double {
            if (i < s.length && s[i] == '-') { i++; return -unary() }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            return primary()
        }

        fun primary(): Double {
            if (i >= s.length) throw IllegalArgumentException("end")
            val c = s[i]
            if (c == '(') {
                i++
                val v = expr()
                expect(')')
                return v
            }
            if (c.isDigit() || c == '.') {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                return s.substring(st, i).toDouble()
            }
            if (c.isLetter()) {
                val st = i
                while (i < s.length && s[i].isLetter()) i++
                when (val name = s.substring(st, i)) {
                    "pi" -> return Math.PI
                    "e" -> return Math.E
                    else -> {
                        expect('(')
                        val a = expr()
                        expect(')')
                        return when (name) {
                            "sqrt" -> sqrt(a)
                            "sin" -> sin(a)
                            "cos" -> cos(a)
                            "tan" -> tan(a)
                            "ln" -> ln(a)
                            "log" -> log10(a)
                            "abs" -> abs(a)
                            "exp" -> exp(a)
                            else -> throw IllegalArgumentException(name)
                        }
                    }
                }
            }
            throw IllegalArgumentException("bad char")
        }

        fun expect(c: Char) {
            if (i < s.length && s[i] == c) i++ else throw IllegalArgumentException("expected $c")
        }
    }
}

// ---------------- Updater (GitHub releases) ----------------

object Updater {
    private const val API = "https://api.github.com/repos/Feynos-Lin/Fedora-Launcher/releases/latest"

    data class Release(val version: String, val notes: String, val apkUrl: String, val page: String)

    val status = mutableStateOf("")
    val progress = mutableStateOf(-1f)
    val available = mutableStateOf<Release?>(null)

    private suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        try {
            val c = URL(API).openConnection() as HttpURLConnection
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            if (c.responseCode != 200) return@withContext null
            val o = JSONObject(c.inputStream.bufferedReader().readText())
            val tag = o.optString("tag_name").removePrefix("v")
            var url = ""
            val assets = o.optJSONArray("assets") ?: JSONArray()
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    url = a.optString("browser_download_url")
                    break
                }
            }
            Release(tag, o.optString("body"), url, o.optString("html_url"))
        } catch (e: Exception) {
            null
        }
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    suspend fun check(): Release? {
        status.value = "Checking for updates…"
        val r = fetchLatest()
        prefs.lastUpdateCheck = System.currentTimeMillis()
        if (r == null) {
            status.value = "Couldn't reach GitHub"
            return null
        }
        if (isNewer(r.version, BuildConfig.VERSION_NAME) && r.apkUrl.isNotEmpty()) {
            available.value = r
            status.value = "Version ${r.version} is available"
            return r
        }
        available.value = null
        status.value = "You're up to date (${BuildConfig.VERSION_NAME})"
        return null
    }

    suspend fun autoCheck() {
        if (System.currentTimeMillis() - prefs.lastUpdateCheck < 6 * 3600_000L) return
        check()?.let { Ui.dialog = DialogState.Update(it) }
    }

    suspend fun downloadAndInstall(ctx: Context, r: Release) {
        val file = withContext(Dispatchers.IO) {
            try {
                val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
                val f = File(dir, "update.apk")
                val c = URL(r.apkUrl).openConnection() as HttpURLConnection
                c.instanceFollowRedirects = true
                c.connectTimeout = 15_000
                c.readTimeout = 30_000
                val total = c.contentLengthLong
                var done = 0L
                progress.value = 0f
                c.inputStream.use { inp ->
                    f.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) progress.value = done.toFloat() / total
                        }
                    }
                }
                f
            } catch (e: Exception) {
                null
            }
        }
        progress.value = -1f
        if (file == null) {
            status.value = "Download failed"
            return
        }
        install(ctx, file)
    }

    fun install(ctx: Context, f: File) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            status.value = "Allow installs from Feynos Launcher, then tap Update again"
            SystemActions.start(
                ctx, Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
            )
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!SystemActions.start(ctx, i)) status.value = "Couldn't open the installer"
    }
}

// ---------------- Backup / restore ----------------

object Backup {
    fun export(ctx: Context, uri: Uri) {
        try {
            val p = JSONObject()
            prefs.sp.all.forEach { (k, v) ->
                val t = when (v) {
                    is Boolean -> "b"
                    is Int -> "i"
                    is Long -> "l"
                    is Float -> "f"
                    is String -> "s"
                    else -> null
                }
                if (t != null) p.put(k, JSONObject().put("t", t).put("v", v))
            }
            val o = JSONObject()
                .put("app", "Feynos Launcher")
                .put("version", BuildConfig.VERSION_NAME)
                .put("prefs", p)
                .put("layout", LayoutStore.jsonFor("folded") ?: org.json.JSONArray())
                .put("layoutUnfolded", LayoutStore.jsonFor("unfolded") ?: org.json.JSONArray())
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(o.toString(2).toByteArray()) }
            Toast.makeText(ctx, "Settings exported", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun import(ctx: Context, uri: Uri) {
        try {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return
            val o = JSONObject(text)
            val p = o.getJSONObject("prefs")
            val ed = prefs.sp.edit().clear()
            p.keys().forEach { k ->
                val e = p.getJSONObject(k)
                when (e.getString("t")) {
                    "b" -> ed.putBoolean(k, e.getBoolean("v"))
                    "i" -> ed.putInt(k, e.getInt("v"))
                    "l" -> ed.putLong(k, e.getLong("v"))
                    "f" -> ed.putFloat(k, e.getDouble("v").toFloat())
                    else -> ed.putString(k, e.getString("v"))
                }
            }
            ed.putBoolean("firstRun", false)
            ed.commit()
            File(ctx.filesDir, "layout.json").writeText(o.getJSONArray("layout").toString())
            val unf = File(ctx.filesDir, "layout_unfolded.json")
            val u = o.optJSONArray("layoutUnfolded")
            if (u != null && u.length() > 0) unf.writeText(u.toString()) else unf.delete()
            Toast.makeText(ctx, "Restored — restarting", Toast.LENGTH_SHORT).show()
            restart(ctx)
        } catch (e: Exception) {
            Toast.makeText(ctx, "Import failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    fun restart(ctx: Context) {
        val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        ctx.startActivity(i)
        Runtime.getRuntime().exit(0)
    }
}
