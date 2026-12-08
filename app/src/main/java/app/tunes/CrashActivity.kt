package app.tunes

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.tunes.ui.EmptyKind
import app.tunes.ui.EmptyState

/** Halaman setelah aplikasi berhenti tiba-tiba. Jalan di proses terpisah, jadi tidak memakai AppContainer. */
class CrashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            intent.getStringExtra("name")?.let {
                app.tunes.data.ErrorReporter.report(this, "crash", it, intent.getStringExtra("location").orEmpty())
            }
        }
        setContent {
            val colors = if (isSystemInDarkTheme()) {
                darkColorScheme(
                    primary = Color.White, onPrimary = Color.Black, background = Color.Black,
                    onSurface = Color.White, onSurfaceVariant = Color(0xFFA6A6A6), surfaceContainerHigh = Color(0xFF1C1C1C),
                )
            } else {
                lightColorScheme(
                    primary = Color.Black, onPrimary = Color.White, background = Color(0xFFF2F2F2),
                    onSurface = Color.Black, onSurfaceVariant = Color(0xFF5E5E5E), surfaceContainerHigh = Color.White,
                )
            }
            MaterialTheme(colorScheme = colors) {
                Box(Modifier.fillMaxSize().background(colors.background)) {
                    EmptyState(EmptyKind.Crash, onAction = {
                        startActivity(
                            Intent(this@CrashActivity, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                        )
                        finish()
                    })
                }
            }
        }
    }
}
