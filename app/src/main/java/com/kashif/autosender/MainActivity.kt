package com.kashif.autosender

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun fmt(t: Long): String = SimpleDateFormat("EEE dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(t))

class MainActivity : Activity() {
    private lateinit var box: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Auto Sender"
        val (sv, l) = page()
        box = l
        setContentView(sv)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() { super.onResume(); render() }

    private fun render() {
        box.removeAllViews()
        box.addView(btn("＋  New schedule") { startActivity(Intent(this, EditActivity::class.java)) })
        box.addView(row(
            btn("Groups / Lists") { startActivity(Intent(this, GroupsActivity::class.java)) },
            btn("Intervals & Setup") { startActivity(Intent(this, SettingsActivity::class.java)) }
        ))
        if (SendAccessibility.instance == null) {
            val w = tv("⚠ Accessibility service is OFF. Open 'Intervals & Setup' and enable it, otherwise nothing will be sent.", 14f, true)
            w.setTextColor(Color.RED)
            box.addView(w)
        }
        val groups = Store.groups(this)
        val list = Store.scheds(this)
        if (list.isEmpty()) box.addView(tv("No schedules yet. First create a Group / List, then tap New schedule."))
        for (s in list.sortedBy { it.time }) {
            val g = groups.find { it.id == s.groupId }
            val rep = listOf("Once", "Daily", "Weekly")[s.repeat]
            var info = "${s.title}\n${appName(s.app)} → ${g?.name ?: "(group deleted)"} (${g?.items?.size ?: 0} targets)\n${fmt(s.time)} · $rep · ${if (s.enabled) "ON" else "OFF"}"
            if (s.attach.isNotEmpty()) info += "\n📎 attachment"
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.setBackgroundColor(0xFFEEEEEE.toInt())
            card.setPadding(dp(10), dp(8), dp(10), dp(8))
            card.addView(tv(info))
            card.addView(row(
                btn("Edit") { startActivity(Intent(this, EditActivity::class.java).putExtra("id", s.id)) },
                btn(if (s.enabled) "Turn off" else "Turn on") {
                    s.enabled = !s.enabled
                    if (s.enabled) Scheduler.normalize(s)
                    Store.saveScheds(this, list)
                    Scheduler.set(this, s)
                    render()
                }
            ))
            card.addView(row(
                btn("Run now") {
                    val svc = SendAccessibility.instance
                    if (svc == null) toast("Enable the Accessibility service first (Intervals & Setup).")
                    else { svc.enqueue(s.copy()); toast("Started. Leave the phone alone until the finished notification.") }
                },
                btn("Delete") {
                    AlertDialog.Builder(this).setMessage("Delete this schedule?")
                        .setPositiveButton("Delete") { _, _ ->
                            list.remove(s)
                            Store.saveScheds(this, list)
                            Scheduler.cancel(this, s.id)
                            render()
                        }.setNegativeButton("No", null).show()
                }
            ))
            box.addView(spacer(10))
            box.addView(card)
        }
    }
}
