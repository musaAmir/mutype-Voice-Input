package com.voiceinput.assistant.services

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.annotation.RequiresApi
import com.voiceinput.assistant.R
import com.voiceinput.assistant.ui.VoiceRecognitionActivityModern
import com.voiceinput.assistant.ui.components.copy
import com.voiceinput.assistant.ui.components.toast
import kotlin.math.abs

/**
 * Shows a button while the keyboard is open. It opens the panel, and the text is then written in the
 * field that was in use. The button can be dragged out of the way.
 */
class KeyboardButtonService : AccessibilityService() {

    /** The app and window whose field was in use when the button was tapped. */
    private data class Target(val packageName: String, val windowId: Int)

    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val main = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("keyboard_button", MODE_PRIVATE) }
    private val size by lazy { (52 * resources.displayMetrics.density).toInt() }

    private var button: View? = null
    private var dragging = false
    private var keyboardTop = 0
    private var target: Target? = null

    // Not focusable, or it would take the keyboard from the app below. It gets touches anyway.
    private val place by lazy {
        WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.LEFT }
    }

    private val update = Runnable { update() }

    override fun onServiceConnected() {
        running = this
        update()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Several events come at once when the keyboard opens or closes.
        main.removeCallbacks(update)
        main.postDelayed(update, 60)
    }

    private fun update() {
        if (dragging) return
        val bounds = Rect()
        windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.getBoundsInScreen(bounds)
        if (bounds.isEmpty || isPassword() || VoiceKeyboard.isInUse(this)) {
            hide()
        } else {
            keyboardTop = bounds.top
            show()
        }
    }

    /** Fields on web pages don't always say it themselves, but the keyboard has to be told. */
    private fun isPassword(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val editor = inputMethod?.takeIf { it.currentInputStarted }?.currentInputEditorInfo
            if (editor != null) return TextField.isPassword(editor.inputType)
        }
        return focusedField()?.isPassword == true
    }

    private fun show() {
        val (x, y) = savedSpot().corner(area())
        if (button != null) {
            if (place.x != x || place.y != y) moveTo(x, y)
            return
        }
        place.x = x
        place.y = y
        val view = makeButton()
        try {
            windowManager.addView(view, place)
            button = view
            view.alpha = 0f
            view.animate().alpha(1f).duration = 150
        } catch (e: RuntimeException) {
            // The service was turned off just now.
        }
    }

    private fun hide() {
        button?.let { windowManager.removeView(it) }
        button = null
    }

    private fun moveTo(x: Int, y: Int) {
        place.x = x
        place.y = y
        button?.let { windowManager.updateViewLayout(it, place) }
    }

    private fun area(): ButtonSpot.Area {
        val screen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.run { Point(width(), height()) }
        } else {
            @Suppress("DEPRECATION")
            Point().also { windowManager.defaultDisplay.getRealSize(it) }
        }
        return ButtonSpot.Area(screen.x, screen.y, keyboardTop, size, resources.displayMetrics.density)
    }

    private fun savedSpot() = ButtonSpot(
        prefs.getInt(FROM_RIGHT, ButtonSpot.DEFAULT.fromRight),
        prefs.getInt(ABOVE_KEYBOARD, ButtonSpot.DEFAULT.aboveKeyboard)
    )

    private fun makeButton() = View(this).apply {
        contentDescription = "Dictate with mutype"
        // The launcher cuts a sixth off each side of the icon, and so does this.
        val icon = InsetDrawable(getDrawable(R.drawable.ic_launcher_foreground), -size / 4)
        val color = ColorDrawable(getColor(R.color.launcher_background))
        background = RippleDrawable(ColorStateList.valueOf(0x33000000), LayerDrawable(arrayOf(color, icon)), null)
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setOval(0, 0, view.width, view.height)
        }
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            openPanel()
        }
        followFinger()
    }

    @SuppressLint("ClickableViewAccessibility") // A touch that isn't a drag becomes performClick().
    private fun View.followFinger() {
        // A finger always moves a little. Android's own limit follows the screen density.
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = place.x
                    startY = place.y
                    touchX = event.rawX
                    touchY = event.rawY
                    view.isPressed = true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    if (dragging || abs(dx) > slop || abs(dy) > slop) {
                        dragging = true
                        view.isPressed = false
                        val (x, y) = area().keepInside(startX + dx.toInt(), startY + dy.toInt())
                        moveTo(x, y)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    if (dragging) {
                        dragging = false
                        val spot = ButtonSpot.at(place.x, place.y, area())
                        prefs.edit().putInt(FROM_RIGHT, spot.fromRight).putInt(ABOVE_KEYBOARD, spot.aboveKeyboard).apply()
                        main.post(update) // The keyboard may have closed during the drag.
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        view.performClick()
                    }
                }
            }
            true
        }
    }

    private fun focusedField(): AccessibilityNodeInfo? {
        val found = findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return null
        // Before Android 13 the field itself is needed, and on a web page the answer is the whole page.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || found.isEditable) return found
        val waiting = ArrayDeque(listOf(found))
        repeat(MAX_SEARCHED) {
            val node = waiting.removeFirstOrNull() ?: return found
            if (node.isFocused && node.isEditable) return node
            for (i in 0 until node.childCount) node.getChild(i)?.let(waiting::add)
        }
        return found
    }

    private fun AccessibilityNodeInfo.asTarget() = Target(packageName?.toString().orEmpty(), windowId)

    private fun openPanel() {
        target = focusedField()?.asTarget()
        startActivity(VoiceRecognitionActivityModern.fromKeyboardButton(this))
    }

    /**
     * The panel is still closing, so it takes a moment before the field can be written in. If it
     * doesn't come back the text is copied instead. It must never end up in another app.
     */
    private fun write(text: String, target: Target) {
        val giveUp = SystemClock.uptimeMillis() + 3000
        main.post(object : Runnable {
            override fun run() {
                val field = focusedField()?.takeIf { it.asTarget() == target && !isPassword() }
                when {
                    field != null && write(text, field) -> Unit
                    SystemClock.uptimeMillis() < giveUp -> main.postDelayed(this, 50)
                    else -> {
                        copy(text, null)
                        toast("Copied. The text field is no longer open.")
                    }
                }
            }
        })
    }

    /** False if the field isn't ready yet. */
    private fun write(text: String, field: AccessibilityNodeInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return type(text, field)
        val hint = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && field.isShowingHintText
        val written = field.text.takeUnless { hint }
        val before = written?.getOrNull(field.textSelectionStart - 1)
        val after = written?.getOrNull(field.textSelectionEnd)
        copy(TextField.spaced(before, text, after), null)
        return field.performAction(AccessibilityNodeInfo.ACTION_PASTE)
    }

    /** The way a keyboard does it, without the clipboard. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun type(text: String, field: AccessibilityNodeInfo): Boolean {
        val keyboard = inputMethod ?: return false
        val connection = keyboard.currentInputConnection ?: return false
        val sameApp = keyboard.currentInputEditorInfo?.packageName == field.packageName?.toString()
        if (!keyboard.currentInputStarted || !sameApp) return false
        val around = connection.getSurroundingText(1, 1, 0)
        val before = around?.run { this.text.getOrNull(selectionStart - 1) }
        val after = around?.run { this.text.getOrNull(selectionEnd) }
        connection.commitText(TextField.spaced(before, text, after), 1, null)
        return true
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        running = null
        main.removeCallbacksAndMessages(null)
        hide()
        return super.onUnbind(intent)
    }

    companion object {
        private const val FROM_RIGHT = "from_right"
        private const val ABOVE_KEYBOARD = "above_keyboard"
        private const val MAX_SEARCHED = 400

        @SuppressLint("StaticFieldLeak") // Only set while the service is on.
        private var running: KeyboardButtonService? = null

        /** False if the button has been turned off, or no field was in use when it was tapped. */
        fun write(text: String): Boolean {
            val service = running ?: return false
            val target = service.target ?: return false
            service.target = null
            service.write(text, target)
            return true
        }

        fun turnOff() {
            running?.disableSelf()
        }
    }
}
