package app.tunes.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import app.tunes.innertube.normalizePhoto
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Akun Olyuno (login Google lewat Supabase Auth). Terpisah dari akun YouTube Music ([AccountStore]). */
data class OlyunoUser(val id: String, val name: String, val email: String?, val photoUrl: String?)

/** Hasil satu kali coba masuk. */
enum class SignInOutcome { Success, Cancelled, NoAccount, Offline, Failed }

/**
 * Client ID OAuth tipe Web dari Google Cloud (proyek olyuno-music). Dipakai sebagai serverClientId supaya Google
 * menerbitkan ID token yang bisa diverifikasi Supabase. Bukan rahasia (Client secret tidak ada di aplikasi).
 */
private const val GOOGLE_WEB_CLIENT_ID =
    "429064010269-17s5tth1mfk9l809g3369t2q9omdommi.apps.googleusercontent.com"

/** Enkripsi token sesi dengan kunci AES-GCM di Android Keystore. Mengembalikan null kalau gagal, tidak melempar. */
private object AuthCipher {
    private const val ALIAS = "olyuno_auth_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String? = try {
        val c = Cipher.getInstance(TRANSFORMATION)
        c.init(Cipher.ENCRYPT_MODE, key())
        Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }

    fun decrypt(encoded: String): String? = try {
        val raw = Base64.decode(encoded, Base64.NO_WRAP)
        if (raw.size <= IV_BYTES) {
            null
        } else {
            val c = Cipher.getInstance(TRANSFORMATION)
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES))
            String(c.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }
}

/**
 * Login akun Olyuno: Google (Credential Manager) -> ID token -> ditukar ke sesi Supabase lewat REST (tanpa SDK
 * tambahan). Sesi (access + refresh token) disimpan terenkripsi; profil (nama, email, foto) di SharedPreferences.
 * [accessToken] menyegarkan token otomatis; dipakai tahap berikutnya (sinkron data per akun).
 */
