package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var listings  by remember { mutableStateOf<List<Listing>>(emptyList()) }
    var favIds    by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading   by remember { mutableStateOf(true) }
    var selected  by remember { mutableStateOf<Listing?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        try {
            val ids = Supabase.client.from("favorites").select()
                .decodeList<Favorite>().map { it.listingId }
            favIds = ids.toSet()
            if (ids.isNotEmpty()) {
                val all = Supabase.client.from("market_listings")
                    .select(Columns.raw(
                        "id, animal_id, price, description, status, contact_phone, seller_id, " +
                                "title, species, photo_url, photos_json, region, age_months, weight_kg, head_count, breed, " +
                                "has_tag, has_vaccine, has_passport, "  +
                                "animals(name, species, breed, sex, photo_url)"
                    )) { filter { eq("status", "active") } }
                    .decodeList<Listing>()
                listings = all.filter { it.id in favIds }
            } else {
                listings = emptyList()
            }
        } catch (_: Exception) {}
        loading = false
    }

    selected?.let {
        ListingDetailScreen(listing = it, onBack = { selected = null })
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Назад", color = Cream) }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("Избранное",
                        style = MaterialTheme.typography.headlineSmall, color = Cream)
                    Text("${listings.size} объявлений",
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
                Icon(Icons.Outlined.FavoriteBorder, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("Нет сохранённых объявлений",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Нажмите ♡ на объявлении в маркете",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(listings, key = { it.id ?: it.displayTitle() }) { l ->
                    ListingGridCard(
                        l = l,
                        isFav = favIds.contains(l.id),
                        onClick = { selected = l },
                        onToggleFav = {
                            scope.launch {
                                try {
                                    Supabase.client.from("favorites").delete {
                                        filter { eq("listing_id", l.id!!) }
                                    }
                                    favIds = favIds - l.id!!
                                    listings = listings.filter { it.id != l.id }
                                } catch (_: Exception) {}
                            }
                        }
                    )
                }
            }
        }
    }
}