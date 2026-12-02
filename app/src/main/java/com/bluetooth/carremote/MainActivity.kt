package com.bluetooth.carremote

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.InputDevice
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.bluetooth.carremote.gamepad.GamepadManager
import com.bluetooth.carremote.ui.AppNav
import com.bluetooth.carremote.ui.theme.CarRemoteTheme

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (GamepadManager.handleKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (GamepadManager.handleMotionEvent(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    /**
     * 部分 ROM 将手柄右摇杆（AXIS_RX/RY）按 SOURCE_CLASS_POINTER 分发到触摸/指针通道，
     * 不会进入 dispatchGenericMotionEvent。这里在 dispatchTouchEvent 中把手柄来源的事件
     * 也转发给 GamepadManager；触摸屏/鼠标事件保持原样交给系统，不影响普通触控。
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val src = event.source
        val fromGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (fromGamepad && event.device?.isVirtual == false) {
            GamepadManager.handleMotionEvent(event)
            return true
        }
        return super.dispatchTouchEvent(event)
    }
}
