// #Komponen UI
package app.tunes.ui

import app.tunes.i18n.t
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/* Dialog gaya iOS: kartu membulat di tengah, judul di tengah, isi opsional */

/** Warna teks tombol: [Primary] = aksen, [Plain] = teks biasa, [Destructive] = merah */
enum class IosTone { Primary, Plain, Destructive }

class IosAction(
    val label: String,
    val onClick: () -> Unit,
    val tone: IosTone = IosTone.Primary,
    val bold: Boolean = false,
    val enabled: Boolean = true,
)

@Composable
private fun IosDialogBody(
    onDismiss: () -> Unit,
    title: String,
    actions: List<IosAction>,
    message: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        DialogDim()
        // Dialog tampil di jendela sendiri
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    // Layar pendek (HP kecil, landscape): tinggi dialog ikut layar, isinya tetap bisa digulir
                    .heightIn(max = minOf(640f, androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.9f).dp)
                    .smoothContentSize()
                    .clip(RoundedCornerShape(28.dp))
                    .background(modalSurface(scheme.surfaceContainerHigh))
                    .pureEdge(RoundedCornerShape(28.dp)),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = if (content != null) 14.dp else 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    if (message != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (content != null) {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
                }
                IosHairline()
                if (actions.size <= 2) {
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).heightIn(min = 50.dp)) {
                        actions.forEachIndexed { i, action ->
                            if (i > 0) Box(Modifier.fillMaxHeight().width(1.dp).background(iosHairlineColor()))
                            IosButton(action, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        actions.forEachIndexed { i, action ->
                            if (i > 0) IosHairline()
                            IosButton(action, Modifier.fillMaxWidth().heightIn(min = 50.dp))
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun iosHairlineColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

/** Garis tipis pemisah di dalam dialog */
@Composable
fun IosHairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(iosHairlineColor()))
}

/** Tombol penuh lebar gaya iOS */
@Composable
internal fun IosButton(action: IosAction, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val base = when (action.tone) {
        IosTone.Primary -> scheme.primary
        IosTone.Plain -> scheme.onSurface
        IosTone.Destructive -> scheme.error
    }
    Box(
        modifier.then(if (action.enabled) Modifier.softClickable(onClick = action.onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            action.label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (action.bold) FontWeight.Bold else FontWeight.Medium,
            color = if (action.enabled) base else base.copy(alpha = 0.38f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Satu pilihan di isi dialog */
@Composable
fun IosChoiceRow(
    label: String,
    selected: Boolean,
    description: String? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        IosHairline()
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (selected) scheme.onSurface.copy(alpha = 0.08f) else Color.Transparent)
                .softClickable(onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 22.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                )
                if (description != null) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            if (selected) {
                Icon(
                    IosIcons.Check,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.padding(start = 12.dp).size(20.dp),
                )
            }
        }
    }
}

/** Satu baris info di isi dialog; garis tipis di antara baris */
@Composable
fun IosInfoRow(title: String, subtitle: String? = null, first: Boolean = false) {
    Column(Modifier.fillMaxWidth()) {
        if (!first) IosHairline(Modifier.padding(horizontal = 22.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 9.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Kolom isian dialog: latar tipis, sudut halus, tanpa garis bawah */
@Composable
fun IosTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    /** Bila diberi, menggantikan teks [placeholder] polos */
    placeholderContent: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    /** Isian beberapa baris (mis. prompt terjemahan) */
    minLines: Int = 1,
) {
    val fill = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    TextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = minLines <= 1,
        minLines = minLines,
        placeholder = placeholderContent ?: { Text(placeholder) },
        trailingIcon = trailingIcon ?: if (minLines <= 1 && value.isNotEmpty()) {
            {
                SearchFieldIconButton(IosIcons.Close, t("Hapus")) { onValueChange("") }
            }
        } else null,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(12.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
            disabledContainerColor = fill,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Modal khas Olyuno: di dalam layar pemutar tetap memakai tema aplikasi */
@Composable
fun IosDialog(
    onDismiss: () -> Unit,
    title: String,
    actions: List<IosAction>,
    message: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    app.tunes.ui.theme.AppSchemeScope { IosDialogBody(onDismiss, title, actions, message, content) }
}
