package com.bluetooth.carremote.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bluetooth.carremote.data.L10n
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.ui.debug.DebugScreen
import com.bluetooth.carremote.ui.devices.DevicesScreen
import com.bluetooth.carremote.ui.help.HelpScreen
import com.bluetooth.carremote.ui.home.HomeScreen
import com.bluetooth.carremote.ui.remote.RemoteScreen
import com.bluetooth.carremote.ui.settings.SettingsScreen
import com.bluetooth.carremote.ui.wave.WaveScreen

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val tabs = listOf(
    Tab("home", "home", Icons.Filled.Home),
    Tab("devices", "bluetooth", Icons.Filled.Bluetooth),
    Tab("debug", "debug", Icons.Filled.Terminal),
    Tab("remote", "remote", Icons.Filled.SportsEsports),
)

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val language by SettingsRepo.language.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = Color.Black,
        bottomBar = {
            // 遥控器横屏沉浸模式下隐藏底部导航栏
            if (!AppUiState.immersive) {
                NavigationBar(containerColor = Color(0xFF0E0E0E)) {
                    tabs.forEach { tab ->
                        val selected = current == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                AppUiState.immersive = false
                                if (current == tab.route) return@NavigationBarItem
                                // 不使用 saveState/restoreState：保存的状态会把设置页等弹出页面
                                // 恢复到起始页之上，导致点「主页」仍显示旧的设置页
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { inclusive = false }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(L10n.text(tab.label, language)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
        ) {
            composable("home") { HomeScreen(nav) }
            composable("remote") { RemoteScreen(nav) }
            composable("devices") { DevicesScreen(nav) }
            composable("debug") { DebugScreen(nav) }
            composable("settings") { SettingsScreen(nav) }
            composable("help") { HelpScreen(nav) }
            composable("wave") { WaveScreen(nav) }
        }
    }
}
