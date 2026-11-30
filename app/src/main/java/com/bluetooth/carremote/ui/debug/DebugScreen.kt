package com.bluetooth.carremote.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.DebugViewModel

private val quickCommands = listOf(
    "AT", "AT+NAME?", "AT+NAME=Car", "AT+BAUD?", "AT+ROLE?",
    "AT+PSWD?", "AT+VERSION?", "AT+ADDR?", "AT+RESET", "AT+ORGL",
)

@Composable
fun DebugScreen(nav: androidx.navigation.NavController) {
    val vm: DebugViewModel = viewModel()
    val messages by vm.messages.collectAsState()
    val input by vm.input.collectAsState()
    val state by vm.state.collectAsState()
    val connectedName by vm.connectedName.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Text("串口调试", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
        }

        SectionCard(title = "连接") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                ConnectionBadge(state, connectedName)
                Spacer(Modifier.weight(1f))
                if (state != ConnectionState.CONNECTED) {
                    TextButton(onClick = { nav.navigate("devices") }) { Text("去连接 ›", color = Color(0xFF3DDC84)) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 接收区
        Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C0C0C)),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("收发日志", color = Color(0xFF888888), fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { vm.clear() }) { Icon(Icons.Filled.Delete, null, tint = Color(0xFF888888)) }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (messages.isEmpty()) {
                    item { Text("暂无数据，连接设备后发送指令…", color = Color(0xFF444444), fontSize = 12.sp) }
                }
                items(messages) { msg ->
                    val color = when {
                        msg.startsWith("→") -> Color(0xFF66B6FF)
                        msg.startsWith("[系统]") -> Color(0xFFFFC107)
                        msg.startsWith("←") -> Color(0xFF3DDC84)
                        else -> Color(0xFFAAAAAA)
                    }
                    Text(msg, color = color, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 快捷指令
        Text("快捷指令", color = Color(0xFF888888), fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {}
        // 用一个简单的换行布局：分两行
        val half = (quickCommands.size + 1) / 2
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            quickCommands.chunked(5).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { cmd ->
                        OutlinedButton(onClick = { vm.sendQuick(cmd) }, modifier = Modifier.height(34.dp)) {
                            Text(cmd, color = Color(0xFFB0B0B0), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        // 输入发送
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { vm.onInputChange(it) },
                modifier = Modifier.weight(1f),
                placeholder = { Text("输入要发送的内容…", color = Color(0xFF555555)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { vm.send() }),
            )
            Spacer(Modifier.height(0.dp))
            IconButton(onClick = { vm.send() }) {
                Icon(Icons.Filled.Send, contentDescription = "发送", tint = Color(0xFF3DDC84))
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}
