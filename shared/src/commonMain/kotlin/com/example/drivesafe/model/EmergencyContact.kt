package com.example.drivesafe.model

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
@kotlinx.serialization.Serializable
data class EmergencyContact(
    val id: String = Uuid.random().toString(),
    val name: String,
    val phone: String,
    val priority: Int, // angka terkecil = kontak utama (penerima missed call)
)
