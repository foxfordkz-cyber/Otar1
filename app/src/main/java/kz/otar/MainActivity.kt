package kz.otar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.foundation.clickable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        ThemeState.load(this)
        setContent {
            OtarTheme(darkTheme = ThemeState.isDark.value) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) { OtarApp() }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = android.app.NotificationChannel(
            "otar_reminders",
            "Напоминания",
            android.app.NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Напоминания о вакцинах, лечении, отёле" }
        getSystemService(android.app.NotificationManager::class.java)
            .createNotificationChannel(channel)
    }
}

@Composable
fun OtarApp() {
    val status by Supabase.client.auth.sessionStatus.collectAsState()
    when (status) {
        is SessionStatus.Authenticated    -> MainScaffold()
        is SessionStatus.NotAuthenticated -> SignInScreen()
        else -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
    }
}

// ─── ЭКРАН ВХОДА ────────────────────────────────────────────────────────────
@Composable
fun SignInScreen() {
    val scope = rememberCoroutineScope()
    var email    by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading  by remember { mutableStateOf(false) }
    var error    by remember { mutableStateOf<String?>(null) }
    var isLogin  by remember { mutableStateOf(true) }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Pasture, Sand)))
    ) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(72.dp))
            Box(
                Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)).background(Cream),
                contentAlignment = Alignment.Center
            ) { Text("🐄", fontSize = 50.sp) }
            Spacer(Modifier.height(16.dp))
            Text("Otar", style = MaterialTheme.typography.headlineMedium,
                color = Cream, fontWeight = FontWeight.Bold)
            Text("Цифровой дневник хозяйства",
                style = MaterialTheme.typography.bodyMedium,
                color = Cream.copy(alpha = 0.85f), textAlign = TextAlign.Center)
            Spacer(Modifier.height(36.dp))
            Card(
                Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Cream),
                elevation = CardDefaults.cardElevation(8.dp)
            ) {
                Column(Modifier.padding(24.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        listOf(true to "Войти", false to "Регистрация").forEach { (tab, label) ->
                            Box(
                                Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                                    .background(
                                        if (isLogin == tab) Pasture
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable(
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }
                                    ) { isLogin = tab }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelLarge,
                                    color = if (isLogin == tab) Cream
                                    else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it },
                        label = { Text("Email") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value = password, onValueChange = { password = it },
                        label = { Text("Пароль") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
                    error?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                loading = true; error = null
                                try {
                                    if (isLogin)
                                        Supabase.client.auth.signInWith(Email) {
                                            this.email = email; this.password = password
                                        }
                                    else
                                        Supabase.client.auth.signUpWith(Email) {
                                            this.email = email; this.password = password
                                        }
                                } catch (e: Exception) { error = e.message }
                                loading = false
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (loading) CircularProgressIndicator(Modifier.size(20.dp),
                            color = Cream, strokeWidth = 2.dp)
                        else Text(if (isLogin) "Войти" else "Создать аккаунт",
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Ваши данные надёжно защищены",
                style = MaterialTheme.typography.bodySmall,
                color = Cream.copy(alpha = 0.7f))
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ─── ФОРМА ДОБАВЛЕНИЯ ЖИВОТНОГО (Bottom Sheet) ──────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAnimalSheet(farmId: String, onDismiss: () -> Unit, onAdded: () -> Unit) {
    val scope = rememberCoroutineScope()
    var species   by remember { mutableStateOf("cow") }
    var name      by remember { mutableStateOf("") }
    var sex       by remember { mutableStateOf("female") }
    var breed     by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var birthDate by remember { mutableStateOf("") }
    var saving    by remember { mutableStateOf(false) }
    var err       by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text("Новое животное",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            Text("Вид", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("cow" to "🐄", "sheep" to "🐑", "horse" to "🐎", "goat" to "🐐")
                    .forEach { (key, emoji) ->
                        FilterChip(
                            selected = species == key,
                            onClick = { species = key },
                            label = { Text(emoji, fontSize = 18.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture,
                                selectedLabelColor = Cream
                            )
                        )
                    }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Кличка / номер бирки") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium
            )

            Spacer(Modifier.height(10.dp))
            Text("Пол", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sex == "female", onClick = { sex = "female" },
                    label = { Text("Самка") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Pasture, selectedLabelColor = Cream
                    )
                )
                FilterChip(
                    selected = sex == "male", onClick = { sex = "male" },
                    label = { Text("Самец") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Pasture, selectedLabelColor = Cream
                    )
                )
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = breed, onValueChange = { breed = it },
                label = { Text("Порода (необязательно)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = birthDate,
                onValueChange = {},
                readOnly = true,
                label = { Text("Дата рождения") },
                placeholder = { Text("Выберите дату") },
                trailingIcon = {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = null)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
                    .clickable { showDatePicker = true },
                enabled = false,
                colors = OutlinedTextFieldDefaults.colors(
                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledBorderColor = MaterialTheme.colorScheme.outline,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                shape = MaterialTheme.shapes.medium
            )

            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (name.isBlank()) { err = "Впиши кличку или номер"; return@Button }
                    scope.launch {
                        saving = true; err = null
                        try {
                            Supabase.client.from("animals").insert(
                                Animal(
                                    farmId = farmId,
                                    species = species,
                                    name = name.trim(),
                                    sex = sex,
                                    breed = breed.trim().ifBlank { null },
                                    birthDate = birthDate.trim().ifBlank { null },
                                )
                            )
                            onAdded()
                        } catch (e: Exception) { err = e.message }
                        saving = false
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Pasture, contentColor = Cream
                )
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp),
                    color = Cream, strokeWidth = 2.dp)
                else Text("Сохранить животное",
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        birthDate = millisToDate(it)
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

// оставляем старую функцию как обёртку — чтобы не ломать места где она вызывается
@Composable
fun AddAnimalForm(farmId: String, onAdded: () -> Unit) {
    AddAnimalSheet(farmId = farmId, onDismiss = {}, onAdded = onAdded)
}

fun speciesLabel(species: String): String = when (species) {
    "cow"   -> "🐄 Корова"
    "sheep" -> "🐑 Овца"
    "horse" -> "🐎 Лошадь"
    "goat"  -> "🐐 Коза"
    else    -> "🐾 $species"
}
fun millisToDate(millis: Long): String {
    val cal = java.util.Calendar.getInstance()
    cal.timeInMillis = millis
    return "%04d-%02d-%02d".format(
        cal.get(java.util.Calendar.YEAR),
        cal.get(java.util.Calendar.MONTH) + 1,
        cal.get(java.util.Calendar.DAY_OF_MONTH)
    )
}