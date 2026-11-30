package com.mecanum.car

import android.app.Application
import com.mecanum.car.bluetooth.BluetoothManager
import com.mecanum.car.data.MacroRepo
import com.mecanum.car.data.SettingsRepo

class MecanumApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepo.init(this)
        MacroRepo.init(this)
        BluetoothManager.init(this)
    }
}
