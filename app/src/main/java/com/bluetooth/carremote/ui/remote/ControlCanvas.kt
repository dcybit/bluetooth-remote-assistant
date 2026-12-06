package com.bluetooth.carremote.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bluetooth.carremote.data.ControlComponent
import com.bluetooth.carremote.data.ControlKind
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.gamepad.GamepadManager
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private val ACCENT = Color(0xFF3DDC84)
private val FG = Color(0xFFE6E6E6)
private val DIM = Color(0xFF777777)
private val TRACK_BG = Color(0xFF2A2A2A)
private val TRACK_FILL = Color(0xFF3DDC84)
private val SPRING_CENTER = Color(0xFF555555)

/** 每个组件显示行最多 8 个字符，最多两行，总有效字符上限 16 */
private const val LABEL_MAX_PER_LINE = 8
private const val LABEL_MAX_TOTAL = 16

/**
 * 把组件 label 拆成显示行（先剥去空白字符，总有效字符上限 16）：
 * - 有效字符数 ≤ 8：单行显示（不拆行）；
 * - 有效字符数 > 8：拆两行，偶数时上下均分，奇数时上行比下行多 1，每行最多 8 字符。
 * 返回值第二项为空表示只显示一行。
 */
private fun splitLabel(label: String): Pair<String, String> {
    val s = label.filter { !it.isWhitespace() }
    if (s.isEmpty()) return "" to ""
    val limited = if (s.length > LABEL_MAX_TOTAL) s.substring(0, LABEL_MAX_TOTAL) else s
    val n = limited.length
    if (n <= LABEL_MAX_PER_LINE) return limited to ""
    val up = (n + 1) / 2       // ceil(n/2)：偶数 n 时 = n/2，奇数 n 时 = (n+1)/2
    val down = n - up          // floor(n/2)：偶数 n 时 = n/2，奇数 n 时 = (n-1)/2
    val upLine = limited.substring(0, up.coerceAtMost(LABEL_MAX_PER_LINE))
    val downLine = limited.substring(up, (up + down).coerceAtMost(up + LABEL_MAX_PER_LINE))
    return upLine to downLine
}

/**
 * 组件尺寸 → 字号的比例系数：组件边长每 1dp 约对应 0.155sp，随组件等比放大/缩小。
 */
private const val LABEL_FONT_RATIO = 0.155f

/**
 * 名称字号：按组件尺寸等比缩放，同时保证最长一行（≤8 字符）不超出组件宽度。
 * [chars] 为本行实际字符数。
 */
private fun labelSize(sizeDp: Int, chars: Int): androidx.compose.ui.unit.TextUnit {
    val proportional = sizeDp * LABEL_FONT_RATIO
    val fitWidth = if (chars <= 0) proportional else sizeDp * 0.94f / chars
    return minOf(proportional, fitWidth).coerceIn(7f, 40f).sp
}

/** 标识/辅助文字（▶、开/关、指令）字号：随组件尺寸同比例缩放 */
private fun markSize(sizeDp: Int, ratio: Float): androidx.compose.ui.unit.TextUnit =
    (sizeDp * LABEL_FONT_RATIO * ratio).coerceIn(6f, 40f).sp

/**
 * 统一渲染组件名称：
 * 是否分行**只取决于有效字符数**——≤8 字符单行，>8 字符拆两行（每行 ≤8、居中）；
 * 每行强制 maxLines=1 + softWrap=false，避免因宽度不足被 Compose 自动折行。
 */
