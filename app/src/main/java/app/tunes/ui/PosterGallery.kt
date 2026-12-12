package app.tunes.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tunes.i18n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Satu poster yang pernah disimpan atau dibagikan: [name] dari pengguna, gambarnya ada di folder aplikasi (`posters/<id>.jpg`). */
internal data class SavedPoster(val id: String, val name: String, val time: Long, val live: Boolean = false)

/** Daftar poster tersimpan untuk halaman Poster. Gambar poster (JPEG, maks. 1080 px) + `index.json` di `filesDir/posters`; semua di perangkat. */
internal object PosterGallery {
    val items = mutableStateListOf<SavedPoster>()
    private var loaded = false
    private const val MAX_W = 1080

    private fun dir(app: Context) = File(app.filesDir, "posters").apply { mkdirs() }

    fun load(app: Context) {
        if (loaded) return
        loaded = true
        runCatching {
            val f = File(dir(app), "index.json")
            if (!f.exists()) return@runCatching
            val arr = JSONArray(f.readText())
            val list = (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                SavedPoster(o.getString("id"), o.getString("name"), o.getLong("time"), o.optBoolean("live", false) && File(dir(app), o.getString("id") + ".mp4").exists())
            }.filter { File(dir(app), it.id + ".jpg").exists() }
            items.clear()
            items.addAll(list)
        }
    }

