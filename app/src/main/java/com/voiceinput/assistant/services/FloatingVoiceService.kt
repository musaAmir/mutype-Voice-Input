package com.voiceinput.assistant.services

import android.annotation.SuppressLint
import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import com.voiceinput.assistant.R
import com.voiceinput.assistant.ui.VoiceRecognitionActivityModern
import kotlin.math.abs

/** Shows a button on top of other apps. It opens the panel, and can be dragged out of the way. */
class FloatingVoiceService : Service() {

    private val windows by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var button: ImageView? = null
    private val size by lazy { (56 * resources.displayMetrics.density).toInt() }

    // The button is not focusable, or it would take the keyboard and the back
    // button from the app below. It gets touches anyway.
    private val place by lazy {
        WindowManager.LayoutParams(size, size, overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT)
            .apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = resources.displayMetrics.widthPixels - size - size / 4
                y = resources.displayMetrics.heightPixels / 3
            }
    }

    override fun onCreate() {
        super.onCreate()
        if (!FloatingButton.canShow(this)) {
            stopSelf()
            return
        }
        val view = makeButton()
        try {
            windows.addView(view, place)
            button = view
        } catch (e: RuntimeException) {
            stopSelf() // The permission was taken back just now.
        }
    }

    private fun makeButton() = ImageView(this).apply {
        contentDescription = "Dictate with mutype"
        setImageResource(R.drawable.ic_launcher_foreground)
        scaleType = ImageView.ScaleType.FIT_CENTER
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(getColor(R.color.launcher_background))
            // Otherwise it can't be seen on a black screen.
            setStroke((1.5f * resources.displayMetrics.density).toInt(), 0x66FFFFFF)
        }
        background = RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), circle, null)
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            openPanel()
        }
        followFinger()
    }

    @SuppressLint("ClickableViewAccessibility") // A touch that isn't a drag becomes performClick().
    private fun ImageView.followFinger() {
        // A finger always moves a little. Android's own limit follows the screen density.
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false
        setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = place.x
                    startY = place.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragging = false
                    view.isPressed = true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (dragging || abs(dx) > slop || abs(dy) > slop) {
                        dragging = true
                        view.isPressed = false
                        moveTo(startX + dx.toInt(), startY + dy.toInt())
                    }
                }
                MotionEvent.ACTION_UP -> {
                    view.isPressed = false
                    if (!dragging) view.performClick()
                }
                MotionEvent.ACTION_CANCEL -> view.isPressed = false
            }
            true
        }
    }

    /** Never outside the screen, where it couldn't be reached. */
    private fun moveTo(x: Int, y: Int) {
        val screen = resources.displayMetrics
        place.x = x.coerceIn(0, maxOf(0, screen.widthPixels - size))
        place.y = y.coerceIn(0, maxOf(0, screen.heightPixels - size))
        button?.let { windows.updateViewLayout(it, place) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        moveTo(place.x, place.y)
    }

    private fun overlayType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun openPanel() = startActivity(
        Intent(this, VoiceRecognitionActivityModern::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
    )

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        button?.let { windows.removeView(it) }
        button = null
    }
}
