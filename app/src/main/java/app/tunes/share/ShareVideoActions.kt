package app.tunes.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import app.tunes.i18n.t
import app.tunes.innertube.SongItem
import java.io.File

/** Menu berbagi untuk file video hasil render. Dipakai halaman Bagikan video dan notifikasi "Video siap". */
internal fun shareVideoChooser(context: Context, file: File, song: SongItem): Intent {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val label = listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" — ")
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, label)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, t("Bagikan video")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

internal fun shareVideoFile(context: Context, file: File, song: SongItem) {
    runCatching {
        context.startActivity(shareVideoChooser(context, file, song))
    }.onFailure {
        Toast.makeText(context, t("Tidak ada aplikasi untuk berbagi"), Toast.LENGTH_SHORT).show()
    }
}

/** Simpan ke Galeri (Movies/Olyuno). Hanya Android 10+, tanpa izin penyimpanan. */
internal fun saveVideoToGallery(context: Context, file: File, displayName: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "$displayName.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Olyuno")
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    return try {
        resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        true
    } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        false
    }
}
