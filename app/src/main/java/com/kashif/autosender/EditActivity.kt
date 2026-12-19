package com.kashif.autosender

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar

class EditActivity : Activity() {
    private var attach = ""
    private val cal: Calendar = Calendar.getInstance()
    private lateinit var attLbl: TextView
    private lateinit var dateB: Button
    private lateinit var timeB: Button

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Schedule"
        val (sv, l) = page()
        setContentView(sv)
        val id = intent.getStringExtra("id")
        val s = Store.scheds(this).find { it.id == id }
        val groups = Store.groups(this)
        attach = s?.attach ?: ""
        cal.timeInMillis = s?.time ?: (System.currentTimeMillis() + 5 * 60000L)
        cal.set(Calendar.SECOND, 0)

        val tTitle = et("Title (e.g. Morning greeting)", s?.title ?: "")
        val tText = et("Message text", s?.text ?: "")
        tText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        tText.minLines = 4
        tText.gravity = Gravity.TOP

        val apps = listOf("wa", "wab", "tg")
        val appSp = Spinner(this)
        appSp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, apps.map { appName(it) })
        appSp.setSelection(apps.indexOf(s?.app ?: "wa").coerceAtLeast(0))

        val grpSp = Spinner(this)
        grpSp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, groups.map { "${it.name} (${it.items.size})" })
        val gi = groups.indexOfFirst { it.id == s?.groupId }
        if (gi >= 0) grpSp.setSelection(gi)

        val repSp = Spinner(this)
        repSp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Send once", "Repeat daily", "Repeat weekly"))
        repSp.setSelection(s?.repeat ?: 0)

        dateB = btn("") {
            DatePickerDialog(this, { _, y, m, d -> cal.set(y, m, d); refresh() },
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
        timeB = btn("") {
            TimePickerDialog(this, { _, h, mi -> cal.set(Calendar.HOUR_OF_DAY, h); cal.set(Calendar.MINUTE, mi); cal.set(Calendar.SECOND, 0); refresh() },
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }
        attLbl = tv("")

        l.addView(tv("Title", 13f)); l.addView(tTitle)
        l.addView(tv("Message", 13f)); l.addView(tText)
        l.addView(tv("Attachment (image / PDF / video)", 13f))
        l.addView(row(
            btn("📎 Attach file") {
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
                i.addCategory(Intent.CATEGORY_OPENABLE)
                i.type = "*/*"
                i.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "application/pdf", "video/*"))
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                startActivityForResult(i, 7)
            },
            btn("Remove") { attach = ""; showAtt() }
        ))
        l.addView(attLbl)
        l.addView(tv("Send with", 13f)); l.addView(appSp)
        l.addView(tv("Send to (Group / Channel / Numbers list)", 13f))
        if (groups.isEmpty()) l.addView(tv("No groups yet. Go back and create one in 'Groups / Lists'."))
        l.addView(grpSp)
        l.addView(tv("Date and time", 13f))
        l.addView(row(dateB, timeB))
        l.addView(tv("Repeat", 13f)); l.addView(repSp)
        l.addView(spacer(14))
        l.addView(btn("Save schedule") {
            if (groups.isEmpty()) { toast("Create a group / list first"); return@btn }
            val text = tText.text.toString().trim()
            if (text.isEmpty() && attach.isEmpty()) { toast("Enter a message or attach a file"); return@btn }
            val ns = Sched(
                s?.id ?: Store.newId(), tTitle.text.toString().ifBlank { "Schedule" }, text, attach,
                apps[appSp.selectedItemPosition], groups[grpSp.selectedItemPosition].id,
                cal.timeInMillis, repSp.selectedItemPosition, true
            )
            Scheduler.normalize(ns)
            if (ns.time <= System.currentTimeMillis()) { toast("Please pick a future time"); return@btn }
            val all = Store.scheds(this)
            val idx = all.indexOfFirst { it.id == ns.id }
            if (idx >= 0) all[idx] = ns else all.add(ns)
            Store.saveScheds(this, all)
            Scheduler.set(this, ns)
            toast("Saved. Next send: " + fmt(ns.time))
            finish()
        })
        refresh()
        showAtt()
    }

    private fun refresh() {
        dateB.text = "📅 " + SimpleDateFormat("EEE dd MMM yyyy").format(cal.time)
        timeB.text = "⏰ " + SimpleDateFormat("hh:mm a").format(cal.time)
    }

    private fun showAtt() {
        attLbl.text = if (attach.isEmpty()) "No attachment" else "📎 " + nameOf(Uri.parse(attach))
    }

    private fun nameOf(u: Uri): String {
        try {
            contentResolver.query(u, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (i >= 0) return c.getString(i)
                }
            }
        } catch (e: Exception) {}
        return u.lastPathSegment ?: "file"
    }

    override fun onActivityResult(r: Int, res: Int, d: Intent?) {
        super.onActivityResult(r, res, d)
        val u = d?.data
        if (r == 7 && res == RESULT_OK && u != null) {
            try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Exception) {}
            attach = u.toString()
            showAtt()
        }
    }
}
