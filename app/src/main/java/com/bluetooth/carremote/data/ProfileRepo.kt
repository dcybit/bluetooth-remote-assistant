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

    /** 导出配置：传 ids 时仅导出选中配置，否则导出全部 */
    fun exportJson(ids: Set<String>? = null): String {
        val list = if (ids == null) _profiles.value else _profiles.value.filter { it.id in ids }
        return toJson(list).toString()
    }

    /** 预检导入内容，供界面提示可导入数量 */
    fun countImport(json: String): Int = runCatching { parse(json).size }.getOrDefault(0)

    /** 导入配置：重新生成 id，避免与现有配置冲突 */
    fun importJson(json: String): Int {
        val incoming = parse(json)
        if (incoming.isEmpty()) return 0
        val list = _profiles.value.toMutableList()
        incoming.forEach { p ->
            val name = if (list.any { it.name == p.name }) "${p.name}（导入）" else p.name
            list += p.copy(
                id = newId(),
                name = name,
                builtin = false,
                components = p.components.map { it.copy(id = newIdForComponent()) },
            )
        }
        _profiles.value = list
        persist(list)
        return incoming.size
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

    /** 批量删除配置（含内置模板），用于遥控器页管理模式 */
    fun deleteMany(ids: Set<String>) {
        val list = _profiles.value.filterNot { it.id in ids }
        _profiles.value = list
        persist(list)
    }

    fun get(id: String): RemoteProfile? = _profiles.value.firstOrNull { it.id == id }

    fun newId(): String = "p_" + UUID.randomUUID().toString().take(8)

    fun newIdForComponent(): String = "c_" + UUID.randomUUID().toString().take(8)

    private fun persist(list: List<RemoteProfile>) {
        prefs.edit().putString(KEY, toJson(list).toString()).apply()
    }

    // ---------------- 内置模板 ----------------
    private fun defaults(): List<RemoteProfile> = listOf(
        RemoteProfile(
            id = "tpl_basic_portrait",
            name = "基础竖屏模板",
            landscape = false,
            builtin = true,
            components = listOf(
                ControlComponent(newIdForComponent(), ControlKind.BUTTON, "前进", "W", x = 0.5f, y = 0.2f, size = 96),
                ControlComponent(newIdForComponent(), ControlKind.BUTTON, "后退", "S", x = 0.5f, y = 0.72f, size = 96),
                ControlComponent(newIdForComponent(), ControlKind.BUTTON, "左转", "A", x = 0.2f, y = 0.46f, size = 96),
                ControlComponent(newIdForComponent(), ControlKind.BUTTON, "右转", "D", x = 0.8f, y = 0.46f, size = 96),
                ControlComponent(newIdForComponent(), ControlKind.JOYSTICK, "摇杆", "J {x},{y}", x = 0.5f, y = 0.46f, size = 150),
            ),
        ),
        RemoteProfile(
            id = "tpl_basic_landscape",
            name = "基础横屏模板",
            landscape = true,
            builtin = true,
            components = listOf(
                ControlComponent(newIdForComponent(), ControlKind.SPRING_H, "横向回中", "X {v}", x = 0.25f, y = 0.3f, size = 120),
                ControlComponent(newIdForComponent(), ControlKind.SPRING_V, "纵向回中", "Y {v}", x = 0.75f, y = 0.3f, size = 120),
                ControlComponent(newIdForComponent(), ControlKind.SLIDER_H, "亮度", "L {v}", x = 0.5f, y = 0.72f, size = 140),
                ControlComponent(newIdForComponent(), ControlKind.TOGGLE, "LED", "LED_ON", "LED_OFF", x = 0.5f, y = 0.12f, size = 96),
                ControlComponent(newIdForComponent(), ControlKind.BUTTON, "鸣笛", "BEEP", x = 0.12f, y = 0.72f, size = 96),
                ControlComponent(newIdForComponent(), ControlKind.BUTTON, "闪灯", "FLASH", x = 0.88f, y = 0.72f, size = 96),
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
                            if (!c.macroId.isNullOrEmpty()) put("macroId", c.macroId)
                            put("deadzone", c.deadzone)
                            put("rateMs", c.rateMs)
                            put("fixed", c.fixed)
                            put("gamepadButtons", JSONArray().apply {
                                c.gamepadButtons.forEach { b ->
                                    put(JSONObject().apply {
                                        put("b", b.button.name)
                                        put("r", b.role.name)
                                    })
                                }
                            })
                            put("gamepadAxes", JSONArray().apply {
                                c.gamepadAxes.forEach { a ->
                                    put(JSONObject().apply {
                                        put("a", a.axis.name)
                                        put("r", a.role.name)
                                    })
                                }
                            })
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
                        gamepadButtons = parseButtonBindings(c.optJSONArray("gamepadButtons")),
                        gamepadAxes = parseAxisBindings(c.optJSONArray("gamepadAxes")),
                    )
                },
            )
        }
    }

    private fun parseButtonBindings(arr: JSONArray?): List<GamepadButtonBinding> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val button = runCatching { GamepadButton.valueOf(o.optString("b")) }.getOrNull() ?: return@mapNotNull null
            val role = runCatching { ButtonRole.valueOf(o.optString("r")) }.getOrDefault(ButtonRole.TRIGGER)
            GamepadButtonBinding(button, role)
        }
    }

    private fun parseAxisBindings(arr: JSONArray?): List<GamepadAxisBinding> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val axis = runCatching { GamepadAxis.valueOf(o.optString("a")) }.getOrNull() ?: return@mapNotNull null
            val role = runCatching { AxisRole.valueOf(o.optString("r")) }.getOrDefault(AxisRole.VALUE)
            GamepadAxisBinding(axis, role)
        }
    }
}
