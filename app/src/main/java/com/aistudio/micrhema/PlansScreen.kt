package com.aistudio.micrhema

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(initialThemeName: String? = null, initialPlanId: String? = null, onNavigateToBible: (String, Int, Int?, String) -> Unit = { _, _, _, _ -> }) {
    val allPlans = if (biblePlansState.isEmpty()) PlansData.categories else biblePlansState
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedCategory by remember { mutableStateOf<PlanCategory?>(null) }
    var selectedTheme by remember { mutableStateOf<PlanTheme?>(null) }

    androidx.activity.compose.BackHandler(enabled = selectedTheme != null || selectedCategory != null) {
        if (selectedTheme != null) {
            selectedTheme = null
        } else if (selectedCategory != null) {
            selectedCategory = null
        }
    }

    var targetName by remember(initialThemeName, initialPlanId) { mutableStateOf(initialThemeName) }
    LaunchedEffect(initialPlanId) {
        if (targetName == null && !initialPlanId.isNullOrBlank()) {
            targetName = runCatching {
                com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("bible_plans")
                    .document(initialPlanId).get().await().getString("name")
            }.getOrNull()
        }
    }
    var notificationOpened by remember(initialThemeName, initialPlanId) { mutableStateOf(false) }
    LaunchedEffect(targetName, biblePlansState.toList()) {
        if (targetName != null && !notificationOpened) {
            val category = allPlans.find { it.name.equals(targetName, ignoreCase = true) }
            val themeOwner = allPlans.firstOrNull { categoryItem ->
                categoryItem.themes.any { it.title.equals(targetName, ignoreCase = true) }
            }
            val theme = themeOwner?.themes?.find { it.title.equals(targetName, ignoreCase = true) }

            when {
                theme != null -> {
                    selectedCategory = themeOwner
                    selectedTheme = theme
                    notificationOpened = true
                }
                category != null -> {
                    selectedTheme = null
                    selectedCategory = category
                    notificationOpened = true
                }
            }
        }
    }

    if (selectedTheme != null) {
        val owner = selectedCategory ?: allPlans.firstOrNull { category ->
            category.themes.any { it.title == selectedTheme!!.title }
        }
        if (owner != null) {
            ThemeDetailScreen(
                category = owner,
                theme = selectedTheme!!,
                onBack = { selectedTheme = null },
                onGoToVerse = { verseRef ->
                    val reference = ContentNavigation.parsePlanReference(verseRef)
                    if (reference == null) {
                        android.widget.Toast.makeText(context, "Referência bíblica indisponível.", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        val version = BollsBibleCatalog.normalize(reference.version ?: BibleReadingPreferences.getLastReading(context)?.version)
                        onNavigateToBible(reference.book, reference.chapter, reference.verse, version)
                    }
                }
            )
        } else {
            selectedTheme = null
        }
    } else if (selectedCategory != null) {
        CategoryScreen(
            category = selectedCategory!!,
            onBack = { selectedCategory = null },
            onThemeClick = { notificationOpened = true; selectedTheme = it }
        )
    } else {
        MainPlansScreen(
            onCategoryClick = { notificationOpened = true; selectedCategory = it },
            onThemeClick = { theme ->
                notificationOpened = true
                selectedCategory = allPlans.firstOrNull { category -> category.themes.any { it.title == theme.title } }
                selectedTheme = theme
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPlansScreen(onCategoryClick: (PlanCategory) -> Unit, onThemeClick: (PlanTheme) -> Unit) {
    val categories = if (biblePlansState.isEmpty()) PlansData.categories else biblePlansState.toList()
    val randomThemes = remember(categories) { categories.flatMap { it.themes }.shuffled() }
    var currentBannerIndex by remember { mutableStateOf(0) }

    LaunchedEffect(randomThemes) {
        if (randomThemes.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(3000)
            currentBannerIndex = (currentBannerIndex + 1) % randomThemes.size
        }
    }

    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            coroutineScope.launch {
                isRefreshing = true
                try { forceRefreshData() } finally { isRefreshing = false }
            }
        },
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Text(
                text = "Planos",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(16.dp, 18.dp, 16.dp, 8.dp)
            )

            if (randomThemes.isNotEmpty()) {
                val theme = randomThemes[currentBannerIndex.coerceIn(0, randomThemes.lastIndex)]
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp)
                        .padding(horizontal = 16.dp)
                        .clickable { onThemeClick(theme) },
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = theme.imageUrl,
                            contentDescription = theme.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.65f))
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = theme.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Plano em destaque",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Explorar por Emoções",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(if (biblePlansState.isEmpty()) PlansData.categories else biblePlansState) { category ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clickable { onCategoryClick(category) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = category.color)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = category.name,
                                color = contrastingContentColor(category.color),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(7.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(64.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(category: PlanCategory, onBack: () -> Unit, onThemeClick: (PlanTheme) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(category.themes) { theme ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onThemeClick(theme) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = theme.imageUrl,
                            contentDescription = theme.title,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.padding(12.dp).weight(1f)) {
                            Text(
                                text = theme.title,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = theme.verses.firstOrNull() ?: "",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeDetailScreen(
    category: PlanCategory,
    theme: PlanTheme,
    onBack: () -> Unit,
    onGoToVerse: (String) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scrollState = rememberScrollState()
    var readingReady by remember(category.name, theme.title) { mutableStateOf(false) }

    // O botão de conclusão só é liberado após leitura real: 20 s + 80% do texto.
    LaunchedEffect(category.name, theme.title, scrollState) {
        delay(20_000L)
        while (!readingReady) {
            val max = scrollState.maxValue
            if (max == 0 || scrollState.value >= (max * 0.80f).toInt()) {
                readingReady = true
                break
            }
            delay(500L)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            AsyncImage(
                model = theme.imageUrl,
                contentDescription = theme.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = theme.title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Versículos Base:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        theme.verses.forEach { verse ->
                            val usable = ContentNavigation.parsePlanReference(verse) != null
                            TextButton(
                                onClick = { onGoToVerse(verse) },
                                enabled = usable,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                            ) {
                                Text(verse, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(if (usable) "Ler" else "Indisponível", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = theme.content,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = 26.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    enabled = readingReady,
                    onClick = {
                        val themeId = "${category.name}:${theme.title}"
                        val member = loggedInMemberState.value
                        val previousThemes = member?.badgeActivityIds?.get(BadgeActivityKeys.PLAN_THEMES).orEmpty().toSet()
                        val completedThemes = previousThemes + themeId
                        val requiredThemes = category.themes
                            .map { "${category.name}:${it.title}" }
                            .toSet()

                        // +3 por tema e +5 pelo dia/etapa concluída. Os receipts do
                        // ledger garantem que tocar novamente não duplica o prêmio.
                        BadgeActivityTracker.record(context, BadgeActivityKeys.PLAN_THEMES, themeId)
                        XpActivityBridge.planDay(context, themeId)

                        if (requiredThemes.isNotEmpty() && completedThemes.containsAll(requiredThemes)) {
                            BadgeActivityTracker.record(context, BadgeActivityKeys.PLANS, category.name)
                            XpActivityBridge.planComplete(context, category.name)
                        }
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Text(
                        if (readingReady) "Concluir Leitura" else "Continue lendo para concluir",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                val firstValidReference = theme.verses.firstOrNull { ContentNavigation.parsePlanReference(it) != null }
                OutlinedButton(
                    onClick = { firstValidReference?.let(onGoToVerse) },
                    enabled = firstValidReference != null,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(26.dp)
                ) {
                    Text("Ir para Versículo", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(64.dp))
            }
        }
    }
}