@Composable
private fun LabelLines(label: String, defaultText: String, color: Color, sizeDp: Int) {
    val (up, down) = splitLabel(label)
    val fs = labelSize(sizeDp, maxOf(up.length, down.length, defaultText.length))
    val lines = when {
        up.isEmpty() -> listOf(defaultText)
        down.isEmpty() -> listOf(up)
        else -> listOf(up, down)
    }
    lines.forEach { line ->
        Text(
            text = line,
            color = color,
            fontSize = fs,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}


/* ============================================================
 *               画布骨架（摆放 + 编辑/控制分流）
 * ============================================================ */

@Composable
fun ControlCanvas(
    components: List<ControlComponent>,
    editable: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    onTapComponent: ((ControlComponent) -> Unit)? = null,
    onTapBlank: ((Float, Float) -> Unit)? = null,
    onMoveComponent: ((String, Float, Float) -> Unit)? = null,
    onRunMacro: ((String) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val gamepadInput by GamepadManager.activeInput.collectAsState()

        // 空白处点击（编辑模式用于新建组件）
        Box(
            Modifier.fillMaxSize().then(
                if (editable && onTapBlank != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { off ->
                            onTapBlank.invoke(
                                (off.x / size.width).coerceIn(0f, 1f),
                                (off.y / size.height).coerceIn(0f, 1f),
                            )
                        }
                    }
                } else Modifier
            ),
        )

        components.forEach { c ->
            val sPx = c.size.toFloat()
            val maxX = (w - sPx).coerceAtLeast(0f)
            val maxY = (h - sPx).coerceAtLeast(0f)
            val oxDp = (c.x * maxX).dp
            val oyDp = (c.y * maxY).dp
            // 画布总 dp 尺寸
            val canvasDpW = w
            val canvasDpH = h

            key(c.id) {
                Box(Modifier.offset(x = oxDp, y = oyDp)) {
                    if (editable) {
                        EditablePlacedComponent(
                            c = c,
                            selected = c.id == selectedId,
                            canvasW = canvasDpW,
                            canvasH = canvasDpH,
                            onTap = { onTapComponent?.invoke(c) },
                            onMoved = { nx, ny ->
                                onMoveComponent?.invoke(c.id, nx, ny)
                            },
                        )
                    } else {
                        ControlItemRuntime(c = c, onSend = onSend, onRunMacro = onRunMacro)
                        if (c.id in gamepadInput.pressedComponents) {
                            GamepadHighlightOverlay(c)
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================
 *               编辑模式：静态预览 + 拖拽换位置
 * ============================================================ */

/**
 * 编辑模式下的组件。父 Box 已把它 offset 到画布正确位置，这里只负责：
 *   - size/corner/background 视觉呈现
 *   - pointerInput 处理 drag（回调节点给外层：画布相对坐标）+ 轻触（选中配置）
 * 画布尺寸 [canvasW] [canvasH]（单位 dp）用于把绝对位移转为 0~1 的相对坐标。
 */
@Composable
private fun EditablePlacedComponent(
    c: ControlComponent,
    selected: Boolean,
    canvasW: Float,
    canvasH: Float,
    onTap: () -> Unit,
    onMoved: (newRelX: Float, newRelY: Float) -> Unit,
) {
    val density = LocalDensity.current
    val latestMove by rememberUpdatedState(onMoved)
    // pointerInput 协程不随重组重启，需持有最新 onTap，否则轻触会回调第一次组合时的旧 c
    // （旧 c 里的 label/位置过期 → 配置框回填旧名称、保存后位置跳回起点）
    val latestTap by rememberUpdatedState(onTap)
    // pointerInput 协程不随重组重启，需持有最新 c，才能在拖动开始时取到当前真实位置
    val currentC by rememberUpdatedState(c)
    // 画布尺寸与组件尺寸同样会被 pointerInput 闭包捕获，用 rememberUpdatedState 保证拖动时取到最新值，
    // 避免配置对话框里改尺寸后仍按旧尺寸计算归一化坐标
    val latestCanvasW by rememberUpdatedState(canvasW)
    val latestCanvasH by rememberUpdatedState(canvasH)
    // 拖动基准(起点相对坐标) + 累计位移(dp)。必须放在 remember 的可变 holder 中：
    //  1) 重组不会重置 holder 字段；
    //  2) 同一帧内多次 onDrag 基于同一基准累加，避免闭包捕获旧 c 导致位移丢失、松手弹回。
    val ref = remember(c.id) { DragRef() }

    Box(
        Modifier
            .size(c.size.dp)
            .clip(shapeFor(c.kind))
            .then(if (selected) Modifier.background(Color(0x333DDC84)) else Modifier)
            .pointerInput(c.id) {
                detectDragGestures(
                    onDragStart = {
                        ref.baseX = currentC.x
                        ref.baseY = currentC.y
                        ref.accX = 0f
                        ref.accY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        ref.accX += dragAmount.x / density.density
                        ref.accY += dragAmount.y / density.density
                        val compSize = currentC.size.toFloat()
                        val totalX = (latestCanvasW - compSize).coerceAtLeast(0f)
                        val totalY = (latestCanvasH - compSize).coerceAtLeast(0f)
                        val nx = if (totalX > 0f) (ref.baseX + ref.accX / totalX).coerceIn(0f, 1f) else ref.baseX
                        val ny = if (totalY > 0f) (ref.baseY + ref.accY / totalY).coerceIn(0f, 1f) else ref.baseY
                        latestMove(nx, ny)
                    },
                )
            }
            .pointerInput(c.id, selected) { detectTapGestures { latestTap() } },
    ) {
        StaticPreview(c, selected)
    }
}

private class DragRef(
    var baseX: Float = 0f,
    var baseY: Float = 0f,
    var accX: Float = 0f,
    var accY: Float = 0f,
)

@Composable
private fun StaticPreview(c: ControlComponent, selected: Boolean) {
    val language by SettingsRepo.language.collectAsState()
    val contentBg = when (c.kind) {
        ControlKind.SLIDER_H, ControlKind.SLIDER_V -> Color(0xFF1A1A1A)
        ControlKind.SPRING_H, ControlKind.SPRING_V -> Color(0xFF1A1A1A)
        ControlKind.JOYSTICK -> Color(0xFF1F2A24)
        ControlKind.MACRO -> Color(0xFF2A1F3A)
        else -> Color(0xFF222222)
    }

    Box(
        Modifier.fillMaxSize().clip(shapeFor(c.kind)).background(contentBg),
        contentAlignment = Alignment.Center,
    ) {
        when (c.kind) {
            ControlKind.JOYSTICK -> {
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width / 2f; val cy = size.height / 2f
                    val r = minOf(cx, cy) * 0.6f
                    drawCircle(Color(0xFF444444), radius = r, center = Offset(cx, cy))
                    drawCircle(ACCENT, radius = r * 0.45f, center = Offset(cx, cy))
                }
            }
            ControlKind.SLIDER_H -> SliderTrackPreview(Modifier.fillMaxSize(), vertical = false, fromZero = true, markerPos = 0.4f)
            ControlKind.SLIDER_V -> SliderTrackPreview(Modifier.fillMaxSize(), vertical = true, fromZero = true, markerPos = 0.3f)
            ControlKind.SPRING_H -> SliderTrackPreview(Modifier.fillMaxSize(), vertical = false, fromZero = false, markerPos = 0f)
            ControlKind.SPRING_V -> SliderTrackPreview(Modifier.fillMaxSize(), vertical = true, fromZero = false, markerPos = 0f)
            ControlKind.MACRO -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LabelLines(c.label, L10n.text("cmp_macro", language), Color(0xFFE0D0FF), c.size)
                Text("▶", color = Color(0xFFBB88FF), fontSize = markSize(c.size, 0.95f))
            }
            ControlKind.BUTTON -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LabelLines(c.label, L10n.text("cmp_button", language), FG, c.size)
                if (c.cmd.isNotEmpty()) Text(c.cmd, color = ACCENT, fontSize = markSize(c.size, 0.62f))
            }
            ControlKind.TOGGLE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LabelLines(c.label, L10n.text("cmp_toggle", language), Color(0xFFCCCCCC), c.size)
                Text(L10n.text("cmp_off", language), color = DIM, fontSize = markSize(c.size, 0.75f))
            }
        }

        if (selected) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    color = ACCENT,
                    topLeft = Offset(2f, 2f),
                    size = Size(size.width - 4f, size.height - 4f),
                    style = Stroke(width = 3f),
                )
            }
        }
    }
}

@Composable
private fun SliderTrackPreview(
    modifier: Modifier,
    vertical: Boolean,
    fromZero: Boolean,
    markerPos: Float,
) {
    Canvas(modifier) {
        if (vertical) {
            val cx = size.width / 2f
            val top = size.height * 0.15f; val bottom = size.height * 0.85f
            drawLine(TRACK_BG, Offset(cx, top), Offset(cx, bottom), strokeWidth = 12f)
            if (fromZero) {
                val markerY = bottom - (bottom - top) * markerPos
                drawLine(TRACK_FILL, Offset(cx, bottom), Offset(cx, markerY), strokeWidth = 12f)
                drawCircle(ACCENT, radius = 16f, center = Offset(cx, markerY))
            } else {
                drawCircle(SPRING_CENTER, radius = 16f, center = Offset(cx, size.height / 2f))
            }
        } else {
            val cy = size.height / 2f
            val left = size.width * 0.15f; val right = size.width * 0.85f
            drawLine(TRACK_BG, Offset(left, cy), Offset(right, cy), strokeWidth = 12f)
            if (fromZero) {
                val markerX = left + (right - left) * markerPos
                drawLine(TRACK_FILL, Offset(left, cy), Offset(markerX, cy), strokeWidth = 12f)
                drawCircle(ACCENT, radius = 16f, center = Offset(markerX, cy))
            } else {
                drawCircle(SPRING_CENTER, radius = 16f, center = Offset(size.width / 2f, cy))
            }
        }
    }
}

private fun shapeFor(kind: ControlKind) = RoundedCornerShape(
    when (kind) {
        ControlKind.JOYSTICK -> 50
        ControlKind.BUTTON -> 16
        ControlKind.TOGGLE -> 16
        else -> 14
    }.dp
)

/** 手柄驱动的组件高亮覆盖层 */
@Composable
private fun GamepadHighlightOverlay(c: ControlComponent) {
    Box(
        Modifier
            .size(c.size.dp)
            .clip(shapeFor(c.kind))
            .background(Color(0x333DDC84)),
    )
}

/* ============================================================
 *               控制模式：完整交互
 * ============================================================ */

@Composable
private fun ControlItemRuntime(c: ControlComponent, onSend: (String) -> Unit, onRunMacro: ((String) -> Unit)?) {
    when (c.kind) {
        ControlKind.BUTTON -> RuntimeButton(c, onSend)
        ControlKind.TOGGLE -> RuntimeToggle(c, onSend)
        ControlKind.JOYSTICK -> RuntimeJoystick(c, onSend)
        ControlKind.SLIDER_H -> RuntimeSlider(c, vertical = false, onSend)
        ControlKind.SLIDER_V -> RuntimeSlider(c, vertical = true, onSend)
        ControlKind.SPRING_H -> RuntimeSpring(c, vertical = false, onSend)
        ControlKind.SPRING_V -> RuntimeSpring(c, vertical = true, onSend)
        ControlKind.MACRO -> RuntimeMacroButton(c, onRunMacro)
    }
}

// 节流器：返回 true 表示可以发送
private fun canSend(lastSend: Long, rateMs: Long): Pair<Boolean, Long> {
    val now = System.currentTimeMillis()
    return (now - lastSend >= rateMs) to now
}

/**
 * 按钮：按下立即发送一次；持续按住按 [ControlComponent.rateMs] 节流重复发送；松手立即停止。
 *
 * 手势用 `detectTapGestures(onPress)` 显式区分按下/松开（与宏按钮一致，本机 Compose 可用），
 * 不用 `clickable`（只在抬手时触发一次，无法持续发送）。
 */
@Composable
private fun RuntimeButton(c: ControlComponent, onSend: (String) -> Unit) {
    val language by SettingsRepo.language.collectAsState()
    val latestSend by rememberUpdatedState(onSend)
    val latestCmd by rememberUpdatedState(c.cmd)
    val latestCmdLong by rememberUpdatedState(c.cmdLong)
    val latestRate by rememberUpdatedState(c.rateMs)
    var pressed by remember(c.id) { mutableStateOf(false) }

    // 按住即发送：首次立刻发送，之后按节流间隔重复；pressed 变 false 时协程被取消
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        val text = latestCmdLong.ifEmpty { latestCmd }
        if (text.isEmpty()) return@LaunchedEffect
        val interval = latestRate.coerceAtLeast(20L)
        latestSend(text)
        while (true) {
            delay(interval)
            latestSend(text)
        }
    }

    Box(
        Modifier.size(c.size.dp).clip(shapeFor(c.kind))
            .background(if (pressed) Color(0xFF2E4636) else Color(0xFF222222))
            .pointerInput(c.id) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LabelLines(c.label, L10n.text("cmp_button", language), FG, c.size)
            if (c.cmd.isNotEmpty()) Text(c.cmd, color = ACCENT, fontSize = markSize(c.size, 0.62f))
        }
    }
}

