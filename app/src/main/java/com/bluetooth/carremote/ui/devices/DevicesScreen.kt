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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.SettingsRepo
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
    val connectedAddress by vm.connectedAddress.collectAsState()
    val btEnabled by vm.bluetoothEnabled.collectAsState()
    val serverMode by vm.serverMode.collectAsState()
    val favorites by SettingsRepo.favoriteDevices.collectAsState()
    val language by SettingsRepo.language.collectAsState()
    val context = LocalContext.current
    var manualMac by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    var aliasTarget by remember { mutableStateOf<BleDeviceInfo?>(null) }
    var aliasDraft by remember { mutableStateOf("") }

    val filteredDevices = devices.filter { dev ->
        val alias = favorites[dev.address].orEmpty()
        val q = search.trim()
        q.isEmpty() || dev.name.contains(q, true) || dev.address.contains(q, true) || alias.contains(q, true)
    }.sortedByDescending { favorites.containsKey(it.address) }

    fun doManualConnect() {
        val trimmed = manualMac.trim()
        when {
            !vm.isValidMacAddress(trimmed) ->
                Toast.makeText(context, L10n.text("devices_mac_invalid", language), Toast.LENGTH_SHORT).show()
            !vm.isBluetoothEnabled() ->
                Toast.makeText(context, L10n.text("devices_bt_off_connect", language), Toast.LENGTH_SHORT).show()
            else -> vm.connectByAddress(trimmed)
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) {
            vm.startScan()
        } else {
            Toast.makeText(context, L10n.text("devices_perm_denied", language), Toast.LENGTH_SHORT).show()
        }
    }

    fun startScanIfReady() {
        if (!vm.hasScanPermission()) {
            permLauncher.launch(vm.requiredPermissions())
        } else if (scanning) {
            vm.stopScan()
        } else {
            vm.startScan()
        }
    }

    val enableBtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (vm.isBluetoothEnabled()) {
            // 蓝牙开启成功后继续走权限检查/扫描流程，避免流程中断
            startScanIfReady()
        }
    }

    fun ensureAndScan() {
        if (!vm.isBluetoothEnabled()) {
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        startScanIfReady()
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(L10n.text("title_devices", language), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            DarkButton(if (scanning) L10n.text("btn_stop", language) else L10n.text("btn_scan", language), onClick = { ensureAndScan() })
        }

        SectionCard(title = L10n.text("devices_current", language)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ConnectionBadge(state, connectedName)
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = {
                    if (serverMode) vm.stopServer() else vm.startServer()
                }) { Text(if (serverMode) L10n.text("btn_stop_server", language) else L10n.text("btn_server", language)) }
                Spacer(Modifier.size(4.dp))
                if (state == ConnectionState.CONNECTED || state == ConnectionState.CONNECTING) {
                    OutlinedButton(onClick = { vm.disconnect() }) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(L10n.text("btn_disconnect", language))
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
                    Text(L10n.text("devices_bt_off", language), color = Color(0xFFE0C090), fontSize = 13.sp)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = {
                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    }) { Text(L10n.text("btn_enable", language)) }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        SectionCard(title = L10n.text("devices_manual", language)) {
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
                    placeholder = { Text(L10n.text("devices_manual_hint", language), color = Color(0xFF555555), fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { doManualConnect() }),
                )
                Spacer(Modifier.size(10.dp))
                DarkButton(L10n.text("btn_connect", language), onClick = { doManualConnect() })
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(L10n.text("devices_search", language), color = Color(0xFF555555), fontSize = 12.sp) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color(0xFF888888), modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(L10n.text("devices_list", language) + "（${filteredDevices.size}）", color = Color(0xFF9AA0A6), fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))

        if (filteredDevices.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.BluetoothSearching, null, tint = Color(0xFF444444), modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(if (scanning) L10n.text("devices_scanning", language) else L10n.text("devices_idle", language), color = Color(0xFF666666), fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredDevices, key = { it.address }) { dev ->
                    DeviceRow(
                        dev = dev,
                        alias = favorites[dev.address].orEmpty(),
                        favorite = favorites.containsKey(dev.address),
                        isCurrent = dev.address.isNotEmpty() && dev.address == connectedAddress && state == ConnectionState.CONNECTED,
                        onClick = { vm.connect(dev) },
                        onToggleFavorite = { SettingsRepo.setFavorite(dev.address, if (favorites.containsKey(dev.address)) null else dev.name) },
                        onRename = { aliasTarget = dev; aliasDraft = favorites[dev.address].orEmpty().ifEmpty { dev.name } },
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }

        aliasTarget?.let { target ->
            AlertDialog(
                containerColor = Color(0xFF1C1C1C),
                onDismissRequest = { aliasTarget = null },
                title = { Text(L10n.text("devices_alias_title", language), color = Color.White) },
                text = {
                    OutlinedTextField(
                        value = aliasDraft,
                        onValueChange = { aliasDraft = it },
                        label = { Text(L10n.text("devices_alias_label", language)) },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        SettingsRepo.setFavorite(target.address, aliasDraft.trim().ifEmpty { target.name })
                        aliasTarget = null
                    }) { Text(L10n.text("btn_save", language), color = Color(0xFF3DDC84)) }
                },
                dismissButton = { TextButton(onClick = { aliasTarget = null }) { Text(L10n.text("btn_cancel", language), color = Color(0xFFAAAAAA)) } },
            )
        }
    }
}

@Composable
private fun DeviceRow(
    dev: BleDeviceInfo,
    alias: String,
    favorite: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
) {
    val language by SettingsRepo.language.collectAsState()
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
                Text(alias.ifEmpty { dev.name }, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(dev.address, color = Color(0xFF777777), fontSize = 11.sp)
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                    contentDescription = if (favorite) L10n.text("cd_unfavorite", language) else L10n.text("cd_favorite", language),
                    tint = if (favorite) Color(0xFFFFC107) else Color(0xFF777777),
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onRename, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Edit, L10n.text("cd_alias", language), tint = Color(0xFF888888), modifier = Modifier.size(16.dp))
            }
            TypeChip(dev.transport)
            if (dev.bonded) {
                Spacer(Modifier.size(6.dp))
                Text(L10n.text("devices_bonded", language), color = Color(0xFF3DDC84), fontSize = 11.sp)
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
    val language by SettingsRepo.language.collectAsState()
    val (text, color) = when (type) {
        TransportType.CLASSIC -> L10n.text("type_classic", language) to Color(0xFF66B6FF)
        TransportType.BLE -> "BLE" to Color(0xFF3DDC84)
        TransportType.UNKNOWN -> L10n.text("type_unknown", language) to Color(0xFF888888)
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .padding(horizontal = 2.dp)
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
