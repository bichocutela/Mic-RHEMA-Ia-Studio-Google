package com.aistudio.micrhema

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp


enum class AdminSection {
    DASHBOARD,
    DEVOTIONALS, NEWS, MEDIA, PLANS, IBR, DISCIPULADO,
    SERVICES, BANNERS, LIVE, DONATIONS, PRAYERS,
    MEMBERS, MEMBER_CENTRAL, PROFILES, TEAM,
    TABS, SETTINGS, ABOUT
}

@Composable
fun AdminDashboard(
    onNavigate: (AdminSection) -> Unit,
    onNewDevotional: () -> Unit,
    paddingValues: PaddingValues
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        // Sempre reabrir a leitura remota ao entrar no dashboard, sem usar estado local.
        MemberManager.syncFromFirestore(context)
        PrayerRepository.startAdminListener()
    }
    val adminUiPrefs = remember { context.getSharedPreferences("micrhema_admin_ui", android.content.Context.MODE_PRIVATE) }
    val approvedCount = memberRequestsState.count { it.isApproved || it.status == "aprovado" }
    val pendingCount = memberRequestsState.count { !it.isApproved && it.status != "aprovado" }
    val ibrCount = memberRequestsState.count { it.isIbr }
    val mediaCount = contentBooksState.size + contentAudiosState.size + contentVideosState.size + contentAlbumsState.size
    val pendingPrayerCount = prayerRequestsState.count { it.status != "respondida" && it.answeredAt <= 0L }
    var contentExpanded by remember { mutableStateOf(adminUiPrefs.getBoolean("category_content", false)) }
    var teachingExpanded by remember { mutableStateOf(adminUiPrefs.getBoolean("category_teaching", false)) }
    var churchExpanded by remember { mutableStateOf(adminUiPrefs.getBoolean("category_church", false)) }
    var membersExpanded by remember { mutableStateOf(adminUiPrefs.getBoolean("category_members", false)) }
    var systemExpanded by remember { mutableStateOf(adminUiPrefs.getBoolean("category_system", false)) }
    var xpShopTab by remember { mutableStateOf<Int?>(null) }
    var showAllShortcuts by remember { mutableStateOf(false) }
    var showCustomize by remember { mutableStateOf(false) }
    var pinned by remember {
        mutableStateOf(AdminDashboardPresentation.normalize(
            adminUiPrefs.getString("dashboard_shortcuts_v1", null)?.split(",").orEmpty()))
    }

    val shortcuts = listOf(
        AdminDashboardShortcut("prayers", "Pedidos de oração", Icons.Default.VolunteerActivism) { onNavigate(AdminSection.PRAYERS) },
        AdminDashboardShortcut("members", "Aprovar membros", Icons.Default.PersonAdd) { onNavigate(AdminSection.MEMBERS) },
        AdminDashboardShortcut("devotional", "Novo devocional", Icons.Default.Book, onNewDevotional),
        AdminDashboardShortcut("banners", "Novo destaque", Icons.Default.ViewCarousel) { onNavigate(AdminSection.BANNERS) },
        AdminDashboardShortcut("news", "Nova notícia", Icons.Default.Article) { onNavigate(AdminSection.NEWS) },
        AdminDashboardShortcut("media", "Adicionar mídia", Icons.Default.CloudUpload) { onNavigate(AdminSection.MEDIA) },
        AdminDashboardShortcut("services", "Atualizar culto", Icons.Default.Event) { onNavigate(AdminSection.SERVICES) },
        AdminDashboardShortcut("ibr", "Cursos e certificados IBR", Icons.Default.School) { onNavigate(AdminSection.IBR) },
        AdminDashboardShortcut("xp", "Loja XP", Icons.Default.CardGiftcard) { xpShopTab = 0 },
        AdminDashboardShortcut("redemptions", "Resgates XP", Icons.Default.ReceiptLong) { xpShopTab = 1 },
        AdminDashboardShortcut("profiles", "Perfis dos membros", Icons.Default.AccountBox) { onNavigate(AdminSection.PROFILES) },
        AdminDashboardShortcut("settings", "Configurações globais", Icons.Default.Settings) { onNavigate(AdminSection.SETTINGS) }
    ).associateBy { it.id }

    val initialXpTab = xpShopTab
    if (initialXpTab != null) {
        BackHandler { xpShopTab = null }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            TextButton(onClick = { xpShopTab = null }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Default.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Voltar ao Painel Administrativo")
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AdminXpShopScreen(initialTab = initialXpTab)
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = paddingValues.calculateTopPadding() + 10.dp,
            bottom = paddingValues.calculateBottomPadding() + 12.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            AdminHeader(
                pendingCount = pendingCount,
                onMembersClick = { onNavigate(AdminSection.MEMBERS) }
            )
        }

        if (pendingPrayerCount > 0) {
            item {
                AdminPrayerPriorityCard(count = pendingPrayerCount, onClick = { onNavigate(AdminSection.PRAYERS) })
            }
        }

        if (pendingCount > 0) {
            item {
                AdminAttentionCard(
                    message = if (pendingCount == 1) "1 solicitação aguarda aprovação" else "$pendingCount solicitações aguardam aprovação",
                    actionText = "Revisar membros agora",
                    icon = Icons.Default.PriorityHigh,
                    onClick = { onNavigate(AdminSection.MEMBERS) }
                )
            }
        }
        if (pendingCount == 0 && pendingPrayerCount == 0) {
            item { AdminStatusCard("Sem pendências de membros e oração", "Os demais módulos estão disponíveis abaixo.") }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ações rápidas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Seus quatro atalhos neste aparelho.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { showCustomize = true }) { Text("Personalizar") }
            }
            AdminShortcutGrid(pinned.mapNotNull(shortcuts::get))
            TextButton(onClick = { showAllShortcuts = !showAllShortcuts }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showAllShortcuts) "Recolher outras ações" else "Mais ações")
                Icon(if (showAllShortcuts) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            if (showAllShortcuts) AdminShortcutGrid(AdminDashboardPresentation.remaining(pinned).mapNotNull(shortcuts::get))
        }

        item {
            AdminSectionHeading(
                title = "Resumo do ministério",
                subtitle = "Acompanhe o que precisa da sua atenção hoje."
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminAdaptivePair(
                    first = { modifier -> AdminOverviewCard(
                        title = "Pendentes",
                        value = pendingCount.toString(),
                        icon = Icons.Default.Warning,
                        accent = MaterialTheme.colorScheme.error,
                        onClick = { onNavigate(AdminSection.MEMBERS) },
                        modifier = modifier
                    ) },
                    second = { modifier -> AdminOverviewCard(
                        title = "Aprovados",
                        value = approvedCount.toString(),
                        icon = Icons.Default.CheckCircle,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigate(AdminSection.MEMBERS) },
                        modifier = modifier
                    ) }
                )
                AdminAdaptivePair(
                    first = { modifier -> AdminOverviewCard(
                        title = "Alunos IBR",
                        value = ibrCount.toString(),
                        icon = Icons.Default.School,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { onNavigate(AdminSection.IBR) },
                        modifier = modifier
                    ) },
                    second = { modifier -> AdminOverviewCard(
                        title = "Itens de mídia",
                        value = mediaCount.toString(),
                        icon = Icons.Default.PlayCircle,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { onNavigate(AdminSection.MEDIA) },
                        modifier = modifier
                    ) }
                )
            }
        }

        item { AdminSectionHeading(title = "Módulos administrativos", subtitle = "Gerencie o conteúdo e a estrutura do MIC Rhema.") }

        item { AdminCategoryTitle("CONTEÚDO", contentExpanded) { contentExpanded = !contentExpanded; adminUiPrefs.edit().putBoolean("category_content", contentExpanded).apply() } }
        if (contentExpanded) {
            item { AdminMenuItem("Devocionais", "Mensagens e reflexões", Icons.Default.Book, { onNavigate(AdminSection.DEVOTIONALS) }) }
            item { AdminMenuItem("Notícias", "Informativos e avisos", Icons.Default.Article, { onNavigate(AdminSection.NEWS) }) }
            item { AdminMenuItem("Mídia", "Áudios, vídeos, livros e álbuns", Icons.Default.PlayArrow, { onNavigate(AdminSection.MEDIA) }) }
            item { AdminMenuItem("Planos Bíblicos", "Planos e jornadas de leitura", Icons.Default.MenuBook, { onNavigate(AdminSection.PLANS) }) }
            item { AdminMenuItem("Discipulado", "Biblioteca pública de estudos em PDF", Icons.Default.PictureAsPdf, { onNavigate(AdminSection.DISCIPULADO) }) }
        }

        item { AdminCategoryTitle("ENSINO", teachingExpanded) { teachingExpanded = !teachingExpanded; adminUiPrefs.edit().putBoolean("category_teaching", teachingExpanded).apply() } }
        if (teachingExpanded) {
            item { AdminMenuItem("Instituto Bíblico Rhema", "Cursos e formação bíblica", Icons.Default.WorkspacePremium, { onNavigate(AdminSection.IBR) }) }
        }

        item { AdminCategoryTitle("IGREJA", churchExpanded) { churchExpanded = !churchExpanded; adminUiPrefs.edit().putBoolean("category_church", churchExpanded).apply() } }
        if (churchExpanded) {
            item { AdminMenuItem("Cultos", "Agenda e programação", Icons.Default.Event, { onNavigate(AdminSection.SERVICES) }) }
            item { AdminMenuItem("Destaques", "Banners e eventos da tela inicial", Icons.Default.ViewCarousel, { onNavigate(AdminSection.BANNERS) }) }
            item { AdminMenuItem("Transmissão ao vivo", "Automático pelo YouTube e modo manual", Icons.Default.LiveTv, { onNavigate(AdminSection.LIVE) }) }
            item { AdminMenuItem("Dízimos e Ofertas", "Contas, PIX e informações", Icons.Default.MonetizationOn, { onNavigate(AdminSection.DONATIONS) }) }
            item { AdminMenuItem("Pedidos de Oração", "Fila pastoral e histórico de orações", Icons.Default.VolunteerActivism, { onNavigate(AdminSection.PRAYERS) }) }
            item { AdminMenuItem("Equipe", "Líderes, pastores e ministérios", Icons.Default.Groups, { onNavigate(AdminSection.TEAM) }) }
        }

        item { AdminCategoryTitle("MEMBROS", membersExpanded) { membersExpanded = !membersExpanded; adminUiPrefs.edit().putBoolean("category_members", membersExpanded).apply() } }
        if (membersExpanded) {
            item { AdminMenuItem("Membros", "Aprovações e permissões", Icons.Default.People, { onNavigate(AdminSection.MEMBERS) }) }
            item { AdminMenuItem("Central de Membros", "Publicações reservadas e liberação pastoral", Icons.Default.Article, { onNavigate(AdminSection.MEMBER_CENTRAL) }) }
            item { AdminMenuItem("Perfis dos Membros", "Dados e informações dos usuários", Icons.Default.AccountBox, { onNavigate(AdminSection.PROFILES) }) }
            item { AdminMenuItem("Loja XP", "Recompensas, estoque e itens da Jornada", Icons.Default.CardGiftcard, { xpShopTab = 0 }) }
            item { AdminMenuItem("Resgates XP", "Consultar solicitações e entregas", Icons.Default.ReceiptLong, { xpShopTab = 1 }) }
        }

        item { AdminCategoryTitle("SISTEMA", systemExpanded) { systemExpanded = !systemExpanded; adminUiPrefs.edit().putBoolean("category_system", systemExpanded).apply() } }
        if (systemExpanded) {
            item { AdminMenuItem("Abas do Aplicativo", "Organização dos atalhos e seções", Icons.Default.Tab, { onNavigate(AdminSection.TABS) }) }
            item { AdminMenuItem("Configurações", "Preferências gerais do aplicativo", Icons.Default.Settings, { onNavigate(AdminSection.SETTINGS) }) }
            item { AdminMenuItem("Sobre", "Informações institucionais", Icons.Default.Info, { onNavigate(AdminSection.ABOUT) }) }
        }
    }
    if (showCustomize) {
        var draft by remember { mutableStateOf(pinned) }
        AlertDialog(
            onDismissRequest = { showCustomize = false },
            title = { Text("Personalizar ações rápidas") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text("Escolha quatro atalhos (${draft.size}/4). As demais ações continuam disponíveis.",
                        style = MaterialTheme.typography.bodyMedium)
                    AdminDashboardPresentation.available.forEach { id ->
                        val shortcut = shortcuts[id] ?: return@forEach
                        val selected = id in draft
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable(enabled = selected || draft.size < 4) {
                                draft = AdminDashboardPresentation.toggle(draft, id)
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = selected, enabled = selected || draft.size < 4,
                                onCheckedChange = { draft = AdminDashboardPresentation.toggle(draft, id) })
                            Icon(shortcut.icon, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(shortcut.title, modifier = Modifier.weight(1f))
                        }
                    }
                    TextButton(onClick = { draft = AdminDashboardPresentation.defaults }) { Text("Restaurar padrão") }
                }
            },
            confirmButton = {
                TextButton(enabled = draft.size == 4, onClick = {
                    pinned = AdminDashboardPresentation.normalize(draft)
                    adminUiPrefs.edit().putString("dashboard_shortcuts_v1", pinned.joinToString(",")).apply()
                    showCustomize = false
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { showCustomize = false }) { Text("Cancelar") } }
        )
    }

}

