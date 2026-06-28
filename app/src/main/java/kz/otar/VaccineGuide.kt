package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch
import java.util.Calendar

data class VaccineStep(
    val ageLabel: String,
    val offsetDays: Int,
    val title: String,
    val note: String
)

val CATTLE_VACCINE_PLAN = listOf(
    VaccineStep("14–30 дней", 20,  "Первичная вакцинация (IBR и др.)",
        "Респираторные инфекции телят. Тип вакцины — по решению ветеринара."),
    VaccineStep("3 месяца", 90,    "Сибирская язва",
        "Повтор через 6 месяцев, далее ежегодно."),
    VaccineStep("4 месяца", 120,   "Ящур (молодняк)",
        "Молодняк с 4 мес, далее по графику региона. Кровь на бруцеллёз."),
    VaccineStep("6 месяцев", 180,  "Исследование на туберкулёз и лейкоз",
        "Плановое диагностическое исследование."),
    VaccineStep("9 месяцев", 270,  "Сибирская язва — ревакцинация",
        "Повтор после первой прививки, далее ежегодно."),
    VaccineStep("12 месяцев", 365, "Ящур + сибирская язва (годовые)",
        "Взрослые: ящур 2 раза в год, сибирская язва 1 раз в год."),
)

fun dateFromBirth(birthDate: String, offsetDays: Int): String? = try {
    val p = birthDate.split("-")
    val cal = Calendar.getInstance()
    cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt())
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    "%04d-%02d-%02d".format(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
} catch (_: Exception) { null }

@Composable
fun VaccineGuideSection(animal: Animal, farmId: String?, snackbar: SnackbarHostState) {
    if (animal.species != "cow") return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📋 Календарь прививок",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface)
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Скрыть" else "Показать", color = Pasture)
            }
        }

        if (!expanded) return

        Card(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0))
        ) {
            Text(
                "⚠️ Ориентировочная памятка по нормам РК. Точные сроки и виды " +
                        "вакцин определяет ваш ветеринар по эпизоотической ситуации района.",
                style = MaterialTheme.typography.bodySmall,
                color = Bark,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (animal.birthDate.isNullOrBlank()) {
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text("Укажите дату рождения животного (через ✎ редактирование), " +
                        "чтобы рассчитать даты прививок.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp))
            }
            return
        }

        CATTLE_VACCINE_PLAN.forEach { step ->
            val date = dateFromBirth(animal.birthDate, step.offsetDays)
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(step.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold)
                    Text("${step.ageLabel}  ·  ${date ?: "—"}",
                        style = MaterialTheme.typography.bodySmall, color = Pasture)
                    Spacer(Modifier.height(4.dp))
                    Text(step.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)

                    if (date != null && farmId != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        Supabase.client.from("reminders").insert(
                                            Reminder(
                                                farmId = farmId,
                                                title = "${animal.name}: ${step.title}",
                                                remindDate = date
                                            )
                                        )
                                        dateToMillis9am(date)?.let { millis ->
                                            if (millis > System.currentTimeMillis()) {
                                                scheduleReminder(
                                                    context,
                                                    id = (animal.name + step.title).hashCode(),
                                                    title = "Otar · прививка",
                                                    text = "${animal.name}: ${step.title}",
                                                    atMillis = millis
                                                )
                                            }
                                        }
                                        snackbar.showSnackbar("Напоминание создано ✓")
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar("Ошибка: ${e.message}")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text("🔔 Создать напоминание", color = Pasture,
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}