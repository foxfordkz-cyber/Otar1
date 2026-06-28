package kz.otar

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.launch
import io.github.jan.supabase.auth.auth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.clickable

fun Listing.displayTitle(): String = animals?.let { it.name } ?: title ?: "Объявление"
fun Listing.displaySpecies(): String? = animals?.species ?: species
fun Listing.displayBreed(): String?   = animals?.breed ?: breed
fun Listing.displaySex(): String?     = animals?.sex
fun Listing.displayPhoto(): String?   = animals?.photoUrl ?: photoUrl

enum class MarketSort(val label: String) {
    NEWEST("Новые"), PRICE_ASC("Цена ↑"), PRICE_DESC("Цена ↓")
}

@Composable
fun MarketScreen() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var allListings   by remember { mutableStateOf<List<Listing>>(MarketCache.load(context)) }
    var favorites     by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading       by remember { mutableStateOf(MarketCache.load(context).isEmpty()) }
    var err           by remember { mutableStateOf<String?>(null) }
    var selected      by remember { mutableStateOf<Listing?>(null) }
    var showNew       by remember { mutableStateOf(false) }
    var showFilters   by remember { mutableStateOf(false) }
    var showFavorites by remember { mutableStateOf(false) }
    var showMine      by remember { mutableStateOf(false) }
    var reloadKey     by remember { mutableStateOf(0) }
    var docsOnly by remember { mutableStateOf(false) }
    var minAge   by remember { mutableStateOf("") }
    var maxAge   by remember { mutableStateOf("") }
    var minWeight by remember { mutableStateOf("") }
    var maxWeight by remember { mutableStateOf("") }

    var query    by remember { mutableStateOf("") }
    var speciesF by remember { mutableStateOf("all") }
    var breedF   by remember { mutableStateOf("all") }
    var regionF  by remember { mutableStateOf("all") }
    var sort     by remember { mutableStateOf(MarketSort.NEWEST) }
    var minPrice by remember { mutableStateOf("") }
    var maxPrice by remember { mutableStateOf("") }

    LaunchedEffect(reloadKey) {
        try {
            val fresh = Supabase.client.from("market_listings")
                .select(Columns.raw(
                    "id, animal_id, price, description, status, contact_phone, seller_id, " +
                            "title, species, photo_url, photos_json, region, " +
                            "age_months, weight_kg, head_count, breed, " +
                            "has_tag, has_vaccine, has_passport, " +
                            "animals(name, species, breed, sex, photo_url)"
                )) { filter { eq("status", "active") } }
                .decodeList<Listing>()
            allListings = fresh
            MarketCache.save(context, fresh)
            err = null
            favorites = try {
                Supabase.client.from("favorites").select()
                    .decodeList<Favorite>().map { it.listingId }.toSet()
            } catch (_: Exception) { favorites }
        } catch (_: Exception) {
            // нет сети — остаёмся на кэше; красноту показываем только если кэш пуст
            if (allListings.isEmpty()) err = "Нет подключения к интернету"
        }
        loading = false
    }

    val minP = minPrice.toDoubleOrNull()
    val maxP = maxPrice.toDoubleOrNull()
    val filtered = allListings
        .filter { l ->
            (speciesF == "all" || l.displaySpecies() == speciesF) &&
                    (breedF   == "all" || l.displayBreed()   == breedF)   &&
                    (regionF  == "all" || l.region            == regionF)  &&
                    (minP == null || l.price >= minP) &&
                    (maxP == null || l.price <= maxP) &&
                    (minAge.toIntOrNull() == null || (l.ageMonths ?: 0) >= minAge.toInt()) &&
                    (maxAge.toIntOrNull() == null || (l.ageMonths ?: Int.MAX_VALUE) <= maxAge.toInt()) &&
                    (minWeight.toDoubleOrNull() == null || (l.weightKg ?: 0.0) >= minWeight.toDouble()) &&
                    (maxWeight.toDoubleOrNull() == null || (l.weightKg ?: Double.MAX_VALUE) <= maxWeight.toDouble()) &&
                    (!docsOnly || l.hasTag || l.hasVaccine || l.hasPassport) &&
                    (query.isBlank() ||
                            l.displayTitle().contains(query, ignoreCase = true) ||
                            l.displayBreed()?.contains(query, ignoreCase = true) == true)
        }
        .let {
            when (sort) {
                MarketSort.NEWEST     -> it
                MarketSort.PRICE_ASC  -> it.sortedBy { x -> x.price }
                MarketSort.PRICE_DESC -> it.sortedByDescending { x -> x.price }
            }
        }

    val activeFilters = listOfNotNull(
        if (speciesF != "all") 1 else null,
        if (breedF   != "all") 1 else null,
        if (regionF  != "all") 1 else null,
        if (minP != null || maxP != null) 1 else null,
        if (minAge.isNotBlank() || maxAge.isNotBlank()) 1 else null,
        if (minWeight.isNotBlank() || maxWeight.isNotBlank()) 1 else null,
        if (docsOnly) 1 else null
    ).size

    selected?.let { ListingDetailScreen(listing = it, onBack = { selected = null }); return }
    if (showNew) {
        NewListingScreen(onBack = { showNew = false }, onPosted = { showNew = false; reloadKey++ })
        return
    }
    if (showFavorites) { FavoritesScreen(onBack = { showFavorites = false; reloadKey++ }); return }
    if (showMine)      { MyListingsScreen(onBack = { showMine = false; reloadKey++ }); return }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))  {
        // шапка
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Маркет", style = MaterialTheme.typography.headlineSmall, color = Cream)
                    Text("${filtered.size} из ${allListings.size} объявлений",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cream.copy(alpha = 0.8f))
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(44.dp).clip(CircleShape)
                        .background(Cream.copy(alpha = 0.2f))
                        .clickable { showMine = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Inventory2, contentDescription = "Мои объявления",
                            tint = Cream, modifier = Modifier.size(22.dp))
                    }
                    Box(Modifier.size(44.dp).clip(CircleShape)
                        .background(Cream.copy(alpha = 0.2f))
                        .clickable { showFavorites = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Избранное",
                            tint = Cream, modifier = Modifier.size(22.dp))
                    }
                    Button(onClick = { showNew = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Ochre, contentColor = Cream),
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = 14.dp)) {
                        Text("+ Продать", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // поиск + фильтры
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Поиск…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant) },
                leadingIcon = { Icon(Icons.Default.Search, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true, modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Pasture,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface))
            FilledTonalButton(onClick = { showFilters = true },
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (activeFilters > 0) Pasture
                    else MaterialTheme.colorScheme.surface,
                    contentColor   = if (activeFilters > 0) Cream
                    else MaterialTheme.colorScheme.onSurface)
            ) { Text(if (activeFilters > 0) "⚙ ($activeFilters)" else "⚙ Фильтры") }
        }

        // активные теги
        if (activeFilters > 0) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (speciesF != "all") item {
                    ActiveTag(speciesLabel(speciesF)) { speciesF = "all"; breedF = "all" } }
                if (breedF  != "all") item { ActiveTag(breedF)  { breedF  = "all" } }
                if (regionF != "all") item { ActiveTag(regionF) { regionF = "all" } }
                if (minP != null || maxP != null) item {
                    ActiveTag("${minP?.toLong() ?: 0}–${maxP?.toLong() ?: "∞"} ₸") {
                        minPrice = ""; maxPrice = "" } }
            }
            Spacer(Modifier.height(4.dp))
        }

        err?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp))
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Pasture) }
        } else if (filtered.isEmpty()) {
            Column(Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Text("🔍", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text(if (allListings.isEmpty()) "Пока нет объявлений" else "Ничего не найдено",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (allListings.isEmpty()) "Нажми «+ Продать»" else "Измени фильтры",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(filtered, key = { it.id ?: it.displayTitle() }) { l ->
                    ListingGridCard(l = l, isFav = favorites.contains(l.id),
                        onClick = { selected = l },
                        onToggleFav = {
                            scope.launch {
                                try {
                                    if (favorites.contains(l.id)) {
                                        Supabase.client.from("favorites").delete {
                                            filter { eq("listing_id", l.id!!) } }
                                        favorites = favorites - l.id!!
                                    } else {
                                        Supabase.client.from("favorites").insert(
                                            Favorite(listingId = l.id!!))
                                        favorites = favorites + l.id!!
                                    }
                                } catch (_: Exception) {}
                            }
                        })
                }
            }
        }
    }

    if (showFilters) {
        FiltersSheet(
            speciesF = speciesF, onSpecies = { speciesF = it; breedF = "all" },
            breedF = breedF, onBreed = { breedF = it },
            regionF = regionF, onRegion = { regionF = it },
            minPrice = minPrice, onMin = { minPrice = it },
            maxPrice = maxPrice, onMax = { maxPrice = it },
            minAge = minAge, onMinAge = { minAge = it },
            maxAge = maxAge, onMaxAge = { maxAge = it },
            minWeight = minWeight, onMinWeight = { minWeight = it },
            maxWeight = maxWeight, onMaxWeight = { maxWeight = it },
            sort = sort, onSort = { sort = it },
            docsOnly = docsOnly, onDocsOnly = { docsOnly = it },
            onReset = { speciesF = "all"; breedF = "all"; regionF = "all"
                minPrice = ""; maxPrice = ""; minAge = ""; maxAge = ""
                minWeight = ""; maxWeight = ""; sort = MarketSort.NEWEST; docsOnly = false },
            onClose = { showFilters = false }
        )
    }
}

