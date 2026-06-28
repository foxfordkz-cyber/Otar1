package kz.otar

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import java.util.Calendar
import androidx.compose.ui.graphics.Color

// ─── РАСЧЁТ ВОЗРАСТА ────────────────────────────────────────────────────────
fun calcAge(birthDateStr: String?): String {
    if (birthDateStr.isNullOrBlank()) return ""
    return try {
        val parts = birthDateStr.split("-")
        val birthYear  = parts[0].toInt()
        val birthMonth = parts[1].toInt()
        val birthDay   = parts[2].toInt()
        val now = Calendar.getInstance()
        var years  = now.get(Calendar.YEAR)  - birthYear
        var months = now.get(Calendar.MONTH) + 1 - birthMonth
        if (months < 0) { years--; months += 12 }
        when {
            years > 0  -> "$years л. $months мес."
            months > 0 -> "$months мес."
            else       -> "< 1 мес."
        }
    } catch (_: Exception) { "" }
}

// ─── РАСЧЁТ ОТЁЛА ───────────────────────────────────────────────────────────
// стандартная стельность по видам (дни)
fun gestationDays(species: String) = when (species) {
    "cow"   -> 285
    "sheep" -> 150
    "goat"  -> 150
    "horse" -> 340
    else    -> 285
}

fun calcExpectedBirth(matingDateStr: String, species: String): String {
    return try {
        val parts = matingDateStr.split("-")
        val cal = Calendar.getInstance()
        cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        cal.add(Calendar.DAY_OF_YEAR, gestationDays(species))
        "%04d-%02d-%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    } catch (_: Exception) { "" }
}

fun daysUntil(dateStr: String): Int? {
    return try {
        val parts = dateStr.split("-")
        val target = Calendar.getInstance()
        target.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        val now = Calendar.getInstance()
        val diff = target.timeInMillis - now.timeInMillis
        (diff / (1000 * 60 * 60 * 24)).toInt()
    } catch (_: Exception) { null }
}

// ─── СЕКЦИЯ РАЗМНОЖЕНИЯ В КАРТОЧКЕ ──────────────────────────────────────────
@Composable
fun BreedingSection(animal: Animal, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    var records  by remember { mutableStateOf<List<BreedingRecord>>(emptyList()) }
    var loading  by remember { mutableStateOf(true) }
    var showForm by remember { mutableStateOf(false) }
    var matingDate by remember { mutableStateOf(today()) }
    var notes      by remember { mutableStateOf("") }
    var saving     by remember { mutableStateOf(false) }

    suspend fun reload() {
        records = Supabase.client.from("breeding_records")
            .select { filter { eq("animal_id", animal.id!!) }
                order("mating_date", Order.DESCENDING) }
            .decodeList<BreedingRecord>()
    }

    LaunchedEffect(animal.id) {
        try { reload() } catch (_: Exception) {}
        loading = false
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Размножение",
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = { showForm = !showForm }) {
                Text(if (showForm) "Закрыть" else "+ Запись", color = Pasture)
            }
        }

        // активная беременность (последняя без actual_birth)
        val active = records.firstOrNull { it.actualBirth == null }
        active?.let { r ->
            val days = r.expectedBirth?.let { daysUntil(it) }
            Card(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = Pasture.copy(alpha = 0.15f))
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("🤰 Беременна",
                        style = MaterialTheme.typography.titleSmall,
                        color = Pasture, fontWeight = FontWeight.Bold)
                    r.expectedBirth?.let {
                        Text(
                            if (days != null && days >= 0) "Ожидаемый отёл: $it (через $days дн.)"
                            else "Ожидаемый отёл: $it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    r.notes?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    Supabase.client.from("breeding_records").update(
                                        mapOf("actual_birth" to today())
                                    ) { filter { eq("id", r.id!!) } }
                                    reload()
                                    snackbar.showSnackbar("Отёл зафиксирован ✓")
                                } catch (e: Exception) {
                                    snackbar.showSnackbar("Ошибка: ${e.message}")
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.medium
                    ) { Text("Отмечить отёл сегодня") }
                }
            }
        }

        if (showForm) {
            Card(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = matingDate, onValueChange = { matingDate = it },
                        label = { Text("Дата случки (ГГГГ-ММ-ДД)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    val expected = calcExpectedBirth(matingDate, animal.species)
                    if (expected.isNotBlank()) {
                        Text("Ожидаемый отёл: $expected " +
                                "(через ${daysUntil(expected) ?: "?"} дн.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Pasture,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                    OutlinedTextField(
                        value = notes, onValueChange = { notes = it },
                        label = { Text("Заметки (необязательно)") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        shape = MaterialTheme.shapes.medium
                    )
                    Button(
                        enabled = !saving && matingDate.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                        onClick = {
                            scope.launch {
                                saving = true
                                try {
                                    Supabase.client.from("breeding_records").insert(
                                        BreedingRecord(
                                            animalId = animal.id!!,
                                            matingDate = matingDate.trim(),
                                            expectedBirth = calcExpectedBirth(
                                                matingDate.trim(), animal.species
                                            ).ifBlank { null },
                                            notes = notes.trim().ifBlank { null }
                                        )
                                    )
                                    matingDate = today(); notes = ""
                                    showForm = false
                                    reload()
                                    snackbar.showSnackbar("Случка записана ✓")
                                } catch (e: Exception) {
                                    snackbar.showSnackbar("Ошибка: ${e.message}")
                                }
                                saving = false
                            }
                        }
                    ) { Text("Сохранить", style = MaterialTheme.typography.labelLarge) }
                }
            }
        }

        if (!loading && records.isNotEmpty()) {
            records.forEach { r ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Случка: ${r.matingDate}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        r.actualBirth?.let {
                            Text("Отёл: $it ✓",
                                style = MaterialTheme.typography.bodySmall, color = Pasture)
                        }
                        r.notes?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    r.expectedBirth?.let {
                        Text("→ $it",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
        }
    }
}