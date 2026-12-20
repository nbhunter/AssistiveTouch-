package com.assistivetouch.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.assistivetouch.app.MainActivity
import com.assistivetouch.app.R
import com.assistivetouch.app.SettingsStore
import com.assistivetouch.app.actions.ActionExecutor
import com.assistivetouch.app.actions.ActionItem
import com.assistivetouch.app.actions.MenuEntry
import com.assistivetouch.app.overlay.AssistiveTouchRoot
import com.assistivetouch.app.overlay.DynamicIslandView
import com.assistivetouch.app.util.KeepAlive
import com.assistivetouch.app.util.ScheduleManager
import com.assistivetouch.app.util.Ui

/**
 * Foreground service that owns the floating Liquid Glass button window.
 *
 * Behaviour:
 *  - collapsed → small blurred window around the orb (passes taps through),
 *  - expanded   → fullscreen window so outside taps close the menu,
 *  - START_STICKY + keep-alive alarm + boot receiver keep it running forever.
 */
class AssistiveTouchService : android.app.Service() {

    companion object {
        const val CHANNEL_ID = "assistive_touch_service"
        private const val NOTIFICATION_ID = 4210

        /** Notification action: turn the button off from the shade. */
        const val ACTION_HIDE = "com.assistivetouch.app.action.HIDE"

        @Volatile
        var instance: AssistiveTouchService? = null
            private set

        /** Start (or refresh) the overlay service. Safe to call repeatedly. */
        fun start(context: Context) {
            val intent = Intent(context, AssistiveTouchService::class.java)
            try {
                androidx.core.content.ContextCompat.startForegroundService(context, intent)
            } catch (_: Throwable) {
                // FGS start can be restricted right after boot on some OEMs;
                // fall back to a plain start and let START_STICKY recover.
                try {
                    context.startService(intent)
                } catch (_: Throwable) {
                    // give up quietly — the next alarm/lock-unlock retries
                }
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, AssistiveTouchService::class.java))
            } catch (_: Throwable) {
                // ignore
            }
        }

        /** Re-read preferences into the live overlay (button size, menu, …). */
        fun refresh(context: Context) {
            if (instance != null) start(context)
        }
    }

    private lateinit var store: SettingsStore
    private var windowManager: WindowManager? = null
    private var root: AssistiveTouchRoot? = null
    private var params: WindowManager.LayoutParams? = null
    private var island: DynamicIslandView? = null
    private var islandParams: WindowManager.LayoutParams? = null
    private var screen = Point()
    private var padPx = 0
    private var buttonPx = 0

    /** Last foreground package seen by the accessibility service. */
    @Volatile
    private var lastForegroundApp: String? = null

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * Self-heal: aggressive OEMs sometimes drop the overlay window while the
     * service survives — re-add it the moment the screen turns on or unlocks.
     * Also the instant spot where schedule / landscape / per-app rules apply,
     * because "screen on" is when users actually pick the phone up.
     */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            try {
                if (!Settings.canDrawOverlays(this@AssistiveTouchService)) return
                if (!overlayAllowed()) {
                    removeOverlay()
                } else if (root == null) {
                    addOverlay()
                } else {
                    refreshOverlay()
                }
            } catch (_: Throwable) {
                // never crash over a self-heal attempt
            }
        }
    }

    /**
     * All visibility rules in one place: master schedule + landscape policy +
     * per-app hide list (fed by the accessibility service).
     */
    private fun overlayAllowed(): Boolean {
        if (ScheduleManager.suppressed(store)) return false
        if (store.hideLandscape &&
            resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        ) {
            return false
        }
        val hidden = store.hiddenApps()
        val fg = lastForegroundApp
        if (fg != null && hidden.contains(fg)) return false
        return true
    }

    /** Called by [AssistiveAccessibilityService] on window state changes. */
    fun onForegroundApp(packageName: String?) {
        if (packageName.isNullOrEmpty() || packageName == lastForegroundApp) return
        lastForegroundApp = packageName
        // WindowManager must be touched on the thread that owns the window.
        mainHandler.post {
            try {
                if (!Settings.canDrawOverlays(this)) return@post
                if (!overlayAllowed()) {
                    removeOverlay()
                } else if (root == null) {
                    addOverlay()
                }
            } catch (_: Throwable) {
                // ignore
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = SettingsStore(this)
        windowManager = getSystemService(WindowManager::class.java)
        padPx = Ui.dp(this, AssistiveTouchRoot.WINDOW_PAD_DP)
        buttonPx = Ui.dp(this, store.buttonSizeDp)

        createNotificationChannel()
        startAsForeground()
        addOverlay()
        KeepAlive.schedule(this)
        ScheduleManager.scheduleNext(this)

        try {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        } catch (_: Throwable) {
            // Receiver is a bonus; the alarm keep-alive still covers us.
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            store.enabled = false
            KeepAlive.cancel(this)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground()
        if (root == null) {
            addOverlay()
        } else {
            refreshOverlay()
        }
        return START_STICKY
    }

    /** Run a menu entry: a system action or an app shortcut. */
    private fun executeMenuEntry(entry: MenuEntry) {
        ActionItem.fromId(entry.id)?.let { item ->
            val ok = ActionExecutor.execute(this, item)
            if (ok && entry.iconRes > 0) {
                island?.showFeedback(entry.iconRes, entry.label)
            }
            return
        }
        val pkg = entry.packageName ?: return
        try {
            val launch = packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
            } else {
                Ui.toast(this, R.string.toast_app_launch_failed)
            }
        } catch (_: Throwable) {
            Ui.toast(this, R.string.toast_app_launch_failed)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // User swiped the app away — the button must survive that too.
        KeepAlive.schedule(this)
        super.onTaskRemoved(rootIntent)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)

        // Apply landscape policy first — it may remove or restore the overlay.
        if (!overlayAllowed()) {
            removeOverlay()
            return
        }
        if (root == null) {
            addOverlay()
            return
        }

        val r = root ?: return
        screen = currentScreenSize()
        r.screenW = screen.x
        r.screenH = screen.y
        if (!r.expandedConfig) {
            updateWindow(collapsedParams(pointOf(r)))
        }
        island?.refresh()
        updateIslandLayout()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Throwable) {
            // already unregistered
        }
        removeOverlay()
        KeepAlive.schedule(this) // if the user still wants it, an alarm revives it
        super.onDestroy()
    }

    // ------------------------------------------------------------- window

    private fun addOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        if (!overlayAllowed()) return // schedule / landscape / per-app says no
        screen = currentScreenSize()
        buttonPx = Ui.dp(this, store.buttonSizeDp)
        val initial = computeInitialButton()

        params = collapsedParams(initial)
        val overlay = AssistiveTouchRoot(this, store)

        overlay.onExpandStart = { switchWindow(true) }
        overlay.onCollapseEnd = { switchWindow(false) }
        overlay.onButtonMoved = { moveWindowToButton() }
        overlay.onActionSelected = { entry -> executeMenuEntry(entry) }
        overlay.onEmptyMenu = { openMainActivity() }

        try {
            overlay.screenW = screen.x
            overlay.screenH = screen.y
            windowManager?.addView(overlay, params)
        } catch (_: Throwable) {
            root = null
            stopSelf()
            return
        }

        root = overlay
        overlay.initPosition(initial.x.toFloat(), initial.y.toFloat())
        addIsland()
    }

    private fun removeOverlay() {
        removeIsland()
        val overlay = root ?: return
        root = null
        try {
            windowManager?.removeViewImmediate(overlay)
        } catch (_: Throwable) {
            // already gone
        }
    }

    // ------------------------------------------------------------- island

    /** iPhone-style Dynamic Island pill (own window, sized to its state). */
    private fun addIsland() {
        if (!store.islandEnabled || island != null) return
        try {
            val view = DynamicIslandView(
                context = this,
                store = store,
                onWindowChanged = { updateIslandLayout() },
                onQuickAction = { item ->
                    executeMenuEntry(
                        MenuEntry(
                            id = item.id,
                            label = getString(item.label),
                            iconRes = item.icon,
                        ),
                    )
                },
            )
            view.refresh()
            val p = buildIslandParams()
            windowManager?.addView(view, p)
            island = view
            islandParams = p
        } catch (_: Throwable) {
            // Overlay permission flake — the orb keeps working; island retries
            // on the next refresh.
            island = null
        }
    }

    private fun removeIsland() {
        val view = island ?: return
        island = null
        islandParams = null
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Throwable) {
            // already gone
        }
    }

    /** Re-measure the island and resize its window to the current state. */
    private fun updateIslandLayout() {
        val view = island ?: return
        val p = islandParams ?: return
        try {
            val spec = android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
            view.measure(spec, spec)
            if (p.width != view.measuredWidth || p.height != view.measuredHeight) {
                p.width = view.measuredWidth
                p.height = view.measuredHeight
                windowManager?.updateViewLayout(view, p)
            }
        } catch (_: Throwable) {
            // window went away — next refresh re-adds it
        }
    }

    private fun buildIslandParams(): WindowManager.LayoutParams {
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        )
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.y = Ui.dp(this, 4f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                p.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            } catch (_: Throwable) {
                // older layout path — pill sits just below the cutout
            }
        }
        return p
    }

    private fun refreshOverlay() {
        if (!overlayAllowed()) {
            removeOverlay()
            return
        }
        if (root == null) {
            addOverlay()
            return
        }
        val overlay = root ?: return
        buttonPx = Ui.dp(this, store.buttonSizeDp)
        overlay.applyConfig()
        if (!overlay.expandedConfig) {
            updateWindow(collapsedParams(pointOf(overlay)))
        }
        if (store.islandEnabled) {
            if (island == null) {
                addIsland()
            } else {
                island?.refresh()
                updateIslandLayout()
            }
        } else {
            removeIsland()
        }
    }

    /** Flip between the small blurred orb window and the fullscreen menu window. */
    private fun switchWindow(expand: Boolean) {
        val overlay = root ?: return
        updateWindow(if (expand) expandedParams() else collapsedParams(pointOf(overlay)))
    }

    /** Follow the orb while it is dragged (collapsed mode only). */
    private fun moveWindowToButton() {
        if (root?.expandedConfig == true) return
        val overlay = root ?: return
        val p = params ?: return
        p.x = (overlay.btnX - padPx).toInt()
        p.y = (overlay.btnY - padPx).toInt()
        updateWindow(p)
    }

    private fun updateWindow(newParams: WindowManager.LayoutParams) {
        val overlay = root ?: return
        params = newParams
        try {
            windowManager?.updateViewLayout(overlay, newParams)
        } catch (_: Throwable) {
            // Window was removed (permission revoked, etc.) — restart next alarm.
        }
    }

    private fun collapsedParams(pos: Point): WindowManager.LayoutParams {
        val p = WindowManager.LayoutParams(
            buttonPx + padPx * 2,
            buttonPx + padPx * 2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        p.gravity = Gravity.TOP or Gravity.START
        p.x = pos.x - padPx
        p.y = pos.y - padPx
        applyWindowBlur(p)
        return p
    }

    private fun expandedParams(): WindowManager.LayoutParams {
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        p.gravity = Gravity.TOP or Gravity.START
        p.x = 0
        p.y = 0
        return p
    }

    /** Real frosted-glass blur behind the orb (Android 12+, when supported). */
    private fun applyWindowBlur(p: WindowManager.LayoutParams) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                p.setBlurBehindRadius(Ui.dp(this, 26))
                p.flags = p.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
            } catch (_: Throwable) {
                // Device may not support cross-window blur; the drawn glass
                // still looks right without it.
            }
        }
    }

    // ------------------------------------------------------------ helpers

    private fun pointOf(r: AssistiveTouchRoot): Point =
        Point(r.btnX.toInt().coerceAtLeast(0), r.btnY.toInt().coerceAtLeast(0))

    private fun computeInitialButton(): Point {
        val margin = Ui.dp(this, 12)
        val maxX = (screen.x - buttonPx).coerceAtLeast(0)
        val maxY = (screen.y - buttonPx).coerceAtLeast(0)
        val x: Int
        val y: Int
        if (store.hasSavedPosition) {
            x = store.buttonXPx
            y = store.buttonYPx
        } else {
            x = screen.x - buttonPx - margin
            y = (screen.y * 0.38f).toInt()
        }
        return Point(x.coerceIn(0, maxX), y.coerceIn(0, maxY))
    }

    private fun currentScreenSize(): Point {
        val wm = windowManager
        if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            if (bounds.width() > 0 && bounds.height() > 0) {
                return Point(bounds.width(), bounds.height())
            }
        }
        if (wm != null) {
            @Suppress("DEPRECATION")
            val legacy = Point().also { wm.defaultDisplay.getRealSize(it) }
            if (legacy.x > 0 && legacy.y > 0) return legacy
        }
        return Point(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
    }

    private fun openMainActivity() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Throwable) {
            // ignore
        }
    }

    // ------------------------------------------------------- notification

    private fun startAsForeground() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Throwable) {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {
                // Last resort; the keep-alive alarm will retry.
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val settingsIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val hideIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, AssistiveTouchService::class.java).setAction(ACTION_HIDE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_ring)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setContentIntent(contentIntent)
            .addAction(R.drawable.ic_status_overlay, getString(R.string.notif_action_settings), settingsIntent)
            .addAction(R.drawable.ic_action_close, getString(R.string.notif_action_hide), hideIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
