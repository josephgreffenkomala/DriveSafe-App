package com.example.drivesafe

import android.app.Application
import com.example.drivesafe.ble.AndroidBleTransport
import com.example.drivesafe.data.AndroidPreferenceStore

class DriveSafeApp : Application() {
    val runtime by lazy {
        DriveSafeRuntime(AndroidBleTransport(this), AndroidPreferenceStore(this))
    }
}
