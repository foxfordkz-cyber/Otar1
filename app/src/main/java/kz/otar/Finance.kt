package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable

data class FinCategory(val key: String, val label: String, val emoji: String, val income: Boolean)

val FIN_CATEGORIES = listOf(
    // доходы
    FinCategory("sale",      "Продажа скота", "💰", true),
    FinCategory("milk",      "Молоко",        "🥛", true),
    FinCategory("wool",      "Шерсть/шкуры",  "🧶", true),
    FinCategory("subsidy",   "Субсидия",      "🏛️", true),
    FinCategory("other_in",  "Прочий доход",  "➕", true),
    // расходы
    FinCategory("feed",      "Корма/сено",    "🌾", false),
    FinCategory("vet",       "Ветеринария",   "💉", false),
    FinCategory("purchase",  "Покупка скота", "🐄", false),
    FinCategory("rent",      "Аренда",        "🏞️", false),
    FinCategory("transport", "Транспорт",     "🚚", false),
    FinCategory("salary",    "Зарплата",      "👷", false),
    FinCategory("other_out", "Прочий расход", "➖", false),
)
fun finCatOf(key: String) = FIN_CATEGORIES.find { it.key == key }

@Composable
fun FinanceScreen() {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var farm    by remember { mutableStateOf<Farm?>(null) }
    var records by remember { mutableStateOf<List<FinanceRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showForm by remember { mutableStateOf(false) }
    var formCategory by remember { mutableStateOf("sale") }
    var reloadKey by remember { mutableStateOf(0) }

    suspend fun loadFor(farmId: String) {
        records = Supabase.client.from("finance_records")
            .select {
                filter { eq("farm_id", farmId) }
                order("record_date", Order.DESCENDING)
            }
            .decodeList<FinanceRecord>()
    }

    LaunchedEffect(reloadKey) {
        loading = true
        try {
            val myId = Supabase.client.auth.currentUserOrNull()?.id
            val farms = Supabase.client.from("farms").select().decodeList<Farm>()
            val f = farms.firstOrNull { it.ownerId != null && it.ownerId != myId }
                ?: farms.firstOrNull()
            farm = f
            if (f != null) loadFor(f.id)
        } catch (_: Exception) {}
        loading = false
    }

    val income  = records.filter { it.type == "income" }.sumOf { it.amount }
    val expense = records.filter { it.type == "expense" }.sumOf { it.amount }
    val balance = income - expense

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (farm != null) {
                FloatingActionButton(
                    onClick = { formCategory = "sale"; showForm = true },
                    containerColor = Ochre, contentColor = Cream
                ) { Text("+", fontSize = 26.sp) }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // шапка с балансом
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush())
                    .padding(20.dp)
            ) {
                Column {
                    Text("Финансы", style = MaterialTheme.typography.headlineSmall, color = Cream)
                    Spacer(Modifier.height(12.dp))
                    Text("Баланс", style = MaterialTheme.typography.bodyMedium,
                        color = Cream.copy(alpha = 0.8f))
                    Text("${balance.toLong()} ₸",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Cream, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("↑ ${income.toLong()} ₸",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB8E6C0))
                        Text("↓ ${expense.toLong()} ₸",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFF5C0BC))
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickFinButton("🌾 Корма") {
                            formCategory = "feed"; showForm = true
                        }
                        QuickFinButton("💉 Ветеринар") {
                            formCategory = "vet"; showForm = true
                        }
                        QuickFinButton("💰 Продажа") {
                            formCategory = "sale"; showForm = true
                        }
                    }
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = Pasture) }
                return@Column
            }

            if (records.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("💰", fontSize = 64.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Пока нет операций",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Нажми + чтобы записать доход или расход",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // разбивка по категориям
                    item {
                        val byCat = records
                            .groupBy { it.category }
                            .map { (cat, recs) ->
                                Triple(cat, recs.sumOf { it.amount },
                                    recs.firstOrNull()?.type == "income")
                            }
                            .sortedByDescending { it.second }

                        Card(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text("На что уходят деньги",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(10.dp))
                                byCat.forEach { (catKey, sum, isIncome) ->
                                    val cat = finCatOf(catKey)
                                    val maxSum = byCat.maxOfOrNull { it.second } ?: 1.0
                                    val fraction = (sum / maxSum).toFloat()
                                    Column(Modifier.padding(vertical = 5.dp)) {
                                        Row(Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Text("${cat?.emoji ?: "💵"} ${cat?.label ?: catKey}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface)
                                            Text("${sum.toLong()} ₸",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isIncome) Pasture
                                                else Color(0xFFC62828))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier.fillMaxWidth().height(6.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = if (isIncome) Pasture else Color(0xFFC62828),
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Text("Все операции",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(vertical = 4.dp))
                    }

                    items(records) { r ->
                        val cat = finCatOf(r.category)
                        val isIncome = r.type == "income"
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Row(
                                Modifier.padding(14.dp).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat?.emoji ?: "💵", fontSize = 24.sp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(cat?.label ?: r.category,
                                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(r.note?.takeIf { it.isNotBlank() } ?: r.recordDate,
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    (if (isIncome) "+" else "−") + "${r.amount.toLong()} ₸",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIncome) Pasture else Color(0xFFC62828)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showForm && farm != null) {
            AddFinanceDialog(
                farmId = farm!!.id,
                startCategory = formCategory,
                onDismiss = { showForm = false },
                onAdded = {
                    showForm = false
                    reloadKey++
                    scope.launch { snackbar.showSnackbar("Операция записана ✓") }
                }
            )
        }
    }
}

@Composable
fun AddFinanceDialog(
    farmId: String,
    startCategory: String = "sale",
    onDismiss: () -> Unit,
    onAdded: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(startCategory) }
    var amount   by remember { mutableStateOf("") }
    var note     by remember { mutableStateOf("") }
    var saving   by remember { mutableStateOf(false) }
    var err      by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        title = { Text("Новая операция") },
        text = {
            Column {
                Text("Доход", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FIN_CATEGORIES.filter { it.income }) { c ->
                        FilterChip(selected = category == c.key,
                            onClick = { category = c.key },
                            label = { Text("${c.emoji} ${c.label}", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture, selectedLabelColor = Cream))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Расход", style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FIN_CATEGORIES.filter { !it.income }) { c ->
                        FilterChip(selected = category == c.key,
                            onClick = { category = c.key },
                            label = { Text("${c.emoji} ${c.label}", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Ochre, selectedLabelColor = Cream))
                    }
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("Сумма, ₸") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Заметка (необязательно)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.medium
                )
                err?.let { Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val a = amount.toDoubleOrNull()
                    if (a == null || a <= 0) { err = "Впиши сумму"; return@TextButton }
                    val cat = finCatOf(category) ?: return@TextButton
                    scope.launch {
                        saving = true; err = null
                        try {
                            Supabase.client.from("finance_records").insert(
                                FinanceRecord(
                                    farmId = farmId,
                                    type = if (cat.income) "income" else "expense",
                                    category = category,
                                    amount = a,
                                    note = note.trim().ifBlank { null },
                                    recordDate = today()
                                )
                            )
                            onAdded()
                        } catch (e: Exception) { err = e.message }
                        saving = false
                    }
                }
            ) { Text(if (saving) "…" else "Записать") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
fun QuickFinButton(label: String, onClick: () -> Unit) {
    Surface(
        color = Cream.copy(alpha = 0.2f),
        shape = RoundedCornerShape(50),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(label,
            style = MaterialTheme.typography.labelMedium,
            color = Cream,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}