package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch

@Composable
fun MyListingsScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var listings  by remember { mutableStateOf<List<Listing>>(emptyList()) }
    var loading   by remember { mutableStateOf(true) }
    var selected  by remember { mutableStateOf<Listing?>(null) }
    var editing   by remember { mutableStateOf<Listing?>(null) }
    var toDelete  by remember { mutableStateOf<Listing?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    val myId = Supabase.client.auth.currentUserOrNull()?.id

    LaunchedEffect(reloadKey) {
        loading = true
        try {
            listings = Supabase.client.from("market_listings")
                .select(Columns.raw(
                    "id, animal_id, price, description, status, contact_phone, seller_id, " +
                            "title, species, photo_url, photos_json, region, age_months, weight_kg, head_count, breed, " +
                            "has_tag, has_vaccine, has_passport, " +
                            "animals(name, species, breed, sex, photo_url)"
                )) {
                    filter { eq("seller_id", myId!!) }
                    order("status", Order.ASCENDING)
                }
                .decodeList<Listing>()
        } catch (_: Exception) {}
        loading = false
    }

    selected?.let {
        ListingDetailScreen(listing = it, onBack = { selected = null })
        return
    }
    editing?.let {
        NewListingScreen(
            existing = it,
            onBack = { editing = null },
            onPosted = { editing = null; reloadKey++ }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush())
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("‹ Назад", color = Cream) }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Мои объявления",
                            style = MaterialTheme.typography.headlineSmall, color = Cream)
                        Text("${listings.count { it.status == "active" }} активных",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cream.copy(alpha = 0.8f))
                    }
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = Pasture)
                }
                return@Column
            }

            if (listings.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Outlined.Inventory2, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("У вас нет объявлений",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Разместите первое через «+ Продать»",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(listings, key = { it.id ?: it.displayTitle() }) { l ->
                        MyListingCard(
                            l = l,
                            onOpen = { selected = l },
                            onEdit = { editing = l },
                            onToggleStatus = {
                                scope.launch {
                                    val newStatus = if (l.status == "active") "sold" else "active"
                                    try {
                                        Supabase.client.from("market_listings").update(
                                            mapOf("status" to newStatus)
                                        ) { filter { eq("id", l.id!!) } }
                                        reloadKey++
                                        snackbar.showSnackbar(
                                            if (newStatus == "sold") "Снято с продажи ✓"
                                            else "Снова в продаже ✓"
                                        )
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar("Ошибка: ${e.message}")
                                    }
                                }
                            },
                            onDelete = { toDelete = l }
                        )
                    }
                }
            }
        }
    }

    toDelete?.let { l ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            title = { Text("Удалить объявление?") },
            text = { Text("«${l.displayTitle()}» будет удалено навсегда.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            Supabase.client.from("market_listings").delete {
                                filter { eq("id", l.id!!) }
                            }
                            toDelete = null
                            reloadKey++
                            snackbar.showSnackbar("Объявление удалено ✓")
                        } catch (e: Exception) {
                            snackbar.showSnackbar("Ошибка: ${e.message}")
                            toDelete = null
                        }
                    }
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Отмена") }
            }
        )
    }
}

@Composable
fun MyListingCard(
    l: Listing,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val isActive = l.status == "active"
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { onOpen() }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val photo = l.displayPhoto()
                    if (photo != null) {
                        AsyncImage(model = photo, contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)))
                    } else {
                        Text(speciesEmoji(l.displaySpecies() ?: ""), fontSize = 30.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.displayTitle(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("${l.price.toLong()} ₸",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ochre, fontWeight = FontWeight.Bold)
                    l.region?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    color = if (isActive) Color(0xFFD9E7DC) else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        if (isActive) "В продаже" else "Продано",
                        color = if (isActive) PastureDark else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.3f))
            Row(Modifier.fillMaxWidth().padding(4.dp)) {
                TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                    Text("Изменить", color = Pasture,
                        style = MaterialTheme.typography.labelMedium)
                }
                VerticalDivider(Modifier.height(24.dp),
                    color = MaterialTheme.colorScheme.outline.copy(0.3f))
                TextButton(onClick = onToggleStatus, modifier = Modifier.weight(1f)) {
                    Text(if (isActive) "Снять" else "Вернуть",
                        color = Pasture, style = MaterialTheme.typography.labelMedium)
                }
                VerticalDivider(Modifier.height(24.dp),
                    color = MaterialTheme.colorScheme.outline.copy(0.3f))
                TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                    Text("Удалить", color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}