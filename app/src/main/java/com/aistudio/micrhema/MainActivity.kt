package com.aistudio.micrhema
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.aistudio.micrhema.ui.theme.MICRhemaTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.unit.dp
import androidx.navigation.navArgument
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight



fun getIconFromName(name: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when(name) {
        "Home" -> androidx.compose.material.icons.Icons.Default.Home
        "Book" -> androidx.compose.material.icons.Icons.Default.Book
        "Church" -> androidx.compose.material.icons.Icons.Default.Home
        "LibraryBooks" -> androidx.compose.material.icons.Icons.Filled.List
        "Favorite" -> androidx.compose.material.icons.Icons.Default.Favorite
        "People" -> androidx.compose.material.icons.Icons.Default.Person
        "Group" -> androidx.compose.material.icons.Icons.Default.AccountCircle
        "Groups" -> androidx.compose.material.icons.Icons.Default.Group
        "Info" -> androidx.compose.material.icons.Icons.Default.Info
        "Settings" -> androidx.compose.material.icons.Icons.Default.Settings
        "Lock" -> androidx.compose.material.icons.Icons.Default.Lock
        "Video" -> androidx.compose.material.icons.Icons.Default.PlayArrow
        "Photo" -> androidx.compose.material.icons.Icons.Default.Face
        "Link" -> androidx.compose.material.icons.Icons.Default.Share
        "ConfirmationNumber" -> androidx.compose.material.icons.Icons.Default.ConfirmationNumber
        "DateRange" -> androidx.compose.material.icons.Icons.Default.DateRange
        else -> androidx.compose.material.icons.Icons.Default.Star
    }
}

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Home : Screen("home", "Início", Icons.Default.Home)
    object Devotionals : Screen("devocionais", "Devocionais", Icons.Default.Book)
    object Services : Screen("services", "Cultos", Icons.Default.Church)
    object Prayer : Screen("prayer", "Oração", Icons.Default.Favorite)
    object Members : Screen("members", "Membros", Icons.Default.People)
    object Ibr : Screen("ibr", "IBR", Icons.Default.Group)
    object Discipulado : Screen("discipulado", "Discipulado", Icons.Default.MenuBook)
    object Plans : Screen("plans", "Planos", Icons.Default.List)
    object Team : Screen("equipe", "Equipe", Icons.Default.Group)
    object About : Screen("about", "Sobre", Icons.Default.Info)
    object Donations : Screen("donations", "Dízimos e Ofertas", Icons.Default.VolunteerActivism)
    object Settings : Screen("settings", "Configurações", Icons.Default.Settings)
    object Content : Screen("content", "Mídia", Icons.Default.LibraryBooks)
    object Admin : Screen("admin", "Área ADM", Icons.Default.Lock)
    object Profile : Screen("profile", "Meu Perfil", Icons.Default.Person)
}

val notificationDestinationState = mutableStateOf<String?>(null)
val adminPrayerTargetState = mutableStateOf<String?>(null)

val drawerItems = listOf(
    Screen.Home,
    Screen.Devotionals,
    Screen.Services,
    Screen.Prayer,
    Screen.Members,
    Screen.Ibr,
    Screen.Discipulado,
    Screen.About,
    Screen.Donations,
    Screen.Settings,
    Screen.Content,
    Screen.Admin
)