@Composable
fun ActiveTag(label: String, onClear: () -> Unit) {
    Surface(color = Color(0xFFD9E7DC), shape = RoundedCornerShape(50)) {
        Row(Modifier.clickable { onClear() }.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = PastureDark)
            Spacer(Modifier.width(4.dp))
            Text("✕", color = PastureDark, fontSize = 12.sp)
        }
    }
}
@Composable
fun TrustBadge(label: String) {
    Surface(
        color = Color(0xFF2E7D32).copy(alpha = 0.12f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null,
                tint = Color(0xFF2E7D32), modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersSheet(
    speciesF: String, onSpecies: (String) -> Unit,
    breedF: String, onBreed: (String) -> Unit,
    regionF: String, onRegion: (String) -> Unit,
    minPrice: String, onMin: (String) -> Unit, // <-- ДОБАВЬ ЭТУ СТРОКУ
    maxPrice: String, onMax: (String) -> Unit,
    minAge: String, onMinAge: (String) -> Unit,
    maxAge: String, onMaxAge: (String) -> Unit,
    minWeight: String, onMinWeight: (String) -> Unit,
    maxWeight: String, onMaxWeight: (String) -> Unit,
    sort: MarketSort, onSort: (MarketSort) -> Unit,
    docsOnly: Boolean, onDocsOnly: (Boolean) -> Unit,
    onReset: () -> Unit, onClose: () -> Unit,
) {
    // ...
    ModalBottomSheet(onDismissRequest = onClose,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Фильтры", style = MaterialTheme.typography.titleLarge,
                    color = Bark, fontWeight = FontWeight.Bold)
                TextButton(onClick = onReset) { Text("Сбросить", color = Ochre) }
            }

            Spacer(Modifier.height(12.dp))
            Text("Вид", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("all" to "Все","cow" to "🐄","sheep" to "🐑",
                    "horse" to "🐎","goat" to "🐐")) { (k, lbl) ->
                    FilterChip(selected = speciesF == k, onClick = { onSpecies(k) },
                        label = { Text(lbl) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream))
                }
            }

            if (speciesF != "all") {
                Spacer(Modifier.height(16.dp))
                Text("Порода", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = breedF == "all", onClick = { onBreed("all") },
                            label = { Text("Все") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture, selectedLabelColor = Cream))
                    }
                    items(breedsFor(speciesF)) { b ->
                        FilterChip(selected = breedF == b, onClick = { onBreed(b) },
                            label = { Text(b, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture, selectedLabelColor = Cream))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Цена, ₸", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = minPrice,
                    onValueChange = { onMin(it.filter { c -> c.isDigit() }) },
                    label = { Text("от") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                OutlinedTextField(value = maxPrice,
                    onValueChange = { onMax(it.filter { c -> c.isDigit() }) },
                    label = { Text("до") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
            }
            Spacer(Modifier.height(16.dp))
            Text("Возраст, мес.", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = minAge,
                    onValueChange = { onMinAge(it.filter { c -> c.isDigit() }) },
                    label = { Text("от") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                OutlinedTextField(value = maxAge,
                    onValueChange = { onMaxAge(it.filter { c -> c.isDigit() }) },
                    label = { Text("до") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
            }

            Spacer(Modifier.height(16.dp))
            Text("Вес, кг", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = minWeight,
                    onValueChange = { onMinWeight(it.filter { c -> c.isDigit() }) },
                    label = { Text("от") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
                OutlinedTextField(value = maxWeight,
                    onValueChange = { onMaxWeight(it.filter { c -> c.isDigit() }) },
                    label = { Text("до") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
            }

            Spacer(Modifier.height(16.dp))
            Text("Регион", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = regionF == "all", onClick = { onRegion("all") },
                        label = { Text("Все") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream))
                }
                items(KZ_REGIONS) { r ->
                    FilterChip(selected = regionF == r, onClick = { onRegion(r) },
                        label = { Text(r, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream))
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Сортировка", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarketSort.entries.forEach { s ->
                    FilterChip(selected = sort == s, onClick = { onSort(s) },
                        label = { Text(s.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Ochre, selectedLabelColor = Cream))
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null,
                    tint = Color(0xFF2E7D32), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Только с документами",
                        style = MaterialTheme.typography.bodyLarge, color = Bark,
                        fontWeight = FontWeight.SemiBold)
                    Text("Бирка, вакцинация или ветпаспорт",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = docsOnly,
                    onCheckedChange = onDocsOnly,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Cream,
                        checkedTrackColor = Color(0xFF2E7D32))
                )
            }

            Spacer(Modifier.height(24.dp))
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Pasture, contentColor = Cream)
            ) { Text("Показать результаты") }
        }
    }
}

@Composable
fun ListingGridCard(l: Listing, isFav: Boolean, onClick: () -> Unit, onToggleFav: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)) {
        Column {
            Box {
                val photo = l.displayPhoto()
                if (photo != null) {
                    AsyncImage(model = photo, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(140.dp))
                } else {
                    Box(Modifier.fillMaxWidth().height(140.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center) {
                        Text(speciesEmoji(l.displaySpecies() ?: ""), fontSize = 44.sp) }
                }
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .size(32.dp).clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable { onToggleFav() },
                    contentAlignment = Alignment.Center) {
                    Icon(if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isFav) Color(0xFFFF5252) else Cream,
                        modifier = Modifier.size(18.dp))
                }
            }
            Column(Modifier.padding(10.dp)) {
                Text("${l.price.toLong()} ₸",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ochre, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(l.displayTitle(), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
                    fontWeight = FontWeight.SemiBold)
                l.displayBreed()?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                l.region?.let {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(" $it", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }

                }
                if (l.hasTag || l.hasVaccine || l.hasPassport) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null,
                            tint = Color(0xFF2E7D32), modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Документы", style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun ListingDetailScreen(listing: Listing, onBack: () -> Unit) {
    var sellerName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(listing.sellerId) {
        listing.sellerId?.let { sid ->
            try {
                val profs = Supabase.client.from("profiles")
                    .select { filter { eq("id", sid) } }
                    .decodeList<Profile>()
                sellerName = profs.firstOrNull()?.displayName
            } catch (_: Exception) {}
        }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myId = Supabase.client.auth.currentUserOrNull()?.id
    var openChat by remember { mutableStateOf<Chat?>(null) }
    var creating by remember { mutableStateOf(false) }
    var showSeller by remember { mutableStateOf(false) }

    // галерея: из photosJson (новое), или одиночное из животного/photo_url
    val gallery = listing.photosJson?.takeIf { it.isNotEmpty() }
        ?: listOfNotNull(listing.displayPhoto())

    val pagerState = rememberPagerState(pageCount = { gallery.size.coerceAtLeast(1) })
    openChat?.let {
        ChatScreen(chat = it, listing = listing, onBack = { openChat = null })
        return
    }
    if (showSeller && listing.sellerId != null) {
        SellerProfileScreen(
            sellerId = listing.sellerId!!,
            onBack = { showSeller = false },
            onOpenListing = { /* пока просто закрываем профиль; переход к объявлению ниже */
                showSeller = false
            }
        )
        return
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()))  {
        Box(Modifier.fillMaxWidth().height(280.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)) {
            if (gallery.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(speciesEmoji(listing.displaySpecies() ?: ""), fontSize = 90.sp) }
            } else {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    AsyncImage(model = gallery[page], contentDescription = null,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (gallery.size > 1) {
                    Row(Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(gallery.size) { i ->
                            Box(Modifier.size(8.dp).clip(CircleShape).background(
                                if (i == pagerState.currentPage) Cream
                                else Cream.copy(alpha = 0.4f)))
                        }
                    }
                }
            }
            Box(Modifier.padding(16.dp).size(40.dp).clip(CircleShape)
                .background(Cream.copy(alpha = 0.85f)).clickable { onBack() },
                contentAlignment = Alignment.Center) {
                Text("‹", fontSize = 22.sp, color = Bark, fontWeight = FontWeight.Bold) }
            if (gallery.size > 1) {
                Surface(color = Bark.copy(alpha = 0.6f), shape = RoundedCornerShape(50),
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    Text("${pagerState.currentPage + 1}/${gallery.size}",
                        color = Cream, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }

        Column(Modifier.padding(20.dp)) {
            Text("${listing.price.toLong()} ₸",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, color = Ochre)
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth()
                .clickable(enabled = listing.sellerId != null) { showSeller = true },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(Pasture),
                        contentAlignment = Alignment.Center) {
                        Text((sellerName ?: "?").firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                            color = Cream, fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sellerName ?: "Продавец",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold)
                        Text("Участник Otar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (listing.sellerId == myId) {
                        Surface(color = Color(0xFFD9E7DC), shape = RoundedCornerShape(50)) {
                            Text("Ваше", color = PastureDark,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    } else {
                        Text("›", style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            listing.region?.let {
                Text("📍 $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (listing.hasTag || listing.hasVaccine || listing.hasPassport) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (listing.hasTag) TrustBadge("Бирка ИСЖ")
                    if (listing.hasVaccine) TrustBadge("Привит")
                    if (listing.hasPassport) TrustBadge("Ветпаспорт")
                }
            }

            Spacer(Modifier.height(20.dp))
            Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Характеристики", style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    SpecRow("Вид", listing.displaySpecies()?.let { speciesLabel(it) } ?: "—")
                    listing.displayBreed()?.let { SpecRow("Порода", it) }
                    listing.displaySex()?.let {
                        SpecRow("Пол", if (it == "male") "самец" else "самка") }
                    listing.ageMonths?.let { SpecRow("Возраст", "$it мес.") }
                    listing.weightKg?.let { SpecRow("Вес", "${it.toLong()} кг") }
                    listing.headCount?.let { if (it > 1) SpecRow("Количество", "$it голов") }
                }
            }

            listing.description?.let {
                Spacer(Modifier.height(16.dp))
                Text("Описание", style = MaterialTheme.typography.titleSmall,
                    color = Bark, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodyLarge, color = Bark)
            }

            listing.contactPhone?.let { phone ->
                Spacer(Modifier.height(24.dp))
                Text("Связаться с продавцом",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))

                // написать в чате (только для чужого объявления)
                if (listing.sellerId != null && listing.sellerId != myId) {
                    Button(
                        onClick = {
                            scope.launch {
                                creating = true
                                try { openChat = findOrCreateChat(listing) }
                                catch (_: Exception) {}
                                creating = false
                            }
                        },
                        enabled = !creating,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Pasture, contentColor = Cream)
                    ) {
                        if (creating) CircularProgressIndicator(Modifier.size(20.dp),
                            color = Cream, strokeWidth = 2.dp)
                        else Text("💬 Написать продавцу")
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Pasture, contentColor = Cream)
                    ) { Text("📞 Позвонить") }
                    Button(
                        onClick = {
                            val clean = phone.filter { it.isDigit() }
                            context.startActivity(Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://wa.me/$clean")))
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF25D366), contentColor = Cream)
                    ) { Text("WhatsApp") }
                }
                Spacer(Modifier.height(8.dp))
                Text("📞 $phone",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
fun SpecRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
}

@Composable
fun SellDialog(animal: Animal, onDismiss: () -> Unit, onSold: () -> Unit) {
    val scope = rememberCoroutineScope()
    var price       by remember { mutableStateOf("") }
    var phone       by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var saving      by remember { mutableStateOf(false) }
    var err         by remember { mutableStateOf<String?>(null) }

    AlertDialog(onDismissRequest = onDismiss, shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surface, title = { Text("Выставить на продажу") },
        text = {
            Column {
                Text("${speciesLabel(animal.species)} · ${animal.name}",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() } },
                    label = { Text("Цена, ₸") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.medium)
                OutlinedTextField(value = phone, onValueChange = { phone = it },
                    label = { Text("Телефон для связи") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.medium)
                OutlinedTextField(value = description, onValueChange = { description = it },
                    label = { Text("Описание (необязательно)") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.medium)
                err?.let { Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val p = price.toDoubleOrNull()
                if (p == null || p <= 0) { err = "Впиши цену"; return@TextButton }
                scope.launch {
                    saving = true; err = null
                    try {
                        // проверяем — нет ли уже активного объявления на это животное
                        val existing = Supabase.client.from("market_listings")
                            .select {
                                filter {
                                    eq("animal_id", animal.id!!)
                                    eq("status", "active")
                                }
                            }
                            .decodeList<Listing>()
                        if (existing.isNotEmpty()) {
                            err = "Это животное уже продаётся"
                            saving = false
                            return@launch
                        }

                        // собираем значки доверия из ветпаспорта
                        val vetRecords = try {
                            Supabase.client.from("vet_records")
                                .select { filter { eq("animal_id", animal.id!!) } }
                                .decodeList<VetRecord>()
                        } catch (_: Exception) { emptyList() }

                        val hasTag = !animal.tagNumber.isNullOrBlank()
                        val hasVaccine = vetRecords.any { it.type == "vaccine" }
                        val hasPassport = vetRecords.any {
                            it.type == "checkup" || it.type == "diagnostic"
                        }

                        Supabase.client.from("market_listings").insert(
                            Listing(animalId = animal.id!!, price = p,
                                description = description.trim().ifBlank { null },
                                contactPhone = phone.trim().ifBlank { null },
                                species = animal.species,
                                breed = animal.breed,
                                photoUrl = animal.photoUrl,
                                title = animal.name,
                                hasTag = hasTag,
                                hasVaccine = hasVaccine,
                                hasPassport = hasPassport))
                        onSold()
                    } catch (e: Exception) { err = e.message }
                    saving = false
                }
            }) { Text(if (saving) "…" else "Выставить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}