package com.bluetooth.carremote.ui.wave

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.SettingsRepo

private val channelColors = listOf(
    Color(0xFF3DDC84), Color(0xFF66B6FF), Color(0xFFFFC107), Color(0xFFFF7676),
)

@Composable
fun WaveScreen(nav: NavController) {
    val language by SettingsRepo.language.collectAsState()
    var points by remember { mutableStateOf<List<FloatArray>>(emptyList()) }
    var paused by remember { mutableStateOf(false) }

    LaunchedEffect(paused) {
        if (paused) return@LaunchedEffect
        BluetoothManager.rawData.collect { data ->
            val text = String(data, SettingsRepo.textEncoding.value.charset)
            val numbers = Regex("[-+]?\\d*\\.?\\d+").findAll(text)
                .mapNotNull { it.value.toFloatOrNull() }
                .take(4)
                .toList()
            if (numbers.isEmpty()) return@collect
            val row = FloatArray(4) { i -> numbers.getOrNull(i) ?: Float.NaN }
            points = (points + row).takeLast(600)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.Filled.ArrowBack, null, tint = Color(0xFFCCCCCC))
            }
            Text(L10n.text("wave_title", language), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${points.size}${L10n.text("wave_points", language)}", color = Color(0xFF666666), fontSize = 11.sp)
            IconButton(onClick = { paused = !paused }) {
                Icon(
                    if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = if (paused) L10n.text("cd_resume", language) else L10n.text("cd_pause", language),
                    tint = Color(0xFFCCCCCC),
                )
            }
            IconButton(onClick = { points = emptyList() }) {
                Icon(Icons.Filled.Refresh, L10n.text("cd_clear", language), tint = Color(0xFFCCCCCC))
            }
        }
        Text(
            L10n.text("wave_hint", language),
            color = Color(0xFF666666), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))

        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp)) {
            Canvas(Modifier.fillMaxSize().background(Color(0xFF0B0B0B))) {
                val w = size.width
                val h = size.height
                for (i in 0..4) {
                    val y = h * i / 4f
                    drawLine(Color(0xFF222222), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                val maxAbs = points.maxOfOrNull { row -> row.filter { !it.isNaN() }.maxOfOrNull { kotlin.math.abs(it) } ?: 0f }
                    ?.coerceAtLeast(1f) ?: 1f
                for (channel in 0 until 4) {
                    val path = Path()
                    var started = false
                    points.forEachIndexed { index, row ->
                        val v = row[channel]
                        if (v.isNaN()) return@forEachIndexed
                        val x = if (points.size <= 1) 0f else w * index / (points.size - 1)
                        val y = h / 2f - (v / maxAbs) * (h / 2f * 0.9f)
                        if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
                    }
                    if (started) drawPath(path, channelColors[channel], style = Stroke(width = 2.5f))
                }
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            channelColors.take(4).forEachIndexed { index, color ->
                Box(Modifier.size(10.dp).background(color))
                Spacer(Modifier.width(5.dp))
                Text("CH${index + 1}", color = Color(0xFFAAAAAA), fontSize = 11.sp)
                Spacer(Modifier.width(14.dp))
            }
        }
    }
}
