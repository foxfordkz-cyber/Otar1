package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.ChevronRight
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

// ─── ГЛАВНЫЙ КАРКАС С НАВИГАЦИЕЙ ──────────────────────────────────────────────
@Composable
fun MainScaffold() {
    val navController = rememberNavController()

    val tabs = listOf(
        TabRoute("home",    "Главная",   Icons.Outlined.Home),
        TabRoute("animals", "Стадо",  Icons.Outlined.Pets),
        TabRoute("market",  "Маркет",    Icons.Outlined.Storefront),
        TabRoute("finance", "Финансы",   Icons.Outlined.AccountBalanceWallet),
        TabRoute("profile", "Профиль",   Icons.Outlined.Person),
    )

    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBottomBar = current in tabs.map { it.route }

    fun goTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = current == t.route,
                            onClick = { goTab(t.route) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(t.label, maxLines = 1, softWrap = false) },
                            colors = itemColors
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding),
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(300)
                ) + fadeIn(animationSpec = tween(300))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(200))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(300))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(300)
                ) + fadeOut(animationSpec = tween(300))
            }
        ) {
            composable("home") {
                DashboardScreen(
                    onOpenAnimal = { navController.navigate("animal/${it.id}") },
                    onTabChange = { goTab(it) }
                )
            }
            composable("animals") {
                ListScreen(onOpenAnimal = { navController.navigate("animal/${it.id}") })
            }
            composable("market")  { MarketScreen() }
            composable("finance") { FinanceScreen() }
            composable("profile") { ProfileScreen() }

            // карточка животного по id
            composable("animal/{id}") { entry ->
                val id = entry.arguments?.getString("id") ?: ""
                AnimalScreen(animalId = id, onBack = { navController.popBackStack() })
            }
        }
    }
}

data class TabRoute(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

// ─── ПРОФИЛЬ (хаб второстепенного) ────────────────────────────────────────────
@Composable
fun ProfileScreen() {
    var screen by remember { mutableStateOf("menu") }

    when (screen) {
        "stats"  -> { StatsScreen(onBack = { screen = "menu" }); return }
        "family" -> { FamilyScreen(onBack = { screen = "menu" }); return }
        "chats"  -> { ChatsListScreen(onBack = { screen = "menu" }); return }
        "settings" -> { SettingsScreen(onBack = { screen = "menu" }); return }
    }

    val email = Supabase.client.auth.currentUserOrNull()?.email ?: ""
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(60.dp).clip(CircleShape).background(Cream),
                    contentAlignment = Alignment.Center
                ) {
                    Text(email.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Pasture, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("Мой профиль",
                        style = MaterialTheme.typography.titleLarge, color = Cream,
                        fontWeight = FontWeight.Bold)
                    Text(email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cream.copy(alpha = 0.85f))
                }
            }
        }

        Column(Modifier.padding(16.dp)) {
            ProfileItem(Icons.Outlined.BarChart, "Статистика",
                "Обзор стада и отчёты") { screen = "stats" }
            ProfileItem(Icons.Outlined.ChatBubbleOutline, "Сообщения",
                "Диалоги с покупателями") { screen = "chats" }
            ProfileItem(Icons.Outlined.Group, "Семья и доступ",
                "Участники хозяйства, роли") { screen = "family" }
            ProfileItem(Icons.Outlined.Settings, "Настройки",
                "Тема, язык приложения") { screen = "settings" }

            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                onClick = { scope.launch { Supabase.client.auth.signOut() } },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Outlined.Logout, contentDescription = null,
                    modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Выйти из аккаунта")
            }
        }
    }
}

