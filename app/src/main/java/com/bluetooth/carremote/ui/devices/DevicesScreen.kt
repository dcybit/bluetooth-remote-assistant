package com.bluetooth.carremote.ui.devices

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bluetooth.carremote.data.BleDeviceInfo
import com.bluetooth.carremote.data.ConnectionState
import com.bluetooth.carremote.data.TransportType
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.ui.common.DarkButton
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.BluetoothViewModel

@Composable
fun DevicesScreen(nav: androidx.navigation.NavController) {
    val vm: BluetoothViewModel = viewModel()
    val devices by vm.devices.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val state by vm.state.collectAsState()
    val connectedName by vm.connectedName.collectAsState()
    val btEnabled = remember { vm.isBluetoothEnabled() }
    val context = LocalContext.current
    var manualMac by remember { mutableStateOf("") }

    fun doManualConnect() {
        val trimmed = manualMac.trim()
        when {
            !vm.isValidMacAddress(trimmed) ->
                Toast.makeText(context, "MAC 格式不正确，形如 3C:26:BE:AF:C1:D2", Toast.LENGTH_SHORT).show()
            !vm.isBluetoothEnabled() ->
                Toast.makeText(context, "请先开启蓝牙", Toast.LENGTH_SHORT).show()
            else -> vm.connectByAddress(trimmed)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) vm.startScan()
    }
    val enableBtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (vm.isBluetoothEnabled() && vm.hasScanPermission()) vm.startScan()
    }

    fun ensureAndScan() {
        if (!vm.isBluetoothEnabled()) {
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        if (!vm.hasScanPermission()) {
            permLauncher.launch(vm.requiredPermissions())
            return
        }
        if (scanning) vm.stopScan() else vm.startScan()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("蓝牙连接", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            DarkButton(if (scanning) "停止" else "扫描", onClick = { ensureAndScan() })
        }

        SectionCard(title = "当前连接") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ConnectionBadge(state, connectedName)
                Spacer(Modifier.weight(1f))
                if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) {
                    OutlinedButton(onClick = { vm.disconnect() }) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("断开")
                    }
                }
            }
        }

        if (!btEnabled) {
            Spacer(Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1A1A)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Bluetooth, null, tint = Color(0xFFFFC107))
                    Spacer(Modifier.size(10.dp))
                    Text("蓝牙未开启，点击右侧按钮开启", color = Color(0xFFE0C090), fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    }) { Text("开启") }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionCard(title = "手动直连") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = manualMac,
                    onValueChange = { manualMac = it },
                    modifier = Modifier.weight(1f),
                    textStyle = LocalTextStyle.current.copy(
                        color = Color(0xFFEDEDED),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    placeholder = { Text("输入 MAC，如 3C:26:BE:AF:C1:D2", color = Color(0xFF555555), fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { doManualConnect() }),
                )
                Spacer(Modifier.size(10.dp))
                DarkButton("直连", onClick = { doManualConnect() })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("设备列表（${devices.size}）", color = Color(0xFF9AA0A6), fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))

        if (devices.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.BluetoothSearching, null, tint = Color(0xFF444444), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(if (scanning) "正在扫描附近设备…" else "点击右上角扫描开始搜索", color = Color(0xFF666666), fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(devices, key = { it.address }) { dev ->
                    DeviceRow(dev, isCurrent = dev.address != "" && connectedName.isNotEmpty() && state == ConnectionState.CONNECTED) {
                        vm.connect(dev)
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun DeviceRow(dev: BleDeviceInfo, isCurrent: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) Color(0xFF143520) else Color(0xFF181818),
        ),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dev.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(dev.address, color = Color(0xFF777777), fontSize = 11.sp)
            }
            TypeChip(dev.transport)
            if (dev.bonded) {
                Spacer(Modifier.size(6.dp))
                Text("已配对", color = Color(0xFF3DDC84), fontSize = 11.sp)
            }
            if (dev.rssi != 0) {
                Spacer(Modifier.size(8.dp))
                Text("${dev.rssi}dBm", color = Color(0xFF666666), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TypeChip(type: TransportType) {
    val (text, color) = when (type) {
        TransportType.CLASSIC -> "经典" to Color(0xFF66B6FF)
        TransportType.BLE -> "BLE" to Color(0xFF3DDC84)
        TransportType.UNKNOWN -> "未知" to Color(0xFF888888)
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp)
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
