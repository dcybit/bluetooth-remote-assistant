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

    // ---------------- 默认配置 ----------------
    private fun defaults(): List<RemoteProfile> = listOf(
        RemoteProfile(
            id = "default_portrait_joy", name = "默认 · 双摇杆", landscape = false, builtin = true,
            components = listOf(
                ControlComponent("p1", ControlKind.JOYSTICK, "左摇杆", "J1,{x},{y}", x = 0.0f, y = 0.26f, size = 150),
                ControlComponent("p2", ControlKind.JOYSTICK, "右摇杆", "J2,{x},{y}", x = 0.63f, y = 0.26f, size = 150),
            ),
        ),
        RemoteProfile(
            id = "default_portrait_dpad", name = "默认 · 十字按键", landscape = false, builtin = true,
            components = listOf(
                ControlComponent("u", ControlKind.BUTTON, "上", "F", x = 0.34f, y = 0.02f, size = 76),
                ControlComponent("l", ControlKind.BUTTON, "左", "L", x = 0.06f, y = 0.22f, size = 76),
                ControlComponent("c", ControlKind.BUTTON, "停", "S", x = 0.34f, y = 0.22f, size = 76),
                ControlComponent("r", ControlKind.BUTTON, "右", "R", x = 0.62f, y = 0.22f, size = 76),
                ControlComponent("d", ControlKind.BUTTON, "下", "B", x = 0.34f, y = 0.42f, size = 76),
            ),
        ),
        RemoteProfile(
            id = "default_land_joy", name = "默认 · 双摇杆", landscape = true, builtin = true,
            components = listOf(
                ControlComponent("p1", ControlKind.JOYSTICK, "左摇杆", "J1,{x},{y}", x = 0.03f, y = 0.12f, size = 150),
                ControlComponent("p2", ControlKind.JOYSTICK, "右摇杆", "J2,{x},{y}", x = 0.55f, y = 0.12f, size = 150),
            ),
        ),
        RemoteProfile(
            id = "default_land_dpad", name = "默认 · 十字按键", landscape = true, builtin = true,
            components = listOf(
                ControlComponent("u", ControlKind.BUTTON, "上", "F", x = 0.10f, y = 0.02f, size = 70),
                ControlComponent("l", ControlKind.BUTTON, "左", "L", x = 0.02f, y = 0.26f, size = 70),
                ControlComponent("c", ControlKind.BUTTON, "停", "S", x = 0.10f, y = 0.26f, size = 70),
                ControlComponent("r", ControlKind.BUTTON, "右", "R", x = 0.18f, y = 0.26f, size = 70),
                ControlComponent("d", ControlKind.BUTTON, "下", "B", x = 0.10f, y = 0.50f, size = 70),
                ControlComponent("u2", ControlKind.BUTTON, "上", "f", x = 0.62f, y = 0.02f, size = 70),
                ControlComponent("l2", ControlKind.BUTTON, "左", "l", x = 0.54f, y = 0.26f, size = 70),
                ControlComponent("c2", ControlKind.BUTTON, "停", "s", x = 0.62f, y = 0.26f, size = 70),
                ControlComponent("r2", ControlKind.BUTTON, "右", "r", x = 0.70f, y = 0.26f, size = 70),
                ControlComponent("d2", ControlKind.BUTTON, "下", "b", x = 0.62f, y = 0.50f, size = 70),
            ),
        ),
    )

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
                    )
                },
            )
        }
    }
}