@Composable
fun ProfileItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String, subtitle: String, onClick: () -> Unit
) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFD9E7DC)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Pasture,
                    modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BackHandlerRow(onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(8.dp)) {
        TextButton(onClick = onBack) { Text("‹ Назад в профиль", color = Pasture) }
    }
}
fun greeting(): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11  -> "Доброе утро"
        in 12..17 -> "Добрый день"
        in 18..22 -> "Добрый вечер"
        else      -> "Доброй ночи"
    }
}
fun prettyDate(): String {
    val cal = java.util.Calendar.getInstance()
    val days = listOf("воскресенье","понедельник","вторник","среда",
        "четверг","пятница","суббота")
    val months = listOf("января","февраля","марта","апреля","мая","июня",
        "июля","августа","сентября","октября","ноября","декабря")
    val dow = days[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
    val day = cal.get(java.util.Calendar.DAY_OF_MONTH)
    val month = months[cal.get(java.util.Calendar.MONTH)]
    return "$dow, $day $month"
}
// ─── ДАШБОРД ────────────────────────────────────────────────────────────────
// ─── ДАШБОРД ────────────────────────────────────────────────────────────────
@Composable
fun DashboardScreen(onOpenAnimal: (Animal) -> Unit, onTabChange: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val cachedAnimals = remember { AnimalCache.load(context) }
    var farm      by remember { mutableStateOf<Farm?>(null) }
    var animals   by remember { mutableStateOf<List<Animal>>(cachedAnimals) }
    var reminders by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    var finances  by remember { mutableStateOf<List<FinanceRecord>>(emptyList()) }
    var loading   by remember { mutableStateOf(cachedAnimals.isEmpty()) }
    val myId      = Supabase.client.auth.currentUserOrNull()?.id
    var userName  by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
            try {
                try {
                    val profs = Supabase.client.from("profiles")
                        .select { filter { eq("id", myId!!) } }
                        .decodeList<Profile>()
                    userName = profs.firstOrNull()?.displayName ?: ""
                } catch (_: Exception) {}
                val farms = Supabase.client.from("farms").select().decodeList<Farm>()
            val f = farms.firstOrNull { it.ownerId != null && it.ownerId != myId }
                ?: farms.firstOrNull()
            farm = f
            val freshAnimals = Supabase.client.from("animals").select().decodeList<Animal>()
            animals = freshAnimals
            AnimalCache.save(context, freshAnimals)
            if (f != null) {
                reminders = Supabase.client.from("reminders")
                    .select {
                        filter { eq("farm_id", f.id); eq("done", false) }
                        order("remind_date", Order.ASCENDING)
                    }.decodeList<Reminder>()
                finances = Supabase.client.from("finance_records")
                    .select {
                        filter { eq("farm_id", f.id) }
                        order("record_date", Order.DESCENDING)
                    }.decodeList<FinanceRecord>()
            }
        } catch (_: Exception) {
            // нет сети — остаёмся на кэше животных, метрики по ним считаются
        }
        loading = false
    }

    val sick     = animals.filter { it.healthStatus != "healthy" }
    val income   = finances.filter { it.type == "income" }.sumOf { it.amount }
    val expense  = finances.filter { it.type == "expense" }.sumOf { it.amount }
    val balance  = income - expense
    val upcoming = reminders.filter {
        val d = daysUntil(it.remindDate); d != null && d >= 0
    }.take(3)

    if (loading) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator(color = Pasture)
        }
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 20.dp, vertical = 26.dp)
        ) {
            Column {
                Text(
                    if (userName.isNotBlank()) "${greeting()}, $userName" else greeting(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Cream.copy(alpha = 0.75f),
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    farm?.name ?: "Otar",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Cream,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    prettyDate(),
                    style = MaterialTheme.typography.bodySmall,
                    color = Cream.copy(alpha = 0.6f)
                )
            }
        }

        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(Icons.Outlined.Pets, "Голов", animals.size.toString(),
                    Pasture, Modifier.weight(1f)) { onTabChange("animals") }
                MetricCard(Icons.Outlined.Warning, "Болеет", sick.size.toString(),
                    if (sick.isEmpty()) Pasture else Color(0xFFC62828), Modifier.weight(1f)) {
                    onTabChange("animals")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(Icons.Outlined.AccountBalanceWallet, "Баланс", "${balance.toLong()} ₸",
                    if (balance >= 0) Pasture else Color(0xFFC62828), Modifier.weight(1f)) {
                    onTabChange("finance")
                }
                MetricCard(Icons.Outlined.Notifications, "Напомин.", upcoming.size.toString(),
                    Ochre, Modifier.weight(1f)) { onTabChange("animals") }
            }

            if (sick.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                DashSection(title = "Требуют внимания") {
                    sick.take(3).forEach { a ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { onOpenAnimal(a) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(speciesEmoji(a.species), fontSize = 24.sp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(a.name, style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface)
                                    Text(speciesLabel(a.species).substringAfter(" "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            StatusBadge(statusOf(a.healthStatus))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.4f))
                    }
                    if (sick.size > 3) {
                        TextButton(onClick = { onTabChange("animals") },
                            modifier = Modifier.fillMaxWidth()) {
                            Text("Показать ещё ${sick.size - 3} →", color = Pasture)
                        }
                    }
                }
            }

            if (upcoming.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                DashSection(title = "Ближайшие напоминания") {
                    upcoming.forEach { r ->
                        val days = daysUntil(r.remindDate)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(r.title, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f))
                            Surface(
                                color = when {
                                    days == 0 -> Ochre
                                    days == 1 -> Color(0xFFF9A825)
                                    else      -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    when (days) {
                                        0 -> "Сегодня"
                                        1 -> "Завтра"
                                        else -> "Через $days дн."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (days != null && days <= 1) Cream
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.4f))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            DashSection(title = "Финансы") {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    FinanceMini("Доходы", income, Color(0xFF2E7D32))
                    VerticalDivider(Modifier.height(40.dp),
                        color = MaterialTheme.colorScheme.outline.copy(0.4f))
                    FinanceMini("Расходы", expense, Color(0xFFC62828))
                    VerticalDivider(Modifier.height(40.dp),
                        color = MaterialTheme.colorScheme.outline.copy(0.4f))
                    FinanceMini("Баланс", balance,
                        if (balance >= 0) Pasture else Color(0xFFC62828))
                }
                TextButton(onClick = { onTabChange("finance") },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Открыть финансы →", color = Pasture)
                }
            }

            Spacer(Modifier.height(16.dp))
            DashSection(title = "Быстрые действия") {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickAction(Icons.Outlined.Pets, "Добавить",
                        Modifier.weight(1f)) { onTabChange("animals") }
                    QuickAction(Icons.Outlined.Storefront, "Маркет",
                        Modifier.weight(1f)) { onTabChange("market") }
                    QuickAction(Icons.Outlined.Person, "Профиль",
                        Modifier.weight(1f)) { onTabChange("profile") }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

// ─── ВСПОМОГАТЕЛЬНЫЕ КОМПОНЕНТЫ ─────────────────────────────────────────────
@Composable
fun MetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, value: String,
    color: Color, modifier: Modifier, onClick: () -> Unit
) {
    Card(
        modifier.clickable { onClick() },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color,
                    modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall,
                color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DashSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun FinanceMini(label: String, amount: Double, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${amount.toLong()} ₸",
            style = MaterialTheme.typography.titleSmall,
            color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun QuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String, modifier: Modifier, onClick: () -> Unit
) {
    Card(
        modifier.clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = Pasture,
                modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}
// ─── СТАТИСТИКА ──────────────────────────────────────────────────────────────
@Composable
fun StatsScreen(onBack: () -> Unit = {}) {
    val context   = LocalContext.current
    val scope     = rememberCoroutineScope()
    val cachedAnimals = remember { AnimalCache.load(context) }
    var animals   by remember { mutableStateOf<List<Animal>>(cachedAnimals) }
    var loading   by remember { mutableStateOf(cachedAnimals.isEmpty()) }
    var err       by remember { mutableStateOf<String?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var farmName  by remember { mutableStateOf("Моё хозяйство") }

    LaunchedEffect(Unit) {
        try {
            val fresh = Supabase.client.from("animals").select().decodeList<Animal>()
            animals = fresh
            AnimalCache.save(context, fresh)
            val farms = Supabase.client.from("farms").select().decodeList<Farm>()
            farms.firstOrNull()?.let { farmName = it.name }
            err = null
        } catch (_: Exception) {
            // нет сети — статистика считается по кэшу животных
        }
        loading = false
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator(color = Pasture)
        }
        return
    }

    val total     = animals.size
    val attention = animals.count { it.healthStatus != "healthy" }
    val bySpecies = animals.groupingBy { it.species }.eachCount()
    val byStatus  = HEALTH_STATUSES.map { st -> st to animals.count { it.healthStatus == st.key } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Назад", color = Cream) }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("Статистика",
                        style = MaterialTheme.typography.headlineSmall, color = Cream)
                    Text("Обзор хозяйства",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cream.copy(alpha = 0.8f))
                }
            }
        }

        Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BigStatCard("Всего голов", total.toString(), "🐄",
                    Pasture, Modifier.weight(1f))
                BigStatCard("Требуют внимания", attention.toString(), "⚠️",
                    Color(0xFFC62828), Modifier.weight(1f))
            }

            Spacer(Modifier.height(24.dp))
            SectionCard("По видам") {
                if (bySpecies.isEmpty()) {
                    Text("Нет животных.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    bySpecies.forEach { (species, count) ->
                        StatRow(speciesLabel(species), count, total, Pasture)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionCard("По здоровью") {
                byStatus.forEach { (st, count) ->
                    StatRow(st.label, count, total, st.color)
                }
            }

            err?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    scope.launch {
                        exporting = true
                        try {
                            val file = buildFarmReportPdf(context, farmName, animals)
                            sharePdf(context, file)
                        } catch (e: Exception) { err = "Ошибка PDF: ${e.message}" }
                        exporting = false
                    }
                },
                enabled = !exporting && animals.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = Ochre, contentColor = Cream)
            ) {
                if (exporting) CircularProgressIndicator(Modifier.size(20.dp),
                    color = Cream, strokeWidth = 2.dp)
                else Text("📄 Экспорт PDF-отчёта",
                    style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun BigStatCard(
    label: String, value: String, emoji: String,
    color: Color, modifier: Modifier = Modifier
) {
    Card(modifier, shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(emoji, fontSize = 24.sp)
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium,
                color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
fun StatRow(label: String, count: Int, total: Int, color: Color) {
    val fraction = if (total > 0) count.toFloat() / total else 0f
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(count.toString(), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
            color = color, trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val isDark = ThemeState.isDark.value
    val myId = Supabase.client.auth.currentUserOrNull()?.id
    val myEmail = Supabase.client.auth.currentUserOrNull()?.email ?: ""

    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val profs = Supabase.client.from("profiles")
                .select { filter { eq("id", myId!!) } }
                .decodeList<Profile>()
            profs.firstOrNull()?.let {
                name = it.displayName ?: ""
                phone = it.phone ?: ""
            }
        } catch (_: Exception) {
        }
        loaded = true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush())
                    .padding(horizontal = 12.dp, vertical = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("‹ Назад", color = Cream) }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Настройки",
                        style = MaterialTheme.typography.headlineSmall, color = Cream
                    )
                }
            }

            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {

                // ── МОИ ДАННЫЕ ──
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Мои данные",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            myEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = name, onValueChange = { name = it },
                            label = { Text("Имя или никнейм") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = phone, onValueChange = { phone = it },
                            label = { Text("Телефон") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            enabled = !saving && loaded,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Pasture, contentColor = Cream
                            ),
                            onClick = {
                                scope.launch {
                                    saving = true
                                    try {
                                        Supabase.client.from("profiles").upsert(
                                            Profile(
                                                id = myId,
                                                displayName = name.trim().ifBlank { null },
                                                phone = phone.trim().ifBlank { null }
                                            )
                                        )
                                        snackbar.showSnackbar("Данные сохранены ✓")
                                    } catch (e: Exception) {
                                        snackbar.showSnackbar("Ошибка: ${e.message}")
                                    }
                                    saving = false
                                }
                            }
                        ) {
                            if (saving) CircularProgressIndicator(
                                Modifier.size(20.dp),
                                color = Cream, strokeWidth = 2.dp
                            )
                            else Text("Сохранить данные")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Row(
                        Modifier.padding(16.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFD9E7DC)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (isDark) "🌙" else "☀️", fontSize = 20.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Тёмная тема",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (isDark) "Включена" else "Выключена",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isDark,
                            onCheckedChange = { ThemeState.set(context, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Cream,
                                checkedTrackColor = Pasture
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "О приложении",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Otar · цифровой дневник хозяйства\nВерсия 1.0",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
