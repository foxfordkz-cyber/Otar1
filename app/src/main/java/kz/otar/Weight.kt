package kz.otar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch

@Composable
fun WeightSection(animalId: String, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    var records     by remember { mutableStateOf<List<WeightRecord>>(emptyList()) }
    var loading     by remember { mutableStateOf(true) }
    var showForm    by remember { mutableStateOf(false) }
    var weightInput by remember { mutableStateOf("") }
    var noteInput   by remember { mutableStateOf("") }
    var saving      by remember { mutableStateOf(false) }

    suspend fun reload() {
        records = Supabase.client.from("weight_records")
            .select {
                filter { eq("animal_id", animalId) }
                order("recorded_at", Order.ASCENDING)
            }
            .decodeList<WeightRecord>()
    }

    LaunchedEffect(animalId) {
        try { reload() } catch (_: Exception) {}
        loading = false
    }

    Column(Modifier.fillMaxWidth()) {
        // ── заголовок ──
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Вес", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (records.isNotEmpty()) {
                    val last = records.last()
                    val prev = if (records.size > 1) records[records.size - 2] else null
                    val gain = prev?.let { last.weightKg - it.weightKg }
                    Text(
                        "${last.weightKg} кг" + (gain?.let {
                            val sign = if (it >= 0) "+" else ""
                            "  $sign${"%.1f".format(it)} от прошлого"
                        } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            gain == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            gain >= 0    -> Pasture
                            else         -> MaterialTheme.colorScheme.error
                        }
                    )
                }
            }
            TextButton(onClick = { showForm = !showForm }) {
                Text(if (showForm) "Закрыть" else "+ Запись", color = Pasture)
            }
        }

        // ── форма ──
        if (showForm) {
            Card(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Вес, кг") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedTextField(
                        value = noteInput, onValueChange = { noteInput = it },
                        label = { Text("Заметка (необязательно)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        shape = MaterialTheme.shapes.medium
                    )
                    Button(
                        enabled = !saving && weightInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                        onClick = {
                            val w = weightInput.toDoubleOrNull() ?: return@Button
                            scope.launch {
                                saving = true
                                try {
                                    Supabase.client.from("weight_records").insert(
                                        WeightRecord(
                                            animalId = animalId,
                                            weightKg = w,
                                            note = noteInput.trim().ifBlank { null },
                                            recordedAt = today()
                                        )
                                    )
                                    weightInput = ""; noteInput = ""
                                    showForm = false
                                    reload()
                                    snackbar.showSnackbar("Вес сохранён ✓")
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

        // ── график ──
        if (!loading && records.size >= 2) {
            Spacer(Modifier.height(12.dp))
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(1.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Динамика веса",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    WeightChart(records = records, lineColor = Pasture)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        WeightStat("Мин",
                            "${records.minOf { it.weightKg }.toLong()} кг")
                        WeightStat("Макс",
                            "${records.maxOf { it.weightKg }.toLong()} кг")
                        WeightStat("Средний",
                            "${"%.0f".format(records.sumOf { it.weightKg } / records.size)} кг")
                    }
                }
            }
        }

        // ── история (последние 5) ──
        if (!loading && records.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            records.reversed().take(5).forEach { r ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${r.weightKg} кг",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        r.note?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(r.recordedAt,
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }
        }
    }
}

// ── CANVAS-ГРАФИК ────────────────────────────────────────────────────────────
@Composable
fun WeightChart(records: List<WeightRecord>, lineColor: Color) {
    val gradientTop = lineColor.copy(alpha = 0.25f)
    val gradientBot = lineColor.copy(alpha = 0.0f)
    val dotColor    = lineColor
    val gridColor   = Color(0xFFE0D8CC)

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        if (records.size < 2) return@Canvas

        val values = records.map { it.weightKg.toFloat() }
        val minV = values.min()
        val maxV = values.max()
        val range = (maxV - minV).coerceAtLeast(1f)

        val w = size.width
        val h = size.height
        val padLeft = 8f; val padRight = 8f
        val padTop = 8f;  val padBot = 8f
        val chartW = w - padLeft - padRight
        val chartH = h - padTop - padBot

        fun xOf(i: Int) = padLeft + i * chartW / (values.size - 1)
        fun yOf(v: Float) = padTop + chartH - (v - minV) / range * chartH

        // горизонтальные линии сетки
        val steps = 4
        for (i in 0..steps) {
            val y = padTop + chartH * i / steps
            drawLine(gridColor, Offset(padLeft, y), Offset(w - padRight, y),
                strokeWidth = 0.8f)
        }

        // заливка под линией
        val fillPath = Path().apply {
            moveTo(xOf(0), yOf(values[0]))
            values.forEachIndexed { i, v -> if (i > 0) lineTo(xOf(i), yOf(v)) }
            lineTo(xOf(values.size - 1), h - padBot)
            lineTo(xOf(0), h - padBot)
            close()
        }
        drawPath(fillPath,
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(gradientTop, gradientBot),
                startY = padTop, endY = h - padBot
            )
        )

        // линия
        val linePath = Path().apply {
            moveTo(xOf(0), yOf(values[0]))
            values.forEachIndexed { i, v -> if (i > 0) lineTo(xOf(i), yOf(v)) }
        }
        drawPath(linePath, color = lineColor,
            style = Stroke(width = 3f, cap = StrokeCap.Round))

        // точки
        values.forEachIndexed { i, v ->
            drawCircle(Color.White, radius = 5f, center = Offset(xOf(i), yOf(v)))
            drawCircle(dotColor, radius = 3.5f, center = Offset(xOf(i), yOf(v)))
        }
    }
}

@Composable
fun WeightStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}