package app.tunes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import app.tunes.i18n.t
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tinggi kolom cari Olyuno (Material bawaan 56dp, dikecilkan; lebar kiri-kanan tidak berubah). */
private val SEARCH_FIELD_HEIGHT = 44.dp

/** Teks di kolom cari dan placeholdernya: sedikit lebih kecil dari bodyLarge supaya pas di tinggi 44dp. */
@Composable
internal fun searchFieldTextStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp)

/** Ikon kiri kolom cari (bukan tombol). */
@Composable
fun SearchFieldIcon(icon: ImageVector) {
    Box(Modifier.size(SEARCH_FIELD_HEIGHT), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tombol ikon kecil di dalam kolom cari (panah kembali di kiri, hapus di kanan). */
@Composable
fun SearchFieldIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    SmoothIconButton(onClick = onClick, modifier = Modifier.size(SEARCH_FIELD_HEIGHT)) {
        if (icon === IosIcons.Close) {
            // Tombol hapus gaya iOS: lingkaran abu-abu kecil berisi silang.
            Box(
                Modifier.size(18.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = description, modifier = Modifier.size(11.dp), tint = MaterialTheme.colorScheme.surface)
            }
        } else {
            Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Kolom cari Olyuno: pil berlatar tipis setinggi 44dp dengan garis tepi super tipis (tidak menebal saat fokus).
 * [modifier] untuk bingkainya (lebar, padding), [fieldModifier] untuk isiannya (focusRequester, onFocusChanged).
 */
@Composable
fun OlyunoSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** Bila diberi, tombol teks "Batal" muncul di kanan kolom (gaya iOS) dan ikon cari jadi ikon kiri bawaan. */
    onCancel: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    SearchFieldFrame(modifier, leading, trailing, onCancel, empty = value.isEmpty(), placeholder = placeholder) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier.fillMaxWidth(),
            singleLine = true,
            textStyle = searchFieldTextStyle().copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
        )
    }
}

/** Sama seperti di atas, untuk isian [TextFieldValue] (posisi kursor bisa diatur). */
@Composable
fun OlyunoSearchField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** Bila diberi, tombol teks "Batal" muncul di kanan kolom (gaya iOS) dan ikon cari jadi ikon kiri bawaan. */
    onCancel: (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    SearchFieldFrame(modifier, leading, trailing, onCancel, empty = value.text.isEmpty(), placeholder = placeholder) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = fieldModifier.fillMaxWidth(),
            singleLine = true,
            textStyle = searchFieldTextStyle().copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
        )
    }
}

@Composable
private fun SearchFieldFrame(
    modifier: Modifier,
    leading: (@Composable () -> Unit)?,
    trailing: (@Composable () -> Unit)?,
    onCancel: (() -> Unit)?,
    empty: Boolean,
    placeholder: @Composable () -> Unit,
    field: @Composable () -> Unit,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // Kapsul abu-abu iOS tanpa garis tepi; ikon cari di kiri, tombol hapus bulat di kanan.
        Row(
            Modifier
                .weight(1f)
                .height(SEARCH_FIELD_HEIGHT)
                .clip(CircleShape)
                .background(pureColor() ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f))
                .pureEdge(CircleShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when {
                leading != null -> leading()
                onCancel != null -> SearchFieldIcon(IosIcons.Search)
                else -> Spacer(Modifier.width(18.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (empty) placeholder()
                field()
            }
            if (trailing != null) trailing() else Spacer(Modifier.width(18.dp))
        }
        if (onCancel != null) {
            androidx.compose.material3.Text(
                t("Batal"),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .softClickable(pressedScale = 0.95f, onClick = onCancel)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            )
        }
    }
}
