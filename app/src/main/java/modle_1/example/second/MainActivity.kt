package modle_1.example.second

import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.ScrollView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import modle_1.example.second.components.StylizedButton
import modle_1.example.second.components.ValidatedInputField
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    private lateinit var formScrollView: ScrollView
    private lateinit var cardButtons: View
    private lateinit var cardInputs: View
    private lateinit var tvFooter: View
    private lateinit var btnFilled: StylizedButton
    private lateinit var btnOutline: StylizedButton
    private lateinit var btnSubmit: StylizedButton
    private lateinit var inputEmail: ValidatedInputField
    private lateinit var inputPhone: ValidatedInputField
    private lateinit var inputPassword: ValidatedInputField
    private var isFilledButtonGreen: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        isFilledButtonGreen = savedInstanceState?.getBoolean(KEY_FILLED_GREEN, false) ?: false

        configureSystemBars()
        bindViews()
        applyFilledButtonState(animate = false)
        setupListeners()

        if (savedInstanceState == null) {
            playEntranceAnimation()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FILLED_GREEN, isFilledButtonGreen)
    }

    private fun configureSystemBars() {
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        // Hero header uses a rich indigo gradient in both light and dark themes.
        insetsController.isAppearanceLightStatusBars = false
        val isNightMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        insetsController.isAppearanceLightNavigationBars = !isNightMode

        val root = findViewById<View>(R.id.main)
        val heroHeader = findViewById<View>(R.id.heroHeader)
        val scrollView = findViewById<View>(R.id.formScrollView)
        val baseHeroTop = heroHeader.paddingTop
        val baseHeroStart = heroHeader.paddingStart
        val baseHeroEnd = heroHeader.paddingEnd
        val baseHeroBottom = heroHeader.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            heroHeader.setPaddingRelative(
                baseHeroStart + bars.left,
                baseHeroTop + bars.top,
                baseHeroEnd + bars.right,
                baseHeroBottom,
            )
            scrollView.setPadding(bars.left, 0, bars.right, max(bars.bottom, ime.bottom))
            insets
        }
    }

    private fun bindViews() {
        formScrollView = findViewById(R.id.formScrollView)
        cardButtons = findViewById(R.id.cardButtons)
        cardInputs = findViewById(R.id.cardInputs)
        tvFooter = findViewById(R.id.tvFooter)
        btnFilled = findViewById(R.id.btnFilled)
        btnOutline = findViewById(R.id.btnOutline)
        btnSubmit = findViewById(R.id.btnSubmit)
        inputEmail = findViewById(R.id.inputEmail)
        inputPhone = findViewById(R.id.inputPhone)
        inputPassword = findViewById(R.id.inputPassword)
    }

    private fun setupListeners() {
        btnFilled.setOnClickListener {
            isFilledButtonGreen = !isFilledButtonGreen
            applyFilledButtonState(animate = true)
            showMessage(
                getString(
                    if (isFilledButtonGreen) R.string.msg_filled_green else R.string.msg_filled_reset,
                ),
            )
        }

        btnOutline.setOnClickListener {
            showMessage(getString(R.string.msg_outline_clicked))
        }

        inputEmail.setImeOptions(EditorInfo.IME_ACTION_NEXT)
        inputEmail.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                inputPhone.requestInputFocus()
                true
            } else {
                false
            }
        }

        inputPhone.setImeOptions(EditorInfo.IME_ACTION_NEXT)
        inputPhone.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_NEXT) {
                inputPassword.requestInputFocus()
                true
            } else {
                false
            }
        }

        inputPassword.setImeOptions(EditorInfo.IME_ACTION_DONE)
        inputPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitForm()
                true
            } else {
                false
            }
        }

        btnSubmit.setOnClickListener {
            submitForm()
        }
    }

    private fun applyFilledButtonState(animate: Boolean) {
        val targetColor = ContextCompat.getColor(
            this,
            if (isFilledButtonGreen) R.color.button_filled_green else R.color.indigo_primary,
        )
        if (animate) {
            btnFilled.setFillColorAnimated(targetColor)
        } else {
            btnFilled.fillColor = targetColor
        }
        btnFilled.text = getString(
            if (isFilledButtonGreen) R.string.btn_filled_active_label else R.string.btn_filled_label,
        )
    }

    private fun playEntranceAnimation() {
        val interpolator = DecelerateInterpolator()
        val slidePx = 24f * resources.displayMetrics.density
        listOf(cardButtons, cardInputs, tvFooter).forEachIndexed { index, view ->
            view.alpha = 0f
            view.translationY = slidePx
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(index * 70L)
                .setDuration(320L)
                .setInterpolator(interpolator)
                .start()
        }
    }

    private fun submitForm() {
        // Validate every field so all errors are displayed together.
        val isEmailValid = inputEmail.validate()
        val isPhoneValid = inputPhone.validate()
        val isPasswordValid = inputPassword.validate()

        if (!isEmailValid || !isPhoneValid || !isPasswordValid) {
            val firstInvalidField = when {
                !isEmailValid -> inputEmail
                !isPhoneValid -> inputPhone
                else -> inputPassword
            }
            firstInvalidField.requestInputFocus()
            formScrollView.post {
                formScrollView.smoothScrollTo(0, cardInputs.top + firstInvalidField.top)
            }
            showMessage(getString(R.string.msg_form_invalid))
            return
        }

        hideKeyboard()
        val email = inputEmail.text.trim()
        val phone = inputPhone.text.trim()
        val passwordLength = inputPassword.text.length
        val maskedPassword = "\u2022".repeat(passwordLength)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.dialog_submitted_title)
            .setMessage(
                getString(
                    R.string.dialog_submitted_message,
                    email,
                    phone,
                    maskedPassword,
                    passwordLength,
                ),
            )
            .setPositiveButton(R.string.dialog_ok, null)
            .setNegativeButton(R.string.dialog_clear_form) { _, _ ->
                clearForm()
            }
            .show()
    }

    private fun clearForm() {
        inputEmail.clear()
        inputPhone.clear()
        inputPassword.clear()
        showMessage(getString(R.string.msg_form_cleared))
    }

    private fun hideKeyboard() {
        val imm = getSystemService(InputMethodManager::class.java)
        val focused = currentFocus ?: window.decorView
        imm?.hideSoftInputFromWindow(focused.windowToken, 0)
        focused.clearFocus()
    }

    private fun showMessage(message: String) {
        Snackbar.make(findViewById(R.id.main), message, Snackbar.LENGTH_SHORT).show()
    }

    private companion object {
        const val KEY_FILLED_GREEN = "filled_button_green"
    }
}
