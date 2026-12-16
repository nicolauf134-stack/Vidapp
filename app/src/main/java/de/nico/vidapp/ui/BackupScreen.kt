@file:OptIn(ExperimentalMaterial3Api::class)

package de.nico.vidapp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun BackupScreen(vm: MainViewModel) {
    val target by vm.exportTarget.collectAsState()
    val prog by vm.exportProgress.collectAsState()
    val st by vm.state.collectAsState()
    val t = target
    val info = remember(t, prog.running, prog.finished) { t?.let { vm.targetInfo(it) } }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setExportTarget(uri)
    }
    val view = LocalView.current
    DisposableEffect(prog.running) {
        view.keepScreenOn = prog.running
        onDispose { view.keepScreenOn = false }
    }
    val favs = st.favoriteItems()
    val totalSize = st.videos.sumOf { it.size }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Auf USB sichern", fontWeight = FontWeight.Black)
                        Text(
                            "Videos auf einen USB-Stick kopieren",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ---------- Ziel ----------
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Accent, Accent2))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Usb, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Ziel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            when {
                                t == null -> "Noch kein Ziel gewählt"
                                else -> info?.first ?: "Gewählter Ordner"
                            },
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (t != null) {
                            val ok = info?.second == true
                            Text(
                                if (ok) "● verbunden" else "● nicht erreichbar – USB-Stick anstecken",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (ok) Color(0xFF4CD98C) else MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                FilledTonalButton(
                    onClick = { pickTree.launch(null) },
                    enabled = !prog.running,
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                ) { Text(if (t == null) "USB-Stick / Ordner wählen" else "Anderes Ziel wählen") }
            }

            // ---------- Fortschritt ----------
            if (prog.running || prog.finished) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (prog.running) {
                            Text("Sichere Videos …", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            LinearProgressIndicator(
                                progress = { prog.fraction },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                            )
                            Text(
                                "Video ${(prog.done + 1).coerceAtMost(prog.total)} von ${prog.total} · " +
                                    "${formatSize(prog.bytesDone)} / ${formatSize(prog.bytesTotal)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                prog.current, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            OutlinedButton(onClick = { vm.cancelExport() }, modifier = Modifier.fillMaxWidth()) {
                                Text("Abbrechen")
                            }
                        } else {
                            val err = prog.error
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (err == null) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
                                    tint = if (err == null) Color(0xFF4CD98C) else MaterialTheme.colorScheme.error
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    err ?: "Sicherung fertig",
                                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "${prog.copied} kopiert · ${prog.skipped} schon vorhanden · ${prog.failed} Fehler",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // ---------- Aktionen ----------
            Button(
                onClick = { vm.export(st.videos) },
                enabled = t != null && !prog.running && st.videos.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(Icons.Rounded.VideoLibrary, null)
                Spacer(Modifier.width(10.dp))
                Text("Alle Videos sichern (${st.videos.size} · ${formatSize(totalSize)})")
            }
            OutlinedButton(
                onClick = { vm.export(favs) },
                enabled = t != null && !prog.running && favs.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Rounded.Favorite, null, tint = Accent2)
                Spacer(Modifier.width(10.dp))
                Text("Nur Favoriten sichern (${favs.size})")
            }

            // ---------- Anleitung ----------
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("So geht's", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    listOf(
                        "1. USB-Stick mit OTG-Adapter ans Handy stecken.",
                        "2. „USB-Stick / Ordner wählen“ tippen, links im Menü den Stick auswählen und unten „Diesen Ordner verwenden“ bestätigen.",
                        "3. „Alle Videos sichern“ tippen. Deine VidApp-Ordner werden auf dem Stick als Ordner angelegt.",
                        "Videos, die schon auf dem Stick sind, werden übersprungen – beim nächsten Mal kommen also nur die neuen dazu.",
                        "Tipp: Einzelne Videos kannst du auch im Videos-Tab gedrückt halten → ⋮ → „Auf USB sichern“.",
                    ).forEach {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
