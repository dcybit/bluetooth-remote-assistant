package com.bluetooth.carremote.data

/** 遥控组件类型（按 control.md 规范命名） */
enum class ControlKind(val label: String) {
    BUTTON("按钮"),
    TOGGLE("开关"),
    JOYSTICK("摇杆（360°）"),
    SLIDER_H("拖动条（横向）"),
    SLIDER_V("拖动条（竖向）"),
    SPRING_H("横向摇杆（水平回中）"),
    SPRING_V("横向摇杆（垂直回中）"),
}

/**
 * 遥控界面上的单个组件。
 * [cmd] 支持占位符：{x} {y}（-100~100，摇杆）、{v}（0~100，拖动条）。
 * 位置 [x]、[y] 为相对画布的比例（0~1），[size] 为组件边长（dp）。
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
)

/** 一套遥控配置（对应 control.md 中的“用户配置”） */
data class RemoteProfile(
    val id: String,
    val name: String,
    val landscape: Boolean,
    val builtin: Boolean = false,
    val components: List<ControlComponent> = emptyList(),
)
