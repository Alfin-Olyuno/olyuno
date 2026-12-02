package app.tunes.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pilihan model untuk Olyuno AI. [label] = nama tampilan di aplikasi, [defaultId] = ID model Gemini yang dipanggil
 * (bisa diganti pengguna di pengaturan karena daftar model gratis Google sering berubah).
 */
enum class AiModel(val label: String, val defaultId: String) {
    /** Model buatan Olyuno sendiri (hasil fine-tune), berjalan di server Olyuno; kalau server mati, proxy memakai Gemini. */
    Olyuno10("Olyuno 1.0", "olyuno-1.0"),
    Olyuno35("Gemini 3.5 Flash", "gemini-3.5-flash"),
}

/**
 * Pengaturan Olyuno AI: ID perangkat acak (untuk pembatas laju di server), model terpilih, dan ID model.
 * Kunci API Gemini TIDAK ada di aplikasi: disimpan di server Olyuno dan dikelola lewat APK admin.
 * Sengaja TIDAK diekspor di cadangan (Backup.kt) dan tidak pernah dicatat di log.
 */
class AiPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("ai_prefs", Context.MODE_PRIVATE)

    /** ID acak per pemasangan; hanya dipakai server untuk membatasi laju, tidak terkait identitas pengguna. */
    val deviceId: String = (prefs.getString(DEVICE, null)?.takeIf { it.length in 16..64 } ?: newDeviceId().also {
        prefs.edit().putString(DEVICE, it).apply()
    }).also {
        // Bersihkan sisa kunci API dari versi lama (kalau ada).
        if (prefs.contains(KEY)) prefs.edit().remove(KEY).apply()
    }

    private val _model = MutableStateFlow(
        runCatching { AiModel.valueOf(prefs.getString(MODEL, null) ?: "") }.getOrDefault(AiModel.Olyuno10),
    )
    val model: StateFlow<AiModel> = _model.asStateFlow()

    private val _modelIds = MutableStateFlow(AiModel.entries.associateWith { m -> prefs.getString(ID_PREFIX + m.name, null)?.takeIf { it.isNotBlank() } ?: m.defaultId })
    val modelIds: StateFlow<Map<AiModel, String>> = _modelIds.asStateFlow()

    private val _saveHistory = MutableStateFlow(prefs.getBoolean(SAVE_HISTORY, true))
    /** Simpan obrolan Olyuno AI ke Riwayat chat (bawaan nyala). */
    val saveHistory: StateFlow<Boolean> = _saveHistory.asStateFlow()

    fun setSaveHistory(on: Boolean) {
        prefs.edit().putBoolean(SAVE_HISTORY, on).apply()
        _saveHistory.value = on
    }

    fun idOf(model: AiModel): String = _modelIds.value[model] ?: model.defaultId

    fun setModel(model: AiModel) {
        prefs.edit().putString(MODEL, model.name).apply()
        _model.value = model
    }

    fun setModelId(model: AiModel, id: String) {
        val v = id.trim().ifEmpty { model.defaultId }
        prefs.edit().putString(ID_PREFIX + model.name, v).apply()
        _modelIds.value = _modelIds.value + (model to v)
    }

    private companion object {
        const val KEY = "gemini_key"
        const val DEVICE = "device_id"
        fun newDeviceId(): String = java.util.UUID.randomUUID().toString().replace("-", "")
        const val MODEL = "model"
        const val SAVE_HISTORY = "save_history"
        const val ID_PREFIX = "model_id_"
    }
}
