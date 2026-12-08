package app.tunes.player

import kotlinx.coroutines.flow.MutableStateFlow

/** Lagu yang tetap gagal setelah dicoba ulang, saat aplikasi sedang tampil. [skip] null = tidak ada lagu berikutnya. */
class PlaybackFailure(val retry: () -> Unit, val skip: (() -> Unit)?) {
    companion object {
        val current = MutableStateFlow<PlaybackFailure?>(null)
    }
}
