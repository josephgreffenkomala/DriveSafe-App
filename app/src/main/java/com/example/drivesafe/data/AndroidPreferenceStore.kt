package com.example.drivesafe.data

import android.content.Context

class AndroidPreferenceStore(context: Context) : PreferenceStore {
    private val prefs = context.getSharedPreferences("drivesafe_mobile", Context.MODE_PRIVATE)

    override fun get(key: String): String? = prefs.getString(key, null)

    override fun put(key: String, value: String?) {
        check(prefs.edit().putString(key, value).commit()) { "Gagal menyimpan data di HP" }
    }
}
