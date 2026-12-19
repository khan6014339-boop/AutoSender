package com.kashif.autosender

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.Executors
import kotlin.random.Random

class SendAccessibility : AccessibilityService() {
    companion object {
        @Volatile var instance: SendAccessibility? = null
        val PKGS = setOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger")
    }

    private val exec = Executors.newSingleThreadExecutor()

    @Volatile private var done = false
    @Volatile private var stage = 0
    @Volatile private var direct = false
    @Volatile private var target = ""

    override fun onServiceConnected() { instance = this }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { instance = null; super.onDestroy() }

    fun enqueue(s: Sched) {
        exec.execute {
            try { run(s) } catch (e: Exception) { Notif.show(this, "Auto Sender error", e.message ?: "unknown") }
        }
    }

    private fun run(s: Sched) {
        val g = Store.groups(this).find { it.id == s.groupId } ?: return
        val cfg = Store.cfg(this)
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val cpu = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autosender:cpu")
        cpu.acquire(8 * 60 * 60 * 1000L)
        var sent = 0
        var failed = 0
        try {
            for ((idx, item) in g.items.withIndex()) {
                if (sendOne(pm, s, g, item)) sent++ else failed++
                if (idx == g.items.lastIndex) break
                val lo = minOf(cfg.gapMin, cfg.gapMax)
                val hi = maxOf(cfg.gapMin, cfg.gapMax)
                Thread.sleep(Random.nextInt(lo, hi + 1) * 1000L)
                if (cfg.batch > 0 && (idx + 1) % cfg.batch == 0) Thread.sleep(cfg.pauseMin * 60_000L)
            }
        } finally {
            if (cpu.isHeld) cpu.release()
        }
        Notif.show(this, "Auto Sender finished", "${s.title}: $sent sent, $failed failed")
    }

    @Suppress("DEPRECATION")
    private fun sendOne(pm: PowerManager, s: Sched, g: Group, item: String): Boolean {
        val pkg = when (s.app) { "wab" -> "com.whatsapp.w4b"; "tg" -> "org.telegram.messenger"; else -> "com.whatsapp" }
        direct = g.type == "NUMBERS" && s.app != "tg"
        target = item
        stage = 0
        done = false
        val screen = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
            "autosender:screen"
        )
        screen.acquire(3 * 60 * 1000L)
        try {
            try {
                startActivity(buildIntent(s, pkg, item))
            } catch (e: Exception) {
                return false
            }
            var n = 0
            while (!done && n < 65) {
                Thread.sleep(700)
                try { step() } catch (e: Exception) {}
                n++
            }
            val ok = done
            if (ok) Thread.sleep(2500)
            performGlobalAction(GLOBAL_ACTION_HOME)
            Thread.sleep(1500)
            return ok
        } finally {
            if (screen.isHeld) screen.release()
        }
    }

    private fun buildIntent(s: Sched, pkg: String, item: String): Intent {
        val hasAtt = s.attach.isNotEmpty()
        val i: Intent
        if (direct && !hasAtt) {
            val num = item.filter { it.isDigit() }
            i = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$num?text=" + Uri.encode(s.text)))
        } else {
            i = Intent(Intent.ACTION_SEND)
            if (hasAtt) {
                val u = Uri.parse(s.attach)
                i.type = contentResolver.getType(u) ?: "*/*"
                i.putExtra(Intent.EXTRA_STREAM, u)
                if (s.text.isNotEmpty()) i.putExtra(Intent.EXTRA_TEXT, s.text)
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else {
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, s.text)
            }
            if (direct) i.putExtra("jid", item.filter { it.isDigit() } + "@s.whatsapp.net")
        }
        i.setPackage(pkg)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return i
    }

    // ---- screen automation ----
    private fun step() {
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() !in PKGS) return

        if (direct || stage == 1) {
            val b = find(root) { isSend(it) }
            if (b != null && click(b)) done = true
            return
        }
        val t = target.trim()
        val hit = find(root) { !isEdit(it) && it.text?.toString()?.trim().equals(t, true) }
        if (hit != null) {
            if (click(hit)) stage = 1
            return
        }
        val edit = find(root) { isEdit(it) }
        if (edit != null) {
            if (edit.text?.toString() != t) {
                val b = Bundle()
                b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, t)
                edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)
            }
            return
        }
        val search = find(root) { isSearch(it) }
        if (search != null) click(search)
    }

    private fun isEdit(n: AccessibilityNodeInfo): Boolean = n.className?.toString()?.contains("EditText") == true

    private fun isSend(n: AccessibilityNodeInfo): Boolean {
        val t = n.text?.toString()
        val d = n.contentDescription?.toString()
        val id = n.viewIdResourceName ?: ""
        val match = t.equals("Send", true) || d.equals("Send", true) || id.endsWith(":id/send")
        return match && n.isVisibleToUser
    }

    private fun isSearch(n: AccessibilityNodeInfo): Boolean {
        val d = n.contentDescription?.toString()
        val id = n.viewIdResourceName ?: ""
        return d.equals("Search", true) || id.endsWith("menuitem_search") || id.endsWith("search_button")
    }

    private fun find(n: AccessibilityNodeInfo?, p: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (n == null) return null
        if (p(n)) return n
        for (i in 0 until n.childCount) {
            val r = find(n.getChild(i), p)
            if (r != null) return r
        }
        return null
    }

    private fun click(n: AccessibilityNodeInfo): Boolean {
        var c: AccessibilityNodeInfo? = n
        while (c != null) {
            if (c.isClickable) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            c = c.parent
        }
        return false
    }
}
