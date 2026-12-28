package modle_1.example.second.components

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.Patterns
import android.util.SparseArray
import android.util.TypedValue
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.use
import androidx.core.os.BundleCompat
import androidx.core.widget.ImageViewCompat
import modle_1.example.second.R
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Reusable compound custom input view with optional label, state-tinted leading icon,
 * animated valid check icon, password visibility toggle, built-in and custom validation
 * rules, state-driven border styling, and full XML + Kotlin customization.
 */
class ValidatedInputField @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    private enum class VisualState {
        DEFAULT,
        VALID,
        ERROR
    }

    private val labelTextView: AppCompatTextView
    private val inputContainer: FrameLayout
    private val startIconView: AppCompatImageView
    private val editText: AppCompatEditText
    private val validIconView: AppCompatImageView
    private val passwordToggleButton: AppCompatImageButton
    private val messageTextView: AppCompatTextView
    private val boxDrawable = GradientDrawable()

    private var currentState: VisualState = VisualState.DEFAULT
    private var currentError: String? = null
    private var isPasswordVisible: Boolean = false
    private var hasLostFocusOnce: Boolean = false
    private var hasBeenSubmitted: Boolean = false
    private var suppressWatcher: Boolean = false
    private var hasStartIcon: Boolean = false

    private var customValidator: ((String) -> String?)? = null

    /** Optional callback fired whenever validation state updates. */
    var onValidationStateChanged: ((isValid: Boolean, errorMessage: String?) -> Unit)? = null

    var validationType: ValidationType = ValidationType.NONE
        set(value) {
            field = value
            isPasswordVisible = false
            configureInputType()
            updateTrailingViews()
        }

    var minLength: Int = DEFAULT_PASSWORD_MIN_LENGTH
        set(value) {
            field = value.coerceAtLeast(0)
        }

    var validateOnChange: Boolean = true

    var showPasswordToggle: Boolean = true
        set(value) {
            field = value
            updateTrailingViews()
        }

    var showValidIcon: Boolean = true
        set(value) {
            field = value
            updateTrailingViews()
        }

    var customErrorMessage: String? = null

    var label: CharSequence?
        get() = labelTextView.text
        set(value) {
            labelTextView.text = value
            labelTextView.visibility = if (value.isNullOrEmpty()) GONE else VISIBLE
        }

    var helperText: String? = null
        set(value) {
            field = value
            refreshMessage()
        }

    @ColorInt
    private var fillColor: Int = ContextCompat.getColor(context, R.color.input_fill)

    @ColorInt
    private var borderColor: Int = ContextCompat.getColor(context, R.color.input_border_default)

    @ColorInt
    private var focusedBorderColor: Int = ContextCompat.getColor(context, R.color.input_border_focused)

    @ColorInt
    private var validColor: Int = ContextCompat.getColor(context, R.color.input_border_valid)

    @ColorInt
    private var errorColor: Int = ContextCompat.getColor(context, R.color.input_border_error)

    private var cornerRadiusPx: Float = resources.getDimension(R.dimen.input_corner_radius)
    private var borderWidthPx: Float = resources.getDimension(R.dimen.input_border_width)
    private var focusedBorderWidthPx: Float = resources.getDimension(R.dimen.input_focused_border_width)

    var text: String
        get() = editText.text?.toString().orEmpty()
        set(value) {
            suppressWatcher = true
            editText.setText(value)
            editText.setSelection(value.length)
            suppressWatcher = false
        }

    var hint: CharSequence?
        get() = editText.hint
        set(value) {
            editText.hint = value
        }

    init {
        orientation = VERTICAL

        val minBoxHeight = resources.getDimensionPixelSize(R.dimen.input_min_height)
        val iconSize = resources.getDimensionPixelSize(R.dimen.input_icon_size)
        val toggleSize = resources.getDimensionPixelSize(R.dimen.input_toggle_size)

        labelTextView = AppCompatTextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = resources.getDimensionPixelSize(R.dimen.input_label_bottom_margin)
                marginStart = dpToPx(2)
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ContextCompat.getColor(context, R.color.input_label_text))
            letterSpacing = 0.01f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            visibility = GONE
        }

        inputContainer = FrameLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            minimumHeight = minBoxHeight
            background = boxDrawable
            isClickable = true
            setOnClickListener { requestInputFocus() }
        }

        startIconView = AppCompatImageView(context).apply {
            id = generateViewId()
            layoutParams = FrameLayout.LayoutParams(
                iconSize,
                iconSize,
                Gravity.START or Gravity.CENTER_VERTICAL,
            ).apply {
                marginStart = dpToPx(14)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = GONE
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        editText = AppCompatEditText(context).apply {
            id = generateViewId()
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL,
            )
            background = null
            minHeight = minBoxHeight
            isSingleLine = true
            maxLines = 1
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(ContextCompat.getColor(context, R.color.input_text))
            setHintTextColor(ContextCompat.getColor(context, R.color.input_hint))
            imeOptions = EditorInfo.IME_ACTION_NEXT
        }

        validIconView = AppCompatImageView(context).apply {
            id = generateViewId()
            layoutParams = FrameLayout.LayoutParams(
                iconSize,
                iconSize,
                Gravity.END or Gravity.CENTER_VERTICAL,
            ).apply {
                marginEnd = dpToPx(14)
            }
            setImageResource(R.drawable.ic_check_circle)
            contentDescription = context.getString(R.string.cd_valid_input)
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0f
            scaleX = 0.7f
            scaleY = 0.7f
            visibility = GONE
        }

        passwordToggleButton = AppCompatImageButton(context).apply {
            id = generateViewId()
            layoutParams = FrameLayout.LayoutParams(
                toggleSize,
                toggleSize,
                Gravity.END or Gravity.CENTER_VERTICAL,
            ).apply {
                marginEnd = dpToPx(6)
            }
            background = TypedValue().let { outValue ->
                val resolved = context.theme.resolveAttribute(
                    android.R.attr.selectableItemBackgroundBorderless,
                    outValue,
                    true,
                )
                if (resolved && (outValue.resourceId != 0)) {
                    ContextCompat.getDrawable(context, outValue.resourceId)
                } else {
                    null
                }
            }
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { togglePasswordVisibility() }
        }

        inputContainer.addView(startIconView)
        inputContainer.addView(editText)
        inputContainer.addView(validIconView)
        inputContainer.addView(passwordToggleButton)

        messageTextView = AppCompatTextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = resources.getDimensionPixelSize(R.dimen.input_helper_top_margin)
                marginStart = dpToPx(4)
                marginEnd = dpToPx(4)
            }
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            visibility = GONE
        }

        addView(labelTextView)
        addView(inputContainer)
        addView(messageTextView)

        context.obtainStyledAttributes(attrs, R.styleable.ValidatedInputField, defStyleAttr, 0).use { a ->
            validationType = ValidationType.fromXmlValue(
                a.getInt(R.styleable.ValidatedInputField_vifValidationType, ValidationType.NONE.xmlValue),
            )
            minLength = a.getInt(
                R.styleable.ValidatedInputField_vifMinLength,
                if (validationType == ValidationType.PASSWORD) DEFAULT_PASSWORD_MIN_LENGTH else 0,
            )
            validateOnChange = a.getBoolean(R.styleable.ValidatedInputField_vifValidateOnChange, true)
            showPasswordToggle = a.getBoolean(R.styleable.ValidatedInputField_vifShowPasswordToggle, true)
            showValidIcon = a.getBoolean(R.styleable.ValidatedInputField_vifShowValidIcon, true)

            fillColor = a.getColor(R.styleable.ValidatedInputField_vifFillColor, fillColor)
            borderColor = a.getColor(R.styleable.ValidatedInputField_vifBorderColor, borderColor)
            focusedBorderColor = a.getColor(
                R.styleable.ValidatedInputField_vifFocusedBorderColor,
                focusedBorderColor,
            )
            validColor = a.getColor(R.styleable.ValidatedInputField_vifValidColor, validColor)
            errorColor = a.getColor(R.styleable.ValidatedInputField_vifErrorColor, errorColor)

            cornerRadiusPx = a.getDimension(R.styleable.ValidatedInputField_vifCornerRadius, cornerRadiusPx)
            borderWidthPx = a.getDimension(R.styleable.ValidatedInputField_vifBorderWidth, borderWidthPx)

            a.getString(R.styleable.ValidatedInputField_vifLabel)?.let { label = it }
            a.getString(R.styleable.ValidatedInputField_vifHint)?.let { hint = it }
            a.getString(R.styleable.ValidatedInputField_vifText)?.let { text = it }
            a.getDrawable(R.styleable.ValidatedInputField_vifStartIcon)?.let { setStartIconDrawable(it) }
            customErrorMessage = a.getString(R.styleable.ValidatedInputField_vifErrorMessage)
            helperText = a.getString(R.styleable.ValidatedInputField_vifHelperText)
        }

        configureInputType()
        updateTrailingViews()
        applyBoxAppearance()
        refreshMessage()
        wireListeners()
    }

    /** Sets a leading icon inside the input box using a drawable resource. */
    @Suppress("unused")
    fun setStartIcon(@DrawableRes iconRes: Int) {
        setStartIconDrawable(ContextCompat.getDrawable(context, iconRes))
    }

    /** Sets or clears the leading icon inside the input box. */
    fun setStartIconDrawable(drawable: Drawable?) {
        hasStartIcon = drawable != null
        startIconView.setImageDrawable(drawable)
        startIconView.visibility = if (hasStartIcon) VISIBLE else GONE
        updateInputPadding()
        applyIconTints()
    }

    /** Supplies a custom validation lambda returning null if valid or an error string otherwise. */
    @Suppress("unused")
    fun setCustomValidator(validator: ((String) -> String?)?) {
        customValidator = validator
    }

    @Suppress("unused")
    fun setFillColor(@ColorInt color: Int) {
        fillColor = color
        applyBoxAppearance()
    }

    @Suppress("unused")
    fun setBorderColor(@ColorInt color: Int) {
        borderColor = color
        applyBoxAppearance()
    }

    @Suppress("unused")
    fun setFocusedBorderColor(@ColorInt color: Int) {
        focusedBorderColor = color
        applyBoxAppearance()
    }

    @Suppress("unused")
    fun setValidColor(@ColorInt color: Int) {
        validColor = color
        applyBoxAppearance()
        refreshMessage()
    }

    @Suppress("unused")
    fun setErrorColor(@ColorInt color: Int) {
        errorColor = color
        applyBoxAppearance()
        refreshMessage()
    }

    @Suppress("unused")
    fun setCornerRadiusPx(radiusPx: Float) {
        cornerRadiusPx = radiusPx.coerceAtLeast(0f)
        applyBoxAppearance()
    }

    @Suppress("unused")
    fun setBorderWidthPx(widthPx: Float) {
        borderWidthPx = widthPx.coerceAtLeast(0f)
        applyBoxAppearance()
    }

    fun setImeOptions(imeOptions: Int) {
        editText.imeOptions = imeOptions
    }

    fun setOnEditorActionListener(listener: TextView.OnEditorActionListener?) {
        editText.setOnEditorActionListener(listener)
    }

    @Suppress("unused")
    fun addTextChangedListener(watcher: TextWatcher) {
        editText.addTextChangedListener(watcher)
    }

    fun requestInputFocus(): Boolean = editText.requestFocus()

    /**
     * Validates the current value and optionally displays error styling and message.
     * Returns true when the value passes validation.
     */
    fun validate(showError: Boolean = true): Boolean {
        if (showError) {
            hasBeenSubmitted = true
        }
        val error = computeError(text)
        return if (error == null) {
            applyValidationResult(VisualState.VALID, null)
            true
        } else {
            if (showError) {
                applyValidationResult(VisualState.ERROR, error)
            } else {
                applyValidationResult(VisualState.DEFAULT, null)
            }
            false
        }
    }

    /** Clears validation state and restores the default/focused border. */
    fun clearError() {
        currentError = null
        currentState = VisualState.DEFAULT
        applyBoxAppearance()
        updateValidIconVisibility(animate = false)
        refreshMessage()
        onValidationStateChanged?.invoke(true, null)
    }

    /** Clears the input text and resets validation state. */
    fun clear() {
        suppressWatcher = true
        editText.setText("")
        suppressWatcher = false
        hasLostFocusOnce = false
        hasBeenSubmitted = false
        clearError()
    }

    override fun dispatchSaveInstanceState(container: SparseArray<Parcelable>) {
        dispatchFreezeSelfOnly(container)
    }

    override fun dispatchRestoreInstanceState(container: SparseArray<Parcelable>) {
        dispatchThawSelfOnly(container)
    }

    override fun onSaveInstanceState(): Parcelable = Bundle().apply {
        putParcelable(KEY_SUPER_STATE, super.onSaveInstanceState())
        putString(KEY_TEXT, text)
        putBoolean(KEY_PASSWORD_VISIBLE, isPasswordVisible)
        putBoolean(KEY_LOST_FOCUS_ONCE, hasLostFocusOnce)
        putBoolean(KEY_SUBMITTED, hasBeenSubmitted)
        putString(KEY_ERROR, currentError)
        putString(KEY_VISUAL_STATE, currentState.name)
    }

    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state is Bundle) {
            val superState = BundleCompat.getParcelable(state, KEY_SUPER_STATE, Parcelable::class.java)
            super.onRestoreInstanceState(superState)

            isPasswordVisible = state.getBoolean(KEY_PASSWORD_VISIBLE, false)
            configureInputType()
            updateTrailingViews()

            hasLostFocusOnce = state.getBoolean(KEY_LOST_FOCUS_ONCE, false)
            hasBeenSubmitted = state.getBoolean(KEY_SUBMITTED, false)
            currentError = state.getString(KEY_ERROR)
            currentState = state.getString(KEY_VISUAL_STATE)
                ?.let { runCatching { VisualState.valueOf(it) }.getOrNull() }
                ?: VisualState.DEFAULT

            state.getString(KEY_TEXT)?.let { text = it }
            applyBoxAppearance()
            updateValidIconVisibility(animate = false)
            refreshMessage()
        } else {
            super.onRestoreInstanceState(state)
        }
    }

    private fun wireListeners() {
        editText.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit

                override fun afterTextChanged(s: Editable?) {
                    if (suppressWatcher || !validateOnChange) return
                    val value = s?.toString().orEmpty()
                    if (value.isEmpty()) {
                        if (hasBeenSubmitted) {
                            val error = computeError(value)
                            if (error != null) {
                                applyValidationResult(VisualState.ERROR, error)
                            } else {
                                applyValidationResult(VisualState.DEFAULT, null)
                            }
                        } else {
                            applyValidationResult(VisualState.DEFAULT, null)
                        }
                        return
                    }

                    val error = computeError(value)
                    when {
                        error == null -> applyValidationResult(VisualState.VALID, null)
                        (hasBeenSubmitted || hasLostFocusOnce || (currentState == VisualState.ERROR)) -> {
                            applyValidationResult(VisualState.ERROR, error)
                        }
                        else -> applyValidationResult(VisualState.DEFAULT, null)
                    }
                }
            },
        )

        editText.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && text.isNotEmpty()) {
                hasLostFocusOnce = true
                if (validateOnChange) {
                    val error = computeError(text)
                    if (error == null) {
                        applyValidationResult(VisualState.VALID, null)
                    } else {
                        applyValidationResult(VisualState.ERROR, error)
                    }
                }
            }
            applyBoxAppearance()
        }
    }

    private fun computeError(rawValue: String): String? {
        customValidator?.let { validator ->
            return validator(rawValue)
        }

        val trimmed = rawValue.trim()
        return when (validationType) {
            ValidationType.NONE -> null
            ValidationType.REQUIRED -> {
                when {
                    trimmed.isEmpty() -> customErrorMessage ?: context.getString(R.string.error_field_required)
                    (minLength > 0) && (trimmed.length < minLength) -> {
                        customErrorMessage ?: context.getString(R.string.error_min_length, minLength)
                    }
                    else -> null
                }
            }
            ValidationType.EMAIL -> {
                when {
                    trimmed.isEmpty() -> customErrorMessage ?: context.getString(R.string.error_field_required)
                    !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() -> {
                        customErrorMessage ?: context.getString(R.string.error_invalid_email)
                    }
                    else -> null
                }
            }
            ValidationType.PHONE -> {
                val digitsOnly = trimmed.filter(Char::isDigit)
                val validChars = trimmed.all {
                    it.isDigit() || (it == '+') || (it == '-') || (it == ' ') || (it == '(') || (it == ')')
                }
                val hasInvalidLength = digitsOnly.length !in (MIN_PHONE_DIGITS..MAX_PHONE_DIGITS)
                when {
                    trimmed.isEmpty() -> customErrorMessage ?: context.getString(R.string.error_field_required)
                    !validChars || hasInvalidLength -> {
                        customErrorMessage ?: context.getString(R.string.error_invalid_phone)
                    }
                    else -> null
                }
            }
            ValidationType.PASSWORD -> {
                val requiredLen = if (minLength > 0) minLength else DEFAULT_PASSWORD_MIN_LENGTH
                val hasLetter = rawValue.any(Char::isLetter)
                val hasDigit = rawValue.any(Char::isDigit)
                when {
                    rawValue.isEmpty() -> customErrorMessage ?: context.getString(R.string.error_field_required)
                    (rawValue.length < requiredLen) || (!hasLetter) || (!hasDigit) -> {
                        customErrorMessage ?: context.getString(R.string.error_invalid_password, requiredLen)
                    }
                    else -> null
                }
            }
        }
    }

    private fun applyValidationResult(state: VisualState, error: String?) {
        val stateChanged = (currentState != state) || (currentError != error)
        currentState = state
        currentError = error
        applyBoxAppearance()
        updateValidIconVisibility(animate = true)
        refreshMessage()
        if (stateChanged) {
            onValidationStateChanged?.invoke((error == null) && (state != VisualState.ERROR), error)
        }
    }

    private fun applyBoxAppearance() {
        val isFocused = editText.hasFocus()
        val strokeColor = when (currentState) {
            VisualState.ERROR -> errorColor
            VisualState.VALID -> validColor
            VisualState.DEFAULT -> if (isFocused) focusedBorderColor else borderColor
        }
        val strokeWidth = if (isFocused || (currentState == VisualState.ERROR)) {
            max(borderWidthPx, focusedBorderWidthPx)
        } else {
            borderWidthPx
        }

        boxDrawable.shape = GradientDrawable.RECTANGLE
        boxDrawable.cornerRadius = cornerRadiusPx
        boxDrawable.setColor(fillColor)
        boxDrawable.setStroke(strokeWidth.roundToInt().coerceAtLeast(1), strokeColor)
        applyIconTints()
    }

    private fun applyIconTints() {
        val startTint = when (currentState) {
            VisualState.ERROR -> errorColor
            VisualState.VALID -> validColor
            VisualState.DEFAULT -> {
                if (editText.hasFocus()) focusedBorderColor else ContextCompat.getColor(context, R.color.input_icon_tint)
            }
        }
        ImageViewCompat.setImageTintList(startIconView, ColorStateList.valueOf(startTint))
        ImageViewCompat.setImageTintList(validIconView, ColorStateList.valueOf(validColor))
        ImageViewCompat.setImageTintList(
            passwordToggleButton,
            ColorStateList.valueOf(ContextCompat.getColor(context, R.color.input_icon_tint)),
        )
    }

    private fun refreshMessage() {
        when {
            !currentError.isNullOrEmpty() -> {
                messageTextView.text = currentError
                messageTextView.setTextColor(errorColor)
                messageTextView.visibility = VISIBLE
            }
            !helperText.isNullOrEmpty() -> {
                messageTextView.text = helperText
                messageTextView.setTextColor(ContextCompat.getColor(context, R.color.input_helper))
                messageTextView.visibility = VISIBLE
            }
            else -> {
                messageTextView.text = ""
                messageTextView.visibility = GONE
            }
        }
    }

    private fun configureInputType() {
        val selection = editText.selectionEnd.coerceAtLeast(0)
        val savedTypeface = editText.typeface

        editText.inputType = when (validationType) {
            ValidationType.EMAIL -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            ValidationType.PHONE -> InputType.TYPE_CLASS_PHONE
            ValidationType.PASSWORD -> {
                if (isPasswordVisible) {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                } else {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
            }
            ValidationType.REQUIRED, ValidationType.NONE -> InputType.TYPE_CLASS_TEXT
        }

        editText.typeface = savedTypeface
        editText.setSelection(selection.coerceAtMost(text.length))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val autofillHint = when (validationType) {
                ValidationType.EMAIL -> AUTOFILL_HINT_EMAIL_ADDRESS
                ValidationType.PHONE -> AUTOFILL_HINT_PHONE
                ValidationType.PASSWORD -> AUTOFILL_HINT_PASSWORD
                ValidationType.REQUIRED, ValidationType.NONE -> null
            }
            if (autofillHint != null) {
                editText.importantForAutofill = IMPORTANT_FOR_AUTOFILL_YES
                editText.setAutofillHints(autofillHint)
            } else {
                editText.importantForAutofill = IMPORTANT_FOR_AUTOFILL_AUTO
            }
        }
    }

    private fun updateTrailingViews() {
        val showToggle = (validationType == ValidationType.PASSWORD) && showPasswordToggle
        if (showToggle) {
            passwordToggleButton.visibility = VISIBLE
            passwordToggleButton.setImageResource(
                if (isPasswordVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
            )
            passwordToggleButton.contentDescription = context.getString(
                if (isPasswordVisible) R.string.cd_hide_password else R.string.cd_show_password,
            )
        } else {
            passwordToggleButton.visibility = GONE
        }

        // Shift the valid checkmark left of the password toggle when both are visible.
        val validParams = validIconView.layoutParams as FrameLayout.LayoutParams
        validParams.marginEnd = if (showToggle) dpToPx(48) else dpToPx(14)
        validIconView.layoutParams = validParams

        updateValidIconVisibility(animate = false)
        updateInputPadding()
    }

    private fun updateValidIconVisibility(animate: Boolean) {
        val shouldShow = showValidIcon && (currentState == VisualState.VALID)
        if (shouldShow) {
            if (validIconView.visibility != VISIBLE) {
                validIconView.visibility = VISIBLE
                if (animate) {
                    validIconView.animate().cancel()
                    validIconView.alpha = 0f
                    validIconView.scaleX = 0.7f
                    validIconView.scaleY = 0.7f
                    validIconView.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(VALID_ICON_ANIM_MS)
                        .start()
                } else {
                    validIconView.alpha = 1f
                    validIconView.scaleX = 1f
                    validIconView.scaleY = 1f
                }
            }
        } else {
            validIconView.animate().cancel()
            validIconView.alpha = 0f
            validIconView.scaleX = 0.7f
            validIconView.scaleY = 0.7f
            validIconView.visibility = GONE
        }
        updateInputPadding()
    }

    private fun updateInputPadding() {
        val padH = resources.getDimensionPixelSize(R.dimen.input_padding_horizontal)
        val padV = resources.getDimensionPixelSize(R.dimen.input_padding_vertical)
        val padStart = if (hasStartIcon) dpToPx(46) else padH

        val showToggle = (validationType == ValidationType.PASSWORD) && showPasswordToggle
        val showingCheck = showValidIcon && (currentState == VisualState.VALID)
        val padEnd = when {
            showToggle && showingCheck -> dpToPx(76)
            showToggle -> dpToPx(48)
            showingCheck -> dpToPx(44)
            else -> padH
        }
        editText.setPaddingRelative(padStart, padV, padEnd, padV)
    }

    private fun togglePasswordVisibility() {
        isPasswordVisible = !isPasswordVisible
        configureInputType()
        updateTrailingViews()
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics,
        ).roundToInt()

    private companion object {
        const val DEFAULT_PASSWORD_MIN_LENGTH = 8
        const val MIN_PHONE_DIGITS = 10
        const val MAX_PHONE_DIGITS = 15
        const val VALID_ICON_ANIM_MS = 180L

        const val KEY_SUPER_STATE = "super_state"
        const val KEY_TEXT = "text"
        const val KEY_PASSWORD_VISIBLE = "password_visible"
        const val KEY_LOST_FOCUS_ONCE = "lost_focus_once"
        const val KEY_SUBMITTED = "submitted"
        const val KEY_ERROR = "error"
        const val KEY_VISUAL_STATE = "visual_state"
    }
}
