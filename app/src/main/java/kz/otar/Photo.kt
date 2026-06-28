package kz.otar

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.launch

@Composable
fun AnimalPhoto(animal: Animal) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoUrl by remember { mutableStateOf(animal.photoUrl) }
    var uploading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            uploading = true; err = null
            try {
                val bytes = context.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() } ?: error("Не удалось прочитать файл")
                val path = "${animal.id}.jpg"
                val bucket = Supabase.client.storage.from("animal-photos")
                bucket.upload(path, bytes) { upsert = true }
                val url = bucket.publicUrl(path) + "?v=" + System.currentTimeMillis()
                Supabase.client.from("animals")
                    .update(mapOf("photo_url" to url)) { filter { eq("id", animal.id!!) } }
                photoUrl = url
            } catch (e: Exception) { err = e.message }
            uploading = false
        }
    }

    Column(Modifier.fillMaxWidth()) {
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = {
                picker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            enabled = !uploading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    uploading -> "Загружаю…"
                    photoUrl != null -> "📷 Заменить фото"
                    else -> "📷 Добавить фото"
                }
            )
        }
        err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}