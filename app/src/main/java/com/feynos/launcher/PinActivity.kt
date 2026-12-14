package com.feynos.launcher

import android.app.Activity
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import java.io.File

/** Accepts "Add to home screen" shortcut requests from other apps (e.g. a browser). */
class PinActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Launcher.init(this)
        try {
            val la = getSystemService(LauncherApps::class.java)
            val req = la.getPinItemRequest(intent)
            val info = req?.shortcutInfo
            if (req != null && req.isValid && info != null) {
                val serial = AppRepo.serialFor(info.userHandle)
                val key = "${info.`package`}|${info.id}|$serial"
                la.getShortcutIconDrawable(info, resources.displayMetrics.densityDpi)?.let { d ->
                    val dir = File(filesDir, "shortcuts").apply { mkdirs() }
                    File(dir, "${key.hashCode()}.png").outputStream().use {
                        drawableToBitmap(d, 192).compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
                if (req.accept()) {
                    val label = (info.shortLabel ?: info.longLabel ?: "Shortcut").toString()
                    LayoutStore.place("shortcut", key, 1, 1, Ui.currentPage, label)
                    Toast.makeText(this, "Added \"$label\" to desktop", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't add shortcut", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
