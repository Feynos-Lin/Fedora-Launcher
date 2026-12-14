package com.feynos.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.feynos.launcher.ui.LauncherRoot
import kotlinx.coroutines.launch
import kotlin.math.ceil

class MainActivity : ComponentActivity() {
    companion object {
        const val REQ_BIND = 11
        const val REQ_CONFIG = 12
        const val REQ_RECONFIG = 13
        var current: MainActivity? = null
    }

    private data class PendingWidget(val id: Int, val info: AppWidgetProviderInfo, val page: Int)

    private var pending: PendingWidget? = null

    val exportBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { Backup.export(this, it) }
    }
    val importBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { Backup.import(this, it) }
    }
    val pickWallpaper = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            prefs.wallpaperUri = uri.toString()
            prefs.wallpaperMode = "image"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        current = this
        Launcher.init(this)
        setContent { LauncherRoot() }
        if (prefs.autoUpdate) lifecycleScope.launch { Updater.autoCheck() }
    }

    override fun onStart() {
        super.onStart()
        WidgetHost.startListening()
    }

    override fun onStop() {
        super.onStop()
        WidgetHost.stopListening()
    }

    override fun onResume() {
        super.onResume()
        current = this
        Ui.resumeTick++
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) {
            when {
                Ui.dialog != null -> Ui.dialog = null
                Ui.overlay != Overlay.None -> Ui.close()
                Ui.editMode -> Ui.editMode = false
                else -> Ui.pageRequest = 0
            }
        }
    }

    // ---------------- App widgets ----------------

    fun addAppWidget(info: AppWidgetProviderInfo, page: Int = Ui.currentPage) {
        val id = WidgetHost.host.allocateAppWidgetId()
        pending = PendingWidget(id, info, page)
        val ok = try {
            WidgetHost.manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)
        } catch (e: Exception) {
            false
        }
        if (ok) {
            configureOrPlace()
        } else {
            val i = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            @Suppress("DEPRECATION")
            startActivityForResult(i, REQ_BIND)
        }
    }

    private fun configureOrPlace() {
        val p = pending ?: return
        val optional = Build.VERSION.SDK_INT >= 28 &&
            (p.info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
        if (p.info.configure != null && !optional) {
            try {
                WidgetHost.host.startAppWidgetConfigureActivityForResult(this, p.id, 0, REQ_CONFIG, null)
                return
            } catch (_: Exception) {
            }
        }
        place()
    }

    private fun place() {
        val p = pending ?: return
        pending = null
        val d = resources.displayMetrics.density
        val wDp = p.info.minWidth / d
        val hDp = p.info.minHeight / d
        val w = ceil(wDp / Ui.cellWDp).toInt().coerceIn(1, Ui.cols)
        val h = ceil(hDp / Ui.cellHDp).toInt().coerceIn(1, Ui.rows)
        if (!LayoutStore.place("appwidget", p.id.toString(), w, h, p.page)) {
            WidgetHost.delete(p.id)
            Toast.makeText(this, "No room for that widget", Toast.LENGTH_SHORT).show()
        }
    }

    fun reconfigureWidget(id: Int) {
        try {
            WidgetHost.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQ_RECONFIG, null)
        } catch (e: Exception) {
            Toast.makeText(this, "This widget has no settings", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_BIND -> if (resultCode == Activity.RESULT_OK) configureOrPlace() else cancelPending()
            REQ_CONFIG -> if (resultCode == Activity.RESULT_OK) place() else cancelPending()
            99 -> Ui.resumeTick++
        }
    }

    private fun cancelPending() {
        pending?.let { WidgetHost.delete(it.id) }
        pending = null
    }
}
