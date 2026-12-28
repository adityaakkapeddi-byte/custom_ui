package modle_1.example.second.components

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.animation.OvershootInterpolator
import androidx.annotation.ColorInt
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.content.res.use
import modle_1.example.second.R
import kotlin.math.min

/**
 * Reusable custom button supporting filled, gradient-filled, and outline variants,
 * smooth animated fill transitions, tactile press scaling, configurable corner radius,
 * stroke, fill, text, and ripple colors via XML attributes or Kotlin.
 */
class StylizedButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.buttonStyle,
) : AppCompatButton(context, attrs, defStyleAttr) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val shapeBounds = RectF()
    private val pressReleaseInterpolator = OvershootInterpolator(1.25f)
    private var colorAnimator: ValueAnimator? = null
    private var hasCustomRipple: Boolean = false

    var variant: ButtonVariant = ButtonVariant.FILLED
        set(value) {
            if (field != value) {
                field = value
                applyDefaultRippleIfUnset()
                rebuildGradientShader()
                updateRippleForeground()
                invalidate()
            }
        }

    @ColorInt
    var fillColor: Int = ContextCompat.getColor(context, R.color.indigo_primary)
        set(value) {
            field = value
            rebuildGradientShader()
            invalidate()
        }

    @ColorInt
    var gradientEndColor: Int? = null
        set(value) {
            field = value
            rebuildGradientShader()
            invalidate()
        }

    @ColorInt
    var strokeColor: Int = ContextCompat.getColor(context, R.color.pink_accent)
        set(value) {
            field = value
            invalidate()
        }

    var strokeWidthPx: Float = resources.getDimension(R.dimen.stylized_button_stroke_width)
        set(value) {
            field = value.coerceAtLeast(0f)
            strokePaint.strokeWidth = field
            invalidate()
        }

    var cornerRadiusPx: Float = resources.getDimension(R.dimen.stylized_button_corner_radius)
        set(value) {
            field = value.coerceAtLeast(0f)
            updateRippleForeground()
            invalidate()
        }

    @ColorInt
    var rippleColor: Int = ContextCompat.getColor(context, R.color.ripple_on_filled)
        set(value) {
            field = value
            hasCustomRipple = true
            updateRippleForeground()
        }

    init {
        background = null
        backgroundTintList = null
        stateListAnimator = null
        isAllCaps = false
        includeFontPadding = false
        minimumWidth = 0
        minWidth = 0
        minimumHeight = resources.getDimensionPixelSize(R.dimen.stylized_button_min_height)
        gravity = Gravity.CENTER

        val defaultFill = ContextCompat.getColor(context, R.color.indigo_primary)
        val defaultStroke = ContextCompat.getColor(context, R.color.pink_accent)
        val defaultStrokeWidth = resources.getDimension(R.dimen.stylized_button_stroke_width)
        val defaultCornerRadius = resources.getDimension(R.dimen.stylized_button_corner_radius)

        var customTextColor: Int? = null
        context.obtainStyledAttributes(attrs, R.styleable.StylizedButton, defStyleAttr, 0).use { a ->
            variant = ButtonVariant.fromXmlValue(
                a.getInt(R.styleable.StylizedButton_sbVariant, ButtonVariant.FILLED.xmlValue),
            )
            fillColor = a.getColor(
                R.styleable.StylizedButton_sbFillColor,
                if (variant == ButtonVariant.FILLED) defaultFill else Color.TRANSPARENT,
            )
            if (a.hasValue(R.styleable.StylizedButton_sbGradientEndColor)) {
                gradientEndColor = a.getColor(R.styleable.StylizedButton_sbGradientEndColor, fillColor)
            }
            strokeColor = a.getColor(R.styleable.StylizedButton_sbStrokeColor, defaultStroke)
            strokeWidthPx = a.getDimension(R.styleable.StylizedButton_sbStrokeWidth, defaultStrokeWidth)
            cornerRadiusPx = a.getDimension(R.styleable.StylizedButton_sbCornerRadius, defaultCornerRadius)
            if (a.hasValue(R.styleable.StylizedButton_sbTextColor)) {
                customTextColor = a.getColor(R.styleable.StylizedButton_sbTextColor, Color.WHITE)
            }
            if (a.hasValue(R.styleable.StylizedButton_sbRippleColor)) {
                rippleColor = a.getColor(
                    R.styleable.StylizedButton_sbRippleColor,
                    defaultRippleFor(variant),
                )
            } else {
                rippleColor = defaultRippleFor(variant)
                hasCustomRipple = false
            }
        }

        val resolvedTextColor = customTextColor ?: when (variant) {
            ButtonVariant.FILLED -> Color.WHITE
            ButtonVariant.OUTLINE -> strokeColor
        }
        setTextColor(resolvedTextColor)

        val defaultPadH = resources.getDimensionPixelSize(R.dimen.stylized_button_padding_horizontal)
        val defaultPadV = resources.getDimensionPixelSize(R.dimen.stylized_button_padding_vertical)
        val padStart = if (paddingStart == 0) defaultPadH else paddingStart
        val padEnd = if (paddingEnd == 0) defaultPadH else paddingEnd
        val padTop = if (paddingTop == 0) defaultPadV else paddingTop
        val padBottom = if (paddingBottom == 0) defaultPadV else paddingBottom
        setPaddingRelative(padStart, padTop, padEnd, padBottom)

        strokePaint.strokeWidth = strokeWidthPx
        isClickable = true
        isFocusable = true
        updateRippleForeground()
    }

    /** Smoothly animates the solid fill color from the current color to [targetColor]. */
    fun setFillColorAnimated(@ColorInt targetColor: Int, durationMs: Long = COLOR_ANIM_DURATION_MS) {
        colorAnimator?.cancel()
        val startColor = fillColor
        gradientEndColor = null
        if (startColor == targetColor) return

        colorAnimator = ValueAnimator.ofObject(ArgbEvaluator(), startColor, targetColor).apply {
            duration = durationMs
            addUpdateListener { animator ->
                fillColor = animator.animatedValue as Int
            }
            start()
        }
    }

    /** Convenience setter for setting the button text color from Kotlin. */
    @Suppress("unused")
    fun setButtonTextColor(@ColorInt color: Int) {
        setTextColor(color)
    }

    /** Convenience setter for configuring corner radius in density-independent pixels. */
    @Suppress("unused")
    fun setCornerRadiusDp(dp: Float) {
        cornerRadiusPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics,
        )
    }

    /** Convenience setter for configuring border thickness in density-independent pixels. */
    @Suppress("unused")
    fun setStrokeWidthDp(dp: Float) {
        strokeWidthPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isEnabled && isClickable) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    animate().cancel()
                    animate()
                        .scaleX(PRESSED_SCALE)
                        .scaleY(PRESSED_SCALE)
                        .setDuration(PRESS_ANIM_DURATION_MS)
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    animate().cancel()
                    animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(RELEASE_ANIM_DURATION_MS)
                        .setInterpolator(pressReleaseInterpolator)
                        .start()
                }
            }
        }
        return super.onTouchEvent(event)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        rebuildGradientShader()
        updateRippleForeground()
    }

    override fun onDetachedFromWindow() {
        colorAnimator?.cancel()
        animate().cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if ((w <= 0f) || (h <= 0f)) {
            super.onDraw(canvas)
            return
        }

        val effectiveAlpha = if (isEnabled) 1f else DISABLED_ALPHA
        val drawStroke = (variant == ButtonVariant.OUTLINE) && (strokeWidthPx > 0f)
        val inset = if (drawStroke) strokeWidthPx / 2f else 0f

        shapeBounds[inset, inset, w - inset] = h - inset
        val clampedRadius = min(cornerRadiusPx, min(shapeBounds.width(), shapeBounds.height()) / 2f)

        val endColor = gradientEndColor
        if ((variant == ButtonVariant.FILLED) && (endColor != null)) {
            fillPaint.alpha = (255 * effectiveAlpha).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(shapeBounds, clampedRadius, clampedRadius, fillPaint)
        } else if (Color.alpha(fillColor) > 0) {
            fillPaint.shader = null
            fillPaint.color = applyAlpha(fillColor, effectiveAlpha)
            canvas.drawRoundRect(shapeBounds, clampedRadius, clampedRadius, fillPaint)
        }

        if (drawStroke) {
            strokePaint.color = applyAlpha(strokeColor, effectiveAlpha)
            strokePaint.strokeWidth = strokeWidthPx
            canvas.drawRoundRect(shapeBounds, clampedRadius, clampedRadius, strokePaint)
        }

        super.onDraw(canvas)
    }

    private fun rebuildGradientShader() {
        val endColor = gradientEndColor
        if ((variant == ButtonVariant.FILLED) && (endColor != null) && (width > 0) && (height > 0)) {
            fillPaint.shader = LinearGradient(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                fillColor,
                endColor,
                Shader.TileMode.CLAMP,
            )
        } else {
            fillPaint.shader = null
        }
    }

    private fun defaultRippleFor(buttonVariant: ButtonVariant): Int =
        ContextCompat.getColor(
            context,
            if (buttonVariant == ButtonVariant.FILLED) {
                R.color.ripple_on_filled
            } else {
                R.color.ripple_on_outline
            },
        )

    private fun applyDefaultRippleIfUnset() {
        if (!hasCustomRipple) {
            rippleColor = defaultRippleFor(variant)
            hasCustomRipple = false
        }
    }

    private fun updateRippleForeground() {
        val effectiveRadius = if ((width > 0) && (height > 0)) {
            min(cornerRadiusPx, min(width, height) / 2f)
        } else {
            cornerRadiusPx
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = effectiveRadius
            setColor(Color.WHITE)
        }
        foreground = RippleDrawable(ColorStateList.valueOf(rippleColor), null, mask)
    }

    private fun applyAlpha(@ColorInt color: Int, factor: Float): Int {
        val newAlpha = (Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(newAlpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private companion object {
        const val DISABLED_ALPHA = 0.45f
        const val PRESSED_SCALE = 0.975f
        const val PRESS_ANIM_DURATION_MS = 90L
        const val RELEASE_ANIM_DURATION_MS = 160L
        const val COLOR_ANIM_DURATION_MS = 260L
    }
}
