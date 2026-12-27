package com.aistudio.micrhema
import androidx.compose.ui.draw.blur

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput

import androidx.activity.compose.BackHandler

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

enum class MediaSortOption(val label: String) {
    RECENT("Mais recente"),
    NAME("Nome"),
    PRESENTER("Preletor"),
    OLDEST("Mais antigo"),
    RELEVANT("Relevante")
}

private fun mediaTimestamp(id: String): Long = id.toLongOrNull() ?: Long.MIN_VALUE

private fun mediaRelevanceScore(query: String, title: String, secondary: String): Int {
    val q = query.trim().lowercase()
    if (q.isBlank()) return 0
    val normalizedTitle = title.trim().lowercase()
    val normalizedSecondary = secondary.trim().lowercase()
    return when {
        normalizedTitle == q -> 100
        normalizedTitle.startsWith(q) -> 85
        normalizedTitle.contains(q) -> 70
        normalizedSecondary == q -> 60
        normalizedSecondary.startsWith(q) -> 50
        normalizedSecondary.contains(q) -> 40
        else -> 0
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ContentScreen(initialType: String? = null, initialId: String? = null) {

    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Livros", "Áudios", "Vídeos", "Fotos")

    var selectedBook by remember { mutableStateOf<ContentBook?>(null) }
    var selectedAudio by remember { mutableStateOf<ContentAudio?>(null) }
    var selectedVideo by remember { mutableStateOf<ContentVideo?>(null) }
    var selectedAlbum by remember { mutableStateOf<ContentPhotoAlbum?>(null) }

    BackHandler(enabled = selectedBook != null || selectedAudio != null || selectedVideo != null || selectedAlbum != null) {
        selectedBook = null
        selectedAudio = null
        selectedVideo = null
        selectedAlbum = null
    }

    var notificationOpened by remember(initialType, initialId) { mutableStateOf(false) }
    LaunchedEffect(initialType, initialId, contentVideosState.toList(), contentAudiosState.toList(), contentBooksState.toList(), contentAlbumsState.toList()) {
        if (notificationOpened) return@LaunchedEffect
        when (initialType) { "video" -> selectedTab = 2; "audio" -> selectedTab = 1; "book" -> selectedTab = 0; "album" -> selectedTab = 3 }
        if (initialType != null && initialId != null) {
            when (initialType) {
                "video" -> {
                    selectedTab = 2
                    selectedVideo = contentVideosState.find { it.id == initialId }
                }
                "audio" -> {
                    selectedTab = 1
                    selectedAudio = ContentNavigation.findAudio(contentAudiosState, initialId)
                }
                "book" -> {
                    selectedTab = 0
                    selectedBook = contentBooksState.find { it.id == initialId }
                }
                "album" -> {
                    selectedTab = 3
                    selectedAlbum = contentAlbumsState.find { it.id == initialId }
                }
            }
        }
        notificationOpened = selectedVideo != null || selectedAudio != null || selectedBook != null || selectedAlbum != null
    }
    var isRefreshing by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sortOption by remember { mutableStateOf(MediaSortOption.RECENT) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var isLocalLoading by remember { mutableStateOf(true) }
    val context = LocalContext.current
    LaunchedEffect(Unit) { delay(1200); isLocalLoading = false }
    val coroutineScope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize()) {

        if (selectedBook == null && selectedVideo == null && selectedAudio == null && selectedAlbum == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Buscar por título ou descrição...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Buscar") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Limpar")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp)
                )

                Box {
                    FilledTonalIconButton(onClick = { sortMenuExpanded = true }) {
                        Icon(
                            Icons.Default.Sort,
                            contentDescription = "Ordenar mídia: ${sortOption.label}"
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        MediaSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                leadingIcon = {
                                    if (sortOption == option) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    sortOption = option
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (selectedBook == null && selectedVideo == null && selectedAudio == null && selectedAlbum == null && recentlyViewedState.isNotEmpty() && searchQuery.isEmpty()) {
            Text(
                "Vistos Recentemente",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            )
            androidx.compose.foundation.lazy.LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(recentlyViewedState) { item ->
                    Card(
                        modifier = Modifier.width(140.dp).clickable {
                            notificationOpened = true
                            when (item.type) {
                                ContentType.BOOK -> {
                                    selectedTab = 0
                                    selectedBook = contentBooksState.find { it.id == item.id }
                                }
                                ContentType.AUDIO -> {
                                    selectedTab = 1
                                    selectedAudio = ContentNavigation.findAudio(contentAudiosState, item.id)
                                }
                                ContentType.VIDEO -> {
                                    selectedTab = 2
                                    selectedVideo = contentVideosState.find { it.id == item.id }
                                }
                                ContentType.ALBUM -> {
                                    selectedTab = 3
                                    selectedAlbum = contentAlbumsState.find { it.id == item.id }
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column {
                            Box {
                                coil.compose.AsyncImage(
                                    model = item.imageUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(if(item.type == ContentType.VIDEO) 16f/9f else 1f)
                                )
                                if (item.isCached) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Baixado",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp)
                                    )
                                }
                                if (item.progress > 0f) {
                                    LinearProgressIndicator(
                                        progress = { item.progress },
                                        modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (selectedBook == null && selectedVideo == null && selectedAudio == null && selectedAlbum == null) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { notificationOpened = true; selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }
        }

        val linkedAudio = selectedAudio
        if (linkedAudio != null) {
            AudioLinkedDetail(
                audio = linkedAudio,
                onBack = { selectedAudio = null },
                onPlay = {
                    if (ContentNavigation.canPlayAudio(linkedAudio)) {
                        BadgeActivityTracker.record(context, BadgeActivityKeys.AUDIOS, linkedAudio.id)
                        addRecentlyViewed(context, RecentlyViewedItem(linkedAudio.id, linkedAudio.title, linkedAudio.artist,
                            linkedAudio.coverUrl, ContentType.AUDIO, linkedAudio.isCached, linkedAudio.progress))
                        // Opening a link never starts or interrupts playback. A deliberate tap may play/resume.
                        if (!ContentNavigation.isCurrentAudio(GlobalAudioPlayer.currentTrack.value, linkedAudio) ||
                            !GlobalAudioPlayer.isPlaying.value) {
                            GlobalAudioPlayer.playTrack(context, AudioTrack(linkedAudio.id, linkedAudio.title,
                                linkedAudio.artist, linkedAudio.audioUrl, linkedAudio.coverUrl))
                        }
                        GlobalAudioPlayer.isExpanded.value = true
                    }
                }
            )
            return@Column
        }

        if (initialType == "audio" && !initialId.isNullOrBlank() && !notificationOpened && !isLocalLoading && selectedTab == 1) {
            Text(
                "O áudio deste link ainda não está disponível. Você pode atualizar ou escolher outro áudio.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                coroutineScope.launch {
                    forceRefreshData()
                    isRefreshing = false
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            when (selectedTab) {
                0 -> BooksList(selectedBook, searchQuery, sortOption, isLocalLoading, onBookSelected = {
                    selectedBook = it
                    if (it != null) notificationOpened = true
                    if (it != null) {
                        BadgeActivityTracker.record(context, BadgeActivityKeys.BOOKS, it.id)
                        addRecentlyViewed(context, RecentlyViewedItem(it.id, it.title, it.author, it.coverUrl, ContentType.BOOK, it.isCached, it.progress))
                    }
                })
                1 -> AudiosList(null, searchQuery, sortOption, isLocalLoading, onAudioSelected = {
                    if (it != null) {
                        notificationOpened = true
                        BadgeActivityTracker.record(context, BadgeActivityKeys.AUDIOS, it.id)
                        addRecentlyViewed(context, RecentlyViewedItem(it.id, it.title, it.artist, it.coverUrl, ContentType.AUDIO, it.isCached, it.progress))
                        GlobalAudioPlayer.playTrack(
                            context,
                            AudioTrack(
                                id = it.id,
                                title = it.title,
                                subtitle = it.artist,
                                audioUrl = it.audioUrl,
                                coverUrl = it.coverUrl
                            )
                        )
                        GlobalAudioPlayer.isExpanded.value = true
                    }
                })
                2 -> VideosList(selectedVideo, searchQuery, sortOption, isLocalLoading, onVideoSelected = {
                    selectedVideo = it
                    if (it != null) notificationOpened = true
                    if (it != null) {
                        BadgeActivityTracker.record(context, BadgeActivityKeys.VIDEOS, it.id)
                        val reliableThumbnail = extractYouTubeVideoId(it.videoUrl)
                            ?.let { youtubeId -> "https://i.ytimg.com/vi/$youtubeId/hqdefault.jpg" }
                            ?: it.thumbnailUrl
                        addRecentlyViewed(context, RecentlyViewedItem(it.id, it.title, it.description, reliableThumbnail, ContentType.VIDEO, it.isCached, it.progress))
                    }
                })
                3 -> AlbumsList(selectedAlbum, searchQuery, sortOption, isLocalLoading, onAlbumSelected = {
                    selectedAlbum = it
                    if (it != null) notificationOpened = true
                })
            }
        }
    }
}

@Composable
private fun AudioLinkedDetail(audio: ContentAudio, onBack: () -> Unit, onPlay: () -> Unit) {
    val current = ContentNavigation.isCurrentAudio(GlobalAudioPlayer.currentTrack.value, audio)
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)
            .verticalScroll(androidx.compose.foundation.rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar aos áudios") }
            Text("Áudio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.sizeIn(maxWidth = 220.dp).fillMaxWidth().aspectRatio(1f)) {
            Box(contentAlignment = Alignment.Center) {
                if (audio.coverUrl.isBlank()) Icon(Icons.Default.MusicNote, null, modifier = Modifier.size(64.dp))
                else AsyncImage(model = audio.coverUrl, contentDescription = "Capa de ${audio.title}",
                    contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
        }
        Text(audio.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (audio.artist.isNotBlank()) Text(audio.artist, style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onPlay, enabled = ContentNavigation.canPlayAudio(audio), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (current && GlobalAudioPlayer.isPlaying.value) "Abrir player" else "Reproduzir áudio")
        }
        if (!ContentNavigation.canPlayAudio(audio)) Text("Arquivo de áudio indisponível.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (audio.content.isNotBlank()) Text(audio.content, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onBack) { Text("Ver todos os áudios") }
    }
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun BooksList(selectedBook: ContentBook?, searchQuery: String, sortOption: MediaSortOption, isLocalLoading: Boolean, onBookSelected: (ContentBook?) -> Unit) {
    val filteredBooks = remember(searchQuery, sortOption, contentBooksState.toList()) {
        val matches = contentBooksState.toList().filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.author.contains(searchQuery, ignoreCase = true)
        }
        when (sortOption) {
            MediaSortOption.RECENT -> matches.sortedByDescending { mediaTimestamp(it.id) }
            MediaSortOption.OLDEST -> matches.sortedBy { mediaTimestamp(it.id) }
            MediaSortOption.NAME -> matches.sortedBy { it.title.lowercase() }
            MediaSortOption.PRESENTER -> matches.sortedWith(compareBy<ContentBook> { it.author.lowercase() }.thenBy { it.title.lowercase() })
            MediaSortOption.RELEVANT -> if (searchQuery.isBlank()) {
                matches.sortedByDescending { mediaTimestamp(it.id) }
            } else {
                matches.sortedWith(
                    compareByDescending<ContentBook> { mediaRelevanceScore(searchQuery, it.title, it.author) }
                        .thenByDescending { mediaTimestamp(it.id) }
                )
            }
        }
    }

    androidx.compose.animation.SharedTransitionLayout {
        androidx.compose.animation.AnimatedContent(
            targetState = selectedBook,
            label = "book_transition"
        ) { activeBook ->
            if (activeBook != null) {
                BookReader(
                    book = activeBook,
                    onBack = { onBookSelected(null) },
                    animatedVisibilityScope = this@AnimatedContent
                )
            } else if (isLocalLoading) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(3) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(80.dp, 120.dp).clip(RoundedCornerShape(12.dp)).background(shimmerBrush()))
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    SkeletonItem(width = 200.dp, height = 24.dp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    SkeletonItem(width = 150.dp, height = 16.dp)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(filteredBooks) { book ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { onBookSelected(book) }
                                .sharedElement(
                                    rememberSharedContentState(key = "book_card_${book.id}"),
                                    animatedVisibilityScope = this@AnimatedContent
                                ),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = book.coverUrl,
                                    contentDescription = "Capa",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(80.dp, 120.dp).clip(RoundedCornerShape(12.dp))
                                        .sharedElement(
                                            rememberSharedContentState(key = "book_cover_${book.id}"),
                                            animatedVisibilityScope = this@AnimatedContent
                                        )
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        book.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.sharedElement(
                                            rememberSharedContentState(key = "book_title_${book.id}"),
                                            animatedVisibilityScope = this@AnimatedContent
                                        )
                                    )
                                    Text(book.author, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (book.isCached) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Baixado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun androidx.compose.animation.SharedTransitionScope.BookReader(book: ContentBook, onBack: () -> Unit, animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).sharedElement(
        rememberSharedContentState(key = "book_card_${book.id}"),
        animatedVisibilityScope = animatedVisibilityScope
    )) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
            }
            Spacer(modifier = Modifier.width(8.dp))
            AsyncImage(
                model = book.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(40.dp, 60.dp).clip(RoundedCornerShape(4.dp))
                    .sharedElement(
                        rememberSharedContentState(key = "book_cover_${book.id}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                book.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.sharedElement(
                    rememberSharedContentState(key = "book_title_${book.id}"),
                    animatedVisibilityScope = animatedVisibilityScope
                )
            )
        }
        HorizontalDivider()
        if (book.bookUrl.isNotBlank()) {
            PdfViewer(bookUrl = book.bookUrl, title = book.title, contentType = book.type)
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(
                        text = book.contentText,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun AudiosList(selectedAudio: ContentAudio?, searchQuery: String, sortOption: MediaSortOption, isLocalLoading: Boolean, onAudioSelected: (ContentAudio?) -> Unit) {
    val filteredAudios = remember(searchQuery, sortOption, contentAudiosState.toList()) {
        val matches = contentAudiosState.toList().filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true)
        }
        when (sortOption) {
            MediaSortOption.RECENT -> matches.sortedByDescending { mediaTimestamp(it.id) }
            MediaSortOption.OLDEST -> matches.sortedBy { mediaTimestamp(it.id) }
            MediaSortOption.NAME -> matches.sortedBy { it.title.lowercase() }
            MediaSortOption.PRESENTER -> matches.sortedWith(compareBy<ContentAudio> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
            MediaSortOption.RELEVANT -> if (searchQuery.isBlank()) {
                matches.sortedByDescending { mediaTimestamp(it.id) }
            } else {
                matches.sortedWith(
                    compareByDescending<ContentAudio> { mediaRelevanceScore(searchQuery, it.title, it.artist) }
                        .thenByDescending { mediaTimestamp(it.id) }
                )
            }
        }
    }

    val context = LocalContext.current

    androidx.compose.animation.SharedTransitionLayout {
        androidx.compose.animation.AnimatedContent(
            targetState = selectedAudio,
            label = "audio_transition"
        ) { activeAudio ->
            if (activeAudio != null) {
                Box(modifier = Modifier.fillMaxSize())
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isLocalLoading) {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(4) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)))
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Box(modifier = Modifier.fillMaxWidth(0.7f).height(16.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(4.dp)))
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Box(modifier = Modifier.fillMaxWidth(0.4f).height(12.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(4.dp)))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(filteredAudios) { audio ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onAudioSelected(audio) }
                                        .sharedElement(
                                            rememberSharedContentState(key = "audio_card_${audio.id}"),
                                            animatedVisibilityScope = this@AnimatedContent
                                        ),
                                    shape = RoundedCornerShape(24.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = audio.coverUrl,
                                                contentDescription = "Capa",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(60.dp).clip(RoundedCornerShape(12.dp))
                                                    .sharedElement(
                                                        rememberSharedContentState(key = "audio_cover_${audio.id}"),
                                                        animatedVisibilityScope = this@AnimatedContent
                                                    )
                                            )
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    audio.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    modifier = Modifier.sharedElement(
                                                        rememberSharedContentState(key = "audio_title_${audio.id}"),
                                                        animatedVisibilityScope = this@AnimatedContent
                                                    )
                                                )
                                                Text(audio.artist, style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (audio.isCached) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = "Baixado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp).size(24.dp))
                                            }
                                        }
                                        if (audio.progress > 0f) {
                                            LinearProgressIndicator(
                                                progress = { audio.progress },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VideosList(selectedVideo: ContentVideo?, searchQuery: String, sortOption: MediaSortOption, isLocalLoading: Boolean, onVideoSelected: (ContentVideo?) -> Unit) {
    val filteredVideos = remember(searchQuery, sortOption, contentVideosState.toList()) {
        val matches = contentVideosState.toList().filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
        }
        when (sortOption) {
            MediaSortOption.RECENT -> matches.sortedByDescending { mediaTimestamp(it.id) }
            MediaSortOption.OLDEST -> matches.sortedBy { mediaTimestamp(it.id) }
            MediaSortOption.NAME -> matches.sortedBy { it.title.lowercase() }
            MediaSortOption.PRESENTER -> matches.sortedWith(compareBy<ContentVideo> { it.description.lowercase() }.thenBy { it.title.lowercase() })
            MediaSortOption.RELEVANT -> if (searchQuery.isBlank()) {
                matches.sortedByDescending { mediaTimestamp(it.id) }
            } else {
                matches.sortedWith(
                    compareByDescending<ContentVideo> { mediaRelevanceScore(searchQuery, it.title, it.description) }
                        .thenByDescending { mediaTimestamp(it.id) }
                )
            }
        }
    }

    val context = LocalContext.current

    if (selectedVideo != null) {
        val authorizedUser = loggedInMemberState.value?.let { it.isApproved || it.isIbr } ?: false
        Column(modifier = Modifier.fillMaxSize()) {
            CleanVideoPlayer(
                videoUrl = selectedVideo.videoUrl,
                title = selectedVideo.title,
                onClose = { onVideoSelected(null) },
                canDownload = authorizedUser,
                onDownload = {
                    DownloadHelper.downloadFile(
                        context = context,
                        url = selectedVideo.videoUrl,
                        title = selectedVideo.title,
                        fileName = "micrhema_video_${selectedVideo.id}.mp4"
                    )
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = selectedVideo.title,
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (selectedVideo.description.isNotBlank()) {
                Text(
                    text = selectedVideo.description,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            YouTubeDescriptionSection(
                videoUrl = selectedVideo.videoUrl
            )
        }
    } else if (isLocalLoading) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(3) {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column {
                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(shimmerBrush()))
                        Column(modifier = Modifier.padding(16.dp)) {
                            SkeletonItem(width = 220.dp, height = 22.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                            SkeletonItem(width = 150.dp, height = 16.dp)
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(filteredVideos) { video ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        onVideoSelected(video)
                    },
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column {
                        YoutubeThumbnailImage(
                            videoUrl = video.videoUrl,
                            explicitThumbnailUrl = video.thumbnailUrl,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f/9f)
                        )
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(video.title, style = MaterialTheme.typography.titleLarge)
                                Text(video.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (video.isCached) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Baixado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            }
                        }
                        if (video.progress > 0f) {
                            LinearProgressIndicator(
                                progress = { video.progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumsList(
    selectedAlbum: ContentPhotoAlbum?,
    searchQuery: String,
    sortOption: MediaSortOption,
    isLocalLoading: Boolean,
    onAlbumSelected: (ContentPhotoAlbum?) -> Unit
) {
    if (selectedAlbum != null) {
        AlbumDetail(album = selectedAlbum, onBack = { onAlbumSelected(null) })
    } else {
        val matchedAlbums = remember(searchQuery, sortOption, contentAlbumsState.toList()) {
            val matches = contentAlbumsState.toList().filter {
                searchQuery.isBlank() ||
                    it.title.contains(searchQuery, ignoreCase = true) ||
                    it.description.contains(searchQuery, ignoreCase = true)
            }
            when (sortOption) {
                MediaSortOption.RECENT -> matches.sortedByDescending { mediaTimestamp(it.id) }
                MediaSortOption.OLDEST -> matches.sortedBy { mediaTimestamp(it.id) }
                MediaSortOption.NAME -> matches.sortedBy { it.title.lowercase() }
                MediaSortOption.PRESENTER -> matches.sortedWith(compareBy<ContentPhotoAlbum> { it.description.lowercase() }.thenBy { it.title.lowercase() })
                MediaSortOption.RELEVANT -> if (searchQuery.isBlank()) {
                    matches.sortedByDescending { mediaTimestamp(it.id) }
                } else {
                    matches.sortedWith(
                        compareByDescending<ContentPhotoAlbum> { mediaRelevanceScore(searchQuery, it.title, it.description) }
                            .thenByDescending { mediaTimestamp(it.id) }
                    )
                }
            }
        }

        if (isLocalLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (matchedAlbums.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nenhum álbum encontrado.")
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(ALBUM_CARD_SIDE_PADDING_DP.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(matchedAlbums) { album ->
                    AlbumCard(album = album, onClick = { onAlbumSelected(album) })
                }
            }
        }
    }
}

@Composable
fun AlbumCard(album: ContentPhotoAlbum, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            if (album.coverUrl != null) {
                AlbumCoverImage(
                    url = album.coverUrl,
                    scale = album.coverScale,
                    offsetX = album.coverOffsetX,
                    offsetY = album.coverOffsetY,
                    fit = album.coverFit,
                    modifier = Modifier.fillMaxWidth().aspectRatio(ALBUM_CARD_ASPECT_RATIO)
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(ALBUM_CARD_ASPECT_RATIO).background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PhotoAlbum, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(modifier = Modifier.padding(16.dp)) {
                Text(album.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(album.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(8.dp))
                Text("${album.photos.size} foto(s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AlbumDetail(album: ContentPhotoAlbum, onBack: () -> Unit) {
    var initialPhotoIndex by remember { mutableStateOf<Int?>(null) }

    BackHandler {
        if (initialPhotoIndex != null) {
            initialPhotoIndex = null
        } else {
            onBack()
        }
    }

    if (initialPhotoIndex != null) {
        val pagerState = androidx.compose.foundation.pager.rememberPagerState(
            initialPage = initialPhotoIndex!!,
            pageCount = { album.photos.size }
        )
        val navigationScope = rememberCoroutineScope()
        val context = LocalContext.current
        var isDownloading by remember { mutableStateOf(false) }
        // Em Android 8 e 9 o sistema abre o seletor de pasta, sem precisar pedir
        // permissões antigas de armazenamento.
        var pendingLegacyDownload by remember { mutableStateOf("") }
        val legacySave = androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("image/jpeg")
        ) { destination ->
            if (destination != null && pendingLegacyDownload.isNotBlank()) {
                val photoUrl = pendingLegacyDownload
                navigationScope.launch {
                    isDownloading = true
                    val success = downloadAlbumPhoto(context, photoUrl, destination)
                    isDownloading = false
                    android.widget.Toast.makeText(context, if (success) "Foto salva no aparelho" else "Não foi possível baixar a foto", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            pendingLegacyDownload = ""
        }
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                ZoomableImage(model = album.photos[page].url)
            }

            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    enabled = !isDownloading,
                    onClick = {
                        val url = album.photos[pagerState.currentPage].url
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            navigationScope.launch {
                                isDownloading = true
                                val success = downloadAlbumPhoto(context, url)
                                isDownloading = false
                                android.widget.Toast.makeText(context, if (success) "Foto salva em Imagens/MIC Rhema" else "Não foi possível baixar a foto", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            pendingLegacyDownload = url
                            legacySave.launch("MIC-Rhema-${System.currentTimeMillis()}.jpg")
                        }
                    }
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Baixar foto", tint = Color.White)
                }
                IconButton(onClick = { initialPhotoIndex = null }) {
                    Icon(Icons.Default.Close, contentDescription = "Fechar", tint = Color.White)
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (album.photos[pagerState.currentPage].caption.isNotBlank()) {
                    Text(
                        text = album.photos[pagerState.currentPage].caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Text(
                    text = "${pagerState.currentPage + 1} / ${album.photos.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = pagerState.currentPage > 0,
                        onClick = {
                            navigationScope.launch {
                                pagerState.animateScrollToPage(
                                    pagerState.currentPage - 1,
                                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Foto anterior", tint = Color.White)
                    }
                    Text("Deslize para mudar de foto", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelSmall)
                    IconButton(
                        enabled = pagerState.currentPage < album.photos.lastIndex,
                        onClick = {
                            navigationScope.launch {
                                pagerState.animateScrollToPage(
                                    pagerState.currentPage + 1,
                                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                                )
                            }
                        }
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Próxima foto", tint = Color.White)
                    }
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Voltar")
                }
                Text("Álbum", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(album.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(album.description, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (album.driveFolderUrl.isNotBlank()) {
                    item {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val driveUrl = album.driveFolderUrl
                        Button(onClick = {
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(driveUrl))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Text("Abrir Álbum Externo no Navegador")
                        }
                    }
                    item {
                        val viewHeight = (LocalConfiguration.current.screenHeightDp - 200).coerceIn(360, 900).dp
                        androidx.compose.ui.viewinterop.AndroidView(
                            factory = { context ->
                                android.webkit.WebView(context).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.builtInZoomControls = true
                                    settings.displayZoomControls = false
                                    isVerticalScrollBarEnabled = true
                                    isHorizontalScrollBarEnabled = true
                                    isScrollbarFadingEnabled = false
                                    webViewClient = android.webkit.WebViewClient()
                                    setOnTouchListener { view, event ->
                                        // WebView e LazyColumn aninhados: deixe o gesto
                                        // na página do Drive até o dedo ser levantado.
                                        when (event.actionMasked) {
                                            android.view.MotionEvent.ACTION_DOWN,
                                            android.view.MotionEvent.ACTION_MOVE ->
                                                view.parent?.requestDisallowInterceptTouchEvent(true)
                                            android.view.MotionEvent.ACTION_UP,
                                            android.view.MotionEvent.ACTION_CANCEL ->
                                                view.parent?.requestDisallowInterceptTouchEvent(false)
                                        }
                                        false
                                    }
                                    loadUrl(album.driveFolderUrl)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(viewHeight).clip(RoundedCornerShape(8.dp))
                        )
                    }
                }

                val chunks = album.photos.chunked(2)
                itemsIndexed(chunks) { rowIndex, rowPhotos ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowPhotos.forEachIndexed { colIndex, photo ->
                            val globalIndex = rowIndex * 2 + colIndex
                            Column(modifier = Modifier.weight(1f)) {
                                coil.compose.SubcomposeAsyncImage(
                                    model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                                        .data(getThumbnailUrl(photo.url))
                                        .crossfade(true)
                                        .build(),
                                    loading = {
                                        Box(modifier = Modifier.fillMaxSize().background(shimmerBrush()))
                                    },
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { initialPhotoIndex = globalIndex }
                                )
                                if (photo.caption.isNotBlank()) {
                                    Text(
                                        text = photo.caption,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(top = 4.dp),
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (rowPhotos.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
fun ZoomableImage(model: Any?) {
    var scale by remember(model) { mutableFloatStateOf(1f) }
    var offset by remember(model) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    coil.compose.SubcomposeAsyncImage(
        model = coil.request.ImageRequest.Builder(LocalContext.current)
            .data(model)
            .crossfade(true)
            .build(),
        loading = {
            coil.compose.AsyncImage(
                model = getThumbnailUrl(model.toString()),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().blur(8.dp)
            )
        },
        contentDescription = "Foto ampliável com dois dedos",
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y
            )
            .pointerInput(model) {
                // Quando a foto não está ampliada, um dedo fica livre para
                // o HorizontalPager deslizar naturalmente para a foto vizinha.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                            offset = if (scale > 1f) {
                                val pan = event.calculatePan()
                                val maxX = size.width * (scale - 1f) / 2f
                                val maxY = size.height * (scale - 1f) / 2f
                                androidx.compose.ui.geometry.Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            } else androidx.compose.ui.geometry.Offset.Zero
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(model) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = if (scale > 1f) 1f else 2f
                        offset = androidx.compose.ui.geometry.Offset.Zero
                    }
                )
            }
    )
}

fun getThumbnailUrl(url: String): String {
    return if (url.contains("unsplash.com")) {
        val withoutWidth = url.replace(Regex("&w=\\d+"), "").replace(Regex("\\?w=\\d+"), "?")
        if (withoutWidth.contains("?")) {
            "$withoutWidth&w=300"
        } else {
            "$withoutWidth?w=300"
        }
    } else {
        url
    }
}
