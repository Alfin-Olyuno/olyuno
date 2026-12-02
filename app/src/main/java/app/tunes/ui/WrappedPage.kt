package app.tunes.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tunes.MainViewModel
import app.tunes.data.PlayRow
import app.tunes.data.StreakStore
import app.tunes.data.toStats
import app.tunes.i18n.t
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

private fun yearStart(): Long = Calendar.getInstance().apply {
    set(Calendar.DAY_OF_YEAR, 1)
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun thisYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

private fun wrappedRun(days: Set<Long>, saved: Set<Long>, fromDay: Long, toDay: Long): Int {
    var best = 0; var run = 0; var d = fromDay
    while (d <= toDay) {
        if (d in days) { run++; if (run > best) best = run } else if (d !in saved) run = 0
        d++
    }
    return best
}

private fun num(n: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(n)

private val SlideGradients = listOf(
    listOf(Color(0xFF3B1E8F), Color(0xFFC2379D)),
    listOf(Color(0xFF0F5C6E), Color(0xFF1B1038)),
    listOf(Color(0xFFC4492F), Color(0xFF2F2144)),
    listOf(Color(0xFF1F6B4A), Color(0xFF0A1F2E)),
    listOf(Color(0xFF8A2A5B), Color(0xFF1B1038)),
    listOf(Color(0xFFD97A1E), Color(0xFF3A1230)),
)

/** Kartu ajakan di halaman Statistik untuk membuka Wrapped tahun ini. */
@Composable
fun WrappedEntryCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(SlideGradients[0]))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Olyuno Wrapped ${thisYear()}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(t("Lihat rekap musikmu tahun ini"), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        }
        Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

/** Wrapped layar penuh ala story: ketuk kanan / kiri atau geser untuk pindah slide. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrappedDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val from = remember { yearStart() }
    val rows: List<PlayRow>? by remember { vm.playRows(from).map<List<PlayRow>, List<PlayRow>?> { it } }
        .collectAsStateWithLifecycle(initialValue = null)
    val stats = remember(rows) { rows?.toStats(5) }
    val streak by vm.streak.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val year = thisYear()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val s = stats
        val pageCount = 6
        val pager = rememberPagerState(pageCount = { pageCount })
        val minutes = if (s != null && s.totalSec > 0) maxOf(1L, (s.totalSec + 30) / 60) else 0L
        val longest = wrappedRun(streak.days, streak.saved, StreakStore.epochDay(from), streak.todayEpochDay)

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(SlideGradients[page % SlideGradients.size]))
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        s == null -> Text(t("Memuat…"), color = Color.White, fontSize = 16.sp)
                        s.total == 0 -> Text(
                            t("Belum cukup data untuk Wrapped tahun ini"),
                            color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center,
                        )
                        else -> when (page) {
                            0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(16.dp))
                                Text("Wrapped", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                                Text("$year", color = Color.White.copy(alpha = 0.9f), fontSize = 28.sp)
                                Spacer(Modifier.height(16.dp))
                                Text(t("Perjalanan musikmu tahun ini"), color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, textAlign = TextAlign.Center)
                            }
                            1 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(t("Kamu mendengarkan selama"), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
                                Text(num(minutes), color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Bold)
                                Text(t("menit"), color = Color.White, fontSize = 22.sp)
                                Spacer(Modifier.height(28.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    WrappedStat(num(s.uniqueSongs.toLong()), t("lagu berbeda"), Modifier.weight(1f))
                                    WrappedStat(num(s.activeDays.toLong()), t("hari aktif"), Modifier.weight(1f))
                                    WrappedStat(num(s.total.toLong()), t("kali diputar"), Modifier.weight(1f))
                                }
                            }
                            2 -> {
                                val top = s.songs.firstOrNull()
                                if (top != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(t("Lagu nomor 1 mu"), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
                                    Spacer(Modifier.height(20.dp))
                                    Artwork(url = top.song.thumbnail, modifier = Modifier.size(220.dp), shape = RoundedCornerShape(24.dp))
                                    Spacer(Modifier.height(20.dp))
                                    Text(top.song.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(top.song.artist, color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(10.dp))
                                    Text(t("%d kali diputar", top.count), color = Color.White, fontSize = 14.sp)
                                }
                            }
                            3 -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(t("Artis teratas"), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
                                Spacer(Modifier.height(20.dp))
                                s.artists.take(3).forEachIndexed { i, a ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${i + 1}", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
                                        Artwork(url = a.thumbnail, modifier = Modifier.size(if (i == 0) 72.dp else 56.dp), shape = CircleShape)
                                        Column(Modifier.padding(start = 14.dp)) {
                                            Text(a.name, color = Color.White, fontSize = if (i == 0) 20.sp else 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(t("%d kali diputar", a.count), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            4 -> Column(Modifier.fillMaxWidth()) {
                                Text(t("5 lagu teratas"), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, modifier = Modifier.padding(bottom = 16.dp))
                                s.songs.take(5).forEachIndexed { i, r ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("${i + 1}", color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp))
                                        Artwork(url = r.song.thumbnail, modifier = Modifier.size(52.dp), shape = RoundedCornerShape(10.dp))
                                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                            Text(r.song.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(r.song.artist, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text("${r.count}×", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                                    }
                                }
                            }
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFFFB02E), modifier = Modifier.size(64.dp))
                                Text(t("Streak terpanjang"), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
                                Text(t("%d hari", longest), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(32.dp))
                                Row(
                                    Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .clickable {
                                            scope.launch {
                                                val ok = shareRekapImage(
                                                    context,
                                                    RekapData(
                                                        periodLabel = "$year",
                                                        minutes = minutes,
                                                        songs = s.uniqueSongs,
                                                        activeDays = s.activeDays,
                                                        longestStreak = longest,
                                                        topSongs = s.songs.take(3).map { RekapEntry(it.song.title, it.song.artist, it.song.thumbnail) },
                                                        topArtists = s.artists.take(3).map { RekapEntry(it.name, null, it.thumbnail) },
                                                    ),
                                                )
                                                if (!ok) Toast.makeText(context, t("Tidak ada aplikasi untuk berbagi"), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        .padding(horizontal = 28.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Share, null, tint = Color(0xFF1C1B1A), modifier = Modifier.size(18.dp))
                                    Text(t("Bagikan rekap"), color = Color(0xFF1C1B1A), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Zona ketuk kiri / kanan (di bawah bilah atas) untuk pindah slide.
            val noRipple = remember { MutableInteractionSource() }
            Row(Modifier.fillMaxSize().padding(top = 96.dp, bottom = 120.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight().clickable(noRipple, null) {
                    scope.launch { if (pager.currentPage > 0) pager.scrollToPage(pager.currentPage - 1) }
                })
                Box(Modifier.weight(1f).fillMaxHeight().clickable(noRipple, null) {
                    scope.launch { if (pager.currentPage < pageCount - 1) pager.scrollToPage(pager.currentPage + 1) else onDismiss() }
                })
            }

            Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    repeat(pageCount) { i ->
                        Box(
                            Modifier.weight(1f).height(3.dp).clip(CircleShape)
                                .background(Color.White.copy(alpha = if (i <= pager.currentPage) 0.95f else 0.3f)),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.align(Alignment.End).size(36.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.25f)).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, t("Tutup"), tint = Color.White, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun WrappedStat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)).padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
    }
}
