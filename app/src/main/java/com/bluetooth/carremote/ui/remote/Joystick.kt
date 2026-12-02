package com.bluetooth.carremote.ui.remote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 虚拟摇杆：输出 x,y ∈ [-100, 100]，y 向上为正。松手回中。
 */
@Composable
fun Joystick(
    modifier: Modifier = Modifier,
    size: Dp = 170.dp,
    deadzone: Int = 8,
    onMove: (x: Int, y: Int) -> Unit,
    onRelease: () -> Unit = {},
) {
    var offset by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val radiusPx = with(density) { (size / 2).toPx() }
    val knobPx = radiusPx * 0.34f
    val maxR = (radiusPx - knobPx).coerceAtLeast(1f)
    val deadPx = with(density) { deadzone.dp.toPx() }

    Box(modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            drawCircle(Color(0xFF1C1C1C), radius = radiusPx)
            drawCircle(Color(0xFF2A2A2A), radius = radiusPx - 6f)
            drawCircle(Color(0xFF333333), radius = knobPx + 4f, center = center + offset)
            drawCircle(Color(0xFF3DDC84), radius = knobPx, center = center + offset)
        }
        Box(
            Modifier
                .size(size)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset = Offset.Zero },
                        onDragEnd = {
                            offset = Offset.Zero
                            onRelease()
                            onMove(0, 0)
                        },
                        onDragCancel = {
                            offset = Offset.Zero
                            onRelease()
                            onMove(0, 0)
                        },
                        onDrag = { _, drag ->
                            val next = offset + drag
                            val len = next.getDistance()
                            val clamped = if (len > maxR && len > 0f) next * (maxR / len) else next
                            offset = clamped
                            val nx = (clamped.x / maxR * 100f).roundToInt().coerceIn(-100, 100)
                            val ny = (-clamped.y / maxR * 100f).roundToInt().coerceIn(-100, 100)
                            if (clamped.getDistance() < deadPx) {
                                onMove(0, 0)
                            } else {
                                onMove(nx, ny)
                            }
                        },
                    )
                },
        )
    }
}
