package app.tunes.innertube

import kotlinx.serialization.json.JsonArray
import java.security.MessageDigest

/** Nama, foto, dan (kalau tersedia) email akun Google yang sedang masuk. */
data class AccountInfo(val name: String, val photoUrl: String?, val email: String? = null)

private fun sha1Hex(s: String): String =
    MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

/** URL foto akun Google: pastikan https dan ukuran cukup besar (=s256). */
internal fun normalizePhoto(url: String): String {
    val full = if (url.startsWith("//")) "https:$url" else url
    return full.replace(Regex("=s\\d+"), "=s256")
}

/** Header login (cookie + SAPISIDHASH) untuk request yang bertindak atas nama akun. Null kalau cookie tidak lengkap. */
internal fun authHeaders(cookie: String): Map<String, String>? {
    val sapisid = Regex("(?:^|;\\s*)SAPISID=([^;]+)").find(cookie)?.groupValues?.get(1)
        ?: Regex("(?:^|;\\s*)__Secure-3PAPISID=([^;]+)").find(cookie)?.groupValues?.get(1)
        ?: return null
    val origin = "https://music.youtube.com"
    val ts = System.currentTimeMillis() / 1000
    return mapOf(
        "Cookie" to cookie,
        "Authorization" to "SAPISIDHASH ${ts}_${sha1Hex("$ts $sapisid $origin")}",
        "X-Goog-AuthUser" to "0",
        "X-Origin" to origin,
    )
}

/**
 * Ambil nama dan foto profil dari akun yang cookie-nya diberikan (hasil login lewat WebView).
 * Mengembalikan null kalau cookie tidak valid / sudah kedaluwarsa.
 */
suspend fun InnerTube.accountInfo(cookie: String): AccountInfo? {
    val headers = authHeaders(cookie) ?: return null
    val root = post(Clients.WEB_REMIX, "account/account_menu", headers) { }

    val header = root.findAll("activeAccountHeaderRenderer").firstOrNull() ?: return null
    val name = header.path("accountName", "runs").objects().joinToString("") { it["text"].text.orEmpty() }
    if (name.isBlank()) return null
    val photo = ((header.path("accountPhoto", "thumbnails") ?: header.path("accountPhoto", "thumbnail", "thumbnails")) as? JsonArray)
        ?.lastOrNull().path("url").text?.let(::normalizePhoto)
    // Email biasanya ada di header yang sama; kalau tidak, cari di seluruh respons, lalu di endpoint cadangan.
    val email = findEmail(header) ?: findEmail(root) ?: fetchEmail(cookie)
    return AccountInfo(name, photo, email)
}

private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9\\-]+(?:\\.[A-Za-z0-9\\-]+)*\\.[A-Za-z]{2,}")

/** Cari alamat email di string mana pun dalam pohon JSON ("@handle" tanpa huruf di depannya tidak ikut). */
internal fun findEmail(e: kotlinx.serialization.json.JsonElement?): String? {
    when (e) {
        is kotlinx.serialization.json.JsonObject -> e.values.forEach { v -> findEmail(v)?.let { return it } }
        is JsonArray -> e.forEach { v -> findEmail(v)?.let { return it } }
        is kotlinx.serialization.json.JsonPrimitive -> if (e.isString) {
            EMAIL_REGEX.find(e.content)?.value?.let { return it.lowercase() }
        }
        else -> Unit
    }
    return null
}

/**
 * Email akun yang sedang masuk (bukan nama akunnya). Dicoba berurutan: account_menu, accounts_list,
 * lalu daftar akun Google (ListAccounts). Null kalau semuanya gagal; halaman Profil menampilkan "–".
 */
suspend fun InnerTube.fetchEmail(cookie: String): String? {
    val headers = authHeaders(cookie) ?: return null
    runCatching {
        findEmail(post(Clients.WEB_REMIX, "account/account_menu", headers) { })
    }.getOrNull()?.let { return it }
    runCatching {
        findEmail(post(Clients.WEB_REMIX, "account/accounts_list", headers) { })
    }.getOrNull()?.let { return it }
    return runCatching {
        val body = getText(
            "https://accounts.google.com/ListAccounts?gpsia=1&source=ChromiumBrowser&json=standard",
            mapOf("Cookie" to cookie),
            Clients.WEB_REMIX.userAgent,
        )
        EMAIL_REGEX.find(body)?.value?.lowercase()
    }.getOrNull()
}

/** Muat ulang email untuk akun yang sudah masuk sebelum email dibaca (null kalau gagal). */
suspend fun InnerTube.refreshEmail(cookie: String): String? = fetchEmail(cookie)
