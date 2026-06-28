package kz.otar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.Color

// найти существующий диалог по объявлению или создать новый
suspend fun findOrCreateChat(listing: Listing): Chat? {
    val myId = Supabase.client.auth.currentUserOrNull()?.id ?: return null
    val sellerId = listing.sellerId ?: return null
    if (myId == sellerId) return null

    val existing = Supabase.client.from("chats")
        .select {
            filter {
                eq("listing_id", listing.id!!)
                eq("buyer_id", myId)
            }
        }
        .decodeList<Chat>()
    if (existing.isNotEmpty()) return existing.first()

    return Supabase.client.from("chats")
        .insert(
            Chat(listingId = listing.id, buyerId = myId, sellerId = sellerId)
        ) { select() }
        .decodeSingle<Chat>()
}

// ─── ЭКРАН ПЕРЕПИСКИ ──────────────────────────────────────────────────────────
@Composable
fun ChatScreen(chat: Chat, listing: Listing?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val myId = Supabase.client.auth.currentUserOrNull()?.id
    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var input    by remember { mutableStateOf("") }
    var sending  by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    suspend fun reload() {
        messages = Supabase.client.from("messages")
            .select {
                filter { eq("chat_id", chat.id!!) }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<Message>()
    }

    // первая загрузка + опрос каждые 3 сек (простой realtime)
    LaunchedEffect(chat.id) {
        try { reload() } catch (_: Exception) {}
        while (true) {
            delay(3000)
            try { reload() } catch (_: Exception) {}
        }
    }

    // прокрутка вниз при новом сообщении
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // ── шапка ──
        Box(
            Modifier.fillMaxWidth()
                .background(headerBrush())
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹", fontSize = 24.sp, color = Cream) }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        listing?.displayTitle() ?: "Диалог",
                        style = MaterialTheme.typography.titleMedium, color = Cream,
                        fontWeight = FontWeight.Bold
                    )
                    listing?.let {
                        Text("${it.price.toLong()} ₸",
                            style = MaterialTheme.typography.bodySmall,
                            color = Cream.copy(alpha = 0.85f))
                    }
                }
            }
        }

        // ── лента сообщений ──
        if (messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("👋", fontSize = 48.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Начните диалог",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Напишите первое сообщение",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id ?: it.text }) { m ->
                    val isMine = m.senderId == myId
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (isMine) Pasture
                            else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(
                                topStart = 16.dp, topEnd = 16.dp,
                                bottomStart = if (isMine) 16.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 16.dp
                            ),
                            shadowElevation = 1.dp,
                            modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Text(
                                m.text,
                                color = if (isMine) Cream
                                else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // ── поле ввода ──
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    placeholder = { Text("Сообщение…", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Pasture,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    )
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        val text = input.trim()
                        if (text.isBlank()) return@FilledIconButton
                        scope.launch {
                            sending = true
                            try {
                                Supabase.client.from("messages").insert(
                                    Message(chatId = chat.id!!, text = text)
                                )
                                // обновляем превью диалога
                                Supabase.client.from("chats").update({
                                    set("last_message", text)
                                    set("last_message_at", "now()")
                                }) { filter { eq("id", chat.id) } }
                                input = ""
                                reload()
                            } catch (_: Exception) {}
                            sending = false
                        }
                    },
                    enabled = !sending && input.isNotBlank(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Pasture, contentColor = Cream)
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(18.dp),
                        color = Cream, strokeWidth = 2.dp)
                    else Text("➤", fontSize = 18.sp)
                }
            }
        }
    }
}
// ─── СПИСОК ДИАЛОГОВ ──────────────────────────────────────────────────────────
@Composable
fun ChatsListScreen(onBack: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val myId = Supabase.client.auth.currentUserOrNull()?.id
    var chats     by remember { mutableStateOf<List<Chat>>(emptyList()) }
    var listings  by remember { mutableStateOf<Map<String, Listing>>(emptyMap()) }
    var loading   by remember { mutableStateOf(true) }
    var openChat  by remember { mutableStateOf<Chat?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    suspend fun reload() {
        // мои диалоги (где я покупатель или продавец)
        chats = Supabase.client.from("chats")
            .select {
                order("last_message_at", Order.DESCENDING)
            }
            .decodeList<Chat>()

        // подтягиваем объявления для превью
        val ids = chats.mapNotNull { it.listingId }.distinct()
        if (ids.isNotEmpty()) {
            val ls = Supabase.client.from("market_listings")
                .select(io.github.jan.supabase.postgrest.query.Columns.raw(
                    "id, animal_id, price, title, species, photo_url, seller_id, " +
                            "animals(name, species, breed, sex, photo_url)"
                )) { filter { isIn("id", ids) } }
                .decodeList<Listing>()
            listings = ls.associateBy { it.id!! }
        }
    }

    LaunchedEffect(reloadKey) {
        loading = true
        try { reload() } catch (_: Exception) {}
        loading = false
    }

    // открыт конкретный диалог
    openChat?.let { c ->
        ChatScreen(
            chat = c,
            listing = c.listingId?.let { listings[it] },
            onBack = { openChat = null; reloadKey++ }
        )
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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
                    Text("Сообщения",
                        style = MaterialTheme.typography.headlineSmall, color = Cream)
                    Text("${chats.size} диалогов",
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

        if (chats.isEmpty()) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("💬", fontSize = 64.sp)
                Spacer(Modifier.height(12.dp))
                Text("Нет диалогов",
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Напишите продавцу из объявления в маркете",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chats, key = { it.id ?: "" }) { c ->
                    val l = c.listingId?.let { listings[it] }
                    val iAmSeller = c.sellerId == myId
                    ChatRow(
                        chat = c,
                        listing = l,
                        roleLabel = if (iAmSeller) "Покупатель" else "Продавец",
                        onClick = { openChat = c }
                    )
                }
            }
        }
    }
}

@Composable
fun ChatRow(chat: Chat, listing: Listing?, roleLabel: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            // эмодзи/фото объявления
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(speciesEmoji(listing?.displaySpecies() ?: ""), fontSize = 26.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(listing?.displayTitle() ?: "Объявление",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(chat.lastMessage ?: "Нет сообщений",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Surface(
                color = Color(0xFFD9E7DC),
                shape = RoundedCornerShape(50)
            ) {
                Text(roleLabel, color = PastureDark,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
    }
}