class OlyunoAuth(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("olyuno_auth", Context.MODE_PRIVATE)

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val _customName = MutableStateFlow(prefs.getString(KEY_CUSTOM_NAME, null)?.takeIf { it.isNotBlank() })

    /** Nama tampilan buatan pengguna (hanya di Olyuno; akun Google tidak berubah). null = nama asli. */
    val customName: StateFlow<String?> = _customName.asStateFlow()

    private val _customPhoto = MutableStateFlow(
        prefs.getString(KEY_CUSTOM_PHOTO, null)?.takeIf { java.io.File(it).exists() },
    )

    /** Path foto profil buatan pengguna (hanya di Olyuno). null = foto asli Google. Filenya dihapus saat keluar. */
    val customPhoto: StateFlow<String?> = _customPhoto.asStateFlow()

    @Synchronized
    fun setCustomName(name: String) {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(30).ifBlank { null }
        prefs.edit().apply { if (clean == null) remove(KEY_CUSTOM_NAME) else putString(KEY_CUSTOM_NAME, clean) }.apply()
        _customName.value = clean
    }

    /** Atur foto tampilan; null = kembali ke foto asli. File foto lama dihapus. */
    @Synchronized
    fun setCustomPhoto(path: String?) {
        val old = _customPhoto.value
        prefs.edit().apply { if (path == null) remove(KEY_CUSTOM_PHOTO) else putString(KEY_CUSTOM_PHOTO, path) }.apply()
        _customPhoto.value = path
        if (old != null && old != path) runCatching { java.io.File(old).delete() }
    }

    private val _user = MutableStateFlow(loadUser())

    /** null = belum masuk ke akun Olyuno. */
    val user: StateFlow<OlyunoUser?> = _user.asStateFlow()

    private class Session(val access: String, val refresh: String, val expiresAtMs: Long)

    private fun loadUser(): OlyunoUser? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        // Tanpa token yang bisa dibaca (kunci Keystore hilang), sesi dianggap berakhir.
        if (loadSession() == null) {
            clearLocal()
            return null
        }
        return OlyunoUser(
            id = id,
            name = prefs.getString(KEY_NAME, null) ?: "Olyuno",
            email = prefs.getString(KEY_EMAIL, null),
            photoUrl = prefs.getString(KEY_PHOTO, null),
        )
    }

    private fun loadSession(): Session? {
        val enc = prefs.getString(KEY_SESSION, null) ?: return null
        val raw = AuthCipher.decrypt(enc) ?: return null
        return try {
            val o = JSONObject(raw)
            Session(o.getString("a"), o.getString("r"), o.getLong("e"))
        } catch (e: Exception) {
            null
        }
    }

    private fun saveSession(s: Session): Boolean {
        val json = JSONObject().put("a", s.access).put("r", s.refresh).put("e", s.expiresAtMs).toString()
        val enc = AuthCipher.encrypt(json) ?: return false
        prefs.edit().putString(KEY_SESSION, enc).apply()
        return true
    }

    private fun clearLocal() {
        _customPhoto.value?.let { runCatching { java.io.File(it).delete() } }
        _customName.value = null
        _customPhoto.value = null
        prefs.edit().clear().apply()
        _user.value = null
    }

    /**
     * Tampilkan pemilih akun Google, lalu masuk ke Olyuno. [activityContext] harus Context Activity (jendela
     * pemilih akun butuh itu). Aman dipanggil dari thread utama.
     */
    suspend fun signIn(activityContext: Context, onPicked: () -> Unit = {}): SignInOutcome {
        val idToken = try {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(GOOGLE_WEB_CLIENT_ID).build())
                .build()
            val cred = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleIdTokenCredential.createFrom(cred.data).idToken
            } else {
                return SignInOutcome.Failed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            return SignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            return SignInOutcome.NoAccount
        } catch (e: GetCredentialException) {
            return SignInOutcome.Failed
        } catch (e: Exception) {
            return SignInOutcome.Failed
        }
        onPicked()
        return withContext(Dispatchers.IO) {
            try {
                val body = JSONObject().put("provider", "google").put("id_token", idToken).toString()
                val text = post("/auth/v1/token?grant_type=id_token", body, bearer = null)
                    ?: return@withContext SignInOutcome.Failed
                if (applyTokenResponse(text)) SignInOutcome.Success else SignInOutcome.Failed
            } catch (e: IOException) {
                SignInOutcome.Offline
            } catch (e: Exception) {
                SignInOutcome.Failed
            }
        }
    }

    /**
     * Access token yang masih berlaku (disegarkan lebih dulu bila hampir habis). null = belum masuk, atau tidak bisa
     * disegarkan sekarang (offline). Kalau server menolak refresh token, sesi dihapus dan pengguna dianggap keluar.
     */
    suspend fun accessToken(): String? = withContext(Dispatchers.IO) {
        val s = loadSession() ?: return@withContext null
        if (s.expiresAtMs - System.currentTimeMillis() > REFRESH_MARGIN_MS) return@withContext s.access
        try {
            val body = JSONObject().put("refresh_token", s.refresh).toString()
            val text = post("/auth/v1/token?grant_type=refresh_token", body, bearer = null)
            if (text == null) {
                // Ditolak server (refresh token dicabut / kedaluwarsa): sesi tidak berlaku lagi.
                clearLocal()
                null
            } else {
                applyTokenResponse(text)
                loadSession()?.access
            }
        } catch (e: IOException) {
            null
        } catch (e: Exception) {
            null
        }
    }

    /** Keluar dari akun Olyuno: cabut sesi di server (kalau bisa), hapus sesi lokal, lupakan pilihan akun Google. */
    suspend fun signOut(activityContext: Context) {
        val token = loadSession()?.access
        clearLocal()
        withContext(Dispatchers.IO) {
            if (token != null) runCatching { post("/auth/v1/logout", "{}", bearer = token) }
        }
        runCatching {
            CredentialManager.create(activityContext).clearCredentialState(ClearCredentialStateRequest())
        }
    }

    /**
     * POST JSON ke Supabase Auth. Mengembalikan isi respons kalau sukses; null kalau server menolak (4xx).
     * Melempar [IOException] kalau jaringan bermasalah atau server error (5xx), supaya tidak dianggap sesi berakhir.
     */
    private fun post(path: String, json: String, bearer: String?): String? {
        val req = Request.Builder()
            .url(SUPABASE_URL + path)
            .header("apikey", SUPABASE_ANON)
            .apply { if (bearer != null) header("Authorization", "Bearer $bearer") }
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (r.isSuccessful) return text
            if (r.code >= 500 || r.code == 429) throw IOException("server ${r.code}")
            return null
        }
    }

    /** Simpan sesi + profil dari respons token Supabase. false kalau isinya tidak lengkap. */
    private fun applyTokenResponse(text: String): Boolean {
        val o = JSONObject(text)
        val access = o.optString("access_token").takeIf { it.isNotBlank() } ?: return false
        val refresh = o.optString("refresh_token").takeIf { it.isNotBlank() } ?: return false
        val now = System.currentTimeMillis()
        val expiresAt = o.optLong("expires_at", 0L).takeIf { it > 0 }?.times(1000)
            ?: (now + o.optLong("expires_in", 3600L) * 1000)
        if (!saveSession(Session(access, refresh, expiresAt))) return false

        val u = o.optJSONObject("user") ?: return _user.value != null
        val id = u.optString("id").takeIf { it.isNotBlank() } ?: return false
        val email = u.optString("email").takeIf { it.isNotBlank() }
        val meta = u.optJSONObject("user_metadata")
        val name = listOf(meta?.optString("full_name"), meta?.optString("name"), email?.substringBefore('@'))
            .firstOrNull { !it.isNullOrBlank() } ?: "Olyuno"
        val photo = listOf(meta?.optString("avatar_url"), meta?.optString("picture"))
            .firstOrNull { !it.isNullOrBlank() }?.let(::normalizePhoto)
        prefs.edit()
            .putString(KEY_ID, id)
            .putString(KEY_NAME, name)
            .putString(KEY_EMAIL, email)
            .putString(KEY_PHOTO, photo)
            .apply()
        _user.value = OlyunoUser(id, name, email, photo)
        return true
    }

    private companion object {
        const val KEY_SESSION = "session_enc"
        const val KEY_ID = "uid"
        const val KEY_NAME = "name"
        const val KEY_EMAIL = "email"
        const val KEY_PHOTO = "photo"
        const val KEY_CUSTOM_NAME = "custom_name"
        const val KEY_CUSTOM_PHOTO = "custom_photo"
        const val REFRESH_MARGIN_MS = 60_000L
    }
}
