package app.tunes.data

import android.content.Context
import app.tunes.lyrics.Languages
import app.tunes.lyrics.TranslationEngine
import app.tunes.lyrics.TranslationPrompt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pengaturan layar lirik: mengikuti per lirik, terjemahan (nyala/mati) dan bahasa tujuannya. */
class LyricsPrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("lyrics_prefs", Context.MODE_PRIVATE)

    private val _followLine = MutableStateFlow(prefs.getBoolean(FOLLOW, true))
    val followLine: StateFlow<Boolean> = _followLine.asStateFlow()

    private val _translate = MutableStateFlow(prefs.getBoolean(TRANSLATE, false))
    val translate: StateFlow<Boolean> = _translate.asStateFlow()

    private val _target = MutableStateFlow(prefs.getString(TARGET, null) ?: Languages.defaultCode())
    val target: StateFlow<String> = _target.asStateFlow()

    // Mesin terjemahan ("google" / "gemini") dan gaya terjemahan buatan pengguna (kosong = bawaan).
    private val _engine = MutableStateFlow(
        if (prefs.getString(ENGINE, null) == "gemini") TranslationEngine.Gemini else TranslationEngine.Google,
    )
    val engine: StateFlow<TranslationEngine> = _engine.asStateFlow()

    private val _prompt = MutableStateFlow((prefs.getString(PROMPT, null) ?: "").take(TranslationPrompt.MAX))
    val prompt: StateFlow<String> = _prompt.asStateFlow()

    fun setEngine(e: TranslationEngine) {
        prefs.edit().putString(ENGINE, if (e == TranslationEngine.Gemini) "gemini" else "google").apply()
        _engine.value = e
    }

    fun setPrompt(text: String) {
        val v = text.trim().take(TranslationPrompt.MAX)
        prefs.edit().putString(PROMPT, v).apply()
        _prompt.value = v
    }

    // Jaga layar tetap hidup selama aplikasi terbuka; mati = mengikuti pengaturan layar sistem.
    private val _keepAwake = MutableStateFlow(prefs.getBoolean(KEEP_AWAKE, false))
    val keepAwake: StateFlow<Boolean> = _keepAwake.asStateFlow()

    fun setKeepAwake(on: Boolean) {
        prefs.edit().putBoolean(KEEP_AWAKE, on).apply()
        _keepAwake.value = on
    }

    fun setFollowLine(on: Boolean) {
        prefs.edit().putBoolean(FOLLOW, on).apply()
        _followLine.value = on
    }

    fun setTranslate(on: Boolean) {
        prefs.edit().putBoolean(TRANSLATE, on).apply()
        _translate.value = on
    }

    // Romanisasi lirik (cara baca huruf Latin untuk lirik Jepang, Korea, Arab).
    private val _romanize = MutableStateFlow(prefs.getBoolean(ROMANIZE, false))
    val romanize: StateFlow<Boolean> = _romanize.asStateFlow()

    fun setRomanize(on: Boolean) {
        prefs.edit().putBoolean(ROMANIZE, on).apply()
        _romanize.value = on
    }

    fun setTarget(code: String) {
        prefs.edit().putString(TARGET, code).apply()
        _target.value = code
    }

    private companion object {
        const val FOLLOW = "follow_line"
        const val TRANSLATE = "translate"
        const val TARGET = "target_lang"
        const val ROMANIZE = "romanize"
        const val KEEP_AWAKE = "keep_awake"
        const val ENGINE = "translate_engine"
        const val PROMPT = "translate_prompt"
    }
}