private data class AdminDashboardShortcut(val id: String, val title: String, val icon: ImageVector, val open: () -> Unit)

@Composable
private fun AdminShortcutGrid(shortcuts: List<AdminDashboardShortcut>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 300.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shortcuts.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { item ->
                        AdminQuickActionCard(item.title, item.icon, item.open, Modifier.weight(1f))
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
fun AdminHeader(pendingCount: Int = 0, onMembersClick: (() -> Unit)? = null) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(60.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.mic_rhema_church_logo),
                    contentDescription = "Logo do Ministério Igreja de Cristo Rhema",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(4.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Painel Administrativo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text("MIC Rhema • visão geral", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
            }
            if (pendingCount > 0 && onMembersClick != null) {
                IconButton(onClick = onMembersClick) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = "Ver pendências", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
fun AdminSectionHeading(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AdminOverviewCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(modifier = Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.14f), modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun AdminQuickActionCard(title: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)),
        modifier = modifier.heightIn(min = 56.dp).clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(7.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
fun AdminStatusCard(message: String, description: String) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Column {
                Text(message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
            }
        }
    }
}

@Composable
fun AdminAttentionCard(message: String, actionText: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(actionText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Abrir pendências", tint = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
fun AdminCategoryTitle(title: String, expanded: Boolean = true, onToggle: () -> Unit = {}) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth().animateContentSize().clickable { onToggle() }
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) "Recolher $title" else "Expandir $title", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun AdminEmptyState(title: String, description: String) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AdminMenuItem(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(modifier = Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(9.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Abrir $title", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}


@Composable
fun AdminStatusChip(text: String, positive: Boolean = true) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (positive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (positive) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AdminPrayerPriorityCard(count: Int, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(Icons.Default.VolunteerActivism, contentDescription = null, tint = MaterialTheme.colorScheme.onError, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Oração Pendente", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    if (count == 1) "1 novo pedido aguarda oração" else "$count pedidos aguardam oração",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.82f)
                )
            }
            Surface(shape = RoundedCornerShape(99.dp), color = MaterialTheme.colorScheme.surface) {
                Text(count.toString(), modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ChevronRight, contentDescription = "Abrir pedidos de oração", tint = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}