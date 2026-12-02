package com.bluetooth.carremote.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.Macro
import com.bluetooth.carremote.data.MacroRepo
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.ui.common.ConnectionBadge
import com.bluetooth.carremote.ui.common.SectionCard
import com.bluetooth.carremote.viewmodel.RemoteViewModel

@Composable
fun HomeScreen(nav: NavController) {
    val state by BluetoothManager.state.collectAsState()
    val connectedName by BluetoothManager.connectedName.collectAsState()
    val macros by MacroRepo.macros.collectAsState()
    val language by SettingsRepo.language.collectAsState()
    val remoteVm: RemoteViewModel = viewModel()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(L10n.text("title_home", language), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Row(Modifier.clickable { nav.navigate("devices") }, verticalAlignment = Alignment.CenterVertically) {
                    ConnectionBadge(state, connectedName)
                    Text(" ›", color = Color(0xFF666666), fontSize = 14.sp)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { nav.navigate("settings") }) {
                    Icon(Icons.Filled.Settings, contentDescription = L10n.text("cd_settings", language), tint = Color(0xFFCCCCCC))
                }
            }
        }
        item {
            SectionCard(title = L10n.text("home_features", language)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeatureRow(Icons.Filled.SportsEsports, L10n.text("remote", language), L10n.text("home_remote_desc", language)) {
                        nav.navigate("remote")
                    }
                    FeatureRow(Icons.Filled.Terminal, L10n.text("debug", language), L10n.text("home_debug_desc", language)) {
                        nav.navigate("debug")
                    }
                    FeatureRow(Icons.Filled.Bluetooth, L10n.text("bluetooth", language), L10n.text("home_bt_desc", language)) {
                        nav.navigate("devices")
                    }
                }
            }
        }
        if (macros.isNotEmpty()) {
            item { SectionCard(title = L10n.text("home_macros", language)) {} }
            items(macros, key = { it.id }) { macro ->
                MacroRow(macro) { remoteVm.runMacro(macro.id) }
            }
        }
        item {
            SectionCard(title = L10n.text("home_system", language)) {
                Row(
                    Modifier.fillMaxWidth().clickable { nav.navigate("settings") },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Settings, null, tint = Color(0xFFCCCCCC), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(10.dp))
                    Text(L10n.text("settings", language), color = Color(0xFFE0E0E0), fontSize = 15.sp)
                    Spacer(Modifier.weight(1f))
                    Text("›", color = Color(0xFF666666), fontSize = 18.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, title: String, desc: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = Color(0xFF3DDC84), modifier = Modifier.size(26.dp))
            Spacer(Modifier.size(12.dp))
            Column {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(desc, color = Color(0xFF9AA0A6), fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("›", color = Color(0xFF555555), fontSize = 20.sp)
        }
    }
}

@Composable
private fun MacroRow(macro: Macro, onRun: () -> Unit) {
    val language by SettingsRepo.language.collectAsState()
    Card(
        onClick = onRun,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.PlayArrow, null, tint = Color(0xFF3DDC84))
            Spacer(Modifier.size(10.dp))
            Text(macro.name, color = Color(0xFFE0E0E0), fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Text("${macro.steps.size}${L10n.text("remote_steps", language)}", color = Color(0xFF777777), fontSize = 12.sp)
        }
    }
}
