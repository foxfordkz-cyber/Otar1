package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import java.util.Calendar
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Sick
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.foundation.clickable

data class HealthStatus(val key: String, val label: String, val color: Color)
data class VetType(val key: String, val label: String, val emoji: String)

val VET_TYPES = listOf(
    VetType("vaccine",   "Вакцинация",  "💉"),
    VetType("diagnostic","Диагностика", "🔬"),
    VetType("illness",   "Болезнь",     "🤒"),
    VetType("medicine",  "Лечение",     "💊"),
    VetType("checkup",   "Осмотр",      "🩺"),
)
fun vetTypeOf(key: String) = VET_TYPES.find { it.key == key } ?: VET_TYPES[0]

fun vetIcon(key: String): androidx.compose.ui.graphics.vector.ImageVector = when (key) {
    "vaccine"    -> Icons.Outlined.Vaccines
    "diagnostic" -> Icons.Outlined.Science
    "illness"    -> Icons.Outlined.Sick
    "medicine"   -> Icons.Outlined.Medication
    "checkup"    -> Icons.Outlined.MonitorHeart
    else         -> Icons.Outlined.Vaccines
}

fun vetColor(key: String): Color = when (key) {
    "vaccine"    -> Color(0xFF2E7D32)
    "diagnostic" -> Color(0xFF1565C0)
    "illness"    -> Color(0xFFC62828)
    "medicine"   -> Color(0xFFF9A825)
    "checkup"    -> Color(0xFF6A1B9A)
    else         -> Pasture
}

val HEALTH_STATUSES = listOf(
    HealthStatus("healthy",    "Здоров",     Color(0xFF2E7D32)),
    HealthStatus("sick",       "Болеет",     Color(0xFFC62828)),
    HealthStatus("treating",   "На лечении", Color(0xFFF9A825)),
    HealthStatus("quarantine", "Карантин",   Color(0xFF6A1B9A)),
)
fun statusOf(key: String) = HEALTH_STATUSES.find { it.key == key } ?: HEALTH_STATUSES[0]

val SPECIES_FILTERS = listOf(
    "all" to "Все", "cow" to "🐄", "sheep" to "🐑", "horse" to "🐎", "goat" to "🐐"
)

