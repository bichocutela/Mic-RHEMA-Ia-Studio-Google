package com.aistudio.micrhema

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Composable
fun MemberProfileShowcaseDialog(
    member: MemberRequest,
    avatar: BiblicalAvatar = biblicalAvatarForId(member.avatarId),
    badge: BiblicalBadge = biblicalBadgeForId(member.equippedBadgeId),
    openDistinctivesDirectly: Boolean = false,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var showAll by remember(openDistinctivesDirectly) { mutableStateOf(openDistinctivesDirectly) }
    XpRewardManager.revision.value
    val distinctives = activeProfileCosmeticsForMember(context, "distintivo", badge.id, member.id)
    val ownedDistinctives = activeProfileCosmeticsForMember(context, "distintivo", badge.id, member.id, true)
    val frames = activeProfileCosmeticsForMember(context, "moldura", badge.id, member.id, true)
    val activeFrames = activeProfileCosmeticsForMember(context, "moldura", badge.id, member.id)
    val availableEffects = availableProfileLightEffects(context, member.id, badge.id)
    val selectedEffects = DistinctiveHighlightsStore.effects(member.id, availableEffects)
    var previewEffectId by remember(member.id, badge.id) { mutableStateOf<String?>(null) }
    val selectedFrame = DistinctiveHighlightsStore.frame(member.id, activeFrames)
    var previewDistinctiveId by remember(member.id, badge.id) { mutableStateOf<String?>(null) }
    var previewFrameId by remember(member.id, badge.id) { mutableStateOf<String?>(null) }
    var applying by remember(member.id) { mutableStateOf(false) }
    var applyError by remember(member.id) { mutableStateOf("") }
    var applyMessage by remember(member.id) { mutableStateOf("") }

    var activeKind by remember(member.id, badge.id) { mutableStateOf(ProfileShowcaseKind.DISTINCTIVE) }

    val availableIds = distinctives.map { it.id }

    LaunchedEffect(member.id, availableIds) {
        runCatching { DistinctiveCatalog.refresh() }
        DistinctiveHighlightsStore.load(context.applicationContext, member.id, availableIds)
    }

    val primaryDistinctive = DistinctiveHighlightsStore.primary(member.id, distinctives)
    val featuredIds = DistinctiveHighlightsStore.ids(member.id)
    val byId = ownedDistinctives.associateBy { it.id }
    val ordered = (featuredIds.mapNotNull(byId::get) + ownedDistinctives.filterNot { it.id in featuredIds }).distinctBy { it.id }
    val previewDistinctive = if (previewDistinctiveId == null) primaryDistinctive else byId[previewDistinctiveId]
    val previewFrame = if (previewFrameId == null) selectedFrame else frames.firstOrNull { it.id == previewFrameId }
    val previewEffects = if (previewEffectId == null) selectedEffects else availableEffects.filter { it.id == previewEffectId }.take(1)
    val pending = profileShowcaseChanges(
        draft = ProfileShowcaseSelections(previewDistinctiveId, previewFrameId, previewEffectId),
        saved = ProfileShowcaseSelections(primaryDistinctive?.id, selectedFrame?.id, selectedEffects.singleOrNull()?.id)
    )

    fun savePending() {
        if (applying || pending.isEmpty()) return
        applying = true
        applyError = ""
        applyMessage = ""
        val changes = pending.toList()
        scope.launch {
            var savedCount = 0
            try {
                for (change in changes) {
                    if (change.id.isEmpty()) {
                        DistinctiveHighlightsStore.clear(context.applicationContext, member.id, change.kind.storeKind)
                    } else when (change.kind) {
                        ProfileShowcaseKind.DISTINCTIVE -> {
                            val cosmetic = byId[change.id] ?: error("Este distintivo não está mais disponível.")
                            DistinctiveHighlightsStore.choose(context.applicationContext, member.id, cosmetic, badge.id)
                        }
                        ProfileShowcaseKind.FRAME -> {
                            val cosmetic = frames.firstOrNull { it.id == change.id } ?: error("Esta moldura não está mais disponível.")
                            DistinctiveHighlightsStore.choose(context.applicationContext, member.id, cosmetic, badge.id)
                        }
                        ProfileShowcaseKind.EFFECT -> {
                            val effect = availableEffects.firstOrNull { it.id == change.id } ?: error("Este efeito não está mais disponível.")
                            DistinctiveHighlightsStore.chooseEffect(context.applicationContext, member.id, effect, badge.id)
                        }
                    }
                    // Only reset a draft after its existing sync operation succeeds.
                    when (change.kind) {
                        ProfileShowcaseKind.DISTINCTIVE -> previewDistinctiveId = null
                        ProfileShowcaseKind.FRAME -> previewFrameId = null
                        ProfileShowcaseKind.EFFECT -> previewEffectId = null
                    }
                    savedCount++
                }
                applyMessage = "Preferências salvas e sincronizadas com sua conta."
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val reason = error.message ?: "Não foi possível salvar. Tente novamente."
                applyError = if (savedCount > 0) "Parte das escolhas foi salva. $reason" else reason
            } finally {
                applying = false
            }
        }
    }

    if (!openDistinctivesDirectly && !showAll) {
        val choices = listOf(ProfileShowcaseOption("", activeKind.noneLabel)) + when (activeKind) {
            ProfileShowcaseKind.DISTINCTIVE -> ordered.map { ProfileShowcaseOption(it.id, it.name, cosmetic = it) }
            ProfileShowcaseKind.FRAME -> frames.map { ProfileShowcaseOption(it.id, it.name, cosmetic = it) }
            ProfileShowcaseKind.EFFECT -> availableEffects.map { ProfileShowcaseOption(it.id, it.name, effect = it) }
        }
        val currentId = when (activeKind) {
            ProfileShowcaseKind.DISTINCTIVE -> previewDistinctiveId ?: primaryDistinctive?.id
            ProfileShowcaseKind.FRAME -> previewFrameId ?: selectedFrame?.id
            ProfileShowcaseKind.EFFECT -> previewEffectId ?: selectedEffects.singleOrNull()?.id
        }.orEmpty()

        Dialog(
            onDismissRequest = { if (!applying && pending.isEmpty()) onDismiss() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = !applying && pending.isEmpty(),
                dismissOnClickOutside = !applying && pending.isEmpty()
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight(.94f),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Personalizar perfil", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(member.name.ifBlank { "Meu perfil" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(enabled = !applying, onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = if (pending.isEmpty()) "Fechar" else "Cancelar alterações")
                            }
                        }
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            val columns = profileShowcaseColumns(maxWidth.value, LocalDensity.current.fontScale)
                            val avatarSize = if (maxHeight < 360.dp) 116.dp else 156.dp
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 8.dp)
                            ) {
                                item(key = "profile-preview") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text("Prévia do seu visual", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                            BiblicalAvatarWithBadge(
                                                avatar = avatar,
                                                badge = badge,
                                                ownerMemberId = member.id,
                                                previewPrimaryDistinctive = previewDistinctive,
                                                previewReaderBadge = false,
                                                previewPromiseFrame = false,
                                                previewLightEffects = previewEffects,
                                                previewDistinctives = listOfNotNull(previewFrame),
                                                modifier = Modifier.size(avatarSize),
                                                contentDescription = "Prévia do perfil com ${previewDistinctive?.name ?: "nenhum distintivo principal"} e ${previewFrame?.name ?: "nenhuma moldura"}"
                                            )
                                            Text("Toque nas opções para visualizar.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                                item(key = "profile-tabs") {
                                    val tabs: @Composable () -> Unit = {
                                        ProfileShowcaseKind.entries.forEach { kind ->
                                            Tab(
                                                selected = activeKind == kind,
                                                enabled = !applying,
                                                onClick = { activeKind = kind },
                                                text = { Text(kind.label, textAlign = TextAlign.Center) }
                                            )
                                        }
                                    }
                                    if (columns == 1) {
                                        ScrollableTabRow(selectedTabIndex = activeKind.ordinal, edgePadding = 0.dp, tabs = tabs)
                                    } else {
                                        TabRow(selectedTabIndex = activeKind.ordinal, tabs = tabs)
                                    }
                                }
                                item(key = "profile-category-title") {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(activeKind.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (choices.size == 1) "Nenhuma opção adicional disponível para este emblema."
                                            else "${choices.size - 1} disponíveis • Escolha uma opção",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                items(choices.chunked(columns), key = { row -> "${activeKind.name}:${row.first().id}" }) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        row.forEach { option ->
                                            ProfileShowcaseChoiceCard(
                                                option = option,
                                                selected = option.id == currentId,
                                                enabled = !applying,
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                                onClick = {
                                                    when (activeKind) {
                                                        ProfileShowcaseKind.DISTINCTIVE -> previewDistinctiveId = option.id.takeUnless { it == primaryDistinctive?.id.orEmpty() }
                                                        ProfileShowcaseKind.FRAME -> previewFrameId = option.id.takeUnless { it == selectedFrame?.id.orEmpty() }
                                                        ProfileShowcaseKind.EFFECT -> previewEffectId = option.id.takeUnless { it == selectedEffects.singleOrNull()?.id.orEmpty() }
                                                    }
                                                    applyError = ""
                                                    applyMessage = ""
                                                }
                                            )
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                                if (activeKind == ProfileShowcaseKind.DISTINCTIVE && ordered.isNotEmpty()) {
                                    item(key = "profile-featured") {
                                        OutlinedCard(Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Text("Meus destaques", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Escolha até 4 distintivos para aparecerem junto ao perfil.", style = MaterialTheme.typography.bodySmall)
                                                if (pending.isNotEmpty()) Text(
                                                    "Salve as alterações antes de editar os destaques.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                OutlinedButton(
                                                    enabled = !applying && pending.isEmpty(),
                                                    onClick = {
                                                        previewDistinctiveId = null
                                                        previewFrameId = null
                                                        previewEffectId = null
                                                        showAll = true
                                                    },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Escolher destaques") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (applying) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (applyMessage.isNotBlank()) Text(applyMessage, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                        if (applyError.isNotBlank()) Text(applyError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(enabled = !applying, onClick = onDismiss, modifier = Modifier.weight(1f)) {
                                Text(if (pending.isEmpty()) "Fechar" else "Cancelar")
                            }
                            Button(enabled = !applying && pending.isNotEmpty(), onClick = { savePending() }, modifier = Modifier.weight(1f)) {
                                Text(if (applying) "Salvando…" else "Salvar")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAll) {
        var selected by remember(featuredIds, availableIds, showAll) { mutableStateOf(featuredIds.filter { it in availableIds }.toSet()) }
        var saving by remember { mutableStateOf(false) }
        var primaryId by remember(member.id, primaryDistinctive?.id) { mutableStateOf(primaryDistinctive?.id.orEmpty()) }
        var choosingPrimary by remember { mutableStateOf(false) }
        var saveError by remember { mutableStateOf("") }
        fun closeDistinctives() {
            if (openDistinctivesDirectly) onDismiss() else showAll = false
        }
        AlertDialog(
            onDismissRequest = { if (!saving) closeDistinctives() },
            title = { Text("Meus distintivos") },
            text = {
                Column(modifier = Modifier.heightIn(max = 500.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Destaque principal", fontWeight = FontWeight.Bold)
                            Text("Escolha 1 distintivo para aparecer sobre o círculo escuro no seu avatar.", style = MaterialTheme.typography.bodySmall)
                            Box {
                                OutlinedButton(enabled = !saving, onClick = { choosingPrimary = true }, modifier = Modifier.fillMaxWidth()) {
                                    distinctives.firstOrNull { it.id == primaryId }?.let {
                                        DistinctiveImage(it, Modifier.size(32.dp))
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(distinctives.firstOrNull { it.id == primaryId }?.name ?: "Escolher distintivo")
                                }
                                DropdownMenu(expanded = choosingPrimary, onDismissRequest = { choosingPrimary = false }, modifier = Modifier.heightIn(max = 260.dp)) {
                                    DropdownMenuItem(text = { Text("Sem destaque principal") }, onClick = { primaryId = ""; choosingPrimary = false })
                                    distinctives.forEach { item ->
                                        DropdownMenuItem(
                                            text = { Text(item.name) },
                                            leadingIcon = { DistinctiveImage(item, Modifier.size(28.dp)) },
                                            onClick = { primaryId = item.id; choosingPrimary = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "Escolha até 4 para aparecerem como destaque na Home, no Drawer e no seu perfil.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                        items(distinctives, key = { it.id }) { item ->
                            val checked = item.id in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !saving && (checked || selected.size < 4)) {
                                        selected = if (checked) selected - item.id else selected + item.id
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DistinctiveImage(item, Modifier.size(44.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(item.name, Modifier.weight(1f))
                                Checkbox(
                                    checked = checked,
                                    enabled = !saving && (checked || selected.size < 4),
                                    onCheckedChange = { value ->
                                        selected = if (value) selected + item.id else selected - item.id
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "${selected.count { it in availableIds }}/4 abaixo do avatar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (saveError.isNotBlank()) Text(saveError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { closeDistinctives() }) { Text("Cancelar") }
            },
            confirmButton = {
                Button(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            saveError = ""
                            runCatching {
                                DistinctiveHighlightsStore.save(
                                    context.applicationContext, member.id,
                                    selected.filter { it in availableIds },
                                    primaryId.takeIf { it in availableIds }.orEmpty()
                                )
                            }.onSuccess { closeDistinctives() }
                                .onFailure { saveError = "Não foi possível salvar os destaques. Tente novamente." }
                            saving = false
                        }
                    }
                ) { Text(if (saving) "Salvando…" else "Usar em destaque") }
            }
        )
    }
}

private data class ProfileShowcaseOption(
    val id: String,
    val label: String,
    val cosmetic: AdminProfileCosmetic? = null,
    val effect: AdminLightEffect? = null
)

@Composable
private fun ProfileShowcaseChoiceCard(
    option: ProfileShowcaseOption,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.padding(10.dp).heightIn(min = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(54.dp), contentAlignment = Alignment.Center) {
                when {
                    option.cosmetic != null -> DistinctiveImage(option.cosmetic, Modifier.size(52.dp))
                    option.effect != null -> {
                        val color = remember(option.effect.colorHex) {
                            runCatching { Color(android.graphics.Color.parseColor(option.effect.colorHex)) }.getOrDefault(Color(0xFFFFD76A))
                        }
                        Icon(Icons.Default.Star, contentDescription = null, tint = color, modifier = Modifier.size(42.dp))
                    }
                    else -> Icon(Icons.Default.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
                }
                if (selected) Surface(
                    modifier = Modifier.align(Alignment.TopEnd),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.padding(3.dp).size(14.dp))
                }
            }
            Text(
                option.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center
            )
        }
    }
}
