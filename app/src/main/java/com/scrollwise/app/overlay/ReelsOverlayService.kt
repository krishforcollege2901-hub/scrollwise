package com.scrollwise.app.overlay

import android.app.Service
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.scrollwise.app.brain.BrainStateMapper
import com.scrollwise.app.settings.ScrollwisePreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.abs

@AndroidEntryPoint
class ReelsOverlayService : Service() {
    @Inject lateinit var prefs: ScrollwisePreferences
    private lateinit var wm: WindowManager
    private var root: FrameLayout? = null
    private var countText: TextView? = null
    private var mascot: BrainMascotView? = null
    private var feedbackText: TextView? = null
    private var lastCount: Int = -1
    private val handler = Handler(Looper.getMainLooper())
    private val hideFeedback = Runnable {
        feedbackText?.animate()?.alpha(0f)?.setDuration(250L)?.withEndAction { feedbackText?.visibility = TextView.GONE }?.start()
    }
    private var params: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Live counter", NotificationManager.IMPORTANCE_LOW))
        startForeground(NOTIFICATION_ID, NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Scrollwise live counter")
            .setContentText("Floating short-form counter is active.")
            .setOngoing(true)
            .build())
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!prefs.overlayEnabled || !Settings.canDrawOverlays(this) || prefs.overlayHiddenUntilMs > System.currentTimeMillis()) {
            stopSelf(); return START_NOT_STICKY
        }
        ensureView()
        val count = intent?.getIntExtra(EXTRA_COUNT, 0) ?: 0
        countText?.text = count.toString()
        mascot?.state = BrainStateMapper.fromCount(count)
        if (lastCount >= 0 && count > lastCount) showCountFeedback(count)
        lastCount = count
        return START_STICKY
    }

    private fun ensureView() {
        if (root != null) return
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val container = FrameLayout(this)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(14,10,18,10)
            setBackgroundColor(0xE6222222.toInt())
        }
        val brain = BrainMascotView(this).apply { layoutParams = LinearLayout.LayoutParams(72,72) }
        val count = TextView(this).apply { textSize = 22f; setTextColor(0xFFFFFFFF.toInt()); text = "0" }
        val feedback = TextView(this).apply { textSize = 12f; setTextColor(0xFFFFD166.toInt()); visibility = TextView.GONE }
        val textColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(count); addView(feedback) }
        row.addView(brain); row.addView(textColumn)
        container.addView(row)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = prefs.overlayX(); y = prefs.overlayY() }
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var downAt = 0L
        container.setOnTouchListener { _, e ->
            when(e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX=e.rawX; downY=e.rawY; startX=lp.x; startY=lp.y; downAt=android.os.SystemClock.uptimeMillis(); true }
                MotionEvent.ACTION_MOVE -> { lp.x = startX + (e.rawX-downX).toInt(); lp.y = startY + (e.rawY-downY).toInt(); wm.updateViewLayout(container,lp); true }
                MotionEvent.ACTION_UP -> {
                    val moved = abs(e.rawX-downX) >= 8 || abs(e.rawY-downY) >= 8
                    val heldMs = android.os.SystemClock.uptimeMillis() - downAt
                    if (!moved && heldMs >= 650L) {
                        prefs.overlayHiddenUntilMs = System.currentTimeMillis()+15*60_000L
                        stopSelf()
                    } else if (!moved) {
                        startActivity(Intent(this, com.scrollwise.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else {
                        val width = resources.displayMetrics.widthPixels
                        val height = resources.displayMetrics.heightPixels
                        lp.x = if (lp.x + container.width/2 < width/2) 0 else (width-container.width).coerceAtLeast(0)
                        lp.y = lp.y.coerceIn(0, (height-container.height).coerceAtLeast(0))
                        wm.updateViewLayout(container,lp)
                        prefs.setOverlayPosition(lp.x,lp.y)
                    }
                    true
                }
                else -> false
            }
        }
        wm.addView(container,lp)
        root=container; countText=count; mascot=brain; feedbackText=feedback; params=lp
    }

    private fun showCountFeedback(count: Int) {
        val view = feedbackText ?: return
        view.text = if (count in setOf(50, 100, 150, 200)) "Brain state changed!" else "+1"
        view.visibility = TextView.VISIBLE
        view.alpha = 1f
        view.scaleX = 1.25f; view.scaleY = 1.25f
        view.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
        mascot?.animate()?.scaleX(1.14f)?.scaleY(1.14f)?.setDuration(120L)?.withEndAction {
            mascot?.animate()?.scaleX(1f)?.scaleY(1f)?.setDuration(180L)?.start()
        }?.start()
        handler.removeCallbacks(hideFeedback)
        handler.postDelayed(hideFeedback, 1_500L)
    }

    override fun onDestroy() {
        handler.removeCallbacks(hideFeedback)
        root?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        root=null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_COUNT = "count_today"
        private const val CHANNEL_ID = "scrollwise_overlay"
        private const val NOTIFICATION_ID = 4101
    }
}
