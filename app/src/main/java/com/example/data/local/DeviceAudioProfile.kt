package com.example.data.local

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class AudioDeviceCategory(val label: String) {
    SPEAKER("Speaker"),
    WIRED("Wired"),
    BLUETOOTH("Bluetooth");

    companion object {
        fun fromName(raw: String?): AudioDeviceCategory =
            entries.firstOrNull { it.name == raw } ?: SPEAKER
    }
}

data class ActiveOutputDevice(
    val key: String,
    val displayName: String,
    val category: AudioDeviceCategory
)

data class DeviceAudioProfile(
    val key: String,
    val displayName: String,
    val category: AudioDeviceCategory,
    val eqEnabled: Boolean = false,
    val presetName: String = EqPreset.FLAT.name,
    val bandsDb: List<Float> = EqPreset.FLAT.gainsDb,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val loudnessMb: Int = 0,
    val preampDb: Float = 0f,
    val balance: Float = 0f,
    val monoEnabled: Boolean = false,
    val lastUsedAt: Long = System.currentTimeMillis()
) {
    val eqPreset: EqPreset
        get() = EqPreset.fromName(presetName)

    fun sanitized(): DeviceAudioProfile {
        val safeBands = if (bandsDb.size == 5) {
            bandsDb.map { it.coerceIn(-12f, 12f) }
        } else {
            EqPreset.FLAT.gainsDb
        }
        return copy(
            bandsDb = safeBands,
            bassBoost = bassBoost.coerceIn(0, 1000),
            virtualizer = virtualizer.coerceIn(0, 1000),
            loudnessMb = loudnessMb.coerceIn(0, 1000),
            preampDb = preampDb.coerceIn(-12f, 12f),
            balance = balance.coerceIn(-1f, 1f)
        )
    }

    fun resetToFlat(): DeviceAudioProfile = copy(
        eqEnabled = false,
        presetName = EqPreset.FLAT.name,
        bandsDb = EqPreset.FLAT.gainsDb,
        bassBoost = 0,
        virtualizer = 0,
        loudnessMb = 0,
        preampDb = 0f,
        balance = 0f,
        monoEnabled = false,
        lastUsedAt = System.currentTimeMillis()
    )
}

object AudioDeviceProfileCodec {
    const val KEY_SPEAKER = "speaker"
    const val KEY_WIRED = "wired"
    const val NAME_SPEAKER = "Phone Speaker"
    const val NAME_WIRED = "Wired Headphones"
    const val NAME_BT_FALLBACK = "Bluetooth Audio"

    fun bluetoothKey(deviceName: String): String {
        val normalized = deviceName.trim().lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .ifEmpty { NAME_BT_FALLBACK.lowercase(Locale.ROOT) }
        return "bt:$normalized"
    }

    fun defaultSpeaker(): DeviceAudioProfile = DeviceAudioProfile(
        key = KEY_SPEAKER,
        displayName = NAME_SPEAKER,
        category = AudioDeviceCategory.SPEAKER
    )

    fun defaultWired(): DeviceAudioProfile = DeviceAudioProfile(
        key = KEY_WIRED,
        displayName = NAME_WIRED,
        category = AudioDeviceCategory.WIRED
    )

    fun defaultFor(device: ActiveOutputDevice): DeviceAudioProfile = when (device.category) {
        AudioDeviceCategory.SPEAKER -> defaultSpeaker()
        AudioDeviceCategory.WIRED -> defaultWired()
        AudioDeviceCategory.BLUETOOTH -> DeviceAudioProfile(
            key = device.key,
            displayName = device.displayName.ifBlank { NAME_BT_FALLBACK },
            category = AudioDeviceCategory.BLUETOOTH
        )
    }

    fun summaryBadge(profile: DeviceAudioProfile): String = when {
        !profile.eqEnabled && profile.preampDb == 0f && profile.balance == 0f && !profile.monoEnabled -> "Off"
        profile.eqEnabled -> profile.eqPreset.displayName
        profile.monoEnabled -> "Mono"
        else -> "DSP"
    }

