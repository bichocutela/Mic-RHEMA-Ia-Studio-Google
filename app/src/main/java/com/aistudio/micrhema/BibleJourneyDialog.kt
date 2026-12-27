package com.aistudio.micrhema

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private fun strongerHint(current: BibleQuizHintUsage, incoming: BibleQuizHintUsage): BibleQuizHintUsage {
    fun rank(value: BibleQuizHintUsage) = when (value) {
        BibleQuizHintUsage.NONE -> 0
        BibleQuizHintUsage.HARD -> 1
        BibleQuizHintUsage.EASY -> 2
    }
    return if (rank(incoming) >= rank(current)) incoming else current
}

@Composable
fun BibleJourneyDialog(
    member: MemberRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedAtOpen = remember(member.id, member.phone) {
        BibleJourneySessionStore.load(context, member)
    }
    var difficulty by remember(member.id, member.phone) {
        mutableStateOf(savedAtOpen?.difficulty ?: BibleQuizDifficulty.EASY)
    }
    var currentQuestionId by remember { mutableStateOf<String?>(null) }
    var reviewMode by remember { mutableStateOf(false) }
    var hintUsed by remember { mutableStateOf(BibleQuizHintUsage.NONE) }
    var selectedOption by remember { mutableIntStateOf(-1) }
    var submission by remember { mutableStateOf<BibleQuizSubmission?>(null) }
    var errorMessage by remember { mutableStateOf("") }
    var showMissions by remember { mutableStateOf(true) }
    var hintLoading by remember { mutableStateOf(false) }
    var answerLoading by remember { mutableStateOf(false) }
    var questionLoading by remember { mutableStateOf(true) }
    var questionLoadFailed by remember { mutableStateOf(false) }
    var questionReloadKey by remember { mutableIntStateOf(0) }
    var serverAnsweredCount by remember { mutableIntStateOf(-1) }
    var serverTotalCount by remember { mutableIntStateOf(-1) }
    var serverRemainingCount by remember { mutableIntStateOf(-1) }

    val liveMember = loggedInMemberState.value?.takeIf { current ->
        current.id == member.id || (member.phone.filter(Char::isDigit).isNotBlank() && current.phone.filter(Char::isDigit) == member.phone.filter(Char::isDigit))
    } ?: member

    LaunchedEffect(liveMember.id) {
        BibleJourneyProgressTracker.reconcileMissionRewards(context, liveMember)
    }

    val serverCounts = remember(liveMember.id) { mutableStateMapOf<BibleQuizDifficulty, Int>() }
    var serverSummary by remember(liveMember.id) { mutableStateOf<QuizServerSummary?>(null) }
    val stats = BibleJourneyProgressTracker.stats(liveMember)
    val badgeProgress = calculateBadgeProgress(liveMember)
    val missionProgress = calculateBibleMissionProgress(liveMember)
    val questions = remember(difficulty, liveMember.id) {
        (BibleQuizCatalog.questions.filter { it.difficulty == difficulty } +
            BibleQuizExpansion.byDifficulty(difficulty)).shuffled()
    }
    val answeredIds = liveMember.badgeActivityIds[BadgeActivityKeys.QUIZ_ANSWERED].orEmpty().toSet()
    val answeredInDifficulty = questions.count { it.id in answeredIds }
    val answeredDisplay = if (serverAnsweredCount >= 0) serverAnsweredCount else answeredInDifficulty
    val totalDisplay = if (serverTotalCount > 0) serverTotalCount else questions.size
    val historyIncomplete = serverCounts.any { (kind, count) ->
        val localQuestions = BibleQuizCatalog.questions.filter { it.difficulty == kind } + BibleQuizExpansion.byDifficulty(kind)
        count > localQuestions.count { it.id in answeredIds }
    }
    val question = currentQuestionId?.let { id -> questions.firstOrNull { it.id == id } }

    LaunchedEffect(difficulty, liveMember.id, liveMember.phone, questions, questionReloadKey) {
        questionLoading = true
        serverAnsweredCount = -1
        serverTotalCount = -1
        serverRemainingCount = -1
        questionLoadFailed = false
        errorMessage = ""
        reviewMode = false
        selectedOption = -1
        submission = null
        hintUsed = BibleQuizHintUsage.NONE
        hintLoading = false
        answerLoading = false
        currentQuestionId = null

        val saved = BibleJourneySessionStore.load(context, liveMember)
            ?.takeIf { it.difficulty == difficulty }
        val savedQuestion = saved?.let { state -> questions.firstOrNull { it.id == state.questionId } }
        val savedSubmission = if (saved != null && savedQuestion != null) {
            runCatching { saved.toSubmission(savedQuestion) }.getOrNull()
        } else null
        if (saved != null && (savedQuestion == null || savedSubmission == null)) {
            BibleJourneySessionStore.clear(context, liveMember)
        }

        runCatching { QuizAuthorityClient.nextQuestionNow(liveMember, difficulty) }
            .onSuccess { state ->
                serverAnsweredCount = state.answered
                serverCounts[difficulty] = state.answered
                serverSummary = state.quizSummary
                serverTotalCount = state.total
                serverRemainingCount = state.remaining

                // Se existe uma resposta final que o membro ainda não decidiu
                // continuar, ela tem prioridade sobre o próximo sorteio do servidor.
                if (savedQuestion != null && savedSubmission != null) {
                    currentQuestionId = savedQuestion.id
                    selectedOption = savedSubmission.result.selectedOptionIndex
                    hintUsed = savedSubmission.result.hintUsed
                    submission = savedSubmission
                } else {
                    val nextId = state.questionId?.takeIf { id -> questions.any { it.id == id } }
                    if (state.remaining > 0 && nextId == null) {
                        questionLoadFailed = true
                        errorMessage = "O servidor retornou uma pergunta que não existe neste catálogo. Atualize o aplicativo e tente novamente."
                    } else {
                        currentQuestionId = nextId
                    }
                }
            }
            .onFailure {
                if (it is CancellationException) throw it
                // A última tela confirmada continua disponível até offline. Só
                // precisamos do servidor novamente quando o membro decidir avançar.
                if (savedQuestion != null && savedSubmission != null) {
                    currentQuestionId = savedQuestion.id
                    selectedOption = savedSubmission.result.selectedOptionIndex
                    hintUsed = savedSubmission.result.hintUsed
                    submission = savedSubmission
                } else {
                    questionLoadFailed = true
                    serverRemainingCount = -1
                    errorMessage = it.message ?: "Não foi possível consultar as perguntas já respondidas."
                }
            }
        questionLoading = false
    }

    Dialog(
        onDismissRequest = { if (!answerLoading && !hintLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !answerLoading && !hintLoading,
            dismissOnClickOutside = !answerLoading && !hintLoading)
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Jornada Bíblica", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Quiz, XP, missões e emblemas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onDismiss, enabled = !answerLoading && !hintLoading) { Text("Fechar") }
                }
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                JourneySummaryCard(stats, badgeProgress, historyIncomplete, serverSummary)

                Text("Dificuldade", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                JourneyDifficultySelector(
                    selected = difficulty,
                    enabled = (submission == null || reviewMode) && !answerLoading && !hintLoading && !questionLoading,
                    onSelect = { difficulty = it }
                )
                if (submission != null && !reviewMode) {
                    Text(
                        "Esta é sua última resposta. Ela ficará aqui até você decidir sortear a próxima pergunta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    "$answeredDisplay/$totalDisplay perguntas já respondidas nesta dificuldade",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (question == null) {
                    when {
                        questionLoading -> {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))) {
                                Text("Sorteando uma pergunta inédita no servidor…", modifier = Modifier.padding(16.dp))
                            }
                        }
                        questionLoadFailed -> {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Não foi possível carregar uma pergunta inédita", fontWeight = FontWeight.Bold)
                                    Text(errorMessage.ifBlank { "Verifique sua conexão e tente novamente." }, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Para não repetir uma pergunta já respondida em outro aparelho, o Quiz normal não usa uma lista local como substituta.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    OutlinedButton(
                                        onClick = { questionReloadKey++ },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Tentar novamente") }
                                }
                            }
                        }
                        questions.isEmpty() -> {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Text("Não há perguntas disponíveis nesta dificuldade.", modifier = Modifier.padding(16.dp))
                            }
                        }
                        serverRemainingCount == 0 -> {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f))) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Todas as perguntas foram concluídas", fontWeight = FontWeight.Bold)
                                    Text("Seu progresso fica salvo. Perguntas já respondidas não voltam ao Quiz normal.", style = MaterialTheme.typography.bodyMedium)
                                    OutlinedButton(
                                        onClick = {
                                            reviewMode = true
                                            currentQuestionId = questions.firstOrNull()?.id
                                            hintUsed = BibleQuizHintUsage.NONE
                                            selectedOption = -1
                                            submission = null
                                            errorMessage = ""
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Revisar perguntas · 0 XP") }
                                }
                            }
                        }
                        else -> {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Não foi possível preparar a pergunta", fontWeight = FontWeight.Bold)
                                    OutlinedButton(onClick = { questionReloadKey++ }, modifier = Modifier.fillMaxWidth()) { Text("Tentar novamente") }
                                }
                            }
                        }
                    }
                } else {
                    if (reviewMode) {
                        Text(
                            "Modo revisão: perguntas já respondidas podem reaparecer somente aqui e não concedem XP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    QuizQuestionCard(
                        question = question,
                        hintUsed = hintUsed,
                        selectedOption = selectedOption,
                        submission = submission,
                        busy = hintLoading || answerLoading,
                        onHardHint = {
                            if (submission != null || hintLoading || answerLoading) return@QuizQuestionCard
                            if (reviewMode) {
                                hintUsed = strongerHint(hintUsed, BibleQuizHintUsage.HARD)
                            } else {
                                val expectedQuestionId = question.id
                                hintLoading = true
                                errorMessage = ""
                                scope.launch {
                                    runCatching {
                                        QuizAuthorityClient.recordHintNow(liveMember, expectedQuestionId, BibleQuizHintUsage.HARD)
                                    }.onSuccess { effective ->
                                        if (currentQuestionId == expectedQuestionId) hintUsed = strongerHint(hintUsed, effective)
                                    }.onFailure {
                                        if (it is CancellationException) throw it
                                        errorMessage = it.message ?: "Não foi possível carregar a dica agora."
                                    }
                                    hintLoading = false
                                }
                            }
                        },
                        onEasyHint = {
                            if (submission != null || hintLoading || answerLoading) return@QuizQuestionCard
                            if (reviewMode) {
                                hintUsed = BibleQuizHintUsage.EASY
                            } else {
                                val expectedQuestionId = question.id
                                hintLoading = true
                                errorMessage = ""
                                scope.launch {
                                    runCatching {
                                        QuizAuthorityClient.recordHintNow(liveMember, expectedQuestionId, BibleQuizHintUsage.EASY)
                                    }.onSuccess { effective ->
                                        if (currentQuestionId == expectedQuestionId) hintUsed = strongerHint(hintUsed, effective)
                                    }.onFailure {
                                        if (it is CancellationException) throw it
                                        errorMessage = it.message ?: "Não foi possível carregar a dica agora."
                                    }
                                    hintLoading = false
                                }
                            }
                        },
                        onAnswer = { index ->
                            if (submission != null || hintLoading || answerLoading) return@QuizQuestionCard
                            val expectedQuestionId = question.id
                            selectedOption = index
                            errorMessage = ""
                            answerLoading = true
                            scope.launch {
                                runCatching {
                                    if (reviewMode) {
                                        val evaluated = BibleQuizEngine.answer(question, index, hintUsed).copy(awardedXp = 0)
                                        BibleQuizSubmission(evaluated, firstAttempt = false, xpGranted = 0,
                                            totalXp = BibleJourneyProgressTracker.totalXp(liveMember))
                                    } else BibleJourneyProgressTracker.submitQuizAnswer(context, question, index, hintUsed)
                                }.onSuccess { value ->
                                    if (currentQuestionId == expectedQuestionId) {
                                        selectedOption = value.result.selectedOptionIndex
                                        hintUsed = value.result.hintUsed
                                        submission = value
                                        if (!reviewMode) {
                                            val latestMember = loggedInMemberState.value ?: liveMember
                                            BibleJourneySessionStore.save(context, latestMember, difficulty, value)
                                            if (value.firstAttempt && serverAnsweredCount >= 0) {
                                                serverAnsweredCount = (serverAnsweredCount + 1).coerceAtMost(totalDisplay)
                                                serverCounts[difficulty] = serverAnsweredCount
                                                serverSummary = serverSummary?.afterConfirmedAnswer(value.result.isCorrect, difficulty == BibleQuizDifficulty.HARD)
                                                if (serverRemainingCount >= 0) serverRemainingCount = (serverRemainingCount - 1).coerceAtLeast(0)
                                            }
                                        }
                                    }
                                }.onFailure {
                                    if (it is CancellationException) throw it
                                    selectedOption = -1
                                    errorMessage = it.message ?: "Não foi possível registrar esta resposta."
                                }
                                answerLoading = false
                            }
                        }
                    )

                    if (hintLoading) {
                        Text("Registrando a dica…", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    } else if (answerLoading) {
                        Text("Validando resposta no servidor…", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                    if (errorMessage.isNotBlank()) {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    if (submission != null) {
                        Button(
                            enabled = !answerLoading,
                            onClick = {
                                if (reviewMode) {
                                    val currentIndex = questions.indexOfFirst { it.id == question.id }.coerceAtLeast(0)
                                    currentQuestionId = if (questions.isEmpty()) null else questions[(currentIndex + 1) % questions.size].id
                                    hintUsed = BibleQuizHintUsage.NONE
                                    selectedOption = -1
                                    submission = null
                                    errorMessage = ""
                                } else {
                                    answerLoading = true
                                    errorMessage = ""
                                    scope.launch {
                                        val latestMember = loggedInMemberState.value ?: liveMember
                                        runCatching { QuizAuthorityClient.nextQuestionNow(latestMember, difficulty) }
                                            .onSuccess { state ->
                                                serverAnsweredCount = state.answered
                                                serverCounts[difficulty] = state.answered
                                                serverSummary = state.quizSummary
                                                serverTotalCount = state.total
                                                serverRemainingCount = state.remaining
                                                val nextId = state.questionId?.takeIf { id -> questions.any { it.id == id } }
                                                if (state.remaining > 0 && nextId == null) {
                                                    errorMessage = "O servidor retornou uma pergunta que não existe neste catálogo. Atualize o aplicativo e tente novamente."
                                                } else {
                                                    // Só aqui a tela final deixa de ser a tela de retomada.
                                                    // Se a rede falhar, ela continua salva para a próxima abertura.
                                                    BibleJourneySessionStore.clear(context, latestMember)
                                                    currentQuestionId = nextId
                                                    hintUsed = BibleQuizHintUsage.NONE
                                                    selectedOption = -1
                                                    submission = null
                                                    hintLoading = false
                                                }
                                            }
                                            .onFailure {
                                                if (it is CancellationException) throw it
                                                errorMessage = it.message ?: "Não foi possível sortear a próxima pergunta. Tente novamente."
                                            }
                                        answerLoading = false
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (reviewMode) "Próxima revisão" else "Sortear próxima pergunta") }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showMissions = !showMissions }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Missões da Jornada", fontWeight = FontWeight.Bold)
                        Text(
                            "${stats.completedMissionIds.size} concluídas · XP confirmado pelo servidor",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(if (showMissions) "Ocultar" else "Mostrar", color = MaterialTheme.colorScheme.primary)
                }

                if (showMissions) {
                    val ordered = missionProgress.sortedWith(compareBy<BibleMissionProgress> { it.completed }.thenBy { it.mission.difficulty.ordinal })
                    ordered.take(10).forEach { MissionJourneyCard(it) }
                    if (ordered.size > 10) {
                        Text(
                            "+ ${ordered.size - 10} missões continuam sendo acompanhadas automaticamente.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    "Regra de progresso: a próxima pergunta é sorteada no servidor apenas entre as ainda não respondidas. A última resposta confirmada permanece na tela até você decidir avançar. Se o servidor estiver indisponível, o Quiz normal espera a sincronização em vez de repetir uma pergunta local. Dicas só podem aumentar de nível (nenhuma → sutil → direta), nunca voltar para um desconto menor. A revisão continua opcional e vale 0 XP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                }
            }
        }
        }
    }
}

@Composable
private fun JourneySummaryCard(stats: BibleJourneyStats, badgeProgress: BadgeProgressSummary,
    historyIncomplete: Boolean, serverSummary: QuizServerSummary?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val display = if (serverSummary != null)
                journeyAccuracyDisplay(serverSummary.answered, serverSummary.correct, serverSummary.incomplete)
            else journeyAccuracyDisplay(stats.answeredQuestions, stats.correctAnswers, historyIncomplete)
            val hardCorrect = serverSummary?.hardCorrect ?: stats.hardCorrectAnswers
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${stats.totalXp} XP", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Experiência acumulada", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Text("Precisão: ${display.precision}", fontWeight = FontWeight.SemiBold)
                Text(if (serverSummary != null) "Histórico confirmado pelo servidor" else "Histórico disponível no perfil", style = MaterialTheme.typography.labelSmall)
                Text("${display.answers} • $hardCorrect difíceis registrados", style = MaterialTheme.typography.bodyMedium)
                if (display.incomplete) Text(
                    if (serverSummary != null) "${serverSummary.knownOutcomes}/${serverSummary.answered} respostas com resultado confirmado. A precisão total depende do histórico restante."
                    else "O servidor já confirmou mais respostas do que o histórico de acertos deste aparelho. A precisão total ainda não está disponível.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            badgeProgress.nextLevel?.let { next ->
                Text("Próximo emblema: Nível ${next.level} · ${next.name}", fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(progress = { badgeProgress.progressToNextLevel }, modifier = Modifier.fillMaxWidth())
                Text(next.requirement, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun JourneyDifficultySelector(
    selected: BibleQuizDifficulty, enabled: Boolean, onSelect: (BibleQuizDifficulty) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = journeyStackDifficulty(maxWidth.value, LocalDensity.current.fontScale)
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BibleQuizDifficulty.entries.forEach { item ->
                    JourneyDifficultyButton(item, item == selected, enabled, Modifier.fillMaxWidth(), onSelect)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BibleQuizDifficulty.entries.forEach { item ->
                    JourneyDifficultyButton(item, item == selected, enabled, Modifier.weight(1f), onSelect)
                }
            }
        }
    }
}

@Composable
private fun JourneyDifficultyButton(
    item: BibleQuizDifficulty, selected: Boolean, enabled: Boolean, modifier: Modifier,
    onSelect: (BibleQuizDifficulty) -> Unit
) {
    val content: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(item.label, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            Text("${item.baseXp} XP", style = MaterialTheme.typography.labelSmall)
        }
    }
    if (selected) Button(onClick = { onSelect(item) }, enabled = enabled, modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { content() }
    else OutlinedButton(onClick = { onSelect(item) }, enabled = enabled, modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) { content() }
}

@Composable
private fun QuizQuestionCard(
    question: BibleQuizQuestion,
    hintUsed: BibleQuizHintUsage,
    selectedOption: Int,
    submission: BibleQuizSubmission?,
    busy: Boolean,
    onHardHint: () -> Unit,
    onEasyHint: () -> Unit,
    onAnswer: (Int) -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(8.dp))
                Text("${question.difficulty.label} · até ${question.difficulty.baseXp} XP", fontWeight = FontWeight.Bold)
            }
            Text(question.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

            if (submission == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onHardHint, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Dica sutil")
                    }
                    OutlinedButton(onClick = onEasyHint, enabled = !busy, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Dica direta")
                    }
                }
                if (hintUsed != BibleQuizHintUsage.NONE) {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))) {
                        Column(Modifier.padding(12.dp)) {
                            Text(hintUsed.label, fontWeight = FontWeight.Bold)
                            Text(BibleQuizEngine.hintText(question, hintUsed))
                            Text(
                                if (hintUsed == BibleQuizHintUsage.EASY) "Acerto com esta dica vale 70% do XP base." else "Acerto com esta dica vale 90% do XP base.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            question.options.forEachIndexed { index, option ->
                val answered = submission != null
                val correctIndex = submission?.result?.correctOptionIndex
                val selected = selectedOption == index
                val container = when {
                    answered && index == correctIndex -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    answered && selected && index != correctIndex -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                    selected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surface
                }
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !answered && !busy) { onAnswer(index) },
                    color = container,
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp
                ) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (answered && index == correctIndex) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (answered && index == correctIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.size(10.dp))
                        Text("${('A'.code + index).toChar()}. $option", modifier = Modifier.weight(1f))
                    }
                }
            }

            submission?.let { value ->
                val result = value.result
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (result.isCorrect) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (result.isCorrect) "Resposta correta" else "Resposta incorreta", fontWeight = FontWeight.Bold)
                        Text(result.explanation)
                        Text("Referência: ${result.bibleReference}", fontWeight = FontWeight.SemiBold)
                        if (value.firstAttempt) {
                            Text(if (value.xpGranted > 0) "+${value.xpGranted} XP · Total ${value.totalXp} XP" else "Primeira tentativa registrada · 0 XP")
                        } else {
                            Text("Questão já registrada/revisada · 0 XP", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissionJourneyCard(progress: BibleMissionProgress) {
    val color = if (progress.completed) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    Card(colors = CardDefaults.cardColors(containerColor = color), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (progress.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.size(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(progress.mission.title, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${progress.mission.difficulty.label} · ${progress.mission.xpReward} XP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(progress.mission.description, style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth())
            progress.objectives.forEach { objective ->
                Text(
                    "${objective.objective.label}: ${objective.current}/${objective.objective.target} ${objective.objective.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (objective.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}