// ─── СПИСОК ЖИВОТНЫХ ──────────────────────────────────────────────────────────
@Composable
fun ListScreen(onOpenAnimal: (Animal) -> Unit) {
    RequestNotificationPermission()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var farm          by remember { mutableStateOf<Farm?>(null) }
    var allAnimals    by remember { mutableStateOf<List<Animal>>(AnimalCache.load(context)) }
    var loading       by remember { mutableStateOf(AnimalCache.load(context).isEmpty()) }
    var showForm      by remember { mutableStateOf(false) }
    var error         by remember { mutableStateOf<String?>(null) }
    var query         by remember { mutableStateOf("") }
    var speciesFilter by remember { mutableStateOf("all") }
    var statusFilter  by remember { mutableStateOf("all") }
    var showReminders by remember { mutableStateOf(false) }

    val filtered = allAnimals.filter { a ->
        (speciesFilter == "all" || a.species == speciesFilter) &&
                (statusFilter  == "all" || a.healthStatus == statusFilter) &&
                (query.isBlank() || a.name.contains(query, ignoreCase = true) ||
                        a.breed?.contains(query, ignoreCase = true) == true)
    }

    suspend fun reload(farmId: String) {
        val fresh = Supabase.client.from("animals")
            .select { filter { eq("farm_id", farmId) } }
            .decodeList<Animal>()
        allAnimals = fresh
        AnimalCache.save(context, fresh)
    }

    LaunchedEffect(Unit) {
        try {
            val myId = Supabase.client.auth.currentUserOrNull()?.id
            val farms = Supabase.client.from("farms").select().decodeList<Farm>()
            val myFarm = farms.firstOrNull { it.ownerId != null && it.ownerId != myId }
                ?: farms.firstOrNull()
                ?: Supabase.client.from("farms")
                    .insert(mapOf("name" to "Моё хозяйство")) { select() }
                    .decodeSingle<Farm>()
            farm = myFarm
            reload(myFarm.id)
        } catch (e: Exception) {
            // нет сети — остаёмся на кэше, не показываем ошибку если данные есть
            if (allAnimals.isEmpty()) error = "Нет подключения. Проверьте интернет."
        }
        loading = false
    }

    if (showReminders) {
        RemindersScreen(onBack = { showReminders = false })
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (farm != null) {
                FloatingActionButton(
                    onClick = { showForm = !showForm },
                    containerColor = Ochre, contentColor = Cream, shape = CircleShape
                ) { Icon(Icons.Default.Add, "Добавить") }
            }
        }
    ) { padding ->
        if (loading) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = Pasture)
            }
            return@Scaffold
        }

        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush())
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(farm?.name ?: "Otar",
                            style = MaterialTheme.typography.headlineSmall, color = Cream)
                        Text(
                            "${allAnimals.size} голов · " +
                                    "${allAnimals.count { it.healthStatus != "healthy" }} требуют внимания",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cream.copy(alpha = 0.8f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { showReminders = true }) {
                            Text("🔔", fontSize = 20.sp)
                        }
                        TextButton(onClick = {
                            scope.launch { Supabase.client.auth.signOut() }
                        }) {
                            Text("Выйти", color = Cream.copy(alpha = 0.8f))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Поиск по кличке или породе…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant) },
                leadingIcon = { Icon(Icons.Default.Search, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Pasture,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                )
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SPECIES_FILTERS) { (key, label) ->
                    FilterChip(
                        selected = speciesFilter == key,
                        onClick = { speciesFilter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream
                        )
                    )
                }
                item { Spacer(Modifier.width(4.dp)) }
                items(HEALTH_STATUSES) { st ->
                    FilterChip(
                        selected = statusFilter == st.key,
                        onClick = { statusFilter = if (statusFilter == st.key) "all" else st.key },
                        label = { Text(st.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = st.color, selectedLabelColor = Cream
                        )
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp))
            }

            if (showForm && farm != null) {
                AddAnimalSheet(
                    farmId = farm!!.id,
                    onDismiss = { showForm = false },
                    onAdded = {
                        showForm = false
                        scope.launch {
                            reload(farm!!.id)
                            snackbar.showSnackbar("Животное добавлено ✓")
                        }
                    }
                )
            }

            when {
                allAnimals.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("🐄", fontSize = 64.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Стадо пока пустое",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Нажми + чтобы добавить первое животное",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                filtered.isEmpty() -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("🔍", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Ничего не найдено",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Попробуй другой фильтр или кличку",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id ?: it.name }) { a ->
                        AnimalCard(a, onClick = { onOpenAnimal(a) })
                    }
                }
            }
        }
    }
}

