package com.aistudio.micrhema
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.delay


import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit = {},
    onLiveOpen: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        NotificationHelper.ensureMessagingReady(context)
        (context as? android.app.Activity)?.let { NotificationHelper.requestNotificationPermission(it) }
    }
    
    val currentMember = loggedInMemberState.value
    var selectedService by remember { mutableStateOf<ChurchService?>(null) }
    var selectedOccurrenceDate by remember { mutableStateOf<LocalDate?>(null) }
    var selectedEventInfo by remember { mutableStateOf<String?>(null) }
    
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            now = LocalDateTime.now()
        }
    }
    val today = now.toLocalDate()
    val validBanners = remember(carouselItemsState.toList(), today) {
        carouselItemsState.filter { banner ->
            if (banner.eventDate.isBlank()) return@filter true
            try {
                !LocalDate.parse(banner.eventDate).isBefore(today)
            } catch (_: DateTimeParseException) {
                true
            }
        }
    }
    
    val bannerListState = rememberLazyListState()
    val bannerIds = remember(validBanners) { validBanners.map { it.id } }
    val bannerRotationMillis = adminAppSettingsState.value.bannerRotationSeconds.coerceIn(3L, 12L) * 1_000L

    var carouselPaused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(bannerIds, bannerRotationMillis, carouselPaused) {
        if (!carouselPaused && validBanners.size > 1) {
            while (true) {
                delay(bannerRotationMillis)
                if (scrollState.isScrollInProgress || bannerListState.isScrollInProgress) continue
                val currentIndex = bannerListState.firstVisibleItemIndex.coerceIn(0, validBanners.lastIndex)
                val nextIndex = if (currentIndex >= validBanners.lastIndex) 0 else currentIndex + 1
                bannerListState.animateScrollToItem(nextIndex)
            }
        }
    }

    val currentMinute = now.withSecond(0).withNano(0)
    val agenda = remember(weeklyServicesState.toList(), churchEventsState.toList(), currentMinute) {
        HomePresentation.agenda(weeklyServicesState.toList(), churchEventsState.toList(), currentMinute)
    }
    val latestTodayService = remember(weeklyServicesState.toList(), currentMinute) {
        weeklyServicesState.filter { HomePresentation.weekday(it.day) == today.dayOfWeek }
            .mapNotNull { service -> HomePresentation.time(service.time)?.let { service to it } }
            .filter { (_, time) -> time < currentMinute.toLocalTime() }
            .maxByOrNull { it.second }?.first
    }

    val todayDevotional = remember(devotionalsState.toList(), today) {
        DevotionalDateUtils.todayOrLatest(devotionalsState.toList(), today)
    }
    
    val newsSource = if (bibleNewsState.isEmpty()) BibleNewsData.newsList else bibleNewsState.toList()
    val hiddenNewsIds = hiddenBibleNewsIdsState.toList()
    val editorialNews = remember(newsSource, hiddenNewsIds) {
        BibleNewsEditorial.withEditorialCatalog(newsSource)
    }
    val latestNews = remember(editorialNews) { HomeNewsSession.select(editorialNews, limit = 5) }
    
    var showMoodSelector by remember { mutableStateOf(false) }
    val prefs = context.getSharedPreferences("mic_rhema_prefs", Context.MODE_PRIVATE)
    val todayDateStr = today.toString()
    var savedMoodKey by remember { mutableStateOf(prefs.getString("moodKey", null)) }
    var savedMoodDate by remember { mutableStateOf(prefs.getString("moodDate", null)) }
    
    if (savedMoodDate != todayDateStr) {
        savedMoodKey = null
        savedMoodDate = null
    }

    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            coroutineScope.launch {
                isRefreshing = true
                try {
                    refreshHomeData()
                } catch (e: Exception) {
                    Toast.makeText(context, "Não foi possível atualizar a página inicial.", Toast.LENGTH_SHORT).show()
                } finally {
                    isRefreshing = false
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        Spacer(modifier = Modifier.height(10.dp))
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (currentMember != null && currentMember.name.isNotBlank()) {
                    val firstName = currentMember.name.split(" ").firstOrNull() ?: ""
                    Text(
                        text = "Olá, $firstName 👋",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                } else {
                    Text(
                        text = "Seja bem-vindo à Rhema",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "Que a paz do Senhor esteja com você",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
            }

            currentMember?.let { member ->
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clickable { onNavigate(Screen.Profile.route) },
                    contentAlignment = Alignment.Center
                ) {
                    BiblicalAvatarWithBadge(
                        avatar = biblicalAvatarForId(member.avatarId),
                        badge = biblicalBadgeForId(member.equippedBadgeId),
                        ownerMemberId = member.id,
                        modifier = Modifier.fillMaxSize(),
                        contentDescription = "Abrir perfil completo de ${member.name}"
                    )
                }
            }
        }
        
        val live = liveStreamState.value
        if (live.isLive && (live.videoId.isNotBlank() || live.url.isNotBlank())) {
            LiveStreamHomeBanner(onOpen = onLiveOpen)
        }

        if (validBanners.isNotEmpty()) {
            Column {
                LazyRow(
                    state = bannerListState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(validBanners, key = { it.id }) { banner ->
                        val hasEventInfo = banner.eventInfo.isNotBlank()
                        Card(
                            modifier = Modifier
                                .fillParentMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clickable(enabled = hasEventInfo) { selectedEventInfo = banner.eventInfo },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                AsyncImage(
                                    model = banner.imageUrl?.takeIf { it.isNotBlank() },
                                    contentDescription = banner.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                if (banner.tag.isNotBlank() || banner.title.isNotBlank() || banner.description.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Column {
                                            if (banner.tag.isNotBlank()) {
                                                Text(
                                                    text = banner.tag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            if (banner.title.isNotBlank()) {
                                                Text(
                                                    text = banner.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if (banner.description.isNotBlank()) {
                                                Text(
                                                    text = banner.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (validBanners.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val currentItem = bannerListState.firstVisibleItemIndex.coerceIn(0, validBanners.lastIndex)
                        IconButton(onClick = {
                            coroutineScope.launch {
                                bannerListState.animateScrollToItem((currentItem - 1 + validBanners.size) % validBanners.size)
                            }
                        }) { Icon(Icons.Filled.ChevronLeft, "Banner anterior") }
                        Text("${currentItem + 1} de ${validBanners.size}", style = MaterialTheme.typography.labelMedium)
                        IconButton(onClick = {
                            coroutineScope.launch { bannerListState.animateScrollToItem((currentItem + 1) % validBanners.size) }
                        }) { Icon(Icons.Filled.ChevronRight, "Próximo banner") }
                        IconButton(onClick = { carouselPaused = !carouselPaused }) {
                            Icon(if (carouselPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                if (carouselPaused) "Retomar rotação dos banners" else "Pausar rotação dos banners")
                        }
                    }
                }
            }
        }
        
        HomeQuickActions(onNavigate = onNavigate)

        if (todayDevotional != null) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { onNavigate(Screen.Devotionals.route + "?id=${todayDevotional.id}") },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(HomePresentation.devotionalLabel(todayDevotional.date, today), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Ler", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Icon(Icons.Filled.ChevronRight, contentDescription = "Ler", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(todayDevotional.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(DevotionalDateUtils.display(todayDevotional.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(todayDevotional.content, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        
        if (todayDevotional == null) {
            OutlinedButton(
                onClick = { onNavigate(Screen.Devotionals.route) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            ) { Text("Consultar devocionais") }
        }

        HomeSectionHeader("Próximos cultos e eventos", "Ver agenda") { onNavigate(Screen.Services.route) }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val nextEntries = agenda.take(3)
            if (nextEntries.isEmpty()) {
                Text("Nenhum horário futuro confirmado. Consulte a programação da igreja.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            nextEntries.forEach { entry ->
                val event = entry.event
                val service = entry.service
                val title = event?.title ?: service?.title.orEmpty()
                val dateText = if (event != null) HomePresentation.eventPeriod(event)
                    else HomePresentation.displayDate(entry.date)
                val timeText = event?.time?.takeIf { it.isNotBlank() } ?: service?.time.orEmpty()
                HomeAgendaCard(
                    title = title,
                    subtitle = dateText,
                    detail = listOfNotNull(timeText.takeIf { it.isNotBlank() }, event?.location?.takeIf { it.isNotBlank() }).joinToString(" • "),
                    highlighted = entry == nextEntries.firstOrNull(),
                    onClick = {
                        if (event != null) {
                            onNavigate(if (event.id.isBlank()) Screen.Services.route else "${Screen.Services.route}?id=${Uri.encode(event.id)}")
                        } else {
                            selectedOccurrenceDate = entry.date
                            selectedService = service
                        }
                    }
                )
            }
            if (latestTodayService != null && agenda.none { it.date == today && it.service != null }) {
                HomeAgendaCard(
                    title = "Hoje: ${latestTodayService.title}",
                    subtitle = "Horário já iniciado • ${latestTodayService.time}",
                    detail = "",
                    highlighted = false,
                    onClick = { selectedOccurrenceDate = today; selectedService = latestTodayService }
                )
            }
        }

        MoodCard(savedMoodKey = savedMoodKey, onSelectMood = { showMoodSelector = true }, onNavigate = onNavigate)

        if (latestNews.isNotEmpty()) {
            HomeSectionHeader(title = "Notícias Bíblicas", action = "Ver todas", onAction = { onNavigate("news_list") })
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(latestNews) { news ->
                    Card(
                        modifier = Modifier.width(224.dp).clickable { onNavigate("news_detail/${news.id}") },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column {
                            BibleNewsImage(
                                news = news,
                                contentDescription = news.title,
                                modifier = Modifier.fillMaxWidth().height(112.dp)
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(news.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(news.category, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("${news.book} ${news.chapter}:${news.verse} • ${BibleNewsEditorial.intensityLabel(news.intensity)}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        
        val recentVideos = remember(contentVideosState.toList()) {
            contentVideosState.sortedByDescending { it.id.toLongOrNull() ?: Long.MIN_VALUE }.take(3)
        }
        val recentAudios = remember(contentAudiosState.toList()) {
            contentAudiosState.sortedByDescending { it.id.toLongOrNull() ?: Long.MIN_VALUE }.take(3)
        }
        val recentBooks = remember(contentBooksState.toList()) {
            contentBooksState.sortedByDescending { it.id.toLongOrNull() ?: Long.MIN_VALUE }.take(3)
        }
        val hasMedia = recentVideos.isNotEmpty() || recentAudios.isNotEmpty() || recentBooks.isNotEmpty()
        if (hasMedia) {
            HomeSectionHeader(title = "Mídia", action = "Ver todas", onAction = { onNavigate(Screen.Content.route) })
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(recentVideos) { video ->
                    MediaCard(
                        title = video.title,
                        type = "Vídeo",
                        icon = Icons.Filled.OndemandVideo,
                        cover = video.thumbnailUrl,
                        videoUrl = video.videoUrl,
                        onClick = { onNavigate("${Screen.Content.route}?type=video&id=${video.id}") }
                    )
                }
                items(recentAudios) { audio ->
                    MediaCard(title = audio.title, type = "Áudio", icon = Icons.Filled.MusicNote, cover = audio.coverUrl, onClick = { onNavigate("${Screen.Content.route}?type=audio&id=${audio.id}") })
                }
                items(recentBooks) { book ->
                    MediaCard(title = book.title, type = "Livro", icon = Icons.Outlined.Book, cover = book.coverUrl, onClick = { onNavigate("${Screen.Content.route}?type=book&id=${book.id}") })
                }
            }
        }
    }
    }
    
    selectedEventInfo?.let { eventInfo ->
        AlertDialog(
            onDismissRequest = { selectedEventInfo = null },
            title = { Text("Informações do evento") },
            text = { Text(eventInfo, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                TextButton(onClick = { selectedEventInfo = null }) { Text("Fechar") }
            }
        )
    }

    selectedService?.let { service ->
        AlertDialog(
            onDismissRequest = { selectedService = null },
            title = { Text(service.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${service.day} às ${service.time}",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    val displayedDate = selectedOccurrenceDate?.let(HomePresentation::displayDate)
                        ?: service.date.takeIf { it.isNotBlank() }?.let(::formatChurchServiceDate)
                    displayedDate?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(
                        service.description.ifBlank { "A descrição deste culto ainda não foi cadastrada." },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedService = null }) { Text("Fechar") }
            }
        )
    }

    if (showMoodSelector) {
        ModalBottomSheet(
            onDismissRequest = { showMoodSelector = false }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Como está seu coração hoje?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                
                val moods = listOf(
                    MoodItem("Feliz", "😊", "Alegria"),
                    MoodItem("Ansioso", "😟", "Ansiedade"),
                    MoodItem("Triste", "😔", "Esperança"),
                    MoodItem("Com medo", "😨", "Medo"),
                    MoodItem("Irritado", "😤", "Raiva"),
                    MoodItem("Desanimado", "😞", "Esperança"),
                    MoodItem("Em paz", "😌", "Paz"),
                    MoodItem("Preciso de esperança", "🙏", "Esperança")
                )
                
                moods.chunked(2).forEach { rowMoods ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowMoods.forEach { mood ->
                            Card(
                                modifier = Modifier.weight(1f).clickable {
                                    prefs.edit().putString("moodKey", mood.title).putString("moodDate", todayDateStr).apply()
                                    savedMoodKey = mood.title
                                    showMoodSelector = false
                                    onNavigate(Screen.Plans.route + "?theme=" + Uri.encode(getMappedPlan(mood.title)))
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(mood.emoji, style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(mood.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

data class MoodItem(val title: String, val emoji: String, val planCategory: String)

@Composable
fun MoodCard(savedMoodKey: String?, onSelectMood: () -> Unit, onNavigate: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelectMood() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    if (savedMoodKey == null) {
                        Text("Como você está se sentindo hoje?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Toque para escolher", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                    } else {
                        Text("Hoje você marcou: $savedMoodKey", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Toque para alterar o sentimento", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                    }
                }
            }
            if (savedMoodKey != null) {
                val mappedPlan = getMappedPlan(savedMoodKey)
                Row(
                    modifier = Modifier
                        .clickable { onNavigate(Screen.Plans.route + "?theme=" + Uri.encode(mappedPlan)) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Ver plano:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                        Text(mappedPlan, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Ver Plano", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

fun getMappedPlan(mood: String): String {
    return when(mood) {
        "Feliz", "Grato" -> "Alegria"
        "Ansioso" -> "Ansiedade"
        "Triste", "Desanimado", "Preciso de esperança" -> "Esperança"
        "Com medo" -> "Medo"
        "Irritado" -> "Raiva"
        "Sem paciência" -> "Paciência"
        "Em paz" -> "Paz"
        "Sofrendo", "Ferido" -> "Cura"
        "Saudade / Perda" -> "Perda"
        "Em dúvida" -> "Dúvida"
        "Tentado" -> "Tentação"
        "Estressado" -> "Estresse"
        "Com inveja" -> "Inveja"
        else -> "Esperança"
    }
}

@Composable
fun HomeSectionHeader(title: String, action: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun MediaCard(title: String, type: String, icon: ImageVector, cover: String, videoUrl: String = "", onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(132.dp).clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(132.dp)) {
                if (videoUrl.isNotBlank() && (type == "Vídeo" || isYoutubeUrl(videoUrl))) {
                    YoutubeThumbnailImage(
                        videoUrl = videoUrl,
                        explicitThumbnailUrl = cover,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = cover,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier.align(Alignment.BottomStart).padding(7.dp).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(type, color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                title, 
                style = MaterialTheme.typography.titleSmall, 
                fontWeight = FontWeight.Bold, 
                maxLines = 2, 
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(7.dp)
            )
        }
    }
}

private data class HomeShortcut(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun HomeQuickActions(onNavigate: (String) -> Unit) {
    val shortcuts = listOf(
        HomeShortcut("bible", "Bíblia", Icons.Outlined.Book),
        HomeShortcut(Screen.Prayer.route, "Oração", PrayingHandsIcon),
        HomeShortcut(Screen.Plans.route, "Planos", Icons.Outlined.DateRange),
        HomeShortcut(Screen.Members.route, "Membros", Icons.Filled.People)
    ).filter { HomePresentation.quickVisible(appTabsState, it.route) }
    if (shortcuts.isEmpty()) return
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val columns = if (maxWidth < 304.dp || fontScale > 1.15f) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shortcuts.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { shortcut ->
                        QuickActionItem(shortcut.icon, shortcut.label, Modifier.weight(1f)) { onNavigate(shortcut.route) }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun QuickActionItem(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 80.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun HomeAgendaCard(title: String, subtitle: String, detail: String, highlighted: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val foreground = if (highlighted) colors.onPrimaryContainer else colors.onSurface
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = if (highlighted) colors.primaryContainer else colors.surfaceVariant,
            contentColor = foreground)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.DateRange, contentDescription = null, tint = foreground, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = foreground)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = foreground)
                if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = foreground)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = foreground)
        }
    }
}

val PrayingHandsIcon: ImageVector
    get() = ImageVector.Builder(
        name = "PrayingHands",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(11.43f, 9.67f)
            curveTo(11.47f, 9.78f, 11.5f, 9.88f, 11.5f, 10f)
            verticalLineTo(15.22f)
            curveTo(11.5f, 15.72f, 11.31f, 16.2f, 10.97f, 16.57f)
            lineTo(8.18f, 19.62f)
            lineTo(4.78f, 16.22f)
            lineTo(6f, 15f)
            lineTo(8.8f, 2.86f)
            curveTo(8.92f, 2.36f, 9.37f, 2f, 9.89f, 2f)
            curveTo(10.5f, 2f, 11f, 2.5f, 11f, 3.11f)
            verticalLineTo(8.07f)
            curveTo(10.84f, 8.03f, 10.67f, 8f, 10.5f, 8f)
            curveTo(9.4f, 8f, 8.5f, 8.9f, 8.5f, 10f)
            verticalLineTo(13f)
            curveTo(8.5f, 13.28f, 8.72f, 13.5f, 9f, 13.5f)
            reflectiveCurveTo(9.5f, 13.28f, 9.5f, 13f)
            verticalLineTo(10f)
            curveTo(9.5f, 9.45f, 9.95f, 9f, 10.5f, 9f)
            curveTo(10.69f, 9f, 10.85f, 9.07f, 11f, 9.16f)
            curveTo(11.12f, 9.23f, 11.21f, 9.32f, 11.3f, 9.42f)
            curveTo(11.33f, 9.46f, 11.36f, 9.5f, 11.38f, 9.55f)
            curveTo(11.4f, 9.59f, 11.42f, 9.63f, 11.43f, 9.67f)
            moveTo(2f, 19f)
            lineTo(6f, 22f)
            lineTo(7.17f, 20.73f)
            lineTo(3.72f, 17.28f)
            lineTo(2f, 19f)
            moveTo(18f, 15f)
            lineTo(15.2f, 2.86f)
            curveTo(15.08f, 2.36f, 14.63f, 2f, 14.11f, 2f)
            curveTo(13.5f, 2f, 13f, 2.5f, 13f, 3.11f)
            verticalLineTo(8.07f)
            curveTo(13.16f, 8.03f, 13.33f, 8f, 13.5f, 8f)
            curveTo(14.6f, 8f, 15.5f, 8.9f, 15.5f, 10f)
            verticalLineTo(13f)
            curveTo(15.5f, 13.28f, 15.28f, 13.5f, 15f, 13.5f)
            reflectiveCurveTo(14.5f, 13.28f, 14.5f, 13f)
            verticalLineTo(10f)
            curveTo(14.5f, 9.45f, 14.05f, 9f, 13.5f, 9f)
            curveTo(13.31f, 9f, 13.15f, 9.07f, 13f, 9.16f)
            curveTo(12.88f, 9.23f, 12.79f, 9.32f, 12.71f, 9.42f)
            curveTo(12.68f, 9.46f, 12.64f, 9.5f, 12.62f, 9.55f)
            curveTo(12.6f, 9.59f, 12.58f, 9.63f, 12.57f, 9.67f)
            curveTo(12.53f, 9.78f, 12.5f, 9.88f, 12.5f, 10f)
            verticalLineTo(15.22f)
            curveTo(12.5f, 15.72f, 12.69f, 16.2f, 13.03f, 16.57f)
            lineTo(15.82f, 19.62f)
            lineTo(19.22f, 16.22f)
            lineTo(18f, 15f)
            moveTo(20.28f, 17.28f)
            lineTo(16.83f, 20.73f)
            lineTo(18f, 22f)
            lineTo(22f, 19f)
            lineTo(20.28f, 17.28f)
            close()
        }
    }.build()

private fun formatChurchServiceDate(date: String): String = runCatching {
    val parsed = LocalDate.parse(date)
    "Data: ${parsed.dayOfMonth.toString().padStart(2, '0')}/${parsed.monthValue.toString().padStart(2, '0')}/${parsed.year}"
}.getOrDefault(date)
