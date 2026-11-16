package it.lodaci.soundboard.ui.library

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.lodaci.soundboard.data.PlaylistItem
import it.lodaci.soundboard.data.SavedPlaylist
import it.lodaci.soundboard.data.TrackKind
import it.lodaci.soundboard.ui.AppViewModel
import it.lodaci.soundboard.ui.formatMs

/** Azioni della sezione playlist (separate dal ViewModel per tenere i composable semplici). */
class PlaylistActions(
    val onToggle: (SavedPlaylist) -> Unit,
    val onRefresh: (SavedPlaylist) -> Unit,
    val onDelete: (SavedPlaylist) -> Unit,
    val onPreview: (PlaylistItem) -> Unit,
    val onAdd: (PlaylistItem) -> Unit,
)

fun previewKey(item: PlaylistItem) = "pl:${item.playlistId}:${item.position}"

/**
 * Playlist salvate, ciascuna come tendina comprimibile. Le voci sono elementi "lazy"
 * separati, così anche playlist con centinaia di video scorrono fluide.
 */
fun LazyListScope.playlistSection(
    playlists: List<AppViewModel.PlaylistWithItems>,
    query: String,
    addedUrls: Set<String>,
    playingKey: String?,
    loadingKey: String?,
    actions: PlaylistActions,
) {
    if (playlists.isEmpty()) return
    item(key = "playlists-header") {
        Text(
            "Playlist",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
        )
    }
    playlists.forEach { pw ->
        val p = pw.playlist
        val visible = if (query.isBlank()) pw.items else pw.items.filter { it.title.contains(query, ignoreCase = true) }
        val added = pw.items.count { it.videoUrl in addedUrls }
        // con una ricerca attiva le playlist con risultati si aprono da sole
        val open = p.expanded || (query.isNotBlank() && visible.isNotEmpty())
        if (query.isNotBlank() && visible.isEmpty()) return@forEach

        item(key = "pl-${p.id}") {
            PlaylistHeader(p, pw.items.size, added, open, actions)
        }
        if (open) {
            items(visible, key = { "pli-${it.playlistId}-${it.position}" }) { item ->
                val key = previewKey(item)
                PlaylistItemRow(
                    item = item,
                    added = item.videoUrl in addedUrls,
                    playing = playingKey == key,
                    loading = loadingKey == key,
                    onPreview = { actions.onPreview(item) },
                    onAdd = { actions.onAdd(item) },
                )
            }
        }
    }
}

@Composable
private fun PlaylistHeader(p: SavedPlaylist, count: Int, added: Int, open: Boolean, actions: PlaylistActions) {
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val rotation by animateFloatAsState(if (open) 0f else -90f, label = "arrow")

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            Modifier.clickable { actions.onToggle(p) }.padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.ExpandMore, if (open) "Comprimi" else "Espandi", modifier = Modifier.rotate(rotation))
            Icon(
                Icons.AutoMirrored.Filled.QueueMusic, null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(p.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "$count tracce" + if (added > 0) " • $added aggiunte" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opzioni playlist") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Aggiorna dalla rete") }, leadingIcon = { Icon(Icons.Default.Refresh, null) },
                        onClick = { menu = false; actions.onRefresh(p) },
                    )
                    DropdownMenuItem(
                        text = { Text("Apri su YouTube") }, leadingIcon = { Icon(Icons.Default.OpenInNew, null) },
                        onClick = {
                            menu = false
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(p.url))) }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Elimina playlist") }, leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = { menu = false; confirmDelete = true },
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare la playlist?") },
            text = { Text("\"${p.title}\" verrà tolta dall'elenco. Le tracce che hai già aggiunto restano nella libreria.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; actions.onDelete(p) }) { Text("Elimina") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla") } },
        )
    }
}

@Composable
private fun PlaylistItemRow(
    item: PlaylistItem,
    added: Boolean,
    playing: Boolean,
    loading: Boolean,
    onPreview: () -> Unit,
    onAdd: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${item.position + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(28.dp),
        )
        IconButton(onClick = onPreview) {
            when {
                loading -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                playing -> Icon(Icons.Default.Stop, "Ferma anteprima", tint = MaterialTheme.colorScheme.primary)
                else -> Icon(Icons.Default.PlayArrow, "Anteprima")
            }
        }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (item.durationMs > 0) {
                Text(formatMs(item.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (added) {
            Icon(
                Icons.Default.CheckCircle, "Già nella libreria",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            IconButton(onClick = onAdd) { Icon(Icons.Default.Add, "Aggiungi all'app") }
        }
    }
}

/** Dialogo del tasto +: tipo (effetto/musica) e modalità (streaming o download). */
@Composable
fun AddPlaylistItemDialog(item: PlaylistItem, onDismiss: () -> Unit, onConfirm: (TrackKind, Boolean) -> Unit) {
    var kind by remember { mutableStateOf(if (item.durationMs in 1..45_000) TrackKind.SFX else TrackKind.MUSIC) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aggiungi all'app") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                KindSelector(kind) { kind = it }
                Text(
                    "Streaming: nessun file sul telefono, serve internet durante la sessione.\n" +
                        "Scarica: salva l'audio nel telefono e funziona offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onConfirm(kind, false) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Wifi, null)
                        Text(" Streaming")
                    }
                    FilledTonalButton(onClick = { onConfirm(kind, true) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Download, null)
                        Text(" Scarica")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