@Composable
private fun RuntimeToggle(c: ControlComponent, onSend: (String) -> Unit) {
    val language by SettingsRepo.language.collectAsState()
    // 开关状态以 GamepadManager 为唯一来源：触摸点击与手柄按键都会更新它，
    // 避免手柄切换后 UI 仍显示旧状态。
    val gamepadInput by GamepadManager.activeInput.collectAsState()
    val on = gamepadInput.toggleStates[c.id] ?: false
    val latestOn by rememberUpdatedState(on)
    val latestSend by rememberUpdatedState(onSend)
    val latestCmd by rememberUpdatedState(c.cmd)
    val latestCmdLong by rememberUpdatedState(c.cmdLong)
    Box(
        Modifier.size(c.size.dp).clip(shapeFor(c.kind))
            .background(if (on) Color(0xFF1F3A2A) else Color(0xFF222222))
            .clickable {
                val nextOn = !latestOn
                GamepadManager.setToggleState(c.id, nextOn)
                val text = if (nextOn) latestCmd else latestCmdLong
                if (text.isNotEmpty()) latestSend(text)
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LabelLines(c.label, L10n.text("cmp_toggle", language), if (on) ACCENT else Color(0xFFCCCCCC), c.size)
            Text(if (on) L10n.text("cmp_on", language) else L10n.text("cmp_off", language), color = if (on) ACCENT else DIM, fontSize = markSize(c.size, 0.75f))
        }
    }
}

