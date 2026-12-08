package com.bubble.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.FrameLayout
import kotlin.math.roundToInt

internal fun clampPosition(value: Int, extent: Int, screen: Int): Int =
    value.coerceIn(0, maxOf(0, screen - extent))

class BubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var bubbleRoot: DragLayout? = null
    private var webView: WebView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForeground(NOTIFICATION_ID, buildNotification())
        attachBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        detachBubble()
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    private fun attachBubble() {
        layoutParams = WindowManager.LayoutParams(
            dp(COLLAPSED_DP),
            dp(COLLAPSED_DP),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(START_X_DP)
            y = dp(START_Y_DP)
        }

        val web = WebView(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            addJavascriptInterface(BubbleBridge(), "Android")
            loadUrl("file:///android_asset/bubble.html")
        }
        val root = DragLayout(this) { dxPx, dyPx -> moveBubble(dxPx, dyPx) }
        root.addView(
            web,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        windowManager.addView(root, layoutParams)
        webView = web
        bubbleRoot = root
    }

    private fun detachBubble() {
        bubbleRoot?.let {
            windowManager.removeView(it)
            it.removeAllViews()
        }
        webView?.destroy()
        bubbleRoot = null
        webView = null
    }

    private fun moveBubble(dxPx: Float, dyPx: Float) {
        val root = bubbleRoot ?: return
        val screen = resources.displayMetrics
        layoutParams.x = clampPosition(layoutParams.x + dxPx.roundToInt(), layoutParams.width, screen.widthPixels)
        layoutParams.y = clampPosition(layoutParams.y + dyPx.roundToInt(), layoutParams.height, screen.heightPixels)
        windowManager.updateViewLayout(root, layoutParams)
    }

    private fun resizeBubble(widthDp: Float, heightDp: Float) {
        val root = bubbleRoot ?: return
        val screen = resources.displayMetrics
        layoutParams.width = dp(widthDp)
        layoutParams.height = dp(heightDp)
        layoutParams.x = clampPosition(layoutParams.x, layoutParams.width, screen.widthPixels)
        layoutParams.y = clampPosition(layoutParams.y, layoutParams.height, screen.heightPixels)
        windowManager.updateViewLayout(root, layoutParams)
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Bubble", NotificationManager.IMPORTANCE_MIN)
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Bubble aktif")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density).roundToInt()

    // Metode ini dipanggil dari thread JavaScript, jadi harus dipindah ke thread utama.
    private inner class BubbleBridge {
        @JavascriptInterface
        fun resize(widthDp: Float, heightDp: Float) {
            mainHandler.post { resizeBubble(widthDp, heightDp) }
        }

        @JavascriptInterface
        fun close() {
            mainHandler.post { stopSelf() }
        }
    }

    private companion object {
        const val CHANNEL_ID = "bubble_channel"
        const val NOTIFICATION_ID = 1
        const val COLLAPSED_DP = 64f
        const val START_X_DP = 16f
        const val START_Y_DP = 200f
    }
}
