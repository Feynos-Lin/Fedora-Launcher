package com.feynos.launcher

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat

// ---------------- Notifications ----------------

data class NotifEntry(
    val key: String,
    val pkg: String,
    val title: String,
    val text: String,
    val time: Long,
    val clearable: Boolean,
    val intent: PendingIntent?,
    val autoCancel: Boolean,
)

object NotifState {
    val entries = mutableStateOf<List<NotifEntry>>(emptyList())
    val counts = mutableStateOf<Map<String, Int>>(emptyMap())
    val connected = mutableStateOf(false)
    var service: NotifService? = null

    fun dismiss(e: NotifEntry) {
        try { service?.cancelNotification(e.key) } catch (_: Exception) {}
    }

    fun clearAll() {
        try { service?.cancelAllNotifications() } catch (_: Exception) {}
    }

    fun open(ctx: Context, e: NotifEntry) {
        val pi = e.intent
        if (pi == null) {
            AppRepo.byPackage(e.pkg)?.let { AppRepo.launch(ctx, it) }
            return
        }
        try {
            val opts = if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            } else null
            pi.send(ctx, 0, null, null, null, null, opts)
            if (e.autoCancel) dismiss(e)
        } catch (ex: Exception) {
            AppRepo.byPackage(e.pkg)?.let { AppRepo.launch(ctx, it) }
        }
    }
}

class NotifService : NotificationListenerService() {
    override fun onListenerConnected() {
        NotifState.service = this
        NotifState.connected.value = true
        refresh()
        MediaState.start(this)
    }

    override fun onListenerDisconnected() {
        NotifState.connected.value = false
        NotifState.service = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val list = try { activeNotifications?.toList() ?: emptyList() } catch (e: Exception) { emptyList() }
        val entries = list
            .filter { (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
            .filter { it.notification.category != Notification.CATEGORY_TRANSPORT }
            .map { sbn ->
                val ex = sbn.notification.extras
                NotifEntry(
                    key = sbn.key,
                    pkg = sbn.packageName,
                    title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "",
                    text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: "",
                    time = sbn.postTime,
                    clearable = sbn.isClearable,
                    intent = sbn.notification.contentIntent,
                    autoCancel = (sbn.notification.flags and Notification.FLAG_AUTO_CANCEL) != 0,
                )
            }
            .sortedByDescending { it.time }
        NotifState.entries.value = entries
        NotifState.counts.value = entries.filter { it.clearable }.groupingBy { it.pkg }.eachCount()
    }
}

// ---------------- Media ----------------

data class MediaInfo(
    val title: String,
    val artist: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val pkg: String,
)

object MediaState {
    val info = mutableStateOf<MediaInfo?>(null)
    private var controller: MediaController? = null
    private var started = false

    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = update()
        override fun onPlaybackStateChanged(state: PlaybackState?) = update()
        override fun onSessionDestroyed() {
            controller = null
            info.value = null
        }
    }

    fun start(ctx: Context) {
        if (started) return
        try {
            val m = ctx.getSystemService(MediaSessionManager::class.java)
            val cn = ComponentName(ctx, NotifService::class.java)
            m.addOnActiveSessionsChangedListener({ list -> pick(list) }, cn, Handler(Looper.getMainLooper()))
            pick(m.getActiveSessions(cn))
            started = true
        } catch (_: Exception) {
        }
    }

    private fun pick(list: List<MediaController>?) {
        val c = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list?.firstOrNull()
        if (c?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(cb)
            controller = c
            c?.registerCallback(cb, Handler(Looper.getMainLooper()))
        }
        update()
    }

    private fun update() {
        val c = controller
        val md = c?.metadata
        if (c == null || md == null) {
            info.value = null
            return
        }
        val art: Bitmap? = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART)
        info.value = MediaInfo(
            title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            art = art?.asImageBitmap(),
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
            pkg = c.packageName,
        )
    }

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
    fun openApp(ctx: Context) {
        val c = controller ?: return
        try { c.sessionActivity?.send() } catch (_: Exception) {
            AppRepo.byPackage(c.packageName)?.let { AppRepo.launch(ctx, it) }
        }
    }
}

// ---------------- Accessibility (lock / power) ----------------

class LockService : AccessibilityService() {
    companion object {
        var instance: LockService? = null
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}

// ---------------- Torch ----------------

object TorchState {
    val on = mutableStateOf(false)
    private var cameraId: String? = null
    private var cm: CameraManager? = null