/**
 * 摇杆：范围 -100~100，死区可配，节流间隔可配。
 *
 * 交互：
 * - 手指按下（不等拖动阈值）即生效：非固定模式下整个摇杆瞬移到手指处、以手指为圆心，松手后回到原处；
 *   固定模式下圆心始终是组件中心，按下时把手直接跳到手指位置。
 * - 手指在圆内：把手中心跟随手指；
 * - 手指移出圆外：把手被夹在边界上，与圆心、手指共线（方向不变，模长截断为最大活动半径）。
 */
@Composable
private fun RuntimeJoystick(c: ControlComponent, onSend: (String) -> Unit) {
    var lastSend by remember(c.id) { mutableStateOf(0L) }
    /** 把手相对"当前圆心"的偏移 */
    var knob by remember(c.id) { mutableStateOf(Offset.Zero) }
    /** 非固定模式下的临时圆心；null 表示圆形处于组件原处 */
    var anchor by remember(c.id) { mutableStateOf<Offset?>(null) }
    /** 记录当前拖动过程中的"圆心"（fixed 时 = home，非 fixed 时 = 按下位置） */
    var dragCenter by remember(c.id) { mutableStateOf(Offset.Zero) }
    /** 是否正在被手指拖动：拖动期间不让手柄输入覆盖把手位置 */
    var dragging by remember(c.id) { mutableStateOf(false) }
    val density = LocalDensity.current
    val boxPx = with(density) { c.size.dp.toPx() }
    val radiusPx = boxPx / 2f
    val knobPx = radiusPx * 0.34f
    val maxR = (radiusPx - knobPx).coerceAtLeast(1f)
    val deadPx = with(density) { c.deadzone.dp.toPx() }

    // 手柄驱动的把手位置（外部输入，与触摸共用同一 knob 状态）；触摸拖动期间不覆盖
    val gamepadInput by GamepadManager.activeInput.collectAsState()
    val gamepadValue = gamepadInput.joystickValues[c.id]
    LaunchedEffect(gamepadValue, dragging) {
        if (!dragging && gamepadValue != null) {
            val (ex, ey) = gamepadValue
            knob = Offset(ex / 100f * maxR, -ey / 100f * maxR)
        }
    }

    val latestCmd by rememberUpdatedState(c.cmd)
    val latestRate by rememberUpdatedState(c.rateMs)

    /** 圆内原样返回，圆外按"圆心→手指"方向投影到边界 */
    fun clampToMaxR(v: Offset): Offset {
        val len = v.getDistance()
        return if (len > maxR && len > 0f) v * (maxR / len) else v
    }

    fun buildJoystickCmdLocal(x: Int, y: Int): String {
        val tpl = latestCmd.ifEmpty { "{x},{y}" }
        return tpl.replace("{x}", x.toString()).replace("{y}", y.toString())
    }

    fun sendOnce(v: Offset) {
        val now = System.currentTimeMillis()
        if (now - lastSend < latestRate.coerceAtLeast(20L)) return
        lastSend = now
        if (v.getDistance() <= deadPx) {
            onSend(buildJoystickCmdLocal(0, 0))
        } else {
            val nx = (v.x / maxR * 100f).roundToInt().coerceIn(-100, 100)
            val ny = (-v.y / maxR * 100f).roundToInt().coerceIn(-100, 100)
            onSend(buildJoystickCmdLocal(nx, ny))
        }
    }

    Box(Modifier.size(c.size.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f; val cy = size.height / 2f
            val rr = minOf(cx, cy)
            val center = anchor ?: Offset(cx, cy)
            // 组件底座（始终画在原处，便于识别组件位置）
            drawCircle(Color(0xFF1F2A24), radius = rr, center = Offset(cx, cy))
            // 圆形范围：非固定模式下会跟随手指瞬移
            drawCircle(Color(0xFF1C1C1C), radius = rr, center = center)
            drawCircle(Color(0xFF2A2A2A), radius = rr - 6f, center = center)
            drawCircle(Color(0xFF444444), radius = rr * 0.58f, center = center)
            drawCircle(Color(0x223DDC84), radius = deadPx, center = center)
            // 把手
            drawCircle(Color(0xFF333333), radius = knobPx + 4f, center = center + knob)
            drawCircle(ACCENT, radius = knobPx, center = center + knob)
        }
        Box(
            Modifier.fillMaxSize().pointerInput(c.id, c.fixed) {
                val home = Offset(size.width / 2f, size.height / 2f)
                detectDragGestures(
                    onDragStart = { pos ->
                        dragging = true
                        val center = if (c.fixed) home else pos
                        dragCenter = center
                        anchor = if (c.fixed) null else center
                        knob = clampToMaxR(pos - center)
                        lastSend = 0L
                        sendOnce(knob)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        knob = clampToMaxR(change.position - dragCenter)
                        sendOnce(knob)
                    },
                    onDragEnd = {
                        knob = Offset.Zero
                        anchor = null
                        dragging = false
                        onSend(buildJoystickCmdLocal(0, 0))
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        anchor = null
                        dragging = false
                        onSend(buildJoystickCmdLocal(0, 0))
                    },
                )
            },
        )
    }
}

