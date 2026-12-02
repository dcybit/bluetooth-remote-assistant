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
        if (SettingsRepo.keepAlive.value) ConnectionService.start(this)
    }
}
