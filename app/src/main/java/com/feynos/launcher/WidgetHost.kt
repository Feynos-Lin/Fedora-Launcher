package com.feynos.launcher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import kotlin.math.abs

class LauncherWidgetHost(ctx: Context, id: Int) : AppWidgetHost(ctx, id) {
    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        LauncherWidgetView(context)
}

/** Host view that reports a long-press even when the widget's own views take the touches. */
class LauncherWidgetView(ctx: Context) : AppWidgetHostView(ctx) {
    var onLongPress: (() -> Unit)? = null
    private var longPressed = false
    private var downX = 0f
    private var downY = 0f
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val longPressRunnable = Runnable {
        longPressed = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        onLongPress?.invoke()
    }

    private fun track(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longPressed = false
                downX = ev.x
                downY = ev.y
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE ->
                if (abs(ev.x - downX) > slop || abs(ev.y - downY) > slop) removeCallbacks(longPressRunnable)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(longPressRunnable)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return longPressed
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        super.onTouchEvent(ev)
        return true
    }
}

object WidgetHost {
    lateinit var host: LauncherWidgetHost
    lateinit var manager: AppWidgetManager
    private val views = HashMap<Int, LauncherWidgetView>()
    private var ready = false

    fun init(ctx: Context) {
        if (ready) return
        ready = true
        manager = AppWidgetManager.getInstance(ctx)
        host = LauncherWidgetHost(ctx.applicationContext, 0x4b44)
    }

    fun startListening() = try { host.startListening() } catch (_: Exception) {}
    fun stopListening() = try { host.stopListening() } catch (_: Exception) {}

    fun info(id: Int): AppWidgetProviderInfo? = try { manager.getAppWidgetInfo(id) } catch (e: Exception) { null }

    fun view(ctx: Context, id: Int): LauncherWidgetView? {
        views[id]?.let { v ->
            (v.parent as? ViewGroup)?.removeView(v)
            return v
        }
        val info = info(id) ?: return null
        val v = host.createView(ctx.applicationContext, id, info) as LauncherWidgetView
        views[id] = v
        return v
    }

    fun updateSize(id: Int, wDp: Float, hDp: Float) {
        val v = views[id] ?: return
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                v.updateAppWidgetSize(Bundle(), listOf(SizeF(wDp, hDp)))
            } else {
                @Suppress("DEPRECATION")
                v.updateAppWidgetSize(null, wDp.toInt(), hDp.toInt(), wDp.toInt(), hDp.toInt())
            }
        } catch (_: Exception) {}
    }

    fun delete(id: Int) {
        views.remove(id)
        try { host.deleteAppWidgetId(id) } catch (_: Exception) {}
    }

    fun providers(): List<AppWidgetProviderInfo> = try { manager.installedProviders } catch (e: Exception) { emptyList() }
}