private fun buildJoystickCmd(c: ControlComponent, x: Int, y: Int): String {
    val tpl = c.cmd.ifEmpty { "{x},{y}" }
    return tpl.replace("{x}", x.toString()).replace("{y}", y.toString())
}

/** 拖动条：0→100 递增。起点 = 最左/最下，终点 = 最右/最上。UI 是从起点到当前位置的填充条。 */
@Composable
private fun RuntimeSlider(c: ControlComponent, vertical: Boolean, onSend: (String) -> Unit) {
    var value01 by remember(c.id) { mutableStateOf(0f) }   // 0~1 比例
    var lastSend by remember { mutableStateOf(0L) }

    Box(
        Modifier.size(c.size.dp).clip(shapeFor(c.kind)).background(Color(0xFF1A1A1A)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackStartPx: Float
            val trackEndPx: Float
            val markerPx: Float
            if (vertical) {
                val cx = size.width / 2f
                val top = size.height * 0.15f; val bottom = size.height * 0.85f
                drawLine(TRACK_BG, Offset(cx, top), Offset(cx, bottom), strokeWidth = 12f)
                // 从 bottom（0）到 top（1）递增
                markerPx = bottom - (bottom - top) * value01
                drawLine(TRACK_FILL, Offset(cx, bottom), Offset(cx, markerPx), strokeWidth = 12f)
                drawCircle(ACCENT, radius = 16f, center = Offset(cx, markerPx))
            } else {
                val cy = size.height / 2f
                val left = size.width * 0.15f; val right = size.width * 0.85f
                drawLine(TRACK_BG, Offset(left, cy), Offset(right, cy), strokeWidth = 12f)
                markerPx = left + (right - left) * value01
                drawLine(TRACK_FILL, Offset(left, cy), Offset(markerPx, cy), strokeWidth = 12f)
                drawCircle(ACCENT, radius = 16f, center = Offset(markerPx, cy))
            }
        }
        Box(
            Modifier.fillMaxSize().pointerInput(c.id, vertical) {
                detectDragGestures(
                    onDragStart = { onMoveSlider(c, it, vertical, size.width.toFloat(), size.height.toFloat(), onSend) { v -> value01 = v; lastSend = System.currentTimeMillis() } },
                    onDrag = { change, _ ->
                        change.consume()
                        val v = if (vertical) {
                            val bottom = size.height * 0.85f; val top = size.height * 0.15f
                            ((bottom - change.position.y) / (bottom - top)).coerceIn(0f, 1f)
                        } else {
                            val left = size.width * 0.15f; val right = size.width * 0.85f
                            ((change.position.x - left) / (right - left)).coerceIn(0f, 1f)
                        }
                        value01 = v
                        val (ok, now) = canSend(lastSend, c.rateMs)
                        if (!ok) return@detectDragGestures
                        lastSend = now
                        val pct = (v * 100f).roundToInt()
                        val tpl = c.cmd.ifEmpty { "{v}" }
                        onSend(tpl.replace("{v}", pct.toString()))
                    },
                )
            },
        )
    }
}

