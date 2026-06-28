package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CalendarMonth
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns

// "2026-03-15T..." → "марте 2026"
fun formatJoinDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return try {
        val datePart = iso.substringBefore("T") // 2026-03-15
        val p = datePart.split("-")
        val year = p[0]
        val month = p[1].toInt()
        val months = listOf(
            "январе", "феврале", "марте", "апреле", "мае", "июне",
            "июле", "августе", "сентябре", "октябре", "ноябре", "декабре"
        )
        "${months[month - 1]} $year"
    } catch (_: Exception) { null }
}

@Composable
fun SellerProfileScreen(
    sellerId: String,
    onBack: () -> Unit,
    onOpenListing: (Listing) -> Unit
) {
    var profile  by remember { mutableStateOf<Profile?>(null) }
    var listings by remember { mutableStateOf<List<Listing>>(emptyList()) }
    var loading  by remember { mutableStateOf(true) }

    LaunchedEffect(sellerId) {
        try {
            val profs = Supabase.client.from("profiles")
                .select { filter { eq("id", sellerId) } }
                .decodeList<Profile>()
            profile = profs.firstOrNull()

            listings = Supabase.client.from("market_listings")
                .select(Columns.raw(
                    "id, animal_id, price, description, status, contact_phone, seller_id, " +
                            "title, species, photo_url, photos_json, region, " +
                            "age_months, weight_kg, head_count, breed, " +
                            "has_tag, has_vaccine, has_passport, " +
                            "animals(name, species, breed, sex, photo_url)"
                )) {
                    filter { eq("seller_id", sellerId); eq("status", "active") }
                }
                .decodeList<Listing>()
        } catch (_: Exception) {}
        loading = false
    }

    val name = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Продавец"
    val joinDate = formatJoinDate(profile?.createdAt)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // шапка
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("‹ Назад", color = Cream) }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(Cream),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Pasture, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(name,
                            style = MaterialTheme.typography.titleLarge, color = Cream,
                            fontWeight = FontWeight.Bold)
                        joinDate?.let {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = null,
                                    tint = Cream.copy(alpha = 0.85f),
                                    modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("на Otar с $it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Cream.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            }
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Pasture)
            }
            return@Column
        }

        // счётчик объявлений
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Inventory2, contentDescription = null,
                tint = Pasture, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("${listings.size} активных объявлений",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold)
        }

        if (listings.isEmpty()) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("Нет активных объявлений",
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
                        isFav = false,
                        onClick = { onOpenListing(l) },
                        onToggleFav = {}
                    )
                }
            }
        }
    }
}