// ─── КАРТОЧКА В СПИСКЕ ─────────────────────────────────────────────────────────
@Composable
fun AnimalCard(a: Animal, onClick: () -> Unit) {
    val st = statusOf(a.healthStatus)
    Card(
        Modifier.fillMaxWidth().clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (a.photoUrl != null) {
                    AsyncImage(
                        model = a.photoUrl, contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Text(speciesEmoji(a.species), fontSize = 28.sp)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.name, style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(
                        speciesLabel(a.species).substringAfter(" "),
                        if (a.sex == "male") "самец" else "самка",
                        a.breed
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(st)
        }
    }
}

@Composable
fun StatusBadge(st: HealthStatus) {
    Surface(color = st.color.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
        Text(st.label, color = st.color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

// ─── КАРТОЧКА ЖИВОТНОГО (грузит по id) ────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimalScreen(animalId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val context = LocalContext.current
    val cached = remember { AnimalCache.load(context).firstOrNull { it.id == animalId } }
    var animal     by remember { mutableStateOf<Animal?>(cached) }
    var loading    by remember { mutableStateOf(cached == null) }
    var current    by remember { mutableStateOf(cached?.healthStatus ?: "") }
    var saving     by remember { mutableStateOf(false) }
    var err        by remember { mutableStateOf<String?>(null) }
    var showSell   by remember { mutableStateOf(false) }
    var showEdit   by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var deleting   by remember { mutableStateOf(false) }

    LaunchedEffect(animalId) {
        try {
            val list = Supabase.client.from("animals")
                .select { filter { eq("id", animalId) } }
                .decodeList<Animal>()
            val fresh = list.firstOrNull()
            if (fresh != null) {
                animal = fresh
                current = fresh.healthStatus
            }
        } catch (_: Exception) {
            // нет сети — остаёмся на кэшированном животном
        }
        loading = false
    }

    if (loading) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.Center) {
            CircularProgressIndicator(color = Pasture)
        }
        return
    }
    val a = animal
    if (a == null) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Животное не найдено", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = Pasture, contentColor = Cream)) {
                    Text("Назад")
                }
            }
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
        ) {
            Box(Modifier.fillMaxWidth().height(260.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant)) {
                if (a.photoUrl != null) {
                    AsyncImage(model = a.photoUrl, contentDescription = null,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text(speciesEmoji(a.species), fontSize = 80.sp)
                    }
                }
                Box(
                    Modifier.padding(16.dp).size(40.dp).clip(CircleShape)
                        .background(Cream.copy(alpha = 0.85f)).clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) { Text("‹", fontSize = 22.sp, color = Bark, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(16.dp)
                        .size(40.dp).clip(CircleShape)
                        .background(Cream.copy(alpha = 0.85f))
                        .clickable { showEdit = true },
                    contentAlignment = Alignment.Center
                ) { Text("✎", fontSize = 18.sp, color = Bark) }
            }

            Column(Modifier.padding(20.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name,
                            style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            listOfNotNull(
                                speciesLabel(a.species).substringAfter(" "),
                                if (a.sex == "male") "самец" else "самка",
                                a.breed
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusBadge(statusOf(current))
                }

                a.birthDate?.let { bd ->
                    val age = calcAge(bd)
                    if (age.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("🎂 Возраст",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(age, style = MaterialTheme.typography.bodyMedium,
                                    color = Bark, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                AnimalPhoto(a)

                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))
                WeightSection(animalId = a.id!!, snackbar = snackbar)

                if (a.sex == "female") {
                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(16.dp))
                    BreedingSection(animal = a, snackbar = snackbar)
                }

                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))

                Text("Статус здоровья",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(10.dp))
                HEALTH_STATUSES.forEach { st ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(
                                if (current == st.key) st.color.copy(alpha = 0.10f)
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { current = st.key }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = current == st.key, onClick = { current = st.key },
                            colors = RadioButtonDefaults.colors(selectedColor = st.color))
                        Spacer(Modifier.width(8.dp))
                        Text(st.label,
                            color = if (current == st.key) st.color else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (current == st.key) FontWeight.SemiBold
                            else FontWeight.Normal)
                    }
                }

                err?.let { Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall) }

                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = !saving && current != a.healthStatus,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = MaterialTheme.shapes.medium,
                    onClick = {
                        scope.launch {
                            saving = true; err = null
                            try {
                                Supabase.client.from("animals").update(
                                    mapOf("health_status" to current)
                                ) { filter { eq("id", a.id!!) } }
                                snackbar.showSnackbar("Статус обновлён ✓")
                                onBack()
                            } catch (e: Exception) { err = e.message }
                            saving = false
                        }
                    }
                ) {
                    if (saving) CircularProgressIndicator(Modifier.size(20.dp),
                        color = Cream, strokeWidth = 2.dp)
                    else Text("Сохранить статус", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showSell = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = MaterialTheme.shapes.medium
                ) { Text("🛒 Выставить на продажу") }

                if (showSell) {
                    SellDialog(animal = a,
                        onDismiss = { showSell = false },
                        onSold = {
                            showSell = false
                            scope.launch { snackbar.showSnackbar("Объявление опубликовано ✓") }
                        })
                }

                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))
                VaccineGuideSection(animal = a, farmId = a.farmId, snackbar = snackbar)
                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))
                VetPassport(animal = a)

                Spacer(Modifier.height(24.dp))
                OutlinedButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error)
                ) { Text("🗑 Удалить животное") }

                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showEdit) {
        EditAnimalDialog(
            animal = a,
            onDismiss = { showEdit = false },
            onSaved = {
                showEdit = false
                scope.launch { snackbar.showSnackbar("Изменения сохранены ✓") }
            }
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            title = { Text("Удалить животное?") },
            text = {
                Text("«${a.name}» и все его записи (вес, ветпаспорт) " +
                        "будут удалены навсегда.")
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting,
                    onClick = {
                        scope.launch {
                            deleting = true
                            try {
                                Supabase.client.from("animals").delete {
                                    filter { eq("id", a.id!!) }
                                }
                                onBack()
                            } catch (e: Exception) {
                                snackbar.showSnackbar("Ошибка: ${e.message}")
                                deleting = false
                            }
                        }
                    }
                ) {
                    Text(if (deleting) "Удаляю…" else "Удалить",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Отмена") }
            }
        )
    }
}

