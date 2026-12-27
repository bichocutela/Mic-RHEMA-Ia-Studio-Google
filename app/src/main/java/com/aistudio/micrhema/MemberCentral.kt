package com.aistudio.micrhema

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date

private const val ACCESS = "member_central_access"
private const val POSTS = "member_central_posts"

private fun DocumentSnapshot.centralPost(): CentralPost = CentralPost(
    id = id,
    title = getString("title").orEmpty(),
    body = getString("body").orEmpty(),
    category = runCatching { CentralCategory.valueOf(getString("category").orEmpty()) }.getOrDefault(CentralCategory.ANNOUNCEMENT),
    link = getString("link").orEmpty(),
    published = getBoolean("published") == true,
    publishAt = getTimestamp("publishAt")?.toDate()?.time ?: Long.MAX_VALUE,
    highlight = getBoolean("highlight") == true,
    eventAt = getTimestamp("eventAt")?.toDate()?.time ?: 0L
)

@Composable
internal fun MemberCentralScreen(member: MemberRequest) {
    val context = LocalContext.current
    val prefs = remember(member.id) { context.getSharedPreferences("member_central_" + member.id, android.content.Context.MODE_PRIVATE) }
    var approved by remember(member.id) { mutableStateOf(false) }
    var loading by remember(member.id) { mutableStateOf(true) }
    var error by remember(member.id) { mutableStateOf(false) }
    var posts by remember(member.id) { mutableStateOf(emptyList<CentralPost>()) }
    var read by remember(member.id) { mutableStateOf(prefs.getStringSet("read", emptySet()).orEmpty().toSet()) }
    var selected by remember(member.id) { mutableStateOf<CentralCategory?>(null) }
    var detail by remember(member.id) { mutableStateOf<CentralPost?>(null) }
    var refresh by remember(member.id) { mutableIntStateOf(0) }

    // Never display cached exclusive contents while the account or server access is unverified.
    LaunchedEffect(member.id, member.isApproved, refresh) {
        loading = true
        if (!member.isApproved) {
            approved = false; posts = emptyList(); detail = null; loading = false
            return@LaunchedEffect
        }
        while (true) {
            try {
                val auth = MemberFirebaseAuth.forMember(member.id)
                    ?: throw IllegalStateException("Sessão indisponível")
                val db = FirebaseFirestore.getInstance(auth.app)
                val access = db.collection(ACCESS).document(member.id).get(Source.SERVER).await()
                if (!MemberCentralPolicy.canRead(member.isApproved, access.getBoolean("allowed") == true)) {
                    approved = false; posts = emptyList(); detail = null; error = false
                } else {
                    // The conservative cutoff avoids clock skew against the server-side rule.
                    val cutoff = Timestamp(Date(System.currentTimeMillis() - 60_000L))
                    val result = db.collection(POSTS).whereLessThanOrEqualTo("visibleAt", cutoff).get(Source.SERVER).await()
                    if (loggedInMemberState.value?.id != member.id) return@LaunchedEffect
                    val next = result.documents.map { it.centralPost() }
                    approved = true; error = false; posts = next
                    detail = detail?.let { old -> next.firstOrNull { it.id == old.id } }
                    val prior = prefs.getStringSet("known", null)
                    val current = next.map { it.id }.toSet()
                    if (prior != null && next.any { it.highlight && it.id !in prior }) {
                        NotificationHelper.showNotification(
                            context, "Central de membros", "Há um novo comunicado na Área de Membros.",
                            destinationRoute = Screen.Members.route,
                            notificationData = mapOf("eventKey" to ("central:" + member.id + ":" + next.filter { it.id !in prior }.map { it.id }.sorted().joinToString(",")))
                        )
                    }
                    prefs.edit().putStringSet("known", current).apply()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                approved = false; error = true; posts = emptyList(); detail = null
            } finally {
                loading = false
            }
            delay(30_000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Área de Membros", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { refresh++ }) { Icon(Icons.Default.Refresh, "Atualizar") }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Olá, " + member.name.trim().substringBefore(' ').ifBlank { "irmão(ã)" } + "!",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Um espaço para caminhar juntos na fé.", style = MaterialTheme.typography.bodyMedium)
                    if (approved) Text("Membro da igreja • acesso autorizado", fontWeight = FontWeight.SemiBold)
                    if (member.isIbr) Text("Aluno IBR", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        else if (!approved) item {
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (error) "Não foi possível confirmar seu acesso" else "Conteúdos reservados aos membros",
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(if (error) "Confira a internet e atualize. Nenhum conteúdo reservado será exibido sem confirmação."
                        else if (!member.isApproved) "Seu cadastro aguarda aprovação. A liberação é feita pela administração da igreja."
                        else "Seu cadastro no aplicativo não libera automaticamente esta área. Procure a administração da igreja para confirmar sua membresia.")
                }
            }
        }
        if (approved) {
            item {
                val unread = posts.count { it.highlight && it.id !in read }
                Text(if (unread > 0) "$unread novo(s) conteúdo(s)" else "Comunicados e conteúdo interno",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected == null, { selected = null }, { Text("Todos") })
                    CentralCategory.entries.forEach { category ->
                        FilterChip(selected == category, { selected = category }, { Text(category.label) })
                    }
                }
            }
            val filtered = MemberCentralPolicy.ordered(posts, selected)
            if (filtered.isEmpty()) item {
                Text("Nenhum conteúdo publicado nesta seção.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(filtered, key = { it.id }) { post ->
                OutlinedCard(onClick = {
                    detail = post
                    read = read + post.id
                    prefs.edit().putStringSet("read", read).apply()
                }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(post.category.label + if (post.highlight && post.id !in read) " • NOVO" else "",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (post.eventAt > 0) Text("Evento: " + MemberCentralPolicy.dateLabel(post.eventAt))
                        Text(post.body, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text("Ver conteúdo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    detail?.takeIf { approved }?.let { post ->
        AlertDialog(onDismissRequest = { detail = null }, title = { Text(post.title) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(post.category.label, color = MaterialTheme.colorScheme.primary)
                if (post.eventAt > 0) Text("Evento: " + MemberCentralPolicy.dateLabel(post.eventAt), fontWeight = FontWeight.SemiBold)
                Text(post.body)
                if (post.link.isNotBlank() && MemberCentralPolicy.validLink(post.link)) {
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(post.link))) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Abrir material") }
                    Text("O acesso ao arquivo depende das permissões do serviço que o hospeda.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }, confirmButton = { TextButton(onClick = { detail = null }) { Text("Fechar") } })
    }
}

@Composable
internal fun MemberCentralFavorites() {
    val context = LocalContext.current
    var expanded by remember(loggedInMemberState.value?.id) { mutableStateOf(false) }
    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.Favorite, null)
        Spacer(Modifier.width(8.dp))
        Text("Meus favoritos (" + favoriteItemsState.size + ")", fontWeight = FontWeight.SemiBold)
    }
    if (expanded) AlertDialog(
        onDismissRequest = { expanded = false },
        title = { Text("Meus favoritos") },
        text = {
            if (favoriteItemsState.isEmpty()) Text("Você ainda não adicionou devocionais ou versículos aos favoritos.")
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(favoriteItemsState.toList(), key = { it.id }) { fav ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(fav.reference, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            Text(fav.text)
                        }
                        IconButton(onClick = { BibleReadingPreferences.removeLocalFavorite(context, fav.id); removeFavorite(fav.id) }) {
                            Icon(Icons.Default.Favorite, "Remover favorito", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { expanded = false }) { Text("Fechar") } }
    )
}

@Composable
internal fun AdminMemberCentralScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { FirebaseFirestore.getInstance() }
    var panel by remember { mutableIntStateOf(0) }
    var posts by remember { mutableStateOf(emptyList<CentralPost>()) }
    var allowed by remember { mutableStateOf(emptySet<String>()) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<CentralPost?>(null) }
    var deleting by remember { mutableStateOf<CentralPost?>(null) }
    var confirmMember by remember { mutableStateOf<MemberRequest?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(refresh) {
        busy = true; error = ""
        try {
            posts = db.collection(POSTS).get(Source.SERVER).await().documents.map { it.centralPost() }
            allowed = db.collection(ACCESS).whereEqualTo("allowed", true).get(Source.SERVER).await().documents.map { it.id }.toSet()
            MemberManager.syncFromFirestore(context)
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { error = "Não foi possível consultar a central. Confirme a sessão do ADM e tente novamente." }
        finally { busy = false }
    }
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true; error = ""
        scope.launch {
            try { action(); refresh++ }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { error = "A alteração não foi confirmada. Tente novamente." }
            finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Central de Membros", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Publique comunicados, palavra pastoral, agenda e materiais. O acesso é separado da aprovação do app e do IBR.")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(panel == 0, { panel = 0 }, { Text("Publicações") })
            FilterChip(panel == 1, { panel = 1 }, { Text("Membresia") })
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (panel == 0) {
            Button(onClick = { editing = CentralPost() }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Nova publicação")
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (posts.isEmpty()) item { Text("Nenhuma publicação ainda.") }
                items(posts.sortedByDescending { it.publishAt }, key = { it.id }) { post ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(post.category.label + " • " + if (!post.published) "Rascunho" else if (post.publishAt > System.currentTimeMillis()) "Agendado" else "Publicado",
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            Text(post.title, fontWeight = FontWeight.Bold)
                            if (post.published) Text(MemberCentralPolicy.dateLabel(post.publishAt))
                            Row {
                                TextButton(enabled = !busy, onClick = { editing = post }) { Text("Editar") }
                                TextButton(enabled = !busy, onClick = { deleting = post }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(query, { query = it }, label = { Text("Buscar cadastro") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Somente contas aprovadas podem receber acesso.")
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(memberRequestsState.filter { it.type == "acesso" && (it.name.contains(query, true) || it.phone.contains(query)) }, key = { it.id }) { member ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(member.name, fontWeight = FontWeight.SemiBold)
                            Text(if (member.id in allowed) "Membro da igreja" else "Sem liberação da central")
                            TextButton(enabled = !busy && (member.isApproved || member.id in allowed), onClick = { confirmMember = member }) {
                                Text(if (member.id in allowed) "Revogar acesso" else "Liberar acesso")
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let { post ->
        CentralPostEditor(post, busy, onDismiss = { editing = null }, onSave = { updated ->
            perform {
                val ref = if (updated.id.isBlank()) db.collection(POSTS).document() else db.collection(POSTS).document(updated.id)
                ref.set(mapOf(
                    "title" to updated.title, "body" to updated.body, "category" to updated.category.name,
                    "link" to updated.link, "published" to updated.published, "publishAt" to Timestamp(Date(updated.publishAt)),
                    "highlight" to updated.highlight, "eventAt" to Timestamp(Date(updated.eventAt)),
                    "visibleAt" to Timestamp(Date(if (updated.published) updated.publishAt else 253402214400000L))
                )).await()
                editing = null
            }
        })
    }
    deleting?.let { post ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Excluir publicação?") },
            text = { Text(post.title) },
            confirmButton = { TextButton(enabled = !busy, onClick = { perform { db.collection(POSTS).document(post.id).delete().await(); deleting = null } }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } })
    }
    confirmMember?.let { member ->
        val enable = member.id !in allowed
        AlertDialog(onDismissRequest = { confirmMember = null },
            title = { Text(if (enable) "Liberar central?" else "Revogar central?") },
            text = { Text(member.name + if (enable) " terá acesso aos conteúdos reservados." else " deixará de acessar os conteúdos reservados. O cadastro, IBR e XP não serão alterados.") },
            confirmButton = { TextButton(enabled = !busy, onClick = { perform {
                db.collection(ACCESS).document(member.id).set(mapOf("allowed" to enable)).await()
                confirmMember = null
            } }) { Text(if (enable) "Liberar" else "Revogar") } },
            dismissButton = { TextButton(onClick = { confirmMember = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun CentralPostEditor(post: CentralPost, busy: Boolean, onDismiss: () -> Unit, onSave: (CentralPost) -> Unit) {
    var title by remember(post.id) { mutableStateOf(post.title) }
    var body by remember(post.id) { mutableStateOf(post.body) }
    var link by remember(post.id) { mutableStateOf(post.link) }
    var category by remember(post.id) { mutableStateOf(post.category) }
    var highlight by remember(post.id) { mutableStateOf(post.highlight) }
    var scheduled by remember(post.id) { mutableStateOf(if (post.publishAt > System.currentTimeMillis()) MemberCentralPolicy.dateLabel(post.publishAt) else "") }
    var event by remember(post.id) { mutableStateOf(if (post.eventAt > 0) MemberCentralPolicy.dateLabel(post.eventAt) else "") }
    val scheduleValue = MemberCentralPolicy.parseDate(scheduled)
    val eventValue = MemberCentralPolicy.parseDate(event)
    val valid = title.isNotBlank() && body.isNotBlank() && MemberCentralPolicy.validLink(link) &&
        (scheduled.isBlank() || scheduleValue != null) && (event.isBlank() || eventValue != null)
    fun result(published: Boolean) = post.copy(
        title = title.trim(), body = body.trim(), link = link.trim(), category = category,
        highlight = highlight, published = published,
        publishAt = scheduleValue ?: if (post.published && post.publishAt <= System.currentTimeMillis()) post.publishAt else System.currentTimeMillis() - 120_000L,
        eventAt = eventValue ?: 0L
    )
    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text(if (post.id.isBlank()) "Nova publicação" else "Editar publicação") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CentralCategory.entries.forEach { c -> FilterChip(category == c, { category = c }, { Text(c.label) }) }
            }
            OutlinedTextField(title, { title = it.take(160) }, label = { Text("Título") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(body, { body = it.take(12000) }, label = { Text("Mensagem") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            OutlinedTextField(link, { link = it.take(2000) }, label = { Text("Link HTTPS (opcional)") }, modifier = Modifier.fillMaxWidth(), isError = !MemberCentralPolicy.validLink(link), supportingText = { Text("Use somente links com acesso restrito no serviço de origem.") })
            OutlinedTextField(scheduled, { scheduled = it.take(16) }, label = { Text("Agendar publicação (opcional)") }, supportingText = { Text("dd/MM/aaaa HH:mm • horário de Natal") }, modifier = Modifier.fillMaxWidth(), isError = scheduled.isNotBlank() && scheduleValue == null)
            if (category == CentralCategory.AGENDA) OutlinedTextField(event, { event = it.take(16) }, label = { Text("Data do evento") }, supportingText = { Text("dd/MM/aaaa HH:mm") }, modifier = Modifier.fillMaxWidth(), isError = event.isNotBlank() && eventValue == null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(highlight, { highlight = it })
                Text("Destacar como novo e avisar o membro quando consultar a central")
            }
        }
    }, confirmButton = {
        Button(enabled = valid && !busy, onClick = { onSave(result(true)) }) { Text(if (scheduleValue != null && scheduleValue > System.currentTimeMillis()) "Agendar" else "Publicar") }
    }, dismissButton = {
        Row { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancelar") }; TextButton(enabled = valid && !busy, onClick = { onSave(result(false)) }) { Text("Rascunho") } }
    })
}