private fun onMoveSlider(
    c: ControlComponent,
    pos: Offset,
    vertical: Boolean,
    wPx: Float,
    hPx: Float,
    onSend: (String) -> Unit,
    updateValue: (Float) -> Unit,
) {
    val v = if (vertical) {
        val bottom = hPx * 0.85f; val top = hPx * 0.15f
        ((bottom - pos.y) / (bottom - top)).coerceIn(0f, 1f)
    } else {
        val left = wPx * 0.15f; val right = wPx * 0.85f
        ((pos.x - left) / (right - left)).coerceIn(0f, 1f)
    }
    updateValue(v)
    val pct = (v * 100f).roundToInt()
    val tpl = c.cmd.ifEmpty { "{v}" }
    onSend(tpl.replace("{v}", pct.toString()))
}

/** 回中摇杆（对称 -100 ↔ 100）：起点中心，往一端拉越远值越大，松手归零。 */
@Composable
private fun RuntimeSpring(c: ControlComponent, vertical: Boolean, onSend: (String) -> Unit) {
    var value by remember(c.id) { mutableStateOf(0f) }   // -1 ~ 1
    var lastSend by remember { mutableStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }

    // 手柄驱动：扳机合成/单轴回中值映射到把手位置；触摸拖动时以外侧 touch 为准，避免冲突。
    // dragging 也作为 key：拖动期间手柄值更新时先跳过，松手后需要重新对齐手柄位置
    val gamepadSpring by GamepadManager.activeInput.collectAsState()
    LaunchedEffect(gamepadSpring.springValues[c.id], dragging) {
        if (!dragging) {
            value = (gamepadSpring.springValues[c.id] ?: 0) / 100f
        }
    }

    Box(
        Modifier.size(c.size.dp).clip(shapeFor(c.kind)).background(Color(0xFF1A1A1A)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackLen = if (vertical) size.height * 0.7f else size.width * 0.7f
            val cx = size.width / 2f; val cy = size.height / 2f
            if (vertical) {
                drawLine(TRACK_BG, Offset(cx, cy - trackLen / 2), Offset(cx, cy + trackLen / 2), strokeWidth = 12f)
                // 上正下负：value > 0 时把手向上移动
                drawLine(TRACK_FILL, Offset(cx, cy), Offset(cx, cy - value * trackLen / 2), strokeWidth = 12f)
                drawCircle(SPRING_CENTER, radius = 12f, center = Offset(cx, cy))
                drawCircle(ACCENT, radius = 16f, center = Offset(cx, cy - value * trackLen / 2))
            } else {
                drawLine(TRACK_BG, Offset(cx - trackLen / 2, cy), Offset(cx + trackLen / 2, cy), strokeWidth = 12f)
                drawLine(TRACK_FILL, Offset(cx, cy), Offset(cx + value * trackLen / 2, cy), strokeWidth = 12f)
                drawCircle(SPRING_CENTER, radius = 12f, center = Offset(cx, cy))
                drawCircle(ACCENT, radius = 16f, center = Offset(cx + value * trackLen / 2, cy))
            }
        }
        Box(
            Modifier.fillMaxSize().pointerInput(c.id, vertical) {
                detectDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false; value = 0f
                        val tpl = c.cmd.ifEmpty { "{v}" }; onSend(tpl.replace("{v}", "0"))
                    },
                    onDragCancel = {
                        dragging = false; value = 0f
                        val tpl = c.cmd.ifEmpty { "{v}" }; onSend(tpl.replace("{v}", "0"))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val center = if (vertical) size.height / 2f else size.width / 2f
                        val halfLen = if (vertical) size.height * 0.35f else size.width * 0.35f
                        // 统一正负：上正下负（竖向）、右正左负（横向）
                        val raw = if (vertical) center - change.position.y else change.position.x - center
                        val v = (raw / halfLen).coerceIn(-1f, 1f)
                        value = v
                        val (ok, now) = canSend(lastSend, c.rateMs); if (!ok) return@detectDragGestures
                        lastSend = now
                        val pct = (v * 100f).roundToInt().coerceIn(-100, 100)
                        val tpl = c.cmd.ifEmpty { "{v}" }; onSend(tpl.replace("{v}", pct.toString()))
                    },
                )
            },
        )
    }
}

@Composable
private fun RuntimeMacroButton(c: ControlComponent, onRunMacro: ((String) -> Unit)?) {
    val language by SettingsRepo.language.collectAsState()
    var pressed by remember(c.id) { mutableStateOf(false) }
    Box(
        Modifier.size(c.size.dp).clip(shapeFor(c.kind))
            .background(if (pressed) Color(0xFF3A2A4F) else Color(0xFF2A1F3A))
            .pointerInput(c.id) {
                detectTapGestures(
                    onTap = { pressed = false; if (!c.macroId.isNullOrEmpty()) onRunMacro?.invoke(c.macroId) },
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LabelLines(c.label, L10n.text("cmp_macro", language), Color(0xFFE0D0FF), c.size)
            Text("▶", color = Color(0xFFBB88FF), fontSize = markSize(c.size, 0.95f))
        }
    }
}
