package com.bluetooth.carremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.bluetooth.carremote.ui.AppNav
import com.bluetooth.carremote.ui.theme.CarRemoteTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 纯黑界面：固定使用浅色系统栏图标，避免系统浅色模式下状态栏图标变深色而不可见
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            CarRemoteTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    AppNav()
                }
            }
        }
    }
}