// ─── ДИАЛОГ РЕДАКТИРОВАНИЯ ЖИВОТНОГО ──────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAnimalDialog(animal: Animal, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name   by remember { mutableStateOf(animal.name) }
    var breed  by remember { mutableStateOf(animal.breed ?: "") }
    var sex    by remember { mutableStateOf(animal.sex) }
    var birth  by remember { mutableStateOf(animal.birthDate ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var err    by remember { mutableStateOf<String?>(null) }
    var tag    by remember { mutableStateOf(animal.tagNumber ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        title = { Text("Редактировать") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("Кличка / номер") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = tag, onValueChange = { tag = it },
                    label = { Text("Номер бирки (ИСЖ)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
                Spacer(Modifier.height(8.dp))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = breed, onValueChange = { breed = it },
                    label = { Text("Порода") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = birth,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Дата рождения") },
                    placeholder = { Text("Выберите дату") },
                    trailingIcon = {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                    },
                    singleLine = true,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                        .clickable { showDatePicker = true },
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = MaterialTheme.shapes.medium
                )
                Spacer(Modifier.height(8.dp))
                Text("Пол", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = sex == "female", onClick = { sex = "female" },
                        label = { Text("Самка") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream))
                    FilterChip(selected = sex == "male", onClick = { sex = "male" },
                        label = { Text("Самец") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Pasture, selectedLabelColor = Cream))
                }
                err?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && name.isNotBlank(),
                onClick = {
                    scope.launch {
                        saving = true; err = null
                        try {
                            Supabase.client.from("animals").update({
                                set("name", name.trim())
                                set("breed", breed.trim().ifBlank { null })
                                set("sex", sex)
                                set("birth_date", birth.trim().ifBlank { null })
                                set("tag_number", tag.trim().ifBlank { null })
                            }) { filter { eq("id", animal.id!!) } }
                            onSaved()
                        } catch (e: Exception) { err = e.message }
                        saving = false
                    }
                }
            ) { Text(if (saving) "…" else "Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        birth = millisToDate(it)
                    }
                    showDatePicker = false
                }) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
// ─── ВЕТПАСПОРТ ───────────────────────────────────────────────────────────────
@Composable
fun VetPassport(animal: Animal) {
    val animalId = animal.id ?: ""
    val scope = rememberCoroutineScope()
    var records  by remember { mutableStateOf<List<VetRecord>>(emptyList()) }
    var showForm by remember { mutableStateOf(false) }
    var loading  by remember { mutableStateOf(true) }
    var err      by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        records = Supabase.client.from("vet_records")
            .select {
                filter { eq("animal_id", animalId) }
                order("record_date", Order.DESCENDING)
            }
            .decodeList<VetRecord>()
    }

    LaunchedEffect(animalId) {
        try { reload() } catch (_: Exception) {
            // нет сети — просто показываем пустой список, без красных букв
        }
        loading = false
    }

    Column(Modifier.fillMaxWidth()) {
        // заголовок
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Ветпаспорт", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            TextButton(onClick = { showForm = !showForm }) {
                Text(if (showForm) "Закрыть" else "+ Запись", color = Pasture)
            }
        }
        // чеклист готовности к продаже
        if (!loading) {
            val hasTag        = !animal.tagNumber.isNullOrBlank()
            val hasVaccine    = records.any { it.type == "vaccine" }
            val hasDiagnostic = records.any { it.type == "diagnostic" }
            val hasCheckup    = records.any { it.type == "checkup" }
            val ready = hasTag && hasVaccine && hasDiagnostic && hasCheckup
            val doneCount = listOf(hasTag, hasVaccine, hasDiagnostic, hasCheckup).count { it }

            Card(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = if (ready) Color(0xFFE3F2E8)
                    else MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (ready) Icons.Outlined.CheckCircle
                            else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (ready) Color(0xFF2E7D32) else Ochre,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (ready) "Готов к продаже" else "Подготовка к продаже",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (ready) Color(0xFF2E7D32)
                                else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text("$doneCount из 4 пунктов готово",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ReadinessRow("Номер бирки (ИСЖ)", hasTag)
                    ReadinessRow("Вакцинация", hasVaccine)
                    ReadinessRow("Диагностика (бруцеллёз, туберкулёз)", hasDiagnostic)
                    ReadinessRow("Ветеринарный осмотр", hasCheckup)
                    if (!ready) {
                        Spacer(Modifier.height(6.dp))
                        Text("Добавьте недостающие записи через «+ Запись». " +
                                "Финальную проверку проводит ветеринар.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // номер бирки (ИСЖ)
        Card(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Badge, contentDescription = null,
                    tint = Pasture, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Номер бирки (ИСЖ)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(animal.tagNumber?.ifBlank { null } ?: "не указан",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (animal.tagNumber.isNullOrBlank())
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (showForm) {
            AddVetForm(animalId = animalId, onAdded = {
                showForm = false
                scope.launch { reload() }
            })
        }



        when {
            loading -> CircularProgressIndicator(Modifier.padding(8.dp), color = Pasture)
            records.isEmpty() -> Column(
                Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.Vaccines, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(8.dp))
                Text("Записей пока нет",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Добавьте вакцинацию, осмотр или исследование",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> Column {
                records.forEach { r ->
                    val t = vetTypeOf(r.type)
                    val col = vetColor(r.type)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        // иконка в кружке
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(col.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(vetIcon(r.type), contentDescription = null,
                                tint = col, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold)
                            }
                            Text("${t.label} · ${r.recordDate}",
                                style = MaterialTheme.typography.bodySmall, color = col)
                            r.medicineName?.let {
                                Text("Препарат: $it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            r.description?.let {
                                Spacer(Modifier.height(2.dp))
                                Text(it, style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.3f))
                }
            }
        }
    }
}
@Composable
fun ReadinessRow(label: String, done: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (done) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = if (done) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddVetForm(animalId: String, onAdded: () -> Unit)  {
    val scope = rememberCoroutineScope()
    var type        by remember { mutableStateOf("vaccine") }
    var title       by remember { mutableStateOf("") }
    var medicine    by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var date        by remember { mutableStateOf(today()) }
    var saving      by remember { mutableStateOf(false) }
    var err         by remember { mutableStateOf<String?>(null) }

    Card(Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = Cream),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("Тип:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(VET_TYPES) { vt ->
                    FilterChip(
                        selected = type == vt.key,
                        onClick = { type = vt.key },
                        label = { Text(vt.label, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(vetIcon(vt.key), contentDescription = null,
                                modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = vetColor(vt.key),
                            selectedLabelColor = Cream,
                            selectedLeadingIconColor = Cream
                        )
                    )
                }
            }
            OutlinedTextField(value = title, onValueChange = { title = it },
                label = { Text("Название") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.medium)
            OutlinedTextField(value = date, onValueChange = { date = it },
                label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.medium)
            if (type == "medicine" || type == "illness" || type == "diagnostic")  {
                OutlinedTextField(value = medicine, onValueChange = { medicine = it },
                    label = { Text("Препарат") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.medium)
            }
            OutlinedTextField(value = description, onValueChange = { description = it },
                label = { Text("Подробности (необязательно)") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.medium)
            err?.let { Text(it, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall) }
            Button(
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(48.dp),
                shape = MaterialTheme.shapes.medium,
                onClick = {
                    if (title.isBlank()) { err = "Впиши название"; return@Button }
                    scope.launch {
                        saving = true; err = null
                        try {
                            Supabase.client.from("vet_records").insert(
                                VetRecord(animalId = animalId, type = type,
                                    title = title.trim(),
                                    description = description.trim().ifBlank { null },
                                    medicineName = medicine.trim().ifBlank { null },
                                    recordDate = date.trim())
                            )
                            onAdded()
                        } catch (e: Exception) { err = e.message }
                        saving = false
                    }
                }
            ) { Text("Сохранить запись", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

fun today(): String {
    val now = Calendar.getInstance()
    return "%04d-%02d-%02d".format(
        now.get(Calendar.YEAR),
        now.get(Calendar.MONTH) + 1,
        now.get(Calendar.DAY_OF_MONTH)
    )
}

fun speciesEmoji(species: String): String = when (species) {
    "cow" -> "🐄"; "sheep" -> "🐑"; "horse" -> "🐎"; "goat" -> "🐐"; else -> "🐾"
}