package com.bluetooth.carremote.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bluetooth.carremote.data.ControlComponent
import com.bluetooth.carremote.data.ControlKind
import kotlin.math.roundToInt

private val ACCENT = Color(0xFF3DDC84)

/**
 * 组件画布：按相对坐标摆放组件。
 * [editable] 为 true 时不发送指令，点击组件回调 [onTapComponent]，点击空白回调 [onTapBlank]。
 */
@Composable
fun ControlCanvas(
    components: List<ControlComponent>,
    editable: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    onTapComponent: ((ControlComponent) -> Unit)? = null,
    onTapBlank: ((Float, Float) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        // 空白处点击（编辑模式用于新建组件）
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (editable && onTapBlank != null) {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures { off ->
                                val sw = size.width.toFloat().coerceAtLeast(1f)
                                val sh = size.height.toFloat().coerceAtLeast(1f)
                                onTapBlank.invoke(
                                    (off.x / sw).coerceIn(0f, 1f),
                                    (off.y / sh).coerceIn(0f, 1f),
                                )
                            }
                        }
                    } else Modifier
                ),
        )
        components.forEach { c ->
            val s = c.size.dp
            val ox = (w.value - c.size).coerceAtLeast(0f) * c.x
            val oy = (h.value - c.size).coerceAtLeast(0f) * c.y
            Box(Modifier.offset(x = ox.dp, y = oy.dp)) {
                ControlItem(
                    c = c,
                    editable = editable,
                    selected = c.id == selectedId,
                    onSend = onSend,
                    onTap = { onTapComponent?.invoke(c) },
                )
            }
        }
    }
}

@Composable
private fun ControlItem(
    c: ControlComponent,
    editable: Boolean,
    selected: Boolean,
    onSend: (String) -> Unit,
    onTap: () -> Unit,
) {
    val s = c.size.dp
    when (c.kind) {
        ControlKind.BUTTON -> ControlButton(c, s, editable, selected, onSend, onTap)
        ControlKind.TOGGLE -> ControlToggle(c, s, editable, selected, onSend, onTap)
        ControlKind.JOYSTICK -> {
            if (editable) {
                EditableBox(c, s, selected, onTap) {
                    Joystick(size = s, deadzone = 0, onMove = { _, _ -> })
                }
            } else {
                Joystick(size = s, deadzone = 6, onMove = { x, y ->
                    val text = c.cmd.ifEmpty { "{x},{y}" }
                        .replace("{x}", x.toString()).replace("{y}", y.toString())
                    onSend(text)
                })
            }
        }
        ControlKind.SLIDER_H, ControlKind.SPRING_H -> AxisControl(c, s, editable, selected, vertical = false, onSend, onTap)
        ControlKind.SLIDER_V, ControlKind.SPRING_V -> AxisControl(c, s, editable, selected, vertical = true, onSend, onTap)
    }
}

