package com.kashif.autosender

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*

class GroupsActivity : Activity() {
    private lateinit var box: LinearLayout
    private val types = listOf("GROUP", "CHANNEL", "NUMBERS")
    private val typeNames = listOf("Group (WhatsApp / Telegram)", "Channel", "List of numbers")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Groups / Lists"
        val (sv, l) = page()
        box = l
        setContentView(sv)
    }

    override fun onResume() { super.onResume(); render() }

    private fun render() {
        box.removeAllViews()
        box.addView(btn("＋  New group / list") { edit(null) })
        box.addView(tv("A group here is just a named list of targets. Groups and channels: type the EXACT name as it appears in the app. Numbers: full number with country code, for example 923001234567.", 13f))
        val all = Store.groups(this)
        for (g in all) {
            box.addView(spacer(8))
            box.addView(tv("${g.name}\n${typeNames[types.indexOf(g.type).coerceAtLeast(0)]} · ${g.items.size} targets", 15f, true))
            box.addView(row(
                btn("Edit") { edit(g) },
                btn("Delete") {
                    AlertDialog.Builder(this).setMessage("Delete '${g.name}'?")
                        .setPositiveButton("Delete") { _, _ ->
                            all.remove(g); Store.saveGroups(this, all); render()
                        }.setNegativeButton("No", null).show()
                }
            ))
        }
    }

    private fun edit(g: Group?) {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.setPadding(dp(16), dp(8), dp(16), dp(8))
        val n = et("Name (e.g. Family groups)", g?.name ?: "")
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, typeNames)
        sp.setSelection(types.indexOf(g?.type ?: "GROUP").coerceAtLeast(0))
        val items = et("One per line", g?.items?.joinToString("\n") ?: "")
        items.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        items.minLines = 5
        items.gravity = Gravity.TOP
        l.addView(n); l.addView(sp)
        l.addView(tv("Targets, one per line: exact group/channel names, or numbers with country code.", 12f))
        l.addView(items)
        val sv = ScrollView(this)
        sv.addView(l)
        AlertDialog.Builder(this).setTitle(if (g == null) "New group / list" else "Edit").setView(sv)
            .setPositiveButton("Save") { _, _ ->
                val list = items.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                val all = Store.groups(this)
                if (n.text.toString().isBlank() || list.isEmpty()) {
                    toast("Name and at least one target are required")
                } else if (g == null) {
                    all.add(Group(Store.newId(), n.text.toString().trim(), types[sp.selectedItemPosition], list))
                } else {
                    val x = all.find { it.id == g.id }
                    if (x != null) { x.name = n.text.toString().trim(); x.type = types[sp.selectedItemPosition]; x.items = list }
                }
                Store.saveGroups(this, all)
                render()
            }.setNegativeButton("Cancel", null).show()
    }
}
