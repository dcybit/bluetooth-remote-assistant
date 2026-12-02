package com.bluetooth.carremote.data

import android.view.KeyEvent
import android.view.MotionEvent

/**
 * 蓝牙手柄输入模型。
 *
 * 手柄作为 HID 设备由 Android 系统托管连接，输入以 [KeyEvent] / [MotionEvent] 分发到应用。
 * 本文件定义「手柄按键 / 轴」的逻辑枚举与「组件 → 手柄输入」的绑定模型，供持久化与映射引擎使用。
 */

/** 手柄按键：映射到 Android HID 标准 KeyCode（Xbox / PS / Switch Pro / 安卓通用手柄通用） */
enum class GamepadButton(val keyCode: Int, val label: String) {
    A(KeyEvent.KEYCODE_BUTTON_A, "A"),
    B(KeyEvent.KEYCODE_BUTTON_B, "B"),
    X(KeyEvent.KEYCODE_BUTTON_X, "X"),
    Y(KeyEvent.KEYCODE_BUTTON_Y, "Y"),
    L1(KeyEvent.KEYCODE_BUTTON_L1, "L1"),
    R1(KeyEvent.KEYCODE_BUTTON_R1, "R1"),
    L2(KeyEvent.KEYCODE_BUTTON_L2, "L2"),
    R2(KeyEvent.KEYCODE_BUTTON_R2, "R2"),
    L3(KeyEvent.KEYCODE_BUTTON_THUMBL, "L3"),
    R3(KeyEvent.KEYCODE_BUTTON_THUMBR, "R3"),
    SELECT(KeyEvent.KEYCODE_BUTTON_SELECT, "SELECT"),
    START(KeyEvent.KEYCODE_BUTTON_START, "START"),
    DPAD_UP(KeyEvent.KEYCODE_DPAD_UP, "上"),
    DPAD_DOWN(KeyEvent.KEYCODE_DPAD_DOWN, "下"),
    DPAD_LEFT(KeyEvent.KEYCODE_DPAD_LEFT, "左"),
    DPAD_RIGHT(KeyEvent.KEYCODE_DPAD_RIGHT, "右"),
    DPAD_CENTER(KeyEvent.KEYCODE_DPAD_CENTER, "中");

    companion object {
        fun fromKeyCode(keyCode: Int): GamepadButton? = values().firstOrNull { it.keyCode == keyCode }
    }
}

/**
 * 手柄轴：逻辑轴 → 候选物理轴列表。
 *
 * 候选数组用于兼容不同厂商的轴编号差异（例如右摇杆 X 有的报 AXIS_RX、有的报 AXIS_Z；
 * 部分手柄把扳机映射到 AXIS_BRAKE/GAS）。读取时按顺序取第一个非零值。
 */
enum class GamepadAxis(val axisCodes: IntArray, val label: String) {
    LEFT_X(intArrayOf(MotionEvent.AXIS_X), "左摇杆 X"),
    LEFT_Y(intArrayOf(MotionEvent.AXIS_Y), "左摇杆 Y"),
    RIGHT_X(intArrayOf(MotionEvent.AXIS_RX, MotionEvent.AXIS_Z), "右摇杆 X"),
    RIGHT_Y(intArrayOf(MotionEvent.AXIS_RY, MotionEvent.AXIS_RZ), "右摇杆 Y"),
    L_TRIGGER(intArrayOf(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE), "左扳机"),
    R_TRIGGER(intArrayOf(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS), "右扳机"),
    HAT_X(intArrayOf(MotionEvent.AXIS_HAT_X), "方向键 X"),
    HAT_Y(intArrayOf(MotionEvent.AXIS_HAT_Y), "方向键 Y"),
}

/** 按键绑定语义 */
enum class ButtonRole(val label: String) {
    /** 按下发 cmdLong.ifEmpty{cmd}，松开停止（对应 BUTTON） */
    TRIGGER("按下触发"),
    /** 每次按下切换开/关（对应 TOGGLE） */
    TOGGLE("按下切换"),
    /** 按下=开（TOGGLE 的 on，发送 cmd） */
    ON("开"),
    /** 按下=关（TOGGLE 的 off，发送 cmdLong） */
    OFF("关"),
    /** 按下触发宏（对应 MACRO） */
    MACRO("触发宏"),
}

/** 轴绑定语义 */
enum class AxisRole(val label: String) {
    /** 摇杆 X 轴（JOYSTICK，右为正） */
    X("X 轴"),
    /** 摇杆 Y 轴（JOYSTICK，上为正） */
    Y("Y 轴"),
    /** 单一数值（SLIDER 0~100 / SPRING -100~100） */
    VALUE("数值"),
    /** 合成轴正方向（TRIGGER_PAIR：如左扳机 → 前进） */
    POSITIVE("正向"),
    /** 合成轴反方向（TRIGGER_PAIR：如右扳机 → 后退） */
    NEGATIVE("反向"),
}

data class GamepadButtonBinding(
    val button: GamepadButton,
    val role: ButtonRole = ButtonRole.TRIGGER,
)

data class GamepadAxisBinding(
    val axis: GamepadAxis,
    val role: AxisRole = AxisRole.VALUE,
)