    private suspend fun persist(app: Context) {
        val snap = items.toList()
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray()
                snap.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("time", it.time).put("live", it.live)) }
                File(dir(app), "index.json").writeText(arr.toString())
            }
        }
    }

    /** Catat poster yang baru disimpan atau dibagikan. Dipanggil dari thread utama. */
    suspend fun add(app: Context, name: String, bmp: Bitmap, video: File? = null) {
        load(app)
        val id = System.currentTimeMillis().toString()
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val img = if (bmp.width > MAX_W) {
                    Bitmap.createScaledBitmap(bmp, MAX_W, Math.round(bmp.height * MAX_W / bmp.width.toFloat()), true)
                } else bmp
                File(dir(app), "$id.jpg").outputStream().use { img.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            }.getOrDefault(false)
        }
        if (!ok) return
        // Foto live: simpan videonya juga supaya Buka poster bisa memutarnya.
        val live = video != null && withContext(Dispatchers.IO) {
            runCatching { video!!.copyTo(File(dir(app), "$id.mp4"), overwrite = true); true }.getOrDefault(false)
        }
        items.add(0, SavedPoster(id, name, System.currentTimeMillis(), live))
        persist(app)
    }

    suspend fun rename(app: Context, id: String, name: String) {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return
        items[i] = items[i].copy(name = name)
        persist(app)
    }

    suspend fun remove(app: Context, id: String) {
        markDeleted(app, id)
        removeLocalOnly(app, id)
    }

    /** Hapus di perangkat ini saja, tanpa catatan penghapusan (poster sudah dihapus di perangkat lain). */
    suspend fun removeLocalOnly(app: Context, id: String) {
        items.removeAll { it.id == id }
        withContext(Dispatchers.IO) { runCatching { File(dir(app), "$id.jpg").delete(); File(dir(app), "$id.mp4").delete() } }
        persist(app)
    }

    // ---- sinkron ke akun Olyuno (lihat PosterCloud)
    private fun syncPrefs(app: Context) = app.getSharedPreferences("poster_sync", Context.MODE_PRIVATE)

    /** Id poster yang dihapus pengguna (urut dari yang terlama); dikirim ke akun supaya perangkat lain ikut menghapus. */
    fun deletedIds(app: Context): Set<String> =
        syncPrefs(app).getString("deleted", null)?.split(',')?.filter { it.isNotBlank() }?.toCollection(LinkedHashSet()) ?: LinkedHashSet()

    fun saveDeleted(app: Context, ids: Collection<String>) {
        syncPrefs(app).edit().putString("deleted", ids.joinToString(",")).apply()
    }

    private fun markDeleted(app: Context, id: String) {
        val s = LinkedHashSet(deletedIds(app))
        s.add(id)
        while (s.size > 300) s.remove(s.first())
        saveDeleted(app, s)
    }

    fun jpgFile(app: Context, id: String): File = File(dir(app), "$id.jpg")

    /** Pasang poster dari akun. false = gambarnya rusak atau tidak wajar. Dipanggil dari thread utama. */
    suspend fun importRemote(app: Context, id: String, name: String, time: Long, bytes: ByteArray): Boolean {
        load(app)
        if (items.any { it.id == id }) return true
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                if (o.outWidth <= 0 || o.outHeight <= 0 || o.outWidth > 4096 || o.outHeight > 8192) return@runCatching false
                File(dir(app), "$id.jpg").writeBytes(bytes)
                true
            }.getOrDefault(false)
        }
        if (!ok) return false
        items.add(SavedPoster(id, name, time, false))
        val sorted = items.sortedByDescending { it.time }
        items.clear()
        items.addAll(sorted)
        persist(app)
        return true
    }

    /** Kosongkan semua poster di perangkat (pindah ke akun Olyuno lain). */
    suspend fun clearLocal(app: Context) {
        load(app)
        items.clear()
        withContext(Dispatchers.IO) {
            runCatching {
                dir(app).listFiles()?.forEach { it.delete() }
                syncPrefs(app).edit().clear().apply()
            }
        }
    }

    /** [sample] 1 = ukuran penuh (Buka poster), 2 = setengah (kotak kecil di daftar). */
    fun videoFile(app: Context, id: String): File = File(dir(app), "$id.mp4")

    fun loadImage(app: Context, id: String, sample: Int): ImageBitmap? =
        BitmapFactory.decodeFile(File(dir(app), "$id.jpg").path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/** Halaman "Poster": tombol Buat poster di atas, di bawahnya poster yang pernah disimpan atau dibagikan (gambar + nama dari pengguna). */
@Composable
internal fun PosterListPage(state: PosterState, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(Unit) { PosterGallery.load(app) }
    var menu by remember { mutableStateOf<SavedPoster?>(null) }
    var renaming by remember { mutableStateOf<SavedPoster?>(null) }
    val list = PosterGallery.items
    var deleting by remember { mutableStateOf<SavedPoster?>(null) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        PosterBar(t("Poster"), onBack)
        Box(
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                .fillMaxWidth()
                // Gerak tekan dipasang SEBELUM clip / background supaya seluruh tombol (latar ikut) mengecil dan
                // lapisan tekan mengikuti sudut bulatnya, seperti tombol lain (r132).
                .softClickable(pressedScale = 0.95f, shape = RoundedCornerShape(28.dp)) { state.reset(); state.step = 0 }
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(IosIcons.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(t("Buat poster"), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(horizontal = 32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t("Belum ada poster"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t("Poster yang kamu simpan atau bagikan akan muncul di sini."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalItemSpacing = 20.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.id }) { p -> PosterTile(p) { menu = p } }
            }
        }
    }
    state.viewing?.let { p -> PosterViewer(p) { state.viewing = null } }
    }
    menu?.let { p ->
        IosSheet(onDismiss = { menu = null }) {
            IosCard {
                IosCardTitle(p.name)
                IosActionRow(t("Ganti nama"), IosIcons.Edit, onClick = { menu = null; renaming = p })
                IosActionRow(t("Buka poster"), Icons.Rounded.Image, onClick = { menu = null; state.viewing = p })
                IosActionRow(t("Hapus poster"), IosIcons.Delete, destructive = true, onClick = { menu = null; deleting = p })
            }
        }
    }
    renaming?.let { p ->
        PosterNameDialog(
            title = t("Ganti nama"),
            confirmLabel = t("Simpan"),
            initial = p.name,
            requireChange = true,
            onConfirm = { n -> renaming = null; scope.launch { PosterGallery.rename(app, p.id, n) } },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { p ->
        ConfirmDeleteDialog(
            title = t("Hapus poster?"),
            message = t("\"%s\" akan dihapus dari halaman Poster. File di Galeri tidak ikut terhapus.", p.name),
            confirmText = t("Hapus"),
            onConfirm = { deleting = null; scope.launch { PosterGallery.remove(app, p.id) } },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun PosterTile(p: SavedPoster, onClick: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val bmp by produceState<ImageBitmap?>(null, p.id) { value = withContext(Dispatchers.IO) { PosterGallery.loadImage(app, p.id, 2) } }
    val date = remember(p.time) { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(p.time)) }
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().softClickable(pressedScale = 0.98f, onClick = onClick)) {
        val b = bmp
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(if (b != null) b.width.toFloat() / b.height else 0.8f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), shape),
        ) {
            if (b != null) Image(b, contentDescription = p.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Text(
            p.name,
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Modal nama poster, bentuknya sama dengan modal Ganti nama akun ([RenameAccountDialog]): satu kolom teks (maks. 40 karakter),
 * Batal, dan tombol [confirmLabel]. [requireChange] true (Ganti nama) = tombol baru aktif setelah nama berubah.
 */
@Composable
internal fun PosterNameDialog(
    title: String,
    confirmLabel: String,
    initial: String,
    requireChange: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initial) }
    val clean = text.trim()
    IosDialog(
        onDismiss = onDismiss,
        title = title,
        actions = listOf(
            IosAction(t("Batal"), onDismiss, tone = IosTone.Plain),
            IosAction(confirmLabel, { onConfirm(clean) }, bold = true, enabled = clean.isNotEmpty() && (!requireChange || clean != initial)),
        ),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
            IosTextField(value = text, onValueChange = { text = it.take(40) }, placeholder = t("Nama"))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp)) {
                Text(
                    t("Nama poster"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${text.length}/40",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Tampilan penuh satu poster (Buka poster): latar hitam, poster utuh di tengah, tombol kembali dan nama di atas. */
@Composable
private fun PosterViewer(p: SavedPoster, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val bmp by produceState<ImageBitmap?>(null, p.id) { value = withContext(Dispatchers.IO) { PosterGallery.loadImage(app, p.id, 1) } }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val area = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 56.dp, bottom = 8.dp)
        // Foto live: videonya diputar berulang (satu putaran cahaya mulus); gambar diam tampil sampai video siap.
        var videoReady by remember(p.id) { mutableStateOf(false) }
        if (p.live) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx ->
                    android.widget.VideoView(ctx).apply {
                        setVideoPath(PosterGallery.videoFile(app, p.id).path)
                        setOnPreparedListener { mp ->
                            mp.isLooping = true
                            mp.setVolume(0f, 0f)
                            videoReady = true
                            start()
                        }
                    }
                },
                modifier = area,
            )
        }
        if (!p.live || !videoReady) {
            bmp?.let {
                Image(it, contentDescription = p.name, modifier = area, contentScale = ContentScale.Fit)
            }
        }
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmoothIconButton(onClick = onBack) {
                Icon(IosIcons.ChevronLeft, contentDescription = t("Kembali"), tint = Color.White)
            }
            Text(
                p.name,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(end = 10.dp),
            )
            if (p.live) {
                Text(
                    "LIVE",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}
