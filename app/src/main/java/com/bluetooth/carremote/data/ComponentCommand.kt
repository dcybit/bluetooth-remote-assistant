package com.bluetooth.carremote.data

/**
 * 组件指令生成纯函数：触摸交互与手柄映射共用，保证两侧发出的指令格式完全一致。
 *
 * 占位符约定（与 [ControlComponent] 注释一致）：
 *   {x} {y} — 摇杆输出，-100 ~ 100
 *   {v}     — 拖动条/回中摇杆/扳机合成轴输出
 */
object ComponentCommand {

    /** 360° 摇杆：{x} {y} 占位，y 向上为正 */
    fun joystick(c: ControlComponent, x: Int, y: Int): String =
        c.cmd.ifEmpty { "{x},{y}" }
            .replace("{x}", x.toString())
            .replace("{y}", y.toString())

    /** 单一数值组件（SLIDER / SPRING / TRIGGER_PAIR）：{v} 占位 */
    fun value(c: ControlComponent, v: Int): String =
        c.cmd.ifEmpty { "{v}" }.replace("{v}", v.toString())
}
