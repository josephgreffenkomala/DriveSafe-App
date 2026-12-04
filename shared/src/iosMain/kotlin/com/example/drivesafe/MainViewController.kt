package com.example.drivesafe

import androidx.compose.ui.window.ComposeUIViewController
import com.example.drivesafe.ble.IosBleTransport
import com.example.drivesafe.data.PreferenceStore
import platform.Foundation.NSUserDefaults

private class IosPreferenceStore : PreferenceStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun get(key: String) = defaults.stringForKey(key)

    override fun put(key: String, value: String?) {
        if (value == null) defaults.removeObjectForKey(key)
        else defaults.setObject(value, forKey = key)
    }
}

// One runtime per process keeps the CBCentralManager and delegate alive across SwiftUI updates.
private val runtime by lazy { DriveSafeRuntime(IosBleTransport(), IosPreferenceStore()) }

fun MainViewController() = ComposeUIViewController {
    androidx.compose.runtime.LaunchedEffect(Unit) { runtime.device.autoConnect() }
    DriveSafeAppContent(runtime)
}
