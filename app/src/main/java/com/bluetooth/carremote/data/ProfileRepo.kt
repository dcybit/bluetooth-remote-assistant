package com.bluetooth.carremote.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** 遥控配置仓库：持久化用户配置，首次启动写入内置默认配置 */
object ProfileRepo {
    private lateinit var prefs: SharedPreferences

    private val _profiles = MutableStateFlow<List<RemoteProfile>>(emptyList())
    val profiles: StateFlow<List<RemoteProfile>> = _profiles

    private const val KEY = "profiles"

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("carremote_profiles", Context.MODE_PRIVATE)
        val loaded = runCatching { parse(prefs.getString(KEY, null)) }.getOrDefault(emptyList())
        _profiles.value = if (loaded.isEmpty()) defaults() else loaded
    }

    fun save(profile: RemoteProfile) {
        val list = _profiles.value.toMutableList()
        val idx = list.indexOfFirst { it.id == profile.id }
        if (idx >= 0) list[idx] = profile else list.add(profile)
        _profiles.value = list
        persist(list)
    }

    fun delete(id: String) {
        val list = _profiles.value.filterNot { it.id == id }
        _profiles.value = list
        persist(list)
    }

    fun get(id: String): RemoteProfile? = _profiles.value.firstOrNull { it.id == id }

    fun newId(): String = "p_" + UUID.randomUUID().toString().take(8)

    fun newIdForComponent(): String = "c_" + UUID.randomUUID().toString().take(8)

    private fun persist(list: List<RemoteProfile>) {
        prefs.edit().putString(KEY, toJson(list).toString()).apply()
    }

    // ---------------- 默认配置（已清空，全部由用户自定义） ----------------
    private fun defaults(): List<RemoteProfile> = emptyList()

    // ---------------- JSON ----------------
    private fun toJson(list: List<RemoteProfile>): JSONArray = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("landscape", p.landscape)
                put("builtin", p.builtin)
                put("components", JSONArray().apply {
                    p.components.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("kind", c.kind.name)
                            put("label", c.label)
                            put("cmd", c.cmd)
                            put("cmdLong", c.cmdLong)
                            if (!c.macroId.isNullOrEmpty()) put("macroId", c.macroId)
                            put("deadzone", c.deadzone)
                            put("rateMs", c.rateMs)
                            put("fixed", c.fixed)
                            put("x", c.x.toDouble())
                            put("y", c.y.toDouble())
                            put("size", c.size)
                        })
                    }
                })
            })
        }
    }

    private fun parse(s: String?): List<RemoteProfile> {
        if (s.isNullOrBlank()) return emptyList()
        val arr = JSONArray(s)
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val comps = o.optJSONArray("components") ?: JSONArray()
            RemoteProfile(
                id = o.optString("id"),
                name = o.optString("name"),
                landscape = o.optBoolean("landscape"),
                builtin = o.optBoolean("builtin"),
                components = (0 until comps.length()).mapNotNull { j ->
                    val c = comps.optJSONObject(j) ?: return@mapNotNull null
                    val kind = runCatching { ControlKind.valueOf(c.optString("kind")) }.getOrDefault(ControlKind.BUTTON)
                    ControlComponent(
                        id = c.optString("id"),
                        kind = kind,
                        label = c.optString("label"),
                        cmd = c.optString("cmd"),
                        cmdLong = c.optString("cmdLong"),
                        x = c.optDouble("x", 0.2).toFloat(),
                        y = c.optDouble("y", 0.4).toFloat(),
                        size = c.optInt("size", 96),
                        macroId = c.optString("macroId").takeIf { it.isNotEmpty() },
                        deadzone = c.optInt("deadzone", 8),
                        rateMs = c.optLong("rateMs", 60L),
                        fixed = c.optBoolean("fixed", false),
                    )
                },
            )
        }
    }
}
