@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.vidapp

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import de.nico.vidapp.data.VideoItem
import de.nico.vidapp.ui.Accent
import de.nico.vidapp.ui.Accent2
import de.nico.vidapp.ui.BackupScreen
import de.nico.vidapp.ui.BusyDialog
import de.nico.vidapp.ui.Filter
import de.nico.vidapp.ui.FoldersScreen
import de.nico.vidapp.ui.HiddenScreen
import de.nico.vidapp.ui.LibraryScreen
import de.nico.vidapp.ui.MainViewModel
import de.nico.vidapp.ui.VidTheme

/** Hält die Abspielliste für den Player (statt sie per Intent zu verschicken). */
object Playlist {
    var items: List<VideoItem> = emptyList()
}

fun playVideos(ctx: Context, list: List<VideoItem>, index: Int) {
    if (list.isEmpty()) return
    Playlist.items = list
    ctx.startActivity(Intent(ctx, PlayerActivity::class.java).putExtra("index", index))
}

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleShare(intent)
        setContent {
            VidTheme { AppRoot(vm) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.checkPermission()
    }

    private fun handleShare(intent: Intent?) {
        if (intent == null) return
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND ->
                listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toList()
                    ?: emptyList()
            else -> emptyList()
        }
        vm.onShared(uris)
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Library("Videos", Icons.Rounded.VideoLibrary),
    Folders("Ordner", Icons.Rounded.Folder),
    Hidden("Versteckt", Icons.Rounded.VisibilityOff),
    Backup("USB", Icons.Rounded.Usb),
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    val hasPerm by vm.hasPermission.collectAsState()
    if (!hasPerm) {
        PermissionScreen()
        return
    }

    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.Library) }
    var filter by remember { mutableStateOf<Filter>(Filter.All) }
    val st by vm.state.collectAsState()
    val busy by vm.busy.collectAsState()
    val originals by vm.pendingOriginals.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }
    // Ordner gelöscht/umbenannt → zurück zu "Alle"
    LaunchedEffect(st.folders) {
        val f = filter
        if (st.loaded && f is Filter.Folder && st.folders.none { it.name == f.name }) filter = Filter.All
    }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        vm.onDeleteResult(r.resultCode == Activity.RESULT_OK)
    }

    BackHandler(enabled = tab != Tab.Library) { tab = Tab.Library }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                            indicatorColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            when (tab) {
                Tab.Library -> LibraryScreen(
                    vm = vm,
                    filter = filter,
                    onFilter = { filter = it },
                    onPlay = { list, i -> playVideos(ctx, list, i) },
                    onGoBackup = { tab = Tab.Backup },
                )
                Tab.Folders -> FoldersScreen(vm) { f ->
                    filter = f
                    tab = Tab.Library
                }
                Tab.Hidden -> HiddenScreen(vm) { list, i -> playVideos(ctx, list, i) }
                Tab.Backup -> BackupScreen(vm)
            }
        }
    }

    busy?.let { BusyDialog(it) }

    if (originals.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { vm.keepOriginals() },
            icon = { Icon(Icons.Rounded.VisibilityOff, null) },
            title = { Text("Originale aus der Galerie entfernen?") },
            text = {
                Text(
                    "Die Videos liegen jetzt sicher und unsichtbar in VidApp. Sollen die Originale gelöscht werden, " +
                        "damit sie nicht mehr in der Galerie auftauchen?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val sender = vm.deleteOriginals()
                    if (sender != null) deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }) { Text("Originale löschen") }
            },
            dismissButton = { TextButton(onClick = { vm.keepOriginals() }) { Text("Behalten") } },
        )
    }
}

@Composable
private fun PermissionScreen() {
    val ctx = LocalContext.current
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(110.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Accent, Accent2))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(52.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text("Willkommen bei VidApp", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(12.dp))
        Text(
            "VidApp speichert deine Videos im Ordner „VidApp“ mit einer .nomedia-Datei – so tauchen sie nicht in " +
                "der Galerie auf. Außerdem findet die App versteckte Videos auf deinem Handy.\n\n" +
                "Dafür braucht VidApp den Zugriff auf alle Dateien.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= 30) {
                    try {
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:${ctx.packageName}")
                            )
                        )
                    } catch (e: Exception) {
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                } else {
                    legacy.launch(
                        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(18.dp),
        ) { Text("Zugriff erlauben") }
    }
}
