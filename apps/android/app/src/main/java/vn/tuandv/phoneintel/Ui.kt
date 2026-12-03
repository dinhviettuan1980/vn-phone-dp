package vn.tuandv.phoneintel

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Tiny programmatic-layout helpers (no AndroidX / XML layouts needed). */
fun Context.dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

fun Context.vbox(padding: Int = 16): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
}

fun Context.card(): LinearLayout = vbox(14).apply {
    background = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setColor(0x14808080)
    }
    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
}

fun Context.text(s: CharSequence, sizeSp: Float = 15f, bold: Boolean = false, secondary: Boolean = false): TextView =
    TextView(this).apply {
        text = s
        textSize = sizeSp
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (secondary) alpha = 0.65f
        setPadding(0, dp(3), 0, dp(3))
    }

fun LinearLayout.add(vararg views: View): LinearLayout { views.forEach { addView(it) }; return this }
