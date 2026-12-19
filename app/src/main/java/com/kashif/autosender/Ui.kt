package com.kashif.autosender

import android.content.Context
import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.*

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
fun Context.toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()

fun Context.tv(t: String, size: Float = 15f, bold: Boolean = false): TextView = TextView(this).apply {
    text = t
    textSize = size
    if (bold) setTypeface(typeface, Typeface.BOLD)
    setPadding(dp(4), dp(6), dp(4), dp(2))
}

fun Context.btn(t: String, onClick: () -> Unit): Button = Button(this).apply {
    text = t
    isAllCaps = false
    setOnClickListener { onClick() }
}

fun Context.et(hint: String, value: String = ""): EditText = EditText(this).apply {
    this.hint = hint
    setText(value)
}

fun Context.spacer(h: Int = 8): View = View(this).apply { layoutParams = ViewGroup.LayoutParams(1, dp(h)) }

fun Context.row(vararg v: View): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    for (x in v) addView(x, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
}

fun Context.page(): Pair<ScrollView, LinearLayout> {
    val l = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(28))
    }
    val s = ScrollView(this)
    s.addView(l)
    return Pair(s, l)
}

fun appName(k: String): String = when (k) {
    "wa" -> "WhatsApp"
    "wab" -> "WhatsApp Business"
    else -> "Telegram"
}
