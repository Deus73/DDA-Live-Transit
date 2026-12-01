package com.dda.livetransit.ui.profile

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.dda.livetransit.R
import java.io.File

private enum class DocSlot { FACE, ID_FRONT, ID_BACK }

@Composable
fun ProfileScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dir = remember { File(context.filesDir, "profile").apply { mkdirs() } }
    var name by remember { mutableStateOf(readMeta(dir, "name")) }
    var docNumber by remember { mutableStateOf(readMeta(dir, "docNumber")) }
    var refresh by remember { mutableStateOf(0) }
    var pendingSlot by remember { mutableStateOf<DocSlot?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var editFaceMenu by remember { mutableStateOf(false) }
    var editIdMenu by remember { mutableStateOf(false) }
    var fullScreenSlot by remember { mutableStateOf<DocSlot?>(null) }
    var fullScreenFlipped by remember { mutableStateOf(false) }

    fun slotFile(slot: DocSlot) = File(dir, when (slot) {
        DocSlot.FACE -> "face.jpg"
        DocSlot.ID_FRONT -> "id_front.jpg"
        DocSlot.ID_BACK -> "id_back.jpg"
    })

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val slot = pendingSlot ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    slotFile(slot).outputStream().use { input.copyTo(it) }
                }
            }
            refresh++
        }
        pendingSlot = null
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (!ok) pendingCameraFile?.delete()
        pendingCameraFile = null
        pendingSlot = null
        refresh++
    }

    fun launchCamera(slot: DocSlot) {
        pendingSlot = slot
        val f = slotFile(slot)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
        pendingCameraFile = f
        takePicture.launch(uri)
    }

    fun launchPick(slot: DocSlot) {
        pendingSlot = slot
        pickImage.launch("image/*")
    }

    if (fullScreenSlot != null) {
        val targetBack = (fullScreenSlot == DocSlot.ID_BACK) xor fullScreenFlipped
        val rotation by animateFloatAsState(if (fullScreenFlipped) 180f else 0f, animationSpec = tween(450), label = "flip")
        val showingBack = if (rotation <= 90f) (fullScreenSlot == DocSlot.ID_BACK) else targetBack
        val bmp = remember(refresh, showingBack) {
            slotFile(if (showingBack) DocSlot.ID_BACK else DocSlot.ID_FRONT).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }
        }
        Dialog(onDismissRequest = { fullScreenSlot = null; fullScreenFlipped = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B1117)).clickable { fullScreenFlipped = !fullScreenFlipped }) {
                Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (targetBack) stringResource(R.string.profile_id_back) else stringResource(R.string.profile_id_front), color = Color.White, style = MaterialTheme.typography.titleMedium)
                        Row {
                            IconButton(onClick = { fullScreenFlipped = !fullScreenFlipped }) { Icon(Icons.Default.Refresh, "Flip", tint = Color.White) }
                            IconButton(onClick = { fullScreenSlot = null; fullScreenFlipped = false }) { Icon(Icons.Default.Close, "Close", tint = Color.White) }
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.graphicsLayer { rotationY = if (rotation <= 90f) rotation else rotation - 180f; cameraDistance = 12f * density }) {
                            if (bmp != null) Image(bmp, null, Modifier.fillMaxWidth().padding(8.dp), contentScale = ContentScale.Fit)
                            else Text(stringResource(R.string.profile_no_photo), color = Color(0xFF9FB3C8))
                        }
                    }
                    Text("Tik om te draaien", color = Color(0xFF9FB3C8), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.profile_local_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val faceFile = slotFile(DocSlot.FACE)
                val faceBmp = remember(refresh) { faceFile.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } }
                Box {
                    Box(
                        Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (faceBmp != null) Image(faceBmp, "Gezichtsfoto", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Text(stringResource(R.string.profile_face), style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { editFaceMenu = true }, modifier = Modifier.align(Alignment.BottomEnd).size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape)) {
                        Icon(Icons.Default.Edit, "Edit", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    DropdownMenu(expanded = editFaceMenu, onDismissRequest = { editFaceMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.profile_camera)) }, onClick = { editFaceMenu = false; launchCamera(DocSlot.FACE) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.profile_file)) }, onClick = { editFaceMenu = false; launchPick(DocSlot.FACE) })
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it; writeMeta(dir, "name", it) }, label = { Text(stringResource(R.string.profile_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = docNumber, onValueChange = { docNumber = it; writeMeta(dir, "docNumber", it) }, label = { Text(stringResource(R.string.profile_doc_number)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.profile_id_front) + " / " + stringResource(R.string.profile_id_back), style = MaterialTheme.typography.titleSmall)
            Box {
                IconButton(onClick = { editIdMenu = true }) { Icon(Icons.Default.Edit, "Edit ID") }
                DropdownMenu(expanded = editIdMenu, onDismissRequest = { editIdMenu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.profile_id_front) + " - " + stringResource(R.string.profile_camera)) }, onClick = { editIdMenu = false; launchCamera(DocSlot.ID_FRONT) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.profile_id_front) + " - " + stringResource(R.string.profile_file)) }, onClick = { editIdMenu = false; launchPick(DocSlot.ID_FRONT) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.profile_id_back) + " - " + stringResource(R.string.profile_camera)) }, onClick = { editIdMenu = false; launchCamera(DocSlot.ID_BACK) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.profile_id_back) + " - " + stringResource(R.string.profile_file)) }, onClick = { editIdMenu = false; launchPick(DocSlot.ID_BACK) })
                }
            }
        }

        IdCard(title = stringResource(R.string.profile_id_front), slot = DocSlot.ID_FRONT, dir = dir, refresh = refresh, onClick = { fullScreenSlot = DocSlot.ID_FRONT; fullScreenFlipped = false })
        IdCard(title = stringResource(R.string.profile_id_back), slot = DocSlot.ID_BACK, dir = dir, refresh = refresh, onClick = { fullScreenSlot = DocSlot.ID_BACK; fullScreenFlipped = false })

        GuidelinesCard()

        TextButton(onClick = {
            listOf("face.jpg","id_front.jpg","id_back.jpg","name.txt","docNumber.txt").forEach { File(dir, it).delete() }
            name = ""; docNumber = ""; refresh++
        }) { Text(stringResource(R.string.profile_clear), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun IdCard(title: String, slot: DocSlot, dir: File, refresh: Int, onClick: () -> Unit) {
    val file = File(dir, if (slot == DocSlot.ID_FRONT) "id_front.jpg" else "id_back.jpg")
    val bmp = remember(refresh, file.absolutePath) { file.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)), modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Box(Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF10263A)), contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bmp, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CreditCard, null, tint = Color(0xFF9FB3C8))
                    Text(stringResource(R.string.profile_no_photo), style = MaterialTheme.typography.bodySmall, color = Color(0xFF9FB3C8))
                }
            }
        }
    }
}

@Composable
private fun GuidelinesCard() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.profile_guidelines), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.profile_face), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.profile_face_tips), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(2.dp))
            Text(stringResource(R.string.profile_id_front) + " / " + stringResource(R.string.profile_id_back), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.profile_id_tips), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.profile_warning), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

private fun readMeta(dir: File, key: String): String = runCatching { File(dir, "$key.txt").takeIf { it.exists() }?.readText().orEmpty() }.getOrDefault("")
private fun writeMeta(dir: File, key: String, value: String) { runCatching { File(dir, "$key.txt").writeText(value) } }
