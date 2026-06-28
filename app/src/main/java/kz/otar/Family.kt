package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch

fun roleLabel(role: String) = when (role) {
    "owner"  -> "Владелец"
    "family" -> "Член семьи"
    "herder" -> "Пастух"
    else     -> role
}

@Composable
fun FamilyScreen(onBack: () -> Unit = {})  {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }

    var farm      by remember { mutableStateOf<Farm?>(null) }
    var members   by remember { mutableStateOf<List<FarmMember>>(emptyList()) }
    var profile   by remember { mutableStateOf<Profile?>(null) }
    var loading   by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableStateOf(0) }

    // редактирование имени
    var editingName  by remember { mutableStateOf(false) }
    var nameInput    by remember { mutableStateOf("") }
    var savingName   by remember { mutableStateOf(false) }

    // редактирование названия хозяйства
    var editingFarm  by remember { mutableStateOf(false) }
    var farmInput    by remember { mutableStateOf("") }
    var savingFarm   by remember { mutableStateOf(false) }

    // вступить в хозяйство
    var joinCode  by remember { mutableStateOf("") }
    var joinRole  by remember { mutableStateOf("family") }
    var joining   by remember { mutableStateOf(false) }

    val myId = Supabase.client.auth.currentUserOrNull()?.id
    val myEmail = Supabase.client.auth.currentUserOrNull()?.email ?: ""

    LaunchedEffect(reloadKey) {
        loading = true
        try {
            // профиль
            val profiles = Supabase.client.from("profiles")
                .select { filter { eq("id", myId!!) } }
                .decodeList<Profile>()
            profile = profiles.firstOrNull() ?: Profile(id = myId)

            // хозяйство
            val farms = Supabase.client.from("farms").select().decodeList<Farm>()
            val f = farms.firstOrNull { it.ownerId != null && it.ownerId != myId }
                ?: farms.firstOrNull()
            farm = f

            // участники
            if (f != null) {
                members = Supabase.client.from("farm_members")
                    .select { filter { eq("farm_id", f.id) } }
                    .decodeList<FarmMember>()
            }
        } catch (_: Exception) {}
        loading = false
    }

    val myRole = members.find { it.userId == myId }?.role
    val isOwner = myRole == "owner"

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // шапка
            // шапка
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush())
                    .padding(horizontal = 12.dp, vertical = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) {
                        Text("‹ Назад", color = Cream)
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Семья и профиль",
                            style = MaterialTheme.typography.headlineSmall, color = Cream)
                        Text(farm?.name ?: "Хозяйство",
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

            Column(
                Modifier.fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {

                // ── МОЙ ПРОФИЛЬ ──────────────────────────────────────
                SectionCard("Мой профиль") {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // аватар-инициал
                        Box(
                            Modifier.size(52.dp).clip(CircleShape)
                                .background(Pasture),
                            contentAlignment = Alignment.Center
                        ) {
                            val initials = (profile?.displayName ?: myEmail)
                                .firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                            Text(initials, color = Cream,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                profile?.displayName?.takeIf { it.isNotBlank() }
                                    ?: "Имя не указано",
                                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(myEmail,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            myRole?.let {
                                Text(roleLabel(it),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Pasture)
                            }
                        }
                        TextButton(onClick = {
                            nameInput = profile?.displayName ?: ""
                            editingName = true
                        }) { Text("Изменить", color = Pasture) }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── НАЗВАНИЕ ХОЗЯЙСТВА ────────────────────────────────
                if (isOwner && farm != null) {
                    SectionCard("Хозяйство") {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Название",
                                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(farm!!.name,
                                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            TextButton(onClick = {
                                farmInput = farm!!.name
                                editingFarm = true
                            }) { Text("Изменить", color = Pasture) }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Код-приглашение",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.shapes.medium
                                )
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(farm!!.id,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(farm!!.id))
                                    scope.launch { snackbar.showSnackbar("Код скопирован ✓") }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Pasture, contentColor = Cream),
                                shape = MaterialTheme.shapes.small
                            ) { Text("Копировать") }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                // ── УЧАСТНИКИ ────────────────────────────────────────
                SectionCard("Участники (${members.size})") {
                    if (members.isEmpty()) {
                        Text("Пока только вы",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        members.forEach { m ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(36.dp).clip(CircleShape)
                                            .background(
                                                if (m.userId == myId) Pasture
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            if (m.userId == myId) "Я" else "👤",
                                            fontSize = if (m.userId == myId) 12.sp else 16.sp,
                                            color = if (m.userId == myId) Cream else Clay
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        if (m.userId == myId) "Вы" else "Участник",
                                        style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Surface(
                                    color = Color(0xFFD9E7DC),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(roleLabel(m.role), color = PastureDark,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(
                                            horizontal = 10.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // ── ПРИСОЕДИНИТЬСЯ ───────────────────────────────────
                SectionCard("Присоединиться по коду") {
                    Text("Введи код-приглашение от владельца хозяйства",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = joinCode, onValueChange = { joinCode = it },
                        label = { Text("Код-приглашение") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Моя роль:",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = joinRole == "family",
                            onClick = { joinRole = "family" },
                            label = { Text("Член семьи") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture, selectedLabelColor = Cream)
                        )
                        FilterChip(
                            selected = joinRole == "herder",
                            onClick = { joinRole = "herder" },
                            label = { Text("Пастух") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Pasture, selectedLabelColor = Cream)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        enabled = !joining && joinCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = MaterialTheme.shapes.medium,
                        onClick = {
                            scope.launch {
                                joining = true
                                try {
                                    Supabase.client.from("farm_members").insert(
                                        FarmMember(farmId = joinCode.trim(),
                                            userId = myId!!, role = joinRole)
                                    )
                                    joinCode = ""
                                    reloadKey++
                                    snackbar.showSnackbar("Вы присоединились ✓")
                                } catch (_: Exception) {
                                    snackbar.showSnackbar("Не удалось. Проверь код.")
                                }
                                joining = false
                            }
                        }
                    ) {
                        if (joining) CircularProgressIndicator(Modifier.size(20.dp),
                            color = Cream, strokeWidth = 2.dp)
                        else Text("Присоединиться",
                            style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(Modifier.height(16.dp))

                // кнопка выйти
                OutlinedButton(
                    onClick = { scope.launch { Supabase.client.auth.signOut() } },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = MaterialTheme.shapes.medium
                ) { Text("Выйти из аккаунта") }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // ── ДИАЛОГ: изменить имя ─────────────────────────────────────────
    if (editingName) {
        AlertDialog(
            onDismissRequest = { editingName = false },
            containerColor = Cream,
            shape = MaterialTheme.shapes.large,
            title = { Text("Моё имя") },
            text = {
                OutlinedTextField(
                    value = nameInput, onValueChange = { nameInput = it },
                    label = { Text("Имя или никнейм") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !savingName,
                    onClick = {
                        scope.launch {
                            savingName = true
                            try {
                                Supabase.client.from("profiles").upsert(
                                    Profile(id = myId, displayName = nameInput.trim())
                                )
                                editingName = false
                                reloadKey++
                                snackbar.showSnackbar("Имя сохранено ✓")
                            } catch (e: Exception) {
                                snackbar.showSnackbar("Ошибка: ${e.message}")
                            }
                            savingName = false
                        }
                    }
                ) { Text(if (savingName) "…" else "Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editingName = false }) { Text("Отмена") }
            }
        )
    }

    // ── ДИАЛОГ: изменить название хозяйства ──────────────────────────
    if (editingFarm && farm != null) {
        AlertDialog(
            onDismissRequest = { editingFarm = false },
            containerColor = Cream,
            shape = MaterialTheme.shapes.large,
            title = { Text("Название хозяйства") },
            text = {
                OutlinedTextField(
                    value = farmInput, onValueChange = { farmInput = it },
                    label = { Text("Название") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !savingFarm && farmInput.isNotBlank(),
                    onClick = {
                        scope.launch {
                            savingFarm = true
                            try {
                                Supabase.client.from("farms").update(
                                    mapOf("name" to farmInput.trim())
                                ) { filter { eq("id", farm!!.id) } }
                                editingFarm = false
                                reloadKey++
                                snackbar.showSnackbar("Название сохранено ✓")
                            } catch (e: Exception) {
                                snackbar.showSnackbar("Ошибка: ${e.message}")
                            }
                            savingFarm = false
                        }
                    }
                ) { Text(if (savingFarm) "…" else "Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { editingFarm = false }) { Text("Отмена") }
            }
        )
    }
}