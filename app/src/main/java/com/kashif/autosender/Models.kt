package com.kashif.autosender

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** type: GROUP, CHANNEL or NUMBERS. items = exact names (GROUP/CHANNEL) or phone numbers with country code (NUMBERS). */
data class Group(val id: String, var name: String, var type: String, var items: MutableList<String>)

/** app: wa, wab or tg. repeat: 0 once, 1 daily, 2 weekly. */
data class Sched(
    val id: String, var title: String, var text: String, var attach: String, var app: String,
    var groupId: String, var time: Long, var repeat: Int, var enabled: Boolean
)

data class Cfg(var gapMin: Int, var gapMax: Int, var batch: Int, var pauseMin: Int)

object Store {
    private fun sp(c: Context) = c.getSharedPreferences("autosender", Context.MODE_PRIVATE)
    fun newId(): String = UUID.randomUUID().toString()

    fun groups(c: Context): MutableList<Group> {
        val a = JSONArray(sp(c).getString("groups", "[]"))
        val out = mutableListOf<Group>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val arr = o.getJSONArray("items")
            val items = mutableListOf<String>()
            for (j in 0 until arr.length()) items.add(arr.getString(j))
            out.add(Group(o.getString("id"), o.getString("name"), o.getString("type"), items))
        }
        return out
    }

    fun saveGroups(c: Context, l: List<Group>) {
        val a = JSONArray()
        for (g in l) a.put(JSONObject().put("id", g.id).put("name", g.name).put("type", g.type).put("items", JSONArray(g.items)))
        sp(c).edit().putString("groups", a.toString()).apply()
    }

    fun scheds(c: Context): MutableList<Sched> {
        val a = JSONArray(sp(c).getString("scheds", "[]"))
        val out = mutableListOf<Sched>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            out.add(
                Sched(
                    o.getString("id"), o.getString("title"), o.getString("text"), o.optString("attach", ""),
                    o.getString("app"), o.getString("groupId"), o.getLong("time"), o.getInt("repeat"), o.getBoolean("enabled")
                )
            )
        }
        return out
    }

    fun saveScheds(c: Context, l: List<Sched>) {
        val a = JSONArray()
        for (s in l) a.put(
            JSONObject().put("id", s.id).put("title", s.title).put("text", s.text).put("attach", s.attach)
                .put("app", s.app).put("groupId", s.groupId).put("time", s.time).put("repeat", s.repeat).put("enabled", s.enabled)
        )
        sp(c).edit().putString("scheds", a.toString()).apply()
    }

    fun cfg(c: Context): Cfg {
        val p = sp(c)
        return Cfg(p.getInt("gmin", 30), p.getInt("gmax", 90), p.getInt("batch", 5), p.getInt("pause", 5))
    }

    fun saveCfg(c: Context, f: Cfg) {
        sp(c).edit().putInt("gmin", f.gapMin).putInt("gmax", f.gapMax).putInt("batch", f.batch).putInt("pause", f.pauseMin).apply()
    }
}
