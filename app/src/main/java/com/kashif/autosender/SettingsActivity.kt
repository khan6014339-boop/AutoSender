package com.kashif.autosender

import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout

class SettingsActivity : Activity() {
    private lateinit var box: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Intervals & Setup"
        val (sv, l) = page()
        box = l
        setContentView(sv)
    }

    override fun onResume() { super.onResume(); render() }

    private fun num(v: Int): EditText {
        val e = et("", v.toString())
        e.inputType = InputType.TYPE_CLASS_NUMBER
        return e
    }

    private fun open(i: Intent) {
        try { startActivity(i) } catch (e: Exception) { toast("Could not open this screen on your phone.") }
    }

    private fun render() {
        box.removeAllViews()
        val cfg = Store.cfg(this)
        val on = SendAccessibility.instance != null
        box.addView(tv("Accessibility service: " + if (on) "ON ✅" else "OFF ❌", 16f, true))
        box.addView(btn("1. Enable Accessibility (find 'Auto Sender')") { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        box.addView(btn("2. Allow 'Display over other apps'") {
            open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        box.addView(btn("3. Disable battery optimisation") {
            open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        })
        box.addView(btn("4. Allow exact alarms (Android 12+)") {
            if (Build.VERSION.SDK_INT >= 31) {
                val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
                if (am.canScheduleExactAlarms()) toast("Already allowed")
                else open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            } else toast("Not needed on this Android version")
        })
        box.addView(spacer(14))
        box.addView(tv("Intervals (anti-block gaps)", 17f, true))
        val a = num(cfg.gapMin); val bb = num(cfg.gapMax); val c = num(cfg.batch); val d = num(cfg.pauseMin)
        box.addView(tv("Gap between two messages: minimum seconds", 13f)); box.addView(a)
        box.addView(tv("Gap between two messages: maximum seconds (a random value in between is used)", 13f)); box.addView(bb)
        box.addView(tv("Messages per batch (a longer pause comes after this many)", 13f)); box.addView(c)
        box.addView(tv("Pause after each batch (minutes)", 13f)); box.addView(d)
        box.addView(btn("Save intervals") {
            val n = Cfg(
                a.text.toString().toIntOrNull() ?: 30,
                bb.text.toString().toIntOrNull() ?: 90,
                (c.text.toString().toIntOrNull() ?: 5).coerceAtLeast(1),
                d.text.toString().toIntOrNull() ?: 5
            )
            if (n.gapMax < n.gapMin) n.gapMax = n.gapMin
            Store.saveCfg(this, n)
            toast("Saved")
            render()
        })
        box.addView(spacer(14))
        box.addView(tv("Tips: keep the phone charged, and it must have no PIN/pattern lock at send time (or be unlocked), because the app presses buttons on screen. Use long gaps (30 to 90 seconds or more) to lower the risk of WhatsApp restrictions.", 13f))
    }
}
