package com.aistudio.micrhema

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TeamScreen() {
    var selectedCategory by remember { mutableStateOf("Todos") }
    val categories = teamCategoryLabels(teamMembersState.map { it.category })
    LaunchedEffect(categories) {
        if (categories.none { it.equals(selectedCategory, ignoreCase = true) }) selectedCategory = "Todos"
    }
    val canEdit = adminAuthenticatedState.value || loggedInMemberState.value?.isAdmin == true
    
    var editingMember by remember { mutableStateOf<TeamMember?>(null) }
    val coroutineScope = rememberCoroutineScope()
    
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    if (editingMember != null && canEdit) {
        TeamMemberDialog(
            member = editingMember,
            onDismiss = { editingMember = null },
            onSave = { newMember ->
                saveTeamMember(newMember)
                editingMember = null
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Nossa Equipe",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory.equals(category, ignoreCase = true),
                        onClick = { selectedCategory = category },
                        label = { Text(category) }
                    )
                }
            }

            AnimatedVisibility(
                visible = isVisible,
                enter = fadeIn(tween(600)) + androidx.compose.animation.slideInVertically(initialOffsetY = { it / 8 }, animationSpec = tween(600)),
                modifier = Modifier.fillMaxSize()
            ) {
                val filteredMembers = teamMembersState.filter {
                    matchesTeamCategory(it.category, selectedCategory)
                }.sortedBy { it.order }
                if (filteredMembers.isEmpty()) Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("Nenhuma pessoa cadastrada nesta categoria.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                } else LazyVerticalGrid(
                    columns = GridCells.Adaptive(140.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 64.dp)
                ) {
                    items(filteredMembers, key = { it.id }) { member ->
                        TeamMemberCard(
                            member = member,
                            modifier = Modifier.animateItem(tween(300)),
                            onEditClick = { if (canEdit) editingMember = member }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EditTeamSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<TeamMember?>(null) }
    val coroutineScope = rememberCoroutineScope()
    
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    var deleteCandidate by remember { mutableStateOf<TeamMember?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf("") }
    if (showAddDialog || editingMember != null) {
        TeamMemberDialog(
            member = editingMember,
            onDismiss = { showAddDialog = false; editingMember = null },
            onSave = { newMember ->
                saveTeamMember(newMember)
                showAddDialog = false
                editingMember = null
            }
        )
    }
    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { if (!deleting) deleteCandidate = null },
            title = { Text("Excluir membro da equipe?") },
            text = { Column { Text(candidate.name); if (deleteError.isNotBlank()) Text(deleteError, color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(enabled = !deleting, onClick = { deleteCandidate = null }) { Text("Cancelar") } },
            confirmButton = {
                Button(enabled = !deleting, onClick = {
                    deleting = true
                    deleteError = ""
                    coroutineScope.launch {
                        try {
                            check(BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) { "O serviço da equipe está indisponível." }
                            Firebase.firestore.collection("equipe").document(candidate.id).delete().await()
                            deleteCandidate = null
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) { deleteError = error.message ?: "Não foi possível excluir o membro." }
                        finally { deleting = false }
                    }
                }) { Text(if (deleting) "Excluindo…" else "Excluir") }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        AdminActionHeader(
            title = "Gerenciar Equipe",
            actionText = "Adicionar Membro",
            onAction = { showAddDialog = true }
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(teamMembersState.sortedBy { it.order }) { member ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(member.imageUrl.takeIf { it.isNotBlank() } ?: "https://ui-avatars.com/api/?name=${member.name.replace(" ", "+")}&background=random")
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.name, fontWeight = FontWeight.Bold)
                            if (member.role.isNotBlank()) Text(member.role, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { editingMember = member }) {
                            Icon(Icons.Default.Edit, contentDescription = "Editar")
                        }
                        IconButton(onClick = { deleteError = ""; deleteCandidate = member }) {
                            Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TeamMemberCard(member: TeamMember, modifier: Modifier = Modifier, onEditClick: () -> Unit = {}) {
    // Public member cards have no tap action; avoid announcing a dead button.
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(12.dp).fillMaxWidth()
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(member.imageUrl.takeIf { it.isNotBlank() } ?: "https://ui-avatars.com/api/?name=${member.name.replace(" ", "+")}&background=random")
                        .crossfade(true)
                        .build(),
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    },
                    contentDescription = "Foto de ${member.name}",
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = member.name,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium
                )
                if (member.role.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = member.role,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val isAdminLogged = adminAuthenticatedState.value || loggedInMemberState.value?.isAdmin == true
            if (isAdminLogged) {
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun TeamMemberDialog(
    member: TeamMember?,
    onDismiss: () -> Unit,
    onSave: suspend (TeamMember) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by remember(member) { mutableStateOf(member?.name ?: "") }
    var role by remember(member) { mutableStateOf(member?.role ?: "") }
    var category by remember(member) { mutableStateOf(member?.category ?: "Geral") }
    var imageUrl by remember(member) { mutableStateOf(member?.imageUrl ?: "") }
    var orderText by remember(member) { mutableStateOf(member?.order?.toString() ?: teamMembersState.size.toString()) }
    var isLoading by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    
    val imagePickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            isUploading = true
            uploadProgress = 0f
            scope.launch {
                try {
                    val uploadedUrl = StorageHelper.uploadFile(context, uri, "equipe", mimeTypeHint = "image/*") { progress ->
                        uploadProgress = progress
                    }
                    if (uploadedUrl.isBlank()) throw IllegalStateException("O Supabase não retornou a URL da equipe.")
                    imageUrl = uploadedUrl
                } catch (error: Exception) {
                    android.widget.Toast.makeText(context, "Upload da imagem não concluído: ${error.message ?: "verifique a conexão"}", android.widget.Toast.LENGTH_LONG).show()
                } finally {
                    isUploading = false
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isLoading && !isUploading) onDismiss() },
        title = { Text(if (member != null) "Editar Membro" else "Novo Membro") },
        text = {
            Column(modifier = Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Cargo / Função") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Categoria (Pastoral, Louvor, etc)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = { Text("URL da Foto") },
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        if (isUploading) {
                            CircularProgressIndicator(progress = { uploadProgress }, modifier = Modifier.size(24.dp))
                        } else {
                            IconButton(onClick = { imagePickerLauncher.launch("image/*") }) {
                                Icon(Icons.Default.Add, contentDescription = "Upload Image")
                            }
                        }
                    }
                )
                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it },
                    isError = orderText.toIntOrNull() == null || (orderText.toIntOrNull() ?: 0) < 0,
                    label = { Text("Ordem (Número)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (saveError.isNotBlank()) Text(saveError, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && (orderText.toIntOrNull() ?: -1) >= 0 && !isLoading && !isUploading,
                onClick = {
                    isLoading = true
                    saveError = ""
                    val order = orderText.toIntOrNull() ?: 0
                    val original = member ?: TeamMember(id = UUID.randomUUID().toString())
                    val newMember = original.copy(name = name.trim(), role = role.trim(), imageUrl = convertGoogleDriveUrl(imageUrl.trim()),
                        order = order, category = category.trim().ifBlank { "Geral" })
                    scope.launch {
                        try { onSave(newMember) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (error: Exception) { saveError = error.message ?: "Não foi possível salvar o membro." }
                        finally { isLoading = false }
                    }
                }
            ) {
                Text(if (isLoading) "Salvando…" else "Salvar")
            }
        },
        dismissButton = {
            TextButton(enabled = !isLoading && !isUploading, onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private suspend fun saveTeamMember(member: TeamMember) {
    check(BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) { "O serviço da equipe está indisponível." }
    // Preserve fields not edited by the dialog and wait for confirmed completion.
    Firebase.firestore.collection("equipe").document(member.id).set(member, com.google.firebase.firestore.SetOptions.merge()).await()
}
