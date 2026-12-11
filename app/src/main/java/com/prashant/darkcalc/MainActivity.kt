package com.prashant.darkcalc

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var tvDisplay: TextView
    private lateinit var tvExpression: TextView
    private lateinit var btnClear: TextView

    private lateinit var operatorButtons: Map<String, TextView>

    private var currentInput = "0"
    private var previousValue: BigDecimal? = null
    private var pendingOperator: String? = null
    private var resetOnNextDigit = false
    private var activeOperator: String? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvDisplay = findViewById(R.id.tvDisplay)
        tvExpression = findViewById(R.id.tvExpression)
        btnClear = findViewById(R.id.btnClear)

        operatorButtons = mapOf(
            "÷" to findViewById(R.id.btnDivide),
            "×" to findViewById(R.id.btnMultiply),
            "-" to findViewById(R.id.btnMinus),
            "+" to findViewById(R.id.btnPlus)
        )

        setupNumberButtons()
        setupFunctionButtons()
        setupOperatorButtons()
        setupSwipeBackspace()
        updateDisplay()
    }

    private fun setupNumberButtons() {
        val numberIds = mapOf(
            R.id.btn0 to "0",
            R.id.btn1 to "1",
            R.id.btn2 to "2",
            R.id.btn3 to "3",
            R.id.btn4 to "4",
            R.id.btn5 to "5",
            R.id.btn6 to "6",
            R.id.btn7 to "7",
            R.id.btn8 to "8",
            R.id.btn9 to "9"
        )

        for ((id, digit) in numberIds) {
            findViewById<TextView>(id).setOnClickListener {
                onDigitPressed(digit)
            }
        }

        findViewById<TextView>(R.id.btnDot).setOnClickListener {
            onDotPressed()
        }
    }

    private fun setupFunctionButtons() {
        btnClear.setOnClickListener {
            onClearPressed()
        }

        findViewById<TextView>(R.id.btnPlusMinus).setOnClickListener {
            onPlusMinusPressed()
        }

        findViewById<TextView>(R.id.btnPercent).setOnClickListener {
            onPercentPressed()
        }
    }

    private fun setupOperatorButtons() {
        for ((op, button) in operatorButtons) {
            button.setOnClickListener {
                onOperatorPressed(op)
            }
        }

        findViewById<TextView>(R.id.btnEquals).setOnClickListener {
            onEqualsPressed()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupSwipeBackspace() {
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 != null && abs(e2.x - e1.x) > 60 && abs(velocityX) > 100) {
                    backspace()
                    return true
                }
                return false
            }
        })

        tvDisplay.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }
    }

    private fun backspace() {
        if (resetOnNextDigit || currentInput == "Error") return
        currentInput = if (currentInput.length <= 1 || (currentInput.length == 2 && currentInput.startsWith("-"))) {
            "0"
        } else {
            currentInput.dropLast(1)
        }
        updateClearButtonLabel()
        updateDisplay()
    }

    private fun onDigitPressed(digit: String) {
        clearOperatorHighlight()
        if (resetOnNextDigit || currentInput == "Error") {
            currentInput = digit
            resetOnNextDigit = false
        } else {
            if (currentInput == "0") {
                currentInput = digit
            } else if (currentInput.replace("-", "").replace(".", "").length < 12) {
                currentInput += digit
            }
        }
        updateClearButtonLabel()
        updateDisplay()
    }

    private fun onDotPressed() {
        clearOperatorHighlight()
        if (resetOnNextDigit || currentInput == "Error") {
            currentInput = "0."
            resetOnNextDigit = false
        } else if (!currentInput.contains(".")) {
            currentInput += "."
        }
        updateClearButtonLabel()
        updateDisplay()
    }

    private fun onClearPressed() {
        if (btnClear.text == "C") {
            currentInput = "0"
            btnClear.text = "AC"
            if (pendingOperator != null) {
                highlightOperator(pendingOperator!!)
            }
        } else {
            currentInput = "0"
            previousValue = null
            pendingOperator = null
            resetOnNextDigit = false
            tvExpression.text = ""
            clearOperatorHighlight()
        }
        updateDisplay()
    }

    private fun onPlusMinusPressed() {
        if (currentInput == "Error" || currentInput == "0") return
        currentInput = if (currentInput.startsWith("-")) {
            currentInput.substring(1)
        } else {
            "-$currentInput"
        }
        updateDisplay()
    }

    private fun onPercentPressed() {
        if (currentInput == "Error") return
        val value = currentInput.toBigDecimalOrNull() ?: return
        val result = value.divide(BigDecimal(100), 10, RoundingMode.HALF_UP).stripTrailingZeros()
        currentInput = result.toPlainString()
        updateDisplay()
    }

    private fun onOperatorPressed(operator: String) {
        if (currentInput == "Error") return
        val inputVal = currentInput.toBigDecimalOrNull() ?: return

        if (previousValue != null && pendingOperator != null && !resetOnNextDigit) {
            val result = calculate(previousValue!!, inputVal, pendingOperator!!)
            if (result == null) {
                showError()
                return
            }
            previousValue = result
            currentInput = formatPlain(result)
            updateDisplay()
        } else {
            previousValue = inputVal
        }

        pendingOperator = operator
        resetOnNextDigit = true
        tvExpression.text = "${formatWithCommas(formatPlain(previousValue!!))} $operator"
        highlightOperator(operator)
    }

    private fun onEqualsPressed() {
        if (previousValue == null || pendingOperator == null || currentInput == "Error") return
        val secondVal = currentInput.toBigDecimalOrNull() ?: return

        val exprText = "${formatWithCommas(formatPlain(previousValue!!))} $pendingOperator ${formatWithCommas(currentInput)}"
        val result = calculate(previousValue!!, secondVal, pendingOperator!!)

        clearOperatorHighlight()
        if (result == null) {
            showError()
            return
        }

        tvExpression.text = exprText
        currentInput = formatPlain(result)
        previousValue = null
        pendingOperator = null
        resetOnNextDigit = true
        updateDisplay()
    }

    private fun calculate(a: BigDecimal, b: BigDecimal, op: String): BigDecimal? {
        return try {
            when (op) {
                "+" -> a.add(b, MathContext.DECIMAL64)
                "-" -> a.subtract(b, MathContext.DECIMAL64)
                "×" -> a.multiply(b, MathContext.DECIMAL64)
                "÷" -> {
                    if (b.compareTo(BigDecimal.ZERO) == 0) null
                    else a.divide(b, 10, RoundingMode.HALF_UP)
                }
                else -> b
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun formatPlain(bd: BigDecimal): String {
        val stripped = bd.stripTrailingZeros()
        return if (stripped.compareTo(BigDecimal.ZERO) == 0) "0" else stripped.toPlainString()
    }

    private fun formatWithCommas(raw: String): String {
        if (raw == "Error") return raw
        val isNegative = raw.startsWith("-")
        val unsigned = if (isNegative) raw.substring(1) else raw
        val parts = unsigned.split(".")
        val intPart = parts[0]
        val decPart = if (parts.size > 1) ".${parts[1]}" else ""

        val num = intPart.toLongOrNull()
        val formattedInt = if (num != null) {
            val symbols = DecimalFormatSymbols(Locale.US)
            DecimalFormat("#,###", symbols).format(num)
        } else {
            intPart
        }
        return (if (isNegative) "-" else "") + formattedInt + decPart
    }

    private fun updateDisplay() {
        tvDisplay.text = formatWithCommas(currentInput)
    }

    private fun updateClearButtonLabel() {
        btnClear.text = if (currentInput != "0") "C" else "AC"
    }

    private fun highlightOperator(op: String) {
        clearOperatorHighlight()
        activeOperator = op
        operatorButtons[op]?.apply {
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_btn_operator_active)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.btn_operator_bg))
        }
    }

    private fun clearOperatorHighlight() {
        activeOperator?.let { op ->
            operatorButtons[op]?.apply {
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_btn_operator)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_white))
            }
        }
        activeOperator = null
    }

    private fun showError() {
        currentInput = "Error"
        previousValue = null
        pendingOperator = null
        resetOnNextDigit = true
        tvExpression.text = ""
        btnClear.text = "AC"
        clearOperatorHighlight()
        updateDisplay()
    }
}
