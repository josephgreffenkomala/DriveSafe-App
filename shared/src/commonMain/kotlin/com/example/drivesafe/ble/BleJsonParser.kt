package com.example.drivesafe.ble

import com.example.drivesafe.model.*
import kotlinx.serialization.json.*

/** Wire keys and byte limits follow DriveSafe-firmware 1.2.0 (config.h / bleif.cpp). */
object BleJsonParser {
    const val MAX_CONTACTS = 5
    const val MAX_FIELD_BYTES = 15
    const val MAX_OWNER_BYTES = 19
    const val MIN_PHONE_LENGTH = 8
    const val MIN_COUNTDOWN = 5
    const val MAX_COUNTDOWN = 120
    private val reserved = setOf("n", "p", "pr", "owner", "profile", "countdown", "contacts")
    private val phonePattern = Regex("^\\+?[0-9]+$")
    private val ussdPattern = Regex("^[*#0-9]+$")

    private fun JsonObject.s(key: String, default: String = "") =
        (get(key) as? JsonPrimitive)?.contentOrNull ?: default

    private fun JsonObject.i(key: String, default: Int = 0) =
        (get(key) as? JsonPrimitive)?.intOrNull ?: default

    private fun JsonObject.d(key: String) =
        (get(key) as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() } ?: 0.0

    private fun objectOf(json: String) = Json.parseToJsonElement(json).jsonObject

    fun parseStatus(json: String): DeviceStatusPayload? =
        runCatching {
                val o = objectOf(json)
                require(o.s("st").isNotEmpty())
                DeviceStatusPayload(
                    parseDeviceStatus(o.s("st")),
                    o.i("bat").coerceIn(0, 100),
                    o.i("sens") == 1,
                    o.i("gps") == 1,
                    o.i("sat"),
                    o.i("gsm").coerceIn(0, 100),
                    o.d("spd").toFloat(),
                    o.i("con"),
                    o.i("cd"),
                    o.s("prof"),
                )
            }
            .getOrNull()

    fun parseEvent(json: String): AccidentEvent? =
        runCatching {
                val o = objectOf(json)
                require(o.containsKey("ph")) // {} is the firmware's cleared-event sentinel.
                AccidentEvent(
                    o.i("seq", -1),
                    parseEventPhase(o.s("ph")),
                    (o["ts"] as? JsonPrimitive)?.longOrNull ?: 0L,
                    o.d("g").toFloat(),
                    o.d("j").toFloat(),
                    o.d("r").toFloat(),
                    o.d("roll").toFloat(),
                    o.d("pitch").toFloat(),
                    o.i("sev"),
                    o.s("sevn"),
                    o.i("type"),
                    o.s("typen"),
                    o.d("lat"),
                    o.d("lon"),
                    o.s("map"),
                )
            }
            .getOrNull()

    fun parseConfig(json: String): DeviceConfigSnapshot? =
        runCatching {
                val o = objectOf(json)
                require(o.containsKey("own") && o.containsKey("prof") && o.containsKey("cd"))
                val contacts =
                    (o["c"] as? JsonArray).orEmpty().mapIndexed { index, el ->
                        val c = el.jsonObject
                        EmergencyContact(
                            name = c.s("n"),
                            phone = c.s("p"),
                            priority = c.i("pr", index + 1),
                        )
                    }
                DeviceConfigSnapshot(
                    o.s("dev"),
                    o.s("own"),
                    o.s("prof"),
                    o.i("cd"),
                    o.i("cnt", contacts.size),
                    o.i("max", MAX_CONTACTS),
                    contacts,
                    o.s("bal"),
                    o.i("balage"),
                )
            }
            .getOrNull()

    fun validateText(label: String, value: String, maxBytes: Int = MAX_FIELD_BYTES): String? =
        when {
            value.isBlank() -> "$label tidak boleh kosong"
            value.encodeToByteArray().size > maxBytes -> "$label maksimal $maxBytes byte UTF-8"
            value.any { it in "\"\\/{}" || it.code < 32 || it.code in 127..159 } ->
                "$label tidak boleh mengandung tanda kutip, garis miring, kurung kurawal, atau karakter kontrol"
            value in reserved -> "$label tidak boleh sama dengan kata kunci alat"
            else -> null
        }

    fun validatePhone(phone: String): String? =
        when {
            phone.length !in MIN_PHONE_LENGTH..MAX_FIELD_BYTES -> "Nomor harus 8–15 karakter"
            !phonePattern.matches(phone) -> "Nomor hanya boleh angka dan awalan +"
            else -> null
        }

    fun validateContact(name: String, phone: String) =
        validateText("Nama", name) ?: validatePhone(phone)

    fun validateContact(contact: EmergencyContact) = validateContact(contact.name, contact.phone)

    fun validateUssd(code: String): String? =
        when {
            code.length !in 3..17 -> "Kode USSD harus 3–17 karakter"
            !ussdPattern.matches(code) -> "Kode USSD hanya boleh angka, * dan #"
            else -> null
        }

    fun isValidProfile(profile: String) = profile in VehicleProfile.OPTIONS

    fun isValidCountdown(seconds: Int) = seconds in MIN_COUNTDOWN..MAX_COUNTDOWN

    fun buildConfigJson(config: DeviceConfig): Result<String> = runCatching {
        validateText("Nama pemilik", config.owner, MAX_OWNER_BYTES)?.let { error(it) }
        require(isValidProfile(config.profile)) { "Profil kendaraan tidak valid" }
        require(isValidCountdown(config.countdownSeconds)) { "Hitung mundur harus 5–120 detik" }
        require(config.contacts.size <= MAX_CONTACTS) { "Maksimal 5 kontak" }
        config.contacts.forEach { validateContact(it)?.let { error(it) } }
        require(config.contacts.map { it.phone }.distinct().size == config.contacts.size) {
            "Nomor kontak harus unik"
        }
        require(
            config.contacts.map { it.priority }.sorted() == (1..config.contacts.size).toList()
        ) {
            "Prioritas kontak harus berurutan"
        }
        buildJsonObject {
                put("owner", config.owner)
                put("profile", config.profile)
                put("countdown", config.countdownSeconds)
                // Firmware 1.2.0 clears its contact store before reading this array, even empty.
                putJsonArray("contacts") {
                    config.contacts
                        .sortedBy { it.priority }
                        .forEach { c ->
                            addJsonObject {
                                put("n", c.name)
                                put("p", c.phone)
                                put("pr", c.priority)
                            }
                        }
                }
            }
            .toString()
            .also {
                require(it.encodeToByteArray().size < 768) {
                    "Konfigurasi harus kurang dari 768 byte"
                }
            }
    }
}