@Composable
private fun EditableBox(
    c: ControlComponent,
    s: androidx.compose.ui.unit.Dp,
    selected: Boolean,
    onTap: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(s)
            .clip(RoundedCornerShape(14.dp))
            .then(if (selected) Modifier.background(Color(0x2A3DDC84)) else Modifier)
            .combinedTap(onTap),
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (c.label.isNotEmpty()) {
            Text(
                c.label,
                color = ACCENT, fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun Modifier.combinedTap(onTap: () -> Unit): Modifier = this.then(
    Modifier.pointerInput(onTap) { detectTapGestures { onTap() } }
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ControlButton(
    c: ControlComponent,
    s: androidx.compose.ui.unit.Dp,
    editable: Boolean,
    selected: Boolean,
    onSend: (String) -> Unit,
    onTap: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(s)
            .clip(RoundedCornerShape(if (s.value >= 90) 18.dp else 12.dp))
            .background(if (pressed) Color(0xFF2E4636) else Color(0xFF222222))
            .then(if (selected) Modifier.background(Color(0x2A3DDC84)) else Modifier)
            .combinedClickable(
                onClick = {
                    if (editable) onTap()
                    else if (c.cmd.isNotEmpty()) onSend(c.cmd)
                },
                onLongClick = {
                    if (editable) onTap()
                    else if (c.cmdLong.isNotEmpty()) onSend(c.cmdLong)
                },
                onLongClickLabel = "发送长按指令",
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                c.label.ifEmpty { "按钮" },
                color = Color(0xFFE6E6E6),
                fontSize = if (s.value >= 80) 16.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (!editable && c.cmd.isNotEmpty()) Text(c.cmd, color = ACCENT, fontSize = 9.sp)
        }
    }
}

@Composable
private fun ControlToggle(
    c: ControlComponent,
    s: androidx.compose.ui.unit.Dp,
    editable: Boolean,
    selected: Boolean,
    onSend: (String) -> Unit,
    onTap: () -> Unit,
) {
    var on by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(s)
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) Color(0xFF1F3A2A) else Color(0xFF222222))
            .then(if (selected) Modifier.background(Color(0x2A3DDC84)) else Modifier)
            .combinedTap {
                if (editable) onTap() else {
                    on = !on
                    onSend(if (on) c.cmd else c.cmdLong)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(c.label.ifEmpty { "开关" }, color = if (on) ACCENT else Color(0xFFCCCCCC), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(if (on) "开" else "关", color = if (on) ACCENT else Color(0xFF777777), fontSize = 11.sp)
        }
    }
}

/** 拖动条 / 回中摇杆：横向或竖向 */
@Composable
private fun AxisControl(
    c: ControlComponent,
    s: androidx.compose.ui.unit.Dp,
    editable: Boolean,
    selected: Boolean,
    vertical: Boolean,
    onSend: (String) -> Unit,
    onTap: () -> Unit,
) {
    val spring = c.kind == ControlKind.SPRING_H || c.kind == ControlKind.SPRING_V
    var value by remember { mutableFloatStateOf(if (spring) 0f else 0f) }
    var lastSend = remember { 0L }
    val density = LocalDensity.current
    val trackPx = with(density) { (s - 28.dp).toPx() }

    fun emit(v: Float) {
        if (editable) return
        val now = System.currentTimeMillis()
        if (now - lastSend < 60) return
        lastSend = now
        val shown = if (spring) (v * 100).roundToInt() else ((v + 1f) / 2f * 100f).roundToInt()
        val tpl = c.cmd.ifEmpty { "{v}" }
        onSend(tpl.replace("{v}", shown.toString()))
    }

    Box(
        Modifier
            .size(s)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF1A1A1A))
            .then(if (selected) Modifier.background(Color(0x2A3DDC84)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(s)) {
            val cx = if (vertical) size.width / 2f else size.width / 2f
            val cy = size.height / 2f
            val half = trackPx / 2f
            if (vertical) {
                drawLine(Color(0xFF333333), Offset(cx, cy - half), Offset(cx, cy + half), strokeWidth = 10f)
                drawCircle(Color(0xFF3DDC84), radius = 18f, center = Offset(cx, cy + value * half))
            } else {
                drawLine(Color(0xFF333333), Offset(cx - half, cy), Offset(cx + half, cy), strokeWidth = 10f)
                drawCircle(Color(0xFF3DDC84), radius = 18f, center = Offset(cx + value * half, cy))
            }
        }
        if (c.label.isNotEmpty()) {
            Text(c.label, color = Color(0xFF888888), fontSize = 10.sp, modifier = Modifier.align(Alignment.TopCenter))
        }
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(editable, vertical, spring) {
                    if (editable) {
                        detectTapGestures { onTap() }
                    } else {
                        detectDragGestures(
                            onDragStart = { off ->
                                val center = size.width / 2f
                                val p = if (vertical) (off.y - center) else (off.x - center)
                                val half = trackPx / 2f
                                value = if (spring) (p / half).coerceIn(-1f, 1f)
                                else ((p / half)).coerceIn(-1f, 1f)
                                emit(value)
                            },
                            onDragEnd = {
                                if (spring) { value = 0f; emit(0f) }
                            },
                            onDragCancel = { if (spring) { value = 0f; emit(0f) } },
                            onDrag = { change, _ ->
                                change.consume()
                                val center = size.width / 2f
                                val p = if (vertical) (change.position.y - center) else (change.position.x - center)
                                val half = trackPx / 2f
                                value = (p / half).coerceIn(-1f, 1f)
                                emit(value)
                            },
                        )
                    }
                },
        )
    }
}
