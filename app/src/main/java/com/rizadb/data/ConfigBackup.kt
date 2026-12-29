package com.rizadb.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON backup of app settings (incl. per-game configs) + shell history/favorites. */
object ConfigBackup {

    data class Parsed(
        val settings: Map<String, Any>,
        val history: List<String>,
        val favorites: List<Pair<String, String>>,
    )

    fun exportJson(
        settings: Map<String, Any>,
        history: List<String>,
        favorites: List<Pair<String, String>>,
    ): String {
        val root = JSONObject()
        root.put("version", 1)
        val s = JSONObject()
        for ((key, value) in settings) s.put(key, value)
        root.put("settings", s)
        root.put("history", JSONArray(history))
        val fav = JSONArray()
        for ((name, cmd) in favorites) fav.put(JSONObject().put("name", name).put("cmd", cmd))
        root.put("favorites", fav)
        return root.toString(2)
    }

    fun parse(json: String): Parsed {
        val root = JSONObject(json)
        val settings = HashMap<String, Any>()
        root.optJSONObject("settings")?.let { obj ->
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value: Any = when (val raw = obj.opt(key)) {
                    is Int -> raw
                    is Long -> raw.toInt()
                    is Double -> raw.toFloat()
                    is Boolean -> raw
                    is String -> raw
                    else -> continue
                }
                settings[key] = value
            }
        }
        val history = ArrayList<String>()
        root.optJSONArray("history")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotEmpty() }?.let { history.add(it) }
            }
        }
        val favorites = ArrayList<Pair<String, String>>()
        root.optJSONArray("favorites")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name")
                val cmd = o.optString("cmd")
                if (name.isNotEmpty() && cmd.isNotEmpty()) favorites.add(name to cmd)
            }
        }
        return Parsed(settings, history, favorites)
    }
}
