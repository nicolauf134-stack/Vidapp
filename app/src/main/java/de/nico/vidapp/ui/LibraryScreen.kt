@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.vidapp.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.nico.vidapp.data.VideoItem

@Composable
fun LibraryScreen(
    vm: MainViewModel,
    filter: Filter,
    onFilter: (Filter) -> Unit,
    onPlay: (List<VideoItem>, Int) -> Unit,
    onGoBackup: () -> Unit,
) {
    val st by vm.state.collectAsState()
    val items = remember(st, filter) { st.itemsFor(filter) }
    var selection by remember { mutableStateOf(setOf<String>()) }
    var showMove by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val selected = items.filter { it.path in selection }

    LaunchedEffect(filter) { selection = emptySet() }
    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }
    BackHandler(enabled = selection.isEmpty() && filter != Filter.All) { onFilter(Filter.All) }

    val targetFolder = (filter as? Filter.Folder)?.name
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importUris(uris, targetFolder)
    }

    val addAction: @Composable () -> Unit = {
        Button(onClick = { picker.launch(arrayOf("video/*")) }) { Text("Videos hinzufügen") }
    }

    val title = when (filter) {
        Filter.All -> "VidApp"
        Filter.Favorites -> "Favoriten"
        Filter.Unsorted -> "Unsortiert"
        is Filter.Folder -> filter.name
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (selection.isEmpty()) {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, fontWeight = FontWeight.Black)
                            Text(
                                "${videoCount(items.size)} · unsichtbar in der Galerie",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.refresh() }) { Icon(Icons.Rounded.Refresh, "Aktualisieren") }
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
                        IconButton(onClick = { showMove = true }) { Icon(Icons.Rounded.FolderOpen, "In Ordner verschieben") }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Mehr") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Auf USB sichern") },
                                    leadingIcon = { Icon(Icons.Rounded.Usb, null) },
                                    onClick = {
                                        menu = false
                                        vm.export(selected)
                                        selection = emptySet()
                                        onGoBackup()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Löschen") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = { menu = false; showDelete = true }
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
        },
        floatingActionButton = {
            if (selection.isEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { picker.launch(arrayOf("video/*")) },
                    icon = { Icon(Icons.Rounded.Add, null) },
                    text = { Text("Hinzufügen") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            FilterRow(st, filter, onFilter) { showNewFolder = true }
            if (st.loaded && items.isEmpty()) {
                val (head, text) = when (filter) {
                    Filter.Favorites -> "Noch keine Favoriten" to
                        "Halte ein Video gedrückt und tippe auf das Herz – oder im Player oben rechts."
                    else -> "Noch keine Videos" to
                        "Füge Videos hinzu – sie werden im Ordner „VidApp“ mit .nomedia gespeichert und tauchen nicht in der Galerie auf. Tipp: Du kannst Videos auch aus der Galerie über „Teilen → VidApp“ schicken."
                }
                EmptyState(
                    icon = if (filter == Filter.Favorites) Icons.Rounded.Favorite else Icons.Rounded.VideoLibrary,
                    title = head,
                    text = text,
                    action = if (filter == Filter.Favorites) null else addAction,
                )
            } else {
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
                )
            }
        }
    }

    if (showMove) {
        FolderPickerDialog(
            title = "Verschieben nach …",
            folders = st.folders.map { it.name },
            onDismiss = { showMove = false },
        ) { f ->
            showMove = false
            vm.move(selected, f)
            selection = emptySet()
        }
    }
    if (showDelete) {
        ConfirmDialog(
            title = "${videoCount(selected.size)} löschen?",
            text = "Die Videos werden endgültig vom Handy gelöscht. Das kann nicht rückgängig gemacht werden.",
            confirmLabel = "Löschen",
            onDismiss = { showDelete = false },
        ) {
            showDelete = false
            vm.deleteVideos(selected)
            selection = emptySet()
        }
    }
    if (showNewFolder) {
        TextInputDialog(
            title = "Neuer Ordner",
            initial = "",
            confirmLabel = "Erstellen",
            onDismiss = { showNewFolder = false },
        ) { name ->
            showNewFolder = false
            vm.createFolder(name)
        }
    }
}

@Composable
private fun FilterRow(st: LibraryState, filter: Filter, onFilter: (Filter) -> Unit, onNewFolder: () -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Chip("Alle", st.videos.size, filter == Filter.All, null) { onFilter(Filter.All) } }
        item {
            Chip("Favoriten", st.favoriteItems().size, filter == Filter.Favorites, Icons.Rounded.Favorite) {
                onFilter(Filter.Favorites)
            }
        }
        item { Chip("Unsortiert", st.unsorted.size, filter == Filter.Unsorted, Icons.Rounded.Inbox) { onFilter(Filter.Unsorted) } }
        items(st.folders, key = { it.name }) { f ->
            Chip(f.name, f.count, filter == Filter.Folder(f.name), Icons.Rounded.Folder) { onFilter(Filter.Folder(f.name)) }
        }
        item {
            AssistChip(
                onClick = onNewFolder,
                label = { Text("Ordner") },
                leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(18.dp)) },
                shape = RoundedCornerShape(50),
            )
        }
    }
}

@Composable
private fun Chip(label: String, count: Int, selected: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text("$label  $count") },
        leadingIcon = if (icon != null) {
            { Icon(icon, null, Modifier.size(18.dp)) }
        } else null,
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}
