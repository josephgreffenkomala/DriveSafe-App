package com.example.drivesafe

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.drivesafe.ble.BlePermissions
import com.example.drivesafe.model.DeviceStatus

class MainActivity : ComponentActivity() {
    private val runtime
        get() = (application as DriveSafeApp).runtime

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.all { it }) runtime.device.startScan()
            else {
                Toast.makeText(
                        this,
                        "Izin Bluetooth dibutuhkan untuk menghubungkan alat. Coba lagi lewat Hubungkan alat.",
                        Toast.LENGTH_LONG,
                    )
                    .show()
                val permanentlyDenied =
                    BlePermissions.getRequiredPermissions().any {
                        androidx.core.content.ContextCompat.checkSelfPermission(this, it) !=
                            android.content.pm.PackageManager.PERMISSION_GRANTED &&
                            !shouldShowRequestPermissionRationale(it)
                    }
                if (permanentlyDenied)
                    android.app.AlertDialog.Builder(this)
                        .setTitle("Izinkan koneksi alat")
                        .setMessage(
                            "Aktifkan izin Bluetooth atau lokasi untuk DriveSafe di Pengaturan aplikasi, lalu kembali dan cari alat lagi."
                        )
                        .setPositiveButton("Buka Pengaturan") { _, _ ->
                            startActivity(
                                android.content.Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:$packageName"),
                                )
                            )
                        }
                        .setNegativeButton("Batal", null)
                        .show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (BlePermissions.hasPermissions(this)) runtime.device.autoConnect()
        setContent {
            val state by runtime.device.ui.collectAsState()
            BackHandler(
                state.countdown != null ||
                    state.lastEvent != null ||
                    state.status?.status == DeviceStatus.ALERT
            ) {}
            DriveSafeAppContent(runtime) {
                if (BlePermissions.hasPermissions(this)) runtime.device.startScan()
                else permissionLauncher.launch(BlePermissions.getRequiredPermissions())
            }
        }
    }
}
