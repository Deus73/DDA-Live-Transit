package com.dda.livetransit.ui.profile

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.dda.livetransit.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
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
                Box(
                    Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable { launchPick(DocSlot.FACE) },
                    contentAlignment = Alignment.Center
                ) {
                    if (faceBmp != null) Image(faceBmp, "Gezichtsfoto", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(stringResource(R.string.profile_face), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedTextField(value = name, onValueChange = { name = it; writeMeta(dir, "name", it) }, label = { Text(stringResource(R.string.profile_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = docNumber, onValueChange = { docNumber = it; writeMeta(dir, "docNumber", it) }, label = { Text(stringResource(R.string.profile_doc_number)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { launchCamera(DocSlot.FACE) }) { Text(stringResource(R.string.profile_camera)) }
                    OutlinedButton(onClick = { launchPick(DocSlot.FACE) }) { Text(stringResource(R.string.profile_file)) }
                }
            }
        }

        Text(stringResource(R.string.profile_id_front) + " / " + stringResource(R.string.profile_id_back), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            DocCard(stringResource(R.string.profile_id_front), DocSlot.ID_FRONT, dir, refresh, Modifier.weight(1f), onCamera = { launchCamera(DocSlot.ID_FRONT) }, onPick = { launchPick(DocSlot.ID_FRONT) }, onDelete = { slotFile(DocSlot.ID_FRONT).delete(); refresh++ })
            DocCard(stringResource(R.string.profile_id_back), DocSlot.ID_BACK, dir, refresh, Modifier.weight(1f), onCamera = { launchCamera(DocSlot.ID_BACK) }, onPick = { launchPick(DocSlot.ID_BACK) }, onDelete = { slotFile(DocSlot.ID_BACK).delete(); refresh++ })
        }

        GuidelinesCard()

        TextButton(onClick = {
            listOf("face.jpg","id_front.jpg","id_back.jpg","name.txt","docNumber.txt").forEach { File(dir, it).delete() }
            name = ""; docNumber = ""; refresh++
        }) { Text(stringResource(R.string.profile_clear), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun DocCard(title: String, slot: DocSlot, dir: File, refresh: Int, modifier: Modifier = Modifier, onCamera: () -> Unit, onPick: () -> Unit, onDelete: () -> Unit) {
    val file = File(dir, when (slot) { DocSlot.FACE -> "face.jpg"; DocSlot.ID_FRONT -> "id_front.jpg"; DocSlot.ID_BACK -> "id_back.jpg" })
    val bmp = remember(refresh, file.absolutePath) { file.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } }
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Box(Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF10263A)), contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bmp, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text(stringResource(R.string.profile_no_photo), style = MaterialTheme.typography.bodySmall, color = Color(0xFF9FB3C8))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCamera) { Text(stringResource(R.string.profile_camera)) }
                TextButton(onClick = onPick) { Text(stringResource(R.string.profile_file)) }
            }
            if (bmp != null) TextButton(onClick = onDelete) { Text(stringResource(R.string.profile_delete)) }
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
