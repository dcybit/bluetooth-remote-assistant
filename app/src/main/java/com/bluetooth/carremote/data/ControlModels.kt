package com.bluetooth.carremote.data

/** 遥控组件类型（按 control.md 规范命名） */
enum class ControlKind(val label: String) {
    BUTTON("按钮"),
    TOGGLE("开关"),
    JOYSTICK("摇杆（360°）"),
    SLIDER_H("拖动条（横向，递增 0→100）"),
    SLIDER_V("拖动条（竖向，递增 0→100）"),
    SPRING_H("横向回中摇杆（-100 ↔ 100）"),
    SPRING_V("竖向回中摇杆（-100 ↔ 100）"),
    MACRO("宏按钮"),
    /** 双扳机合成轴：L2/R2 合成 -100 ~ 100（专为蓝牙手柄映射设计） */
    TRIGGER_PAIR("扳机合成轴（-100 ↔ 100）"),
}

/**
 * 遥控界面上的单个组件。
 *
 * 占位符说明：
 *   {x} {y} — 摇杆输出，范围 -100 ~ 100
 *   {v}     — 拖动条/回中摇杆输出
 *     · SLIDER_H / SLIDER_V：0 ~ 100（递增，起点 = 0，终点 = 100）
 *     · SPRING_H / SPRING_V：-100 ~ 100（对称回中，中心 = 0）
 *
 * [macroId] 绑定的宏 ID（当 kind == MACRO 时生效）。
 * 位置 [x]、[y] 为相对画布的比例（0~1），[size] 为组件边长（dp），
 * 同时决定触摸/控制区域的实际尺寸——显示和触发严格一致。
 */
data class ControlComponent(
    val id: String,
    val kind: ControlKind,
    val label: String = "",
    val cmd: String = "",
    val cmdLong: String = "",
    val x: Float = 0.2f,
    val y: Float = 0.4f,
    val size: Int = 96,
    val macroId: String? = null,
    /** 摇杆死区：距中心 [deadzone] dp 以内一律视为 0（仅 JOYSTICK 生效） */
    val deadzone: Int = 8,
    /** 发送节流间隔 ms（仅 JOYSTICK / SLIDER / SPRING 生效） */
    val rateMs: Long = 60L,
    /** 固定摇杆：true 时手指首次触摸不再瞬移到手指位置，而是以中心为拖动起点（仅 JOYSTICK） */
    val fixed: Boolean = false,
    /** 手柄按键绑定（蓝牙手柄映射） */
    val gamepadButtons: List<GamepadButtonBinding> = emptyList(),
    /** 手柄轴绑定（蓝牙手柄映射） */
    val gamepadAxes: List<GamepadAxisBinding> = emptyList(),
)

/** 一套遥控配置（对应 control.md 中的"用户配置"） */
data class RemoteProfile(
    val id: String,
    val name: String,
    val landscape: Boolean,
    val builtin: Boolean = false,
    val components: List<ControlComponent> = emptyList(),
)
