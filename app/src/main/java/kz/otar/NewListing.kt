package kz.otar

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.launch

val KZ_REGIONS = listOf(
    "Астана", "Алматы", "Шымкент",
    "Абайская", "Акмолинская", "Актюбинская", "Алматинская",
    "Атырауская", "Восточно-Казахстанская", "Жамбылская", "Жетысуская",
    "Западно-Казахстанская", "Карагандинская", "Костанайская", "Кызылординская",
    "Мангистауская", "Павлодарская", "Северо-Казахстанская",
    "Туркестанская", "Улытауская"
)

@Composable
fun NewListingScreen(
    existing: Listing? = null,
    onBack: () -> Unit,
    onPosted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEdit = existing != null

    var species     by remember { mutableStateOf(existing?.species ?: "cow") }
    var title       by remember { mutableStateOf(existing?.title ?: "") }
    var breed       by remember { mutableStateOf(existing?.breed ?: "") }
    var price       by remember { mutableStateOf(existing?.price?.toLong()?.toString() ?: "") }
    var phone       by remember { mutableStateOf(existing?.contactPhone ?: "") }
    var region      by remember { mutableStateOf(existing?.region ?: KZ_REGIONS.first()) }
    var age         by remember { mutableStateOf(existing?.ageMonths?.toString() ?: "") }
    var weight      by remember { mutableStateOf(existing?.weightKg?.toLong()?.toString() ?: "") }
    var headCount   by remember { mutableStateOf(existing?.headCount?.toString() ?: "1") }
    var description by remember { mutableStateOf(existing?.description ?: "") }

    // берём фото из photosJson (новое поле), или из одиночного photo_url
    var photos by remember {
        mutableStateOf(
            existing?.photosJson?.takeIf { it.isNotEmpty() }
                ?: listOfNotNull(existing?.photoUrl)
        )
    }
    var uploading by remember { mutableStateOf(false) }
    var saving    by remember { mutableStateOf(false) }
    var err       by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            uploading = true; err = null
            try {
                val bucket = Supabase.client.storage.from("animal-photos")
                val newUrls = mutableListOf<String>()
                uris.forEach { uri ->
                    val bytes = context.contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() } ?: return@forEach
                    val path = "listing-${System.currentTimeMillis()}-${newUrls.size}.jpg"
                    bucket.upload(path, bytes) { upsert = true }
                    newUrls.add(bucket.publicUrl(path))
                }
                photos = (photos + newUrls).take(8)
            } catch (e: Exception) { err = e.message }
            uploading = false
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("‹ Назад", color = Pasture) }
            Spacer(Modifier.weight(1f))
            Text(
                if (isEdit) "Редактировать" else "Новое объявление",
                style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
        }

        Column(Modifier.padding(horizontal = 16.dp)) {
            // галерея превью
            if (photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(photos) { url ->
                        Box {
                            AsyncImage(
                                model = url, contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(120.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(4.dp)
                                    .size(24.dp).clip(RoundedCornerShape(50))
                                    .background(Bark.copy(alpha = 0.6f))
                                    .clickable { photos = photos - url },
                                contentAlignment = Alignment.Center
                            ) { Text("✕", color = Cream, fontSize = 12.sp) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = {
                    picker.launch(PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !uploading && photos.size < 8,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(when {
                    uploading    -> "Загружаю…"
                    photos.isEmpty() -> "📷 Добавить фото"
                    else         -> "📷 Ещё фото (${photos.size}/8)"
                })
            }

            // вид
            Spacer(Modifier.height(16.dp))
            Text("Вид", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("cow" to "🐄", "sheep" to "🐑", "horse" to "🐎", "goat" to "🐐")
                    .forEach { (k, e) ->
                        FilterChip(
                            selected = species == k,
                            onClick = { species = k; breed = "" },
                            label = { Text(e, fontSize = 18.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture, selectedLabelColor = Cream)
                        )
                    }
            }

            OutlinedTextField(
                value = title, onValueChange = { title = it },
                label = { Text("Заголовок") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = MaterialTheme.shapes.medium
            )

            // порода
            Spacer(Modifier.height(12.dp))
            Text("Порода", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(breedsFor(species)) { b ->
                    FilterChip(
                        selected = breed == b, onClick = { breed = b },
                        label = { Text(b, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream)
                    )
                }
            }

            // цена + голов
            Row(Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() } },
                    label = { Text("Цена, ₸") }, singleLine = true,
                    modifier = Modifier.weight(2f), shape = MaterialTheme.shapes.medium)
                OutlinedTextField(
                    value = headCount,
                    onValueChange = { headCount = it.filter { c -> c.isDigit() } },
                    label = { Text("Голов") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
            }

            // возраст + вес
            Row(Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it.filter { c -> c.isDigit() } },
                    label = { Text("Возраст, мес.") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Вес, кг") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
            }

            // регион
            Spacer(Modifier.height(12.dp))
            Text("Регион", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(KZ_REGIONS) { r ->
                    FilterChip(
                        selected = region == r, onClick = { region = r },
                        label = { Text(r, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream)
                    )
                }
            }

            OutlinedTextField(
                value = phone, onValueChange = { phone = it },
                label = { Text("Телефон для связи") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = MaterialTheme.shapes.medium
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text("Описание") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(100.dp),
                shape = MaterialTheme.shapes.medium
            )

            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                enabled = !saving && !uploading,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Ochre, contentColor = Cream),
                onClick = {
                    val p = price.toDoubleOrNull()
                    when {
                        title.isBlank()      -> { err = "Впиши заголовок"; return@Button }
                        p == null || p <= 0  -> { err = "Впиши цену"; return@Button }
                    }
                    scope.launch {
                        saving = true; err = null
                        try {
                            if (isEdit) {
                                Supabase.client.from("market_listings").update({
                                    set("title", title.trim())
                                    set("species", species)
                                    set("breed", breed.ifBlank { null })
                                    set("price", p!!)
                                    set("region", region)
                                    set("age_months", age.toIntOrNull())
                                    set("weight_kg", weight.toDoubleOrNull())
                                    set("head_count", headCount.toIntOrNull() ?: 1)
                                    set("photos_json", photos.ifEmpty { null })
                                    set("photo_url", photos.firstOrNull())
                                    set("description", description.trim().ifBlank { null })
                                    set("contact_phone", phone.trim().ifBlank { null })
                                }) { filter { eq("id", existing!!.id!!) } }
                            } else {
                                Supabase.client.from("market_listings").insert(
                                    Listing(
                                        price = p!!,
                                        title = title.trim(),
                                        species = species,
                                        breed = breed.ifBlank { null },
                                        photoUrl = photos.firstOrNull(),
                                        photosJson = photos.ifEmpty { null },
                                        region = region,
                                        ageMonths = age.toIntOrNull(),
                                        weightKg = weight.toDoubleOrNull(),
                                        headCount = headCount.toIntOrNull() ?: 1,
                                        description = description.trim().ifBlank { null },
                                        contactPhone = phone.trim().ifBlank { null },
                                    )
                                )
                            }
                            onPosted()
                        } catch (e: Exception) { err = e.message }
                        saving = false
                    }
                }
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp),
                    color = Cream, strokeWidth = 2.dp)
                else Text(
                    if (isEdit) "Сохранить изменения" else "Опубликовать",
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}