    fun init(ctx: Context) {
        try {
            val m = ctx.getSystemService(CameraManager::class.java)
            cm = m
            cameraId = m.cameraIdList.firstOrNull {
                m.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            m.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(id: String, enabled: Boolean) {
                    if (id == cameraId) on.value = enabled
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {}
    }

    val available get() = cameraId != null

    fun toggle(ctx: Context) {
        val id = cameraId ?: return
        try { cm?.setTorchMode(id, !on.value) } catch (e: Exception) {
            Toast.makeText(ctx, "Flashlight unavailable", Toast.LENGTH_SHORT).show()
        }
    }
}

// ---------------- System actions ----------------

object SystemActions {
    private fun toast(ctx: Context, s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

    fun start(ctx: Context, intent: Intent): Boolean = try {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }

    fun lockServiceEnabled() = LockService.instance != null

    private fun global(ctx: Context, action: Int, what: String): Boolean {
        val s = LockService.instance
        if (s != null && s.performGlobalAction(action)) return true
        toast(ctx, "Enable \"Feynos Launcher\" in Accessibility to $what")
        start(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        return false
    }

    fun lock(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 28) global(ctx, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN, "lock the screen")
        else toast(ctx, "Locking needs Android 9+")
    }

    fun powerMenu(ctx: Context) { global(ctx, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG, "open the power menu") }
    fun recents(ctx: Context) { global(ctx, AccessibilityService.GLOBAL_ACTION_RECENTS, "show recent apps") }
    fun screenshot(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 28) global(ctx, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT, "take screenshots")
    }

    @SuppressLint("WrongConstant", "PrivateApi")
    private fun statusBar(ctx: Context, method: String): Boolean = try {
        val sbm = ctx.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod(method).invoke(sbm)
        true
    } catch (e: Exception) {
        false
    }

    fun notifications(ctx: Context) {
        if (!statusBar(ctx, "expandNotificationsPanel")) {
            LockService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
        }
    }

    fun quickSettings(ctx: Context) {
        if (!statusBar(ctx, "expandSettingsPanel")) {
            LockService.instance?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
        }
    }

    fun volume(ctx: Context) {
        val am = ctx.getSystemService(AudioManager::class.java)
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
    }

    fun panel(ctx: Context, action: String, fallback: String) {
        if (Build.VERSION.SDK_INT >= 29 && start(ctx, Intent(action))) return
        start(ctx, Intent(fallback))
    }

    fun wifi(ctx: Context) = panel(ctx, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
    fun internet(ctx: Context) = panel(ctx, Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_WIRELESS_SETTINGS)
    fun volumePanel(ctx: Context) = panel(ctx, Settings.Panel.ACTION_VOLUME, Settings.ACTION_SOUND_SETTINGS)
    fun bluetooth(ctx: Context) { start(ctx, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    fun display(ctx: Context) { start(ctx, Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
    fun battery(ctx: Context) {
        if (!start(ctx, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))) start(ctx, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
    }
    fun systemSettings(ctx: Context) { start(ctx, Intent(Settings.ACTION_SETTINGS)) }
    fun setWallpaper(ctx: Context) {
        start(ctx, Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Set system wallpaper"))
    }

    fun openUrl(ctx: Context, url: String) {
        val u = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        if (!start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(u)))) toast(ctx, "No browser found")
    }

    fun webSearch(ctx: Context, q: String) {
        openUrl(ctx, prefs.searchEngine.replace("%s", Uri.encode(q)))
    }

    fun copy(ctx: Context, text: String) {
        val cm = ctx.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("result", text))
        if (Build.VERSION.SDK_INT < 33) toast(ctx, "Copied $text")
    }

    fun notificationAccess(ctx: Context) =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun requestNotificationAccess(ctx: Context) {
        start(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun isDefaultLauncher(ctx: Context): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        val ri = ctx.packageManager.resolveActivity(i, 0)
        return ri?.activityInfo?.packageName == ctx.packageName
    }

    fun requestDefaultLauncher(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = ctx.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                val act = MainActivity.current
                if (act != null) {
                    @Suppress("DEPRECATION")
                    act.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 99)
                    return
                }
            }
        }
        start(ctx, Intent(Settings.ACTION_HOME_SETTINGS))
    }
}
