package com.bluetooth.carremote.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 宏（录制的指令序列）仓库 */
object MacroRepo {
    private lateinit var prefs: SharedPreferences
    private val _macros = MutableStateFlow<List<Macro>>(emptyList())
    val macros: StateFlow<List<Macro>> = _macros

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("carremote_macros", Context.MODE_PRIVATE)
        _macros.value = load()
    }

    fun all(): List<Macro> = _macros.value
    fun save(macro: Macro) {
        val list = _macros.value.toMutableList()
        val idx = list.indexOfFirst { it.id == macro.id }
        if (idx >= 0) list[idx] = macro else list.add(macro)
        persist(list)
    }
    fun delete(id: String) {
        persist(_macros.value.filterNot { it.id == id })
    }
    fun rename(id: String, name: String) {
        persist(_macros.value.map { if (it.id == id) it.copy(name = name) else it })
    }
    fun newId(): String = UUID.randomUUID().toString()

    private fun persist(list: List<Macro>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id); put("name", m.name); put("createdAt", m.createdAt)
                put("steps", JSONArray().apply {
                    m.steps.forEach { s -> put(JSONObject().apply { put("delay", s.delayMs); put("data", s.data) }) }
                })
            })
        }
        prefs.edit().putString("macros", arr.toString()).apply()
        _macros.value = list
    }

    private fun load(): List<Macro> = runCatching {
        val arr = JSONArray(prefs.getString("macros", "[]")!!)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val stepsArr = o.optJSONArray("steps") ?: JSONArray()
            val steps = (0 until stepsArr.length()).map { j ->
                val s = stepsArr.getJSONObject(j)
                MacroStep(s.optLong("delay"), s.optString("data"))
            }
            Macro(o.optString("id"), o.optString("name"), steps, o.optLong("createdAt"))
        }
    }.getOrDefault(emptyList())
}
