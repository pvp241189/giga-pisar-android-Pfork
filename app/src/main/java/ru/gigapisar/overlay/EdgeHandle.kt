package ru.gigapisar.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import android.view.View
import ru.gigapisar.R
import ru.gigapisar.settings.AppLanguage
import ru.gigapisar.settings.SettingsRepository

/**
 * The floating button tucked into a screen edge: a narrow strip that stays out of the way.
 * Holding it starts a dictation; the owner decides whether a drag may move or detach it.
 */
class EdgeHandle(
    context: Context,
) : View(context) {
    companion object {
        const val MIN_TOUCH_DP = 48
        const val MIN_TOUCH_HEIGHT_DP = 88
    }

    private val density = resources.displayMetrics.density

    var onTouch: ((MotionEvent) -> Boolean)? = null

    var onRight = true
        set(value) {
            field = value
            invalidate()
        }

    var dimmed = false
        set(value) {
            field = value
            invalidate()
        }

    var resting = true
        set(value) {
            if (field == value) return
            field = value
            animate().alpha(if (value) 1f else 0f).setDuration(120L).start()
        }

    var stripWidthDp = SettingsRepository.STRIP_WIDTH_DEFAULT
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var stripLengthDp = SettingsRepository.STRIP_LENGTH_DEFAULT
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var stripOpacity = SettingsRepository.STRIP_OPACITY_DEFAULT
        set(value) {
            field = value
            invalidate()
        }

    val windowWidthPx: Int
        get() = (maxOf(MIN_TOUCH_DP.toFloat(), stripWidthDp + 16f) * density).toInt()

    val windowHeightPx: Int
        get() = (maxOf(MIN_TOUCH_HEIGHT_DP.toFloat(), stripLengthDp + 28f) * density).toInt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1FA3D6.toInt() }
    private val outline =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 1f * density
        }
    private val strip = RectF()

    init {
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = AppLanguage.wrap(context.applicationContext).getString(R.string.button_idle)
        setBackgroundColor(Color.TRANSPARENT)
    }

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        setMeasuredDimension(windowWidthPx, windowHeightPx)
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        super.onLayout(changed, left, top, right, bottom)
        // Keep the system back gesture from stealing a hold or a vertical drag on the strip.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = onTouch?.invoke(event) ?: false

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = stripWidthDp * density
        val h = stripLengthDp * density
        val inset = 2f * density
        val x = if (onRight) width - inset - w else inset
        strip.set(x, (height - h) / 2f, x + w, (height + h) / 2f)
        val alpha = ((if (dimmed) 0.45f else 1f) * stripOpacity * 255).toInt().coerceIn(40, 255)
        fill.alpha = alpha
        outline.alpha = alpha * 2 / 3
        canvas.drawRoundRect(strip, w / 2f, w / 2f, fill)
        canvas.drawRoundRect(strip, w / 2f, w / 2f, outline)
    }
}