class MainActivity : ComponentActivity() {
    private fun captureNotificationDestination(source: Intent?) {
        val stored = source?.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_DESTINATION)
        val payload = listOf("category", "collection", "documentId", "document_id", "destination", "route", "courseId", "chapterId", "theme", "planId")
            .mapNotNull { key -> source?.getStringExtra(key)?.let { key to it } }.toMap()
        val destination = NotificationNavigation.safeRoute(stored)
            ?: payload.takeIf { it.isNotEmpty() }?.let { NotificationNavigation.resolve(it).route }
        notificationDestinationState.value = destination
        if (destination?.startsWith("admin_prayer/") == true) {
            adminPrayerTargetState.value = android.net.Uri.decode(destination.substringAfter("admin_prayer/")).takeIf { it.isNotBlank() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureNotificationDestination(intent)
    }

    override fun onStart() {
        super.onStart()
        BadgeActivityTracker.startActiveSession()
    }

    override fun onStop() {
        BadgeActivityTracker.stopActiveSession(this)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureNotificationDestination(intent)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        try {
            currentThemeMode.value = SettingsManager.getThemeMode(this)
            isOfflineModeState.value = SettingsManager.isOfflineMode(this)
            UserSettingsManager.loadSettings(this)
            setContent {
                val isDark = when (currentThemeMode.value) {
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                }
                val currentDensity = androidx.compose.ui.platform.LocalDensity.current
                val appFontScale = when (currentSettingsState.value.fontSizeIndex.coerceIn(0, 4)) {
                    0 -> 0.90f
                    1 -> 1.00f
                    2 -> 1.10f
                    3 -> 1.20f
                    else -> 1.30f
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        density = currentDensity.density,
                        fontScale = appFontScale
                    )
                ) {
                MICRhemaTheme(darkTheme = isDark) {
                    val lastCrash = CrashHandler.getLastCrash(this@MainActivity)
                    var showCrashRecovery by androidx.compose.runtime.remember(lastCrash) {
                        androidx.compose.runtime.mutableStateOf(lastCrash != null)
                    }
                    if (showCrashRecovery) {
                        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                            androidx.compose.material3.Text("Ocorreu um erro inesperado. O problema foi registrado para análise.", color = androidx.compose.ui.graphics.Color.Red)
                            if (com.aistudio.micrhema.BuildConfig.DEBUG) {
                                androidx.compose.material3.Text(lastCrash.orEmpty())
                            }
                            androidx.compose.material3.Button(onClick = {
                                CrashHandler.clearLastCrash(this@MainActivity)
                                showCrashRecovery = false
                            }) {
                                androidx.compose.material3.Text("Continuar")
                            }
                        }
                    } else {
                        MainScreen()
                    }
                }
                }
            }
        } catch (e: Exception) {
            setContent {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    androidx.compose.material3.Text("Não foi possível iniciar o aplicativo. O problema foi registrado para análise.", color = androidx.compose.ui.graphics.Color.Red)
                    if (com.aistudio.micrhema.BuildConfig.DEBUG) {
                        androidx.compose.material3.Text(android.util.Log.getStackTraceString(e))
                    }
                    try {
                        com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().recordException(e)
                    } catch (_: Exception) { }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isCompact = configuration.screenWidthDp < 600
    val density = androidx.compose.ui.platform.LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val visibleTabs by remember {
        derivedStateOf {
            appTabsState
                .filter { it.isVisible && (it.id != "10" || adminAppSettingsState.value.showDonationsTab) }
                .sortedBy { it.order }
        }
    }
    ForcedUpdateGate()
    val bottomBarItems = remember(visibleTabs) { visibleTabs.filter { it.showInBottomBar } }
    val drawerItems = remember(visibleTabs) { visibleTabs.filter { !it.showInBottomBar } }
    
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Permission handled
    }

    LaunchedEffect(Unit) {
        GlobalAudioPlayer.restoreLastPlaybackIfEnabled(context)
    }

    // Keep cosmetic catalogs fresh with one app-level poller. Previously every
    // visible avatar started its own polling coroutine when it entered composition.
    LaunchedEffect(Unit) {
        while (true) {
            try { XpLightEffectsAdminClient.refreshPublicCatalog() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { android.util.Log.w("AvatarLight", "Não foi possível atualizar efeitos", error) }
            try { DistinctiveCatalog.refresh() }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { android.util.Log.w("Distinctives", "Não foi possível atualizar distintivos", error) }
            kotlinx.coroutines.delay(60_000L)
        }
    }

    LaunchedEffect(loggedInMemberState.value?.id) {
        UserSettingsManager.loadSettings(context)
    }

    LaunchedEffect(loggedInMemberState.value?.id, currentSettingsState.value.syncFavorites) {
        favoriteItemsState.clear()
        BibleReadingPreferences.loadLocalFavoritesIntoState(context)
        if (loggedInMemberState.value != null && currentSettingsState.value.syncFavorites) {
            loadFavoritesFromFirestore()
        }
    }

    LaunchedEffect(loggedInMemberState.value?.id, loggedInMemberState.value?.isIbr) {
        // Conteúdos gerais chegam a todos; conteúdos segmentados só chegam
        // aos usuários autenticados no grupo correspondente.
        runCatching {
            val messaging = com.google.firebase.messaging.FirebaseMessaging.getInstance()
            if (loggedInMemberState.value != null) {
                messaging.subscribeToTopic("members_users")
            } else {
                messaging.unsubscribeFromTopic("members_users")
            }
            if (loggedInMemberState.value?.isIbr == true) {
                messaging.subscribeToTopic("ibr_users")
            } else {
                messaging.unsubscribeFromTopic("ibr_users")
            }
        }.onFailure {
            android.util.Log.w("MainActivity", "Não foi possível atualizar os tópicos segmentados", it)
        }
    }

    LaunchedEffect(Unit) {
        // Initialize Firebase if keys are present (via Secrets panel/BuildConfig)
        if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty() && com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            try {
                val options = com.google.firebase.FirebaseOptions.Builder()
                    .setProjectId(com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID)
                    .setApplicationId(com.aistudio.micrhema.BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(com.aistudio.micrhema.BuildConfig.FIREBASE_API_KEY)
                    .build()
                com.google.firebase.FirebaseApp.initializeApp(context, options)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        NotificationHelper.createNotificationChannel(context)
        try {
            NotificationHelper.scheduleDailyReminder(context)
            try {
                NotificationHelper.scheduleDevotionalSync(context)
                NotificationHelper.scheduleServiceAlert(context)
            } catch(e: Exception) {}
            try {
                com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("devocionais")
            } catch(e: Exception) {}
        } catch (e: Exception) {
            e.printStackTrace()
        }
        RemoteConfigManager.init()

        LocalDataManager.loadAll(context)
        if (devotionalsState.isEmpty()) {
            loadDevotionalsFromJson(context)
        }
        DevotionalManager.syncDevotionals(context, this)
        initializeTabs()
        loadContentFromFirebase(context)
        loadTeamMembersFromFirebase()
        loadBannersFromFirestore()
        loadDonationsFromFirestore()
        syncBibleNewsAndPlans()
        MemberManager.loadMembers(context)
        // The full private member collection is ADM-only. Loading it for
        // every ordinary member consumes quota and can interrupt offline use.
        // Admin panels explicitly start their own authorized listener.
        if (adminAuthenticatedState.value) MemberManager.syncFromFirestore(context)
        
        // A rede é habilitada sem criar um escopo global de longa duração.
        launch {
            try {
                com.google.firebase.firestore.FirebaseFirestore.getInstance().enableNetwork().await()
            } catch (e: Exception) {
                android.util.Log.w("MainActivity", "Não foi possível habilitar a rede", e)
            }
        }
        
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic("all_users")
        } catch (e: Exception) {
            e.printStackTrace()
        }
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (!NotificationHelper.hasNotificationPermission(context)) {
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val navController = rememberNavController()
    val drawerPreferences = remember(context) {
        context.applicationContext.getSharedPreferences("navigation_drawer", android.content.Context.MODE_PRIVATE)
    }
    val initialDrawerValue = remember(drawerPreferences) {
        if (drawerPreferences.getBoolean("open", false)) DrawerValue.Open else DrawerValue.Closed
    }
    val drawerState = rememberDrawerState(initialValue = initialDrawerValue)
    LaunchedEffect(notificationDestinationState.value) {
        val destination = notificationDestinationState.value ?: return@LaunchedEffect
        val route = if (destination.startsWith("admin_prayer/")) Screen.Admin.route else NotificationNavigation.safeRoute(destination)
        route?.let {
            drawerState.close()
            navController.navigate(it) {
                popUpTo(navController.graph.startDestinationId)
                launchSingleTop = true
            }
        }
        notificationDestinationState.value = null
    }
    LaunchedEffect(drawerState) {
        snapshotFlow { drawerState.currentValue }.collect { value ->
            drawerPreferences.edit().putBoolean("open", value == DrawerValue.Open).apply()
        }
    }
    val scope = rememberCoroutineScope()
    var currentRoute by remember { mutableStateOf(Screen.Home.route) }
    var topBarTitle by remember { mutableStateOf(Screen.Home.title) }

    LaunchedEffect(adminAppSettingsState.value.notificationsEnabled) {
        NotificationHelper.applyAdminNotificationPolicy(
            context,
            adminAppSettingsState.value.notificationsEnabled
        )
    }

    DisposableEffect(navController) {
    val listener = androidx.navigation.NavController.OnDestinationChangedListener { _, destination, _ ->
        currentRoute = destination.route ?: Screen.Home.route
        val foundTab = appTabsState.find {
            (if (it.id == "bible_tab") "bible" else (it.systemRoute ?: "custom_tab/${it.id}")) == currentRoute
        }
        topBarTitle = foundTab?.title ?: "MIC Rhema"
    }
    navController.addOnDestinationChangedListener(listener)
    onDispose { navController.removeOnDestinationChangedListener(listener) }
}

LaunchedEffect(loggedInMemberState.value?.id, currentRoute) {
    if (loggedInMemberState.value == null && currentRoute == Screen.Profile.route) {
        if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
            navController.navigate(Screen.Home.route) {
                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                launchSingleTop = true
            }
        }
    }
}

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Spacer(Modifier.height(16.dp))
                
                val member = loggedInMemberState.value
                val profileName = member?.name?.takeIf { it.isNotBlank() } ?: "Entrar"
                val profilePhone = if (member != null) "Meu Perfil" else "Solicite acesso para membros"
                val initial = if (member != null && member.name.isNotBlank()) member.name.firstOrNull()?.toString()?.uppercase() ?: "?" else "👤"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val route = if (member != null) Screen.Profile.route else Screen.Members.route
                            navController.navigate(route) {
                                popUpTo(navController.graph.startDestinationId)
                                launchSingleTop = true
                            }
                            scope.launch { drawerState.close() }
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (member != null) {
                            BiblicalAvatarWithBadge(
                                avatar = biblicalAvatarForId(member.avatarId),
                                badge = biblicalBadgeForId(member.equippedBadgeId),
                                contentDescription = "Avatar bíblico de ${member.name} com emblema equipado",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (initial == "👤") {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = initial,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(16.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profileName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = profilePhone,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.KeyboardArrowRight,
                        contentDescription = "Ver Perfil",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                if (drawerState.isOpen) {
                    DrawerBadgesSection(member = member)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                
                val groupsMapping = remember {
                    listOf(
                        "CONTEÚDO" to listOf("Início", "Bíblia", "Devocionais", "Cursos IBR", "Mídia", "Planos"),
                        "Comunidade" to listOf("Pedidos de Oração", "Membros", "Equipe"),
                        "Igreja" to listOf("Cultos", "Dízimos e Ofertas"),
                        "Sistema" to listOf("Configurações", "Sobre"),
                        "Administração" to listOf("Área ADM")
                    )
                }
                var expandedGroups by remember(drawerPreferences) {
                    mutableStateOf(drawerPreferences.getStringSet("expanded_groups", setOf("CONTEÚDO"))!!.toSet())
                }
                
                val groupedItems = remember(drawerItems, groupsMapping) {
                    drawerItems.groupBy { item ->
                        groupsMapping.find { it.second.contains(item.title) }?.first ?: "CONTEÚDO"
                    }.toSortedMap(compareBy { key -> 
                        groupsMapping.indexOfFirst { it.first == key }
                    })
                }
                
                groupedItems.forEach { (groupName, items) ->
                    val isExpanded = expandedGroups.contains(groupName)
                    val groupIcon = when (groupName) {
                        "CONTEÚDO" -> androidx.compose.material.icons.Icons.Default.List
                        "Comunidade" -> androidx.compose.material.icons.Icons.Default.People
                        "Igreja" -> androidx.compose.material.icons.Icons.Default.Church
                        "Sistema" -> androidx.compose.material.icons.Icons.Default.Settings
                        "Administração" -> androidx.compose.material.icons.Icons.Default.Lock
                        else -> androidx.compose.material.icons.Icons.Default.List
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedGroups = if (isExpanded) {
                                    expandedGroups - groupName
                                } else {
                                    expandedGroups + groupName
                                }
                                drawerPreferences.edit().putStringSet("expanded_groups", expandedGroups).apply()
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = groupIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Text(
                                text = groupName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = if (isExpanded) androidx.compose.material.icons.Icons.Default.KeyboardArrowUp else androidx.compose.material.icons.Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Recolher" else "Expandir",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isExpanded,
                        enter = androidx.compose.animation.expandVertically(animationSpec = tween(140)) + androidx.compose.animation.fadeIn(animationSpec = tween(100)),
                        exit = androidx.compose.animation.shrinkVertically(animationSpec = tween(120)) + androidx.compose.animation.fadeOut(animationSpec = tween(90))
                    ) {
                        Column {
                            items.forEach { item ->
                                val route = if (item.id == "bible_tab") "bible" else (item.systemRoute ?: "custom_tab/${item.id}")
                                val itemIcon = when (item.title) {
                                    "Bíblia" -> androidx.compose.material.icons.Icons.Default.MenuBook
                                    "Devocionais" -> androidx.compose.material.icons.Icons.Default.Book
                                    "Cursos IBR" -> androidx.compose.material.icons.Icons.Default.School
                                    "Mídia" -> androidx.compose.material.icons.Icons.Default.PlayCircle
                                    "Pedidos de Oração" -> androidx.compose.material.icons.Icons.Default.VolunteerActivism
                                    "Membros" -> androidx.compose.material.icons.Icons.Default.Group
                                    "Equipe" -> androidx.compose.material.icons.Icons.Default.Badge
                                    "Dízimos e Ofertas" -> androidx.compose.material.icons.Icons.Default.Favorite
                                    "Configurações" -> androidx.compose.material.icons.Icons.Default.Settings
                                    "Sobre" -> androidx.compose.material.icons.Icons.Default.Info
                                    "Área ADM" -> androidx.compose.material.icons.Icons.Default.AdminPanelSettings
                                    else -> getIconFromName(item.iconName)
                                }
                                NavigationDrawerItem(
                                    icon = { Icon(itemIcon, contentDescription = null) },
                                    label = { Text(item.title) },
                                    selected = currentRoute == route,
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                                        unselectedContainerColor = Color.Transparent,
                                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    onClick = {
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.startDestinationId)
                                            launchSingleTop = true
                                        }
                                        scope.launch { drawerState.close() }
                                    },
                                    modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                }

                DrawerVersionFooter(
                    onOpenUpdate = {
                        navController.navigate(Screen.About.route) {
                            popUpTo(navController.graph.startDestinationId)
                            launchSingleTop = true
                        }
                        scope.launch { drawerState.close() }
                    }
                )
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (!isCompact) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    }
                ) {
                    bottomBarItems.forEach { item ->
                        val route = if (item.id == "bible_tab") "bible" else (item.systemRoute ?: "custom_tab/${item.id}")
                        NavigationRailItem(
                            icon = { Icon(getIconFromName(item.iconName), contentDescription = null) },
                            label = { Text(item.title) },
                            selected = currentRoute == route,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.startDestinationId)
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!isImeVisible && currentRoute != Screen.Admin.route) {
                        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                            PersistentAudioPlayerBar()
                            if (isCompact) {
                                FloatingNavigationBar(
                                    items = bottomBarItems,
                                    currentRoute = currentRoute,
                                    onNavigate = { route ->
                                        navController.navigate(route) {
                                            popUpTo(navController.graph.startDestinationId)
                                            launchSingleTop = true
                                        }
                                    },
                                    onMenuClick = { scope.launch { drawerState.open() } }
                                )
                            }
                        }
                    }
                }
            ) { paddingValues ->
            Column(modifier = Modifier.padding(paddingValues).consumeWindowInsets(paddingValues).imePadding().fillMaxSize()) {
                if (RemoteConfigManager.showWarningBanner.value && RemoteConfigManager.warningBannerText.value.isNotBlank()) {
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (RemoteConfigManager.promoLinkUrl.value.isNotBlank()) {
                                try {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(RemoteConfigManager.promoLinkUrl.value))
                                    context.startActivity(intent)
                                } catch (e: Exception) { e.printStackTrace() }
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = RemoteConfigManager.warningBannerText.value,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (RemoteConfigManager.promoLinkUrl.value.isNotBlank()) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open Link",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
                
                NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                enterTransition = {
                    slideIntoContainer(androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(180)) + fadeIn(animationSpec = tween(160))
                },
                exitTransition = {
                    slideOutOfContainer(androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Left, animationSpec = tween(180)) + fadeOut(animationSpec = tween(160))
                },
                popEnterTransition = {
                    slideIntoContainer(androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(180)) + fadeIn(animationSpec = tween(160))
                },
                popExitTransition = {
                    slideOutOfContainer(androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection.Right, animationSpec = tween(180)) + fadeOut(animationSpec = tween(160))
                }
            ) {
                composable(Screen.Home.route) { HomeScreenWithLive(onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } }) }
                composable(
                    route = "${Screen.Devotionals.route}?id={id}",
                    arguments = listOf(navArgument("id") { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null })
                ) { backStackEntry ->
                    DevotionalsScreen(initialDevotionalId = backStackEntry.arguments?.getString("id"))
                }
                composable("devotionals") { DevotionalsScreen() }
                composable("services?id={id}", arguments = listOf(navArgument("id") { nullable = true; defaultValue = null })) { entry ->
                    ServicesScreen(initialServiceId = entry.arguments?.getString("id"))
                }
                composable("prayer?request={request}", arguments = listOf(navArgument("request") { nullable = true; defaultValue = null })) { entry ->
                    PrayerScreen(initialRequestId = entry.arguments?.getString("request"))
                }
                composable(Screen.Members.route) { MembersScreen() }
                composable(Screen.Ibr.route) { 
                    IbrMainScreen(
                        onNavigateToCourse = { courseId -> navController.navigate("ibr_course/$courseId") },
                        onNavigateToLesson = { courseId, chapterId ->
                            navController.navigate("ibr_lesson/${android.net.Uri.encode(courseId)}/${android.net.Uri.encode(chapterId)}")
                        }
                    ) 
                }
                composable(Screen.Discipulado.route) {
                    DiscipuladoScreen(
                        onOpenPdf = { pdf -> navController.navigate("discipulado_pdf/${pdf.id}") }
                    )
                }
                composable("discipulado_pdf/{pdfId}") { backStackEntry ->
                    val pdfId = backStackEntry.arguments?.getString("pdfId") ?: return@composable
                    DiscipuladoPdfReaderScreen(pdfId = pdfId, onBack = { navController.popBackStack() })
                }
                
                composable("ibr_course/{courseId}") { backStackEntry ->
                    val courseId = backStackEntry.arguments?.getString("courseId") ?: return@composable
                    NotificationIbrDestination(
                        courseId = courseId,
                        onBack = { navController.popBackStack() },
                        onNavigateToCourse = { navController.navigate("ibr_course/$it") },
                        onNavigateToLesson = { cid, chid -> navController.navigate("ibr_lesson/$cid/$chid") }
                    )
                }
                
                composable("ibr_lesson/{courseId}/{chapterId}") { backStackEntry ->
                    val courseId = backStackEntry.arguments?.getString("courseId") ?: return@composable
                    val chapterId = backStackEntry.arguments?.getString("chapterId") ?: return@composable
                    NotificationIbrDestination(
                        courseId = courseId,
                        chapterId = chapterId,
                        onBack = { navController.popBackStack() },
                        onNavigateToCourse = { navController.navigate("ibr_course/$it") },
                        onNavigateToLesson = { cid, chid -> navController.navigate("ibr_lesson/$cid/$chid") }
                    )
                }
                composable("equipe") { TeamScreen() }
                composable("team") { TeamScreen() }
                composable(
                    route = "plans?theme={theme}&planId={planId}",
                    arguments = listOf(
                        navArgument("planId") { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("theme") {
                            type = androidx.navigation.NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                ) { backStackEntry ->
                    val theme = backStackEntry.arguments?.getString("theme")
                    PlansScreen(initialThemeName = theme, initialPlanId = backStackEntry.arguments?.getString("planId"), onNavigateToBible = { book, chap, verse, version ->
                        navController.navigate(YouVersionLinks.internalRoute(book, chap, version, verse))
                    })
                }
                composable(Screen.About.route) { AboutScreen() }
                composable(Screen.Donations.route) { DonationsScreen() }
                composable(Screen.Settings.route) {
                    SettingsScreen(onNavigateProfile = { navController.navigate(Screen.Profile.route) })
                }
                composable(
                    route = "${Screen.Content.route}?type={type}&id={id}",
                    arguments = listOf(
                        navArgument("type") { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null },
                        navArgument("id") { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null }
                    )
                ) { backStackEntry ->
                    val type = backStackEntry.arguments?.getString("type")
                    val id = backStackEntry.arguments?.getString("id")
                    ContentScreen(initialType = type, initialId = id)
                }
                composable("admin?section={section}", arguments = listOf(navArgument("section") { nullable = true; defaultValue = null })) { entry ->
                    AdminScreen(initialSection = entry.arguments?.getString("section"))
                }
        composable(Screen.Profile.route) {
            ProfileScreen(
                onNavigateBack = { navController.popBackStack() },
                onLoggedOut = {
                    if (!navController.popBackStack(Screen.Home.route, inclusive = false)) {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
                composable("news_list") { NewsListScreen(
                    onNavigateToDetail = { id -> navController.navigate("news_detail/$id") },
                    onBack = { navController.popBackStack() }
                ) }
                composable(
                    route = "news_detail/{id}",
                    arguments = listOf(navArgument("id") { type = androidx.navigation.NavType.IntType })
                ) { backStackEntry ->
                    val id = backStackEntry.arguments?.getInt("id") ?: return@composable
                    NewsDetailScreen(
                        newsId = id,
                        onBack = { navController.popBackStack() },
                        onNavigateToBible = { book, chap, version ->
                            navController.navigate(YouVersionLinks.internalRoute(book, chap, version ?: "ARA"))
                        }
                    )
                }
                composable(
                    route = "bible?book={book}&chapter={chapter}&version={version}",
                    arguments = listOf(
                        navArgument("book") { nullable = true; defaultValue = null },
                        navArgument("chapter") { nullable = true; defaultValue = null },
                        navArgument("version") { nullable = true; defaultValue = null }
                    )
                ) { backStackEntry ->
                    val book = backStackEntry.arguments?.getString("book")
                    val chapter = backStackEntry.arguments?.getString("chapter")?.toIntOrNull()
                    val version = backStackEntry.arguments?.getString("version")?.takeIf { it.isNotBlank() }
                    BibleScreen(
                        initialBook = book,
                        initialChapter = chapter,
                        initialVersion = version,
                        onOpenBible = { selectedBook, selectedChapter, selectedVersion, selectedVerse ->
                            navController.navigate(
                                YouVersionLinks.internalRoute(
                                    selectedBook,
                                    selectedChapter,
                                    selectedVersion,
                                    selectedVerse
                                )
                            )
                        }
                    )
                }
                composable(
                    route = "bible_reader?book={book}&chapter={chapter}&version={version}&verse={verse}",
                    arguments = listOf(
                        navArgument("book") { nullable = true; defaultValue = null },
                        navArgument("chapter") { nullable = true; defaultValue = null },
                        navArgument("version") { nullable = true; defaultValue = "ARA" },
                        navArgument("verse") { nullable = true; defaultValue = null }
                    )
                ) { backStackEntry ->
                    BollsBibleScreen(
                        book = backStackEntry.arguments?.getString("book"),
                        chapter = backStackEntry.arguments?.getString("chapter")?.toIntOrNull(),
                        versionCode = backStackEntry.arguments?.getString("version"),
                        verse = backStackEntry.arguments?.getString("verse")?.toIntOrNull(),
                        onBack = { navController.popBackStack() },
                        onOpenChapter = { nextBook, nextChapter, nextVersion ->
                            navController.navigate(YouVersionLinks.internalRoute(nextBook, nextChapter, nextVersion))
                        },
                        onOpenComparison = { compareBook, compareChapter, compareVerse ->
                            navController.navigate("bible_compare?book=${android.net.Uri.encode(compareBook)}&chapter=$compareChapter&verse=$compareVerse")
                        },
                        onOpenReference = { referenceBook, referenceChapter, referenceVerse, referenceVersion ->
                            navController.navigate(YouVersionLinks.internalRoute(referenceBook, referenceChapter, referenceVersion, referenceVerse))
                        }
                    )
                }
                composable(
                    route = "bible_compare?book={book}&chapter={chapter}&verse={verse}",
                    arguments = listOf(
                        navArgument("book") { nullable = true; defaultValue = null },
                        navArgument("chapter") { nullable = true; defaultValue = null },
                        navArgument("verse") { nullable = true; defaultValue = null }
                    )
                ) { backStackEntry ->
                    BibleComparisonScreen(
                        initialBook = backStackEntry.arguments?.getString("book"),
                        initialChapter = backStackEntry.arguments?.getString("chapter")?.toIntOrNull(),
                        initialVerse = backStackEntry.arguments?.getString("verse")?.toIntOrNull(),
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(
                    route = "custom_tab/{id}",
                    arguments = listOf(androidx.navigation.navArgument("id") { type = androidx.navigation.NavType.StringType })
                ) { backStackEntry ->
                    val tabId = backStackEntry.arguments?.getString("id")
                    CustomTabScreen(tabId)
                }
            }
        }
        
        if (GlobalAudioPlayer.isExpanded.value) {
            ExpandedAudioPlayerModal()
        }

        badgeAwardNotificationState.value?.let { notification ->
            val awardMember = loggedInMemberState.value
            val awardAvatar = biblicalAvatarForId(awardMember?.avatarId ?: DEFAULT_BIBLICAL_AVATAR_ID)
            BadgeUnlockCelebration(
                notification = notification,
                avatar = awardAvatar,
                onOpenBadge = { badgeId ->
                    badgeUnlockFocusState.value = badgeId
                    badgeAwardNotificationState.value = null
                    navController.navigate(Screen.Profile.route) {
                        popUpTo(navController.graph.startDestinationId)
                        launchSingleTop = true
                    }
                },
                onDismiss = { badgeAwardNotificationState.value = null }
            )
        }
        }
        }
    }
}
