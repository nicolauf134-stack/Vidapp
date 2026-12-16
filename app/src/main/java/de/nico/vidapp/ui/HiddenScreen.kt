@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.vidapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.nico.vidapp.data.HiddenFolder
import de.nico.vidapp.data.VideoItem

@Composable
fun HiddenScreen(vm: MainViewModel, onPlay: (List<VideoItem>, Int) -> Unit) {
    val scanning by vm.hiddenScanning.collectAsState()
    val found by vm.hiddenFolders.collectAsState()
    var open by remember { mutableStateOf<HiddenFolder?>(null) }

    val current = open
    if (current != null) {
        HiddenFolderDetail(vm, current, onBack = { open = null }, onPlay = onPlay)
        return
    }

    val list = found
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Versteckt", fontWeight = FontWeight.Black)
                        Text(
                            "Videos in .nomedia- und versteckten Ordnern",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (list != null && !scanning) {
                        IconButton(onClick = { vm.scanHidden() }) { Icon(Icons.Rounded.Refresh, "Neu suchen") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        val mod = Modifier.padding(pad)
        when {
            scanning -> Column(
                mod.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Durchsuche dein Handy …", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            list == null -> EmptyState(
                icon = Icons.Rounded.VisibilityOff,
                title = "Versteckte Videos finden",
                text = "VidApp durchsucht deinen Speicher nach Ordnern mit .nomedia-Datei und versteckten Ordnern " +
                    "(Name mit Punkt am Anfang) und zeigt dir alle Videos darin – auch Dateien ohne Endung.",
                modifier = mod,
                action = {
                    Button(onClick = { vm.scanHidden() }) {
                        Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Jetzt suchen")
                    }
                },
            )

            list.isEmpty() -> EmptyState(
                icon = Icons.Rounded.Search,
                title = "Nichts gefunden",
                text = "Auf deinem Handy gibt es außerhalb von VidApp keine versteckten Videos.",
                modifier = mod,
            )

            else -> LazyColumn(
                mod.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "${list.size} Ordner · ${videoCount(list.sumOf { it.videos.size })}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                    )
                }
                items(list, key = { it.dir.absolutePath }) { f ->
                    HiddenFolderRow(f) { open = f }
                }
            }
        }
    }
}

@Composable
private fun HiddenFolderRow(f: HiddenFolder, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThumbImage(
            f.videos.first(),
            Modifier.size(width = 112.dp, height = 72.dp).clip(RoundedCornerShape(14.dp)),
            showDuration = false
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                f.dir.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                f.shortPath, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(videoCount(f.videos.size), style = MaterialTheme.typography.labelMedium, color = Accent)
        }
    }
}

@Composable
private fun HiddenFolderDetail(
    vm: MainViewModel,
    folder: HiddenFolder,
    onBack: () -> Unit,
    onPlay: (List<VideoItem>, Int) -> Unit,
) {
    val st by vm.state.collectAsState()
    var selection by remember(folder) { mutableStateOf(setOf<String>()) }
    var showCopy by remember { mutableStateOf(false) }
    val items = folder.videos
    val selected = items.filter { it.path in selection }

    BackHandler {
        if (selection.isNotEmpty()) {
            selection = emptySet()
        } else {
            onBack()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (selection.isEmpty()) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Zurück") }
                    },
                    title = {
                        Column {
                            Text(folder.dir.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${videoCount(items.size)} · ${folder.shortPath}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { selection = items.map { it.path }.toSet() }) {
                            Icon(Icons.Rounded.SelectAll, "Alle auswählen")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            } else {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { selection = emptySet() }) { Icon(Icons.Rounded.Close, "Auswahl beenden") }
                    },
                    title = { Text("${selection.size} ausgewählt") },
                    actions = {
                        IconButton(onClick = { selection = items.map { it.path }.toSet() }) {
                            Icon(Icons.Rounded.SelectAll, "Alle auswählen")
                        }
                        IconButton(onClick = { vm.toggleFavorites(selected); selection = emptySet() }) {
                            Icon(Icons.Rounded.Favorite, "Favorit", tint = Accent2)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
        },
        floatingActionButton = {
            if (selection.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showCopy = true },
                    icon = { Icon(Icons.Rounded.Download, null) },
                    text = { Text("In VidApp kopieren") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { pad ->
        VideoGrid(
            items = items,
            favorites = st.favorites,
            selection = selection,
            onClick = { i ->
                val v = items[i]
                if (selection.isNotEmpty()) {
                    selection = selection.toggle(v.path)
                } else {
                    onPlay(items, i)
                }
            },
            onLongClick = { v -> selection = selection.toggle(v.path) },
            modifier = Modifier.padding(pad),
        )
    }

    if (showCopy) {
        FolderPickerDialog(
            title = "In VidApp kopieren nach …",
            folders = st.folders.map { it.name },
            onDismiss = { showCopy = false },
        ) { f ->
            showCopy = false
            vm.copyIntoVault(selected, f)
            selection = emptySet()
        }
    }
}