    fun resolveActiveOutputDevice(context: Context): ActiveOutputDevice {
        val audioManager = context.getSystemService(AudioManager::class.java)
            ?: return ActiveOutputDevice(KEY_SPEAKER, NAME_SPEAKER, AudioDeviceCategory.SPEAKER)

        val outputs = runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink }
        }.getOrDefault(emptyList())

        val btDevice = outputs.firstOrNull { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> false
            }
        }
        if (btDevice != null) {
            val rawName = runCatching { btDevice.productName?.toString()?.trim() }.getOrNull().orEmpty()
            val cleanName = rawName.takeIf {
                it.isNotEmpty() && !it.equals(android.os.Build.MODEL, ignoreCase = true)
            } ?: NAME_BT_FALLBACK
            return ActiveOutputDevice(
                key = bluetoothKey(cleanName),
                displayName = cleanName,
                category = AudioDeviceCategory.BLUETOOTH
            )
        }

        val wiredDevice = outputs.firstOrNull { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> true
                else -> false
            }
        }
        if (wiredDevice != null) {
            return ActiveOutputDevice(
                key = KEY_WIRED,
                displayName = NAME_WIRED,
                category = AudioDeviceCategory.WIRED
            )
        }

        return ActiveOutputDevice(KEY_SPEAKER, NAME_SPEAKER, AudioDeviceCategory.SPEAKER)
    }

    fun parseMap(json: String?): Map<String, DeviceAudioProfile> {
        val map = linkedMapOf<String, DeviceAudioProfile>(
            KEY_SPEAKER to defaultSpeaker(),
            KEY_WIRED to defaultWired()
        )
        if (json.isNullOrBlank()) return map

        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("key").trim()
                if (key.isEmpty()) continue
                val category = AudioDeviceCategory.fromName(obj.optString("category"))
                val displayName = obj.optString("displayName").ifBlank {
                    when (category) {
                        AudioDeviceCategory.SPEAKER -> NAME_SPEAKER
                        AudioDeviceCategory.WIRED -> NAME_WIRED
                        AudioDeviceCategory.BLUETOOTH -> NAME_BT_FALLBACK
                    }
                }
                val bandsArr = obj.optJSONArray("bandsDb")
                val bands = if (bandsArr != null && bandsArr.length() == 5) {
                    (0 until 5).map { idx -> bandsArr.optDouble(idx, 0.0).toFloat() }
                } else {
                    EqPreset.FLAT.gainsDb
                }
                map[key] = DeviceAudioProfile(
                    key = key,
                    displayName = displayName,
                    category = category,
                    eqEnabled = obj.optBoolean("eqEnabled", false),
                    presetName = obj.optString("presetName", EqPreset.FLAT.name),
                    bandsDb = bands,
                    bassBoost = obj.optInt("bassBoost", 0),
                    virtualizer = obj.optInt("virtualizer", 0),
                    loudnessMb = obj.optInt("loudnessMb", 0),
                    preampDb = obj.optDouble("preampDb", 0.0).toFloat(),
                    balance = obj.optDouble("balance", 0.0).toFloat(),
                    monoEnabled = obj.optBoolean("monoEnabled", false),
                    lastUsedAt = obj.optLong("lastUsedAt", 0L)
                ).sanitized()
            }
        }
        return map
    }

    fun orderedList(map: Map<String, DeviceAudioProfile>, activeKey: String): List<DeviceAudioProfile> {
        val speaker = map[KEY_SPEAKER] ?: defaultSpeaker()
        val wired = map[KEY_WIRED] ?: defaultWired()
        val btProfiles = map.values
            .filter { it.category == AudioDeviceCategory.BLUETOOTH }
            .sortedWith(compareByDescending<DeviceAudioProfile> { it.key == activeKey }.thenByDescending { it.lastUsedAt })
        return listOf(speaker, wired) + btProfiles
    }

    fun encodeMap(profiles: Map<String, DeviceAudioProfile>): String {
        val arr = JSONArray()
        profiles.values.forEach { raw ->
            val p = raw.sanitized()
            val obj = JSONObject().apply {
                put("key", p.key)
                put("displayName", p.displayName)
                put("category", p.category.name)
                put("eqEnabled", p.eqEnabled)
                put("presetName", p.presetName)
                put("bandsDb", JSONArray().apply { p.bandsDb.forEach { put(it.toDouble()) } })
                put("bassBoost", p.bassBoost)
                put("virtualizer", p.virtualizer)
                put("loudnessMb", p.loudnessMb)
                put("preampDb", p.preampDb.toDouble())
                put("balance", p.balance.toDouble())
                put("monoEnabled", p.monoEnabled)
                put("lastUsedAt", p.lastUsedAt)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun exportBackupJson(profiles: List<DeviceAudioProfile>): String {
        val map = linkedMapOf<String, DeviceAudioProfile>()
        profiles.forEach { map[it.key] = it.sanitized() }
        val wrapper = JSONObject().apply {
            put("app", "Beatz")
            put("type", "eq_device_profiles")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("profiles", JSONArray(encodeMap(map)))
        }
        return wrapper.toString(2)
    }

    fun importBackupJson(rawJson: String): Result<List<DeviceAudioProfile>> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Backup file is empty" }
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val obj = JSONObject(trimmed)
            obj.optJSONArray("profiles")
                ?: error("No equalizer profiles found in this file")
        }
        val parsed = mutableListOf<DeviceAudioProfile>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val key = item.optString("key").trim()
            if (key.isEmpty()) continue
            val category = AudioDeviceCategory.fromName(item.optString("category"))
            val displayName = item.optString("displayName").trim().ifBlank {
                when (category) {
                    AudioDeviceCategory.SPEAKER -> NAME_SPEAKER
                    AudioDeviceCategory.WIRED -> NAME_WIRED
                    AudioDeviceCategory.BLUETOOTH -> NAME_BT_FALLBACK
                }
            }
            val bandsArr = item.optJSONArray("bandsDb")
            val bands = if (bandsArr != null && bandsArr.length() == 5) {
                (0 until 5).map { idx -> bandsArr.optDouble(idx, 0.0).toFloat() }
            } else {
                EqPreset.FLAT.gainsDb
            }
            parsed.add(
                DeviceAudioProfile(
                    key = key,
                    displayName = displayName,
                    category = category,
                    eqEnabled = item.optBoolean("eqEnabled", false),
                    presetName = item.optString("presetName", EqPreset.FLAT.name),
                    bandsDb = bands,
                    bassBoost = item.optInt("bassBoost", 0),
                    virtualizer = item.optInt("virtualizer", 0),
                    loudnessMb = item.optInt("loudnessMb", 0),
                    preampDb = item.optDouble("preampDb", 0.0).toFloat(),
                    balance = item.optDouble("balance", 0.0).toFloat(),
                    monoEnabled = item.optBoolean("monoEnabled", false),
                    lastUsedAt = item.optLong("lastUsedAt", System.currentTimeMillis())
                ).sanitized()
            )
        }
        require(parsed.isNotEmpty()) { "No valid equalizer profiles found" }
        parsed
    }
}
