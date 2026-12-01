package com.dda.livetransit.ui.tickets

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun TicketsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ticketsDir = remember { File(context.filesDir, "tickets").apply { mkdirs() } }
    val tickets = remember { mutableStateListOf<File>() }
    fun refresh() { tickets.clear(); tickets.addAll(ticketsDir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()) }
    LaunchedEffect(Unit) { refresh() }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val name = (uri.lastPathSegment ?: "ticket").replace(Regex("[^A-Za-z0-9._-]"), "_")
                val ext = context.contentResolver.getType(uri)?.substringAfter('/')?.take(4) ?: "bin"
                val out = File(ticketsDir, "${System.currentTimeMillis()}_$name.$ext".take(120))
                context.contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } }
            }
            refresh()
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Tickets & Passen", style = MaterialTheme.typography.headlineMedium)
        Text("Importeer tickets/passen voor weergave. Voor inchecken/betalen gebruik je je wallet (Google Wallet/Apple Pay/Revolut/OV-chipkaart): houd je telefoon tegen de lezer. De app opent alleen de wallet.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { importLauncher.launch(arrayOf("application/pdf", "image/*", "application/vnd.apple.pkpass", "*/*")) }) { Text("Importeer ticket") }
            TextButton(onClick = {
                val intents = listOf(
                    context.packageManager.getLaunchIntentForPackage("com.google.android.apps.walletnfcrel"),
                    context.packageManager.getLaunchIntentForPackage("nl.ovchipkaart.ovchip"),
                    context.packageManager.getLaunchIntentForPackage("nl.ns.android.activity"),
                )
                val i = intents.firstOrNull { it != null }
                if (i != null) runCatching { context.startActivity(i) }
                else runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wallet.google/"))) }
            }) { Text("Open wallet") }
        }
        if (tickets.isEmpty()) {
            Text("Nog geen tickets geïmporteerd.", style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tickets, key = { it.absolutePath }) { f ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f).clickable {
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
                                val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, context.contentResolver.getType(uri) ?: "application/octet-stream").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                runCatching { context.startActivity(Intent.createChooser(intent, "Open ticket")) }
                            }) {
                                Text(f.name, style = MaterialTheme.typography.bodyMedium)
                                Text("${f.length()/1024} KB", style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { f.delete(); refresh() }) { Text("Verwijder") }
                        }
                    }
                }
            }
        }
    }
}
