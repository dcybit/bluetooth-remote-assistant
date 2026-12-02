package com.bluetooth.carremote

import android.app.Application
import com.bluetooth.carremote.bluetooth.BluetoothManager
import com.bluetooth.carremote.gamepad.GamepadManager
import com.bluetooth.carremote.data.MacroRepo
import com.bluetooth.carremote.data.ProfileRepo
import com.bluetooth.carremote.data.SettingsRepo
import com.bluetooth.carremote.data.UpdateManager
import com.bluetooth.carremote.service.ConnectionService

class BluetoothCarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepo.init(this)
        ProfileRepo.init(this)
        MacroRepo.init(this)
        BluetoothManager.init(this)
        GamepadManager.init(this)
        UpdateManager.start(this)
        if (SettingsRepo.keepAlive.value) {
            // 后台启动前台服务可能被系统拒绝（Android 12+），失败不影响主流程
            runCatching { ConnectionService.start(this) }
        }
    }
}
