package com.aistudio.micrhema
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob


import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import android.util.Log

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf

private val dataSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

object DevotionalManager {
    fun syncDevotionals(context: Context, scope: CoroutineScope) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val cached = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    IbrDatabaseHelper(appContext).getCachedDevotionals()
                }
                if (cached.isNotEmpty()) devotionalsState.replaceContentsIfChanged(cached)
                if (isOfflineModeState.value) return@launch
                DevotionalRepository.getDevotionalsFlow().collect { newList ->
                    val sorted = newList.distinctBy { it.id }
                    if (devotionalsState.toList() != sorted) {
                        devotionalsState.replaceContentsIfChanged(sorted)
                        kotlinx.coroutines.withContext(Dispatchers.IO) {
                            IbrDatabaseHelper(appContext).saveCachedDevotionals(sorted)
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Log.e("DevotionalManager", "Firestore error", e)
            }
        }
    }
}

suspend fun loadDevotionalsFromJson(context: Context) {
    val fetched = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val db = IbrDatabaseHelper(context.applicationContext)
        try {
            val json = context.assets.open("devotionals.json").bufferedReader().use { it.readText() }
            val array = org.json.JSONArray(json)
            val list = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                Devotional(
                    id = item.getString("id"), title = item.getString("title"),
                    date = item.getString("date"), verse = item.getString("verse"),
                    verseReference = item.getString("verseReference"), content = item.getString("content")
                )
            }
            if (list.isNotEmpty()) db.saveCachedDevotionals(list)
            list
        } catch (e: Exception) {
            Log.w("Data", "Usando cache de devocionais", e)
            db.getCachedDevotionals()
        }
    }
    if (fetched.isNotEmpty()) devotionalsState.replaceContentsIfChanged(fetched)
}

data class Devotional(
    var id: String = "",
    var title: String = "",
    var date: String = "",
    var verse: String = "",
    var verseReference: String = "",
    var content: String = "",
    var likes: Int = 0,
    var type: String = "devocional",
    var mediaUrl: String = "",
    var isApproved: Boolean = true,
    var timestamp: Long = System.currentTimeMillis()
)

data class ChurchService(
    var id: String = "",
    var date: String = "",
    var day: String = "",
    var dayShort: String = "",
    var time: String = "",
    var title: String = "",
    var description: String = "",
    var type: String = "culto",
    var content: String = "",
    var mediaUrl: String = "",
    var isApproved: Boolean = true
)

data class ChurchEvent(
    var id: String = "",
    var title: String = "",
    var date: String = "",
    var description: String = "",
    var location: String = ""
)

data class PrayerRequest(
    var id: String = "",
    var name: String = "",
    var request: String = "",
    var date: String = "",
    var createdAt: Long = 0L,
    var requesterUid: String = "",
    var requesterMemberId: String = "",
    var requesterFcmToken: String = "",
    var status: String = "pendente",
    var answeredAt: Long = 0L,
    var answeredDate: String = "",
    var responseMessage: String = "",
    var answeredBy: String = ""
)

data class CarouselItem(
    var id: String = "",
    var title: String = "",
    var description: String = "",
    var date: String = "",
    var tag: String = "", // "EVENTO" ou "NOTÍCIA"
    var imageUrl: String? = null,
    var eventDate: String = "", // Formato: yyyy-MM-dd
    var eventInfo: String = "" // Informação explícita que libera o clique do evento
)

// Global mutable states
val carouselItemsState = mutableStateListOf<CarouselItem>(
    CarouselItem(
        id = "1",
        title = "Inauguração do Novo Templo",
        description = "Venha celebrar conosco a abertura do nosso novo espaço de adoração e comunhão com toda a igreja.",
        date = "2026-07-20",
        tag = "EVENTO"
    ),
    CarouselItem(
        id = "2",
        title = "Campanha do Agasalho",
        description = "Estamos arrecadando cobertores e roupas de frio para doar às famílias em situação de vulnerabilidade de nossa cidade.",
        date = "2026-07-25",
        tag = "NOTÍCIA"
    ),
    CarouselItem(
        id = "3",
        title = "Escola de Líderes 2026",
        description = "Inscrições abertas para o novo curso de formação ministerial e capacitação espiritual.",
        date = "2026-08-01",
        tag = "NOTÍCIA"
    )
)

val prayerRequestsState = mutableStateListOf<PrayerRequest>()

val devotionalsState = mutableStateListOf<Devotional>(
    Devotional(
        id = "1",
        title = "Co-Herdeiros",
        date = "2026-05-21",
        verse = "O mesmo Espírito testifica com o nosso espírito que somos filhos de Deus. E, se nós somos filhos, somos, logo, herdeiros também, herdeiros de Deus e co-herdeiros de Cristo.",
        verseReference = "Romanos 8:16-17",
        content = "Você acha que as pessoas que viviam segundo a Antiga Aliança podiam ser mais abençoadas do que aquelas que estão na Igreja do Senhor Jesus Cristo?\n\nVocê acha que a Igreja, o Corpo de Cristo, o Corpo do Filho de Deus, precisa debater-se na vida, empobrecida, emaciada, desgastada pela fome, doença e aflição?\n\nFora com tais ideias!\n\nA Bíblia declara que somos co-herdeiros com Cristo! Filhos de Deus! Estamos no Reino de Deus!\n\nNão somos mendigos! Somos novas criaturas. Somos bem-aventurados acima de todas as pessoas.\n\nConfissão: \"O próprio Espírito Santo testifica com o meu espírito que sou um filho de Deus. Deus é meu Pai. Eu sou Seu filho. Posto que sou o Seu filho, logo, sou o Seu herdeiro. Sou um herdeiro de Deus, o Criador do Universo e co-herdeiro com Jesus Cristo!\""
    ),
    Devotional(
        id = "2",
        title = "Para Meu Benefício",
        date = "2026-05-20",
        verse = "E amar-te-á, e abençoar-te-á, e te fará multiplicar... E o SENHOR de ti desviará toda enfermidade; sobre ti não porá nenhuma das más doenças dos egípcios.",
        verseReference = "Deuteronômio 7:13-15",
        content = "E amar-te-á... Amar-te-á! Amar-te-á!\n\nEle porá enfermidade sobre você? Fará você morrer ainda criança? Não! Não! Não! As Sagradas Escrituras não ensinam dessa forma!\n\nA Primeira Carta de Paulo aos Coríntios está no Novo Testamento. Examinemos 1 Coríntios 10:11: \"Ora, tudo isso lhes sobreveio como figuras, e estão escritas para aviso nosso, para quem já são chegados os fins dos séculos.\"\n\nGlória! Deuteronômio 7:13-15 foi escrito para meu benefício. Foi escrito para minha advertência!\n\nConfissão: \"O Senhor me ama. Ele me abençoa. Ele abençoa os meus filhos. O Senhor desvia de mim toda enfermidade. Sou abençoado mais do que todos os povos!\""
    ),
    Devotional(
        id = "3",
        title = "A Força da Comunhão",
        date = "2026-05-18",
        verse = "Não deixemos de congregar-nos, como é costume de alguns; antes, façamos admoestações e tanto mais quanto vedes que o Dia se aproxima.",
        verseReference = "Hebreus 10:25",
        content = "A vida cristã não foi projetada para ser vivida em isolamento. Deus nos colocou em comunidade porque sabe que precisamos uns dos outros. Na comunhão, somos fortalecidos, corrigidos, encorajados e edificados.\n\nA igreja não é um prédio, é um corpo vivo onde cada membro tem função e valor. Quando nos afastamos da comunhão, ficamos vulneráveis. Quando nos aproximamos, somos fortalecidos.\n\nValoize sua igreja, seus irmãos e o tempo que passam juntos adorando ao Senhor. Cada culto é uma oportunidade de receber uma palavra rhema — específica, pessoal e transformadora — diretamente de Deus para a sua vida."
    ),
    Devotional(
        id = "4",
        title = "Palavra Viva",
        date = "2026-05-17",
        verse = "Porque a palavra de Deus é viva, e eficaz, e mais cortante do que qualquer espada de dois gumes.",
        verseReference = "Hebreus 4:12",
        content = "A Palavra de Deus não é um livro comum. Ela é viva e ativa, capaz de transformar realidades, curar feridas e direcionar caminhos. Quando lemos a Bíblia com fé, algo sobrenatural acontece: o Espírito Santo fala diretamente ao nosso coração.\n\nÉ o rhema — a palavra específica de Deus para o seu momento. Não deixe a Bíblia fechada. Abra-a com expectativa, leia com fé e permita que ela penetre nas profundezas do seu ser.\n\nA Palavra tem poder para mudar sua história hoje. Cada versículo que você lê com fé é uma semente plantada no solo do seu coração, pronta para germinar e produzir frutos em abundância."
    )
)

val weeklyServicesState = mutableStateListOf<ChurchService>(
    ChurchService(
        id = "1",
        day = "Terça-feira",
        dayShort = "TER",
        time = "19:00",
        title = "Culto de Ensino",
        description = "Estudo aprofundado da Palavra de Deus para edificação e crescimento espiritual."
    ),
    ChurchService(
        id = "2",
        day = "Quinta-feira",
        dayShort = "QUI",
        time = "19:00",
        title = "Culto de Oração",
        description = "Momento de intercessão, louvor e busca pela presença de Deus."
    ),
    ChurchService(
        id = "3",
        day = "Domingo",
        dayShort = "DOM",
        time = "18:30",
        title = "Culto de Celebração",
        description = "Celebração com louvor, adoração e ministração da Palavra."
    )
)

val eventsState = mutableStateListOf<ChurchEvent>(
    ChurchEvent(
        id = "1",
        title = "Discipulado MIC Rhema",
        date = "2026-05-24",
        description = "Encontro de discipulado para novos membros e interessados em crescer na fé.",
        location = "Igreja MIC Rhema"
    ),
    ChurchEvent(
        id = "2",
        title = "Noite de Louvor",
        date = "2026-05-31",
        description = "Uma noite especial dedicada à adoração e louvor ao Senhor.",
        location = "Igreja MIC Rhema"
    ),
    ChurchEvent(
        id = "3",
        title = "Encontro de Jovens",
        date = "2026-06-07",
        description = "Momento de comunhão, palavra e atividades para a juventude da igreja.",
        location = "Igreja MIC Rhema"
    )
)

// Dynamic home states
val palavraDoDiaVerse = mutableStateOf("\"Porque Deus amou o mundo de tal maneira que deu o seu Filho unigênito, para que todo aquele que nele crê não pereça, mas tenha a vida eterna.\"")
val palavraDoDiaRef = mutableStateOf("João 3:16")

// Dynamic next service states
val proximoCultoDayShort = mutableStateOf("DOM")
val proximoCultoTime = mutableStateOf("18:30")
val proximoCultoTitle = mutableStateOf("Culto de Celebração")
val proximoCultoDayFull = mutableStateOf("Domingo")

// Dynamic about states
val pastorNameState = mutableStateOf("Pr. Nome do Pastor")
val pastorTitleState = mutableStateOf("Pastor Presidente")
val missionTaglineState = mutableStateOf("\"Alcançando Vidas, Restaurando Famílias\"")
val rhemaMeaningState = mutableStateOf("Rhema é a palavra revelada de Deus, falada diretamente ao nosso coração no tempo presente.")

data class MemberRequest(
    var id: String = "",
    var firebaseUid: String = "",
    var name: String = "",
    var ibrCertificateName: String = "",
    var phone: String = "",
    var email: String = "",
    var isApproved: Boolean = false,
    var isVip: Boolean = false,
    var isIbr: Boolean = false,
    var isAdmin: Boolean = false,
    var ibrCertificateUrl: String = "",
    var ibrCertificateStoragePath: String = "",
    var status: String = "pendente",
    var title: String = "",
    var type: String = "acesso",
    var content: String = "",
    var mediaUrl: String = "",
    var profilePhotoUrl: String = "",
    var avatarId: String = DEFAULT_BIBLICAL_AVATAR_ID,
    var unlockedBadgeIds: List<String> = listOf(DEFAULT_BIBLICAL_BADGE_ID),
    var equippedBadgeId: String = DEFAULT_BIBLICAL_BADGE_ID,
    var badgeActivityIds: Map<String, List<String>> = emptyMap(),
    var supabaseStoragePath: String = "",
    var address: String = "",
    var birthDate: String = "",
    var createdAt: Long = 0L,
    var updatedAt: Long = 0L
)

// A lista oficial é preenchida exclusivamente pelo listener do Firestore.
val memberRequestsState = mutableStateListOf<MemberRequest>()

val loggedInMemberState = mutableStateOf<MemberRequest?>(null)
val adminAuthenticatedState = androidx.compose.runtime.mutableStateOf(false)

object MemberManager {
    private const val PREFS_NAME = "micrhema_members_prefs"
    private const val KEY_MEMBERS = "members_list"
    private const val KEY_LOGGED_IN_ID = "logged_in_member_id"
    private var membersListener: com.google.firebase.firestore.ListenerRegistration? = null

    fun stopSync() {
        membersListener?.remove()
        membersListener = null
    }

    fun syncFromFirestore(context: android.content.Context) {
        stopSync()
        try {
            val db = Firebase.firestore

            membersListener = db.collection("acessos_pendentes").addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("MemberManager", "Falha ao sincronizar solicitações de membros", e)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    Log.w("MemberManager", "Listener de solicitações retornou snapshot nulo")
                    return@addSnapshotListener
                }
                val newList = mutableListOf<MemberRequest>()
                for (document in snapshot.documents) {
                    val id = document.id
                    val firebaseUid = document.getString("firebaseUid") ?: ""
                    val name = document.getString("name") ?: ""
                    val ibrCertificateName = document.getString("ibrCertificateName") ?: ""
                    val phone = document.getString("phone") ?: ""
                    val rawIsApproved = document.getBoolean("isApproved") ?: false
                    // VIP não aprova automaticamente o acesso. A aprovação é explícita pelo ADM.
                    val isVip = document.getBoolean("isVip") ?: false
                    val isApproved = rawIsApproved
                    val isIbr = document.getBoolean("isIbr") ?: false
                    val email = document.getString("email") ?: ""
                    val isAdmin = document.getBoolean("isAdmin") ?: false
                    val ibrCertificateUrl = document.getString("ibrCertificateUrl") ?: ""
                    val ibrCertificateStoragePath = document.getString("ibrCertificateStoragePath") ?: ""
                    val status = if (isApproved || isIbr) "aprovado" else "pendente"
                    val title = document.getString("title") ?: ""
                    val type = document.getString("type") ?: "acesso"
                    val content = document.getString("content") ?: ""
                    val mediaUrl = document.getString("mediaUrl") ?: ""
                    val remoteProfilePhotoUrl = document.getString("profilePhotoUrl") ?: ""
                    val avatarId = document.getString("avatarId").orEmpty().ifBlank { DEFAULT_BIBLICAL_AVATAR_ID }
                    val unlockedBadgeIds = (document.get("unlockedBadgeIds") as? List<*>)
                        ?.mapNotNull { it?.toString() }
                        ?.filter { it.isNotBlank() }
                        ?.ifEmpty { listOf(DEFAULT_BIBLICAL_BADGE_ID) }
                        ?: listOf(DEFAULT_BIBLICAL_BADGE_ID)
                    val equippedBadgeId = document.getString("equippedBadgeId").orEmpty().ifBlank { DEFAULT_BIBLICAL_BADGE_ID }
                    val badgeActivityIds = (document.get("badgeActivityIds") as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
                        val activity = key?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val ids = (value as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                        activity to ids
                    }.toMap()
                    val supabaseStoragePath = document.getString("supabaseStoragePath") ?: ""
                    val profilePhotoUrl = resolveProfilePhotoUrl(context, id, remoteProfilePhotoUrl, supabaseStoragePath)
                    val address = document.getString("address") ?: ""
                    val birthDate = document.getString("birthDate") ?: ""
                    val createdAt = document.getLong("createdAt") ?: 0L
                    val updatedAt = document.getLong("updatedAt") ?: 0L
                                            newList.add(MemberRequest(
                        id = id,
                        firebaseUid = firebaseUid,
                        name = name,
                        ibrCertificateName = ibrCertificateName,
                        phone = phone,
                        email = email,
                        isApproved = isApproved,
                        isVip = isVip,
                        isIbr = isIbr,
                        isAdmin = isAdmin,
                        ibrCertificateUrl = ibrCertificateUrl,
                        ibrCertificateStoragePath = ibrCertificateStoragePath,
                        status = status,
                        title = title,
                        type = type,
                        content = content,
                        mediaUrl = mediaUrl,
                        profilePhotoUrl = profilePhotoUrl,
                        avatarId = avatarId,
                        unlockedBadgeIds = unlockedBadgeIds,
                        equippedBadgeId = equippedBadgeId,
                        badgeActivityIds = badgeActivityIds,

                        supabaseStoragePath = supabaseStoragePath,
                        address = address,
                        birthDate = birthDate,
                        createdAt = createdAt,
                        updatedAt = updatedAt
                    ))
                }
                memberRequestsState.replaceContentsIfChanged(newList)
                saveMembers(context)
                refreshSignedStorageUrls(context, newList)

                val loggedInId = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                        .getString(KEY_LOGGED_IN_ID, "") ?: ""
                if (loggedInId.isNotEmpty()) {
                    val member = memberRequestsState.find { it.id == loggedInId }
                    // Never drop a verified offline profile because a listener
                    // returned an empty/partial list during cache or quota issues.
                    if (member != null) {
                        loggedInMemberState.value = member
                        loadIbrProgressFromFirestore()
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MemberManager", "Firestore not initialized or error", e)
        }
    }
    
    fun deleteFromFirestore(context: android.content.Context, member: MemberRequest) {
        if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) return
        try {
            val db = Firebase.firestore
            db.collection("acessos_pendentes").document(member.id).delete()
        } catch (e: Exception) {
            Log.e("MemberManager", "Firestore not initialized or error", e)
        }
    }

    private fun resolveProfilePhotoUrl(
        context: android.content.Context,
        memberId: String,
        remoteUrl: String,
        storagePath: String
    ): String {
        if (remoteUrl.startsWith("http://") || remoteUrl.startsWith("https://")) return remoteUrl
        val localUrl = StorageManager.getLocalProfilePhotoUri(context, memberId)
        return localUrl.ifBlank { if (remoteUrl.startsWith("file://") || storagePath.isNotBlank()) "" else remoteUrl }
    }

    private fun refreshSignedStorageUrls(context: android.content.Context, members: List<MemberRequest>) {
        dataSyncScope.launch {
            members.forEach { member ->
                val profileUrl = if (member.supabaseStoragePath.isNotBlank()) {
                    runCatching {
                        StorageManager.getSignedUrl("profile-photos", member.supabaseStoragePath, member.id, context)
                    }.getOrNull().orEmpty()
                } else ""
                val certificateUrl = if (member.ibrCertificateStoragePath.isNotBlank()) {
                    runCatching {
                        StorageManager.getSignedUrl("church-documents", member.ibrCertificateStoragePath, member.id, context)
                    }.getOrNull().orEmpty()
                } else ""
                if (profileUrl.isBlank() && certificateUrl.isBlank()) return@forEach
                kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                    val index = memberRequestsState.indexOfFirst { it.id == member.id }
                    if (index >= 0) {
                        val current = memberRequestsState[index]
                        val updated = current.copy(
                            profilePhotoUrl = if (profileUrl.isNotBlank() && current.supabaseStoragePath == member.supabaseStoragePath) profileUrl else current.profilePhotoUrl,
                            ibrCertificateUrl = if (certificateUrl.isNotBlank() && current.ibrCertificateStoragePath == member.ibrCertificateStoragePath) certificateUrl else current.ibrCertificateUrl
                        )
                        memberRequestsState[index] = updated
                        if (loggedInMemberState.value?.id == member.id) loggedInMemberState.value = updated.copy()
                        saveMembers(context)
                    }
                }
            }
        }
    }

    fun saveToFirestore(context: android.content.Context, member: MemberRequest, onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
        val remoteProfilePhotoUrl = member.profilePhotoUrl.takeIf {
            it.startsWith("http://") || it.startsWith("https://")
        }.orEmpty()
        saveMembers(context)
        val firebaseReady = runCatching {
            com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)
        if (!firebaseReady) {
            onFailure(IllegalStateException("O Firebase não está inicializado nesta versão do aplicativo."))
            return
        }
        val completed = java.util.concurrent.atomic.AtomicBoolean(false)
        fun finishSuccess() {
            if (completed.compareAndSet(false, true)) onSuccess()
        }
        fun finishFailure(error: Exception) {
            if (completed.compareAndSet(false, true)) onFailure(error)
        }

        val timeoutHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val timeoutRunnable = Runnable {
            finishFailure(IllegalStateException("O Firebase demorou mais que 15 segundos para salvar. Verifique a conexão e as regras do Firestore."))
        }
        timeoutHandler.postDelayed(timeoutRunnable, 15_000L)

        try {
            val db = Firebase.firestore
            val memberMap = hashMapOf<String, Any>(
                "name" to member.name,
                "firebaseUid" to member.firebaseUid,
                "ibrCertificateName" to member.ibrCertificateName,
                "phone" to member.phone,
                "email" to member.email,
                "isApproved" to member.isApproved,
                "isVip" to false,
                "isIbr" to member.isIbr,
                "isAdmin" to member.isAdmin,
                "ibrCertificateUrl" to if (member.ibrCertificateStoragePath.isBlank()) member.ibrCertificateUrl else "",
                "ibrCertificateStoragePath" to member.ibrCertificateStoragePath,
                "status" to member.status.ifBlank { if (member.isApproved || member.isIbr) "aprovado" else "pendente" },
                "title" to member.title,
                "type" to member.type,
                "content" to member.content,
                "mediaUrl" to member.mediaUrl,
                "avatarId" to member.avatarId.ifBlank { DEFAULT_BIBLICAL_AVATAR_ID },
                "unlockedBadgeIds" to member.unlockedBadgeIds.ifEmpty { listOf(DEFAULT_BIBLICAL_BADGE_ID) },
                "equippedBadgeId" to member.equippedBadgeId.ifBlank { DEFAULT_BIBLICAL_BADGE_ID },
                "badgeActivityIds" to member.badgeActivityIds,
                "address" to member.address,
                "birthDate" to member.birthDate,
                "createdAt" to member.createdAt,
                "updatedAt" to member.updatedAt,
                "supabaseStoragePath" to member.supabaseStoragePath
            )
            if (member.supabaseStoragePath.isNotBlank()) {
                memberMap["profilePhotoUrl"] = ""
            } else if (member.profilePhotoUrl.isBlank() || remoteProfilePhotoUrl.isNotBlank()) {
                memberMap["profilePhotoUrl"] = remoteProfilePhotoUrl
            }

            fun writeDocument() {
                db.collection("acessos_pendentes").document(member.id)
                    .set(memberMap, com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        Log.d("MemberManager", "Documento de membro gravado no Firestore")
                        finishSuccess()
                    }
                    .addOnFailureListener { error ->
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        Log.e("MemberManager", "Falha ao gravar documento de membro", error)
                        finishFailure(error)
                    }
            }

            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            if (auth.currentUser != null) {
                writeDocument()
            } else {
                auth.signInAnonymously()
                    .addOnSuccessListener { writeDocument() }
                    .addOnFailureListener { error ->
                        timeoutHandler.removeCallbacks(timeoutRunnable)
                        finishFailure(error)
                    }
            }
        } catch (e: Exception) {
            timeoutHandler.removeCallbacks(timeoutRunnable)
            Log.e("MemberManager", "Erro ao preparar gravação no Firestore", e)
            finishFailure(e)
        }
    }


    /**
     * Cria um pedido de acesso estritamente pendente. Esta rota não reutiliza a
     * persistência de perfil, que é administrativa e pode conter campos protegidos.
     */
    fun submitPendingAccessRequest(
        context: android.content.Context,
        request: MemberRequest,
        onSuccess: () -> Unit = {},
        onFailure: (Exception) -> Unit = {}
    ) {
        val firebaseReady = runCatching {
            com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)
        if (!firebaseReady) {
            onFailure(IllegalStateException("O Firebase não está inicializado nesta versão do aplicativo."))
            return
        }

        val now = System.currentTimeMillis()
        request.isApproved = false
        request.isVip = false
        request.isIbr = false
        request.isAdmin = false
        request.status = "pendente"
        request.createdAt = now
        request.updatedAt = now

        val pendingData = hashMapOf<String, Any>(
            "name" to request.name,
            "ibrCertificateName" to request.ibrCertificateName,
            "phone" to request.phone,
            "email" to "",
            "isApproved" to false,
            "isVip" to false,
            "isIbr" to false,
            "isAdmin" to false,
            "status" to "pendente",
            "type" to "acesso",
            "avatarId" to request.avatarId.ifBlank { DEFAULT_BIBLICAL_AVATAR_ID },
            "createdAt" to now,
            "updatedAt" to now
        )

        Firebase.firestore.collection("acessos_pendentes").document(request.id)
            .set(pendingData)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { error ->
                Log.e("MemberManager", "Falha ao criar solicitação pendente", error)
                onFailure(error)
            }
    }

    /**
     * A lista de membros não é restaurada do aparelho. O Firestore é a única fonte
     * de verdade; este método mantém apenas a compatibilidade com chamadas antigas
     * e restaura a sessão depois que o listener remoto carregar os dados.
     */
    fun loadMembers(context: android.content.Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_MEMBERS).apply()
        val loggedInId = prefs.getString(KEY_LOGGED_IN_ID, "") ?: ""
        if (loggedInId.isNotEmpty()) {
            val trusted = MemberOfflineCache.restoreTrusted(context)
                ?.takeIf { it.id == loggedInId }
            if (trusted != null) {
                setLoggedInMember(context, trusted, bindFirebaseIdentity = false)
                // Restore the verified XP balance asynchronously: this API is suspend.
                dataSyncScope.launch {
                    XpAccountCache.restore(context, trusted)
                }
                MemberOfflineSync.schedule(context)
            } else {
                // Existing signed-in devices can migrate from Firestore's disk
                // cache without requiring their old Firebase Auth token or quota.
                dataSyncScope.launch {
                    val restored = MemberOfflineCache.restoreLegacy(context)
                    if (restored != null && prefs.getString(KEY_LOGGED_IN_ID, "") == restored.id) {
                        kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                            if (loggedInMemberState.value == null) {
                                setLoggedInMember(context, restored, bindFirebaseIdentity = false)
                                XpAccountCache.restore(context, restored)
                                MemberOfflineSync.schedule(context)
                            }
                        }
                    }
                }
            }
        }
    }

    /** A lista de membros nunca é salva localmente; toda alteração deve ir para o Firestore. */
    fun saveMembers(context: android.content.Context) {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MEMBERS)
            .apply()
    }
    
    suspend fun bindFirebaseUidToLoggedInMember(context: android.content.Context, firebaseUid: String) {
        val member = loggedInMemberState.value ?: return
        if (firebaseUid.isBlank() || member.firebaseUid == firebaseUid) return

        member.firebaseUid = firebaseUid
        val index = memberRequestsState.indexOfFirst { it.id == member.id }
        if (index >= 0) memberRequestsState[index] = member.copy()
        loggedInMemberState.value = member.copy()
        saveMembers(context)

        if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
            Firebase.firestore.collection("acessos_pendentes").document(member.id)
                .set(mapOf("firebaseUid" to firebaseUid), com.google.firebase.firestore.SetOptions.merge())
                .await()
        }
    }

    fun setLoggedInMember(
        context: android.content.Context,
        member: MemberRequest?,
        bindFirebaseIdentity: Boolean = true,
        preserveAdminFirebaseOnLogout: Boolean = false
    ) {
        loggedInMemberState.value = member
        member?.let { BadgeActivityTracker.reconcile(context, it) }
        loadIbrProgressFromFirestore()
        context.getSharedPreferences("micrhema_member_session", android.content.Context.MODE_PRIVATE)
            .edit()
            .putBoolean("isIbr", member?.isIbr == true)
            .putString("memberId", member?.id.orEmpty())
            .apply()
        runCatching {
            val messaging = com.google.firebase.messaging.FirebaseMessaging.getInstance()
            if (member?.isIbr == true) messaging.subscribeToTopic("ibr_users")
            else messaging.unsubscribeFromTopic("ibr_users")
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        if (member == null) {
            prefs.edit().remove(KEY_LOGGED_IN_ID).apply()
            // Explicit logout and remote revocation must invalidate offline access.
            MemberOfflineCache.clear(context)
            if (!preserveAdminFirebaseOnLogout) {
                runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().signOut() }
            }
            runCatching { MemberFirebaseAuth.get().signOut() }
        } else {
            prefs.edit().putString(KEY_LOGGED_IN_ID, member.id).apply()
            UserSettingsManager.loadSettings(context)
            if (bindFirebaseIdentity) {
                dataSyncScope.launch {
                    runCatching {
                        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
                        val firebaseUser = auth.currentUser
                            ?: auth.signInAnonymously().await().user
                        firebaseUser?.let { bindFirebaseUidToLoggedInMember(context, it.uid) }
                    }.onFailure { error ->
                        Log.w("MemberManager", "Não foi possível preparar a sessão Firebase do perfil", error)
                    }
                }
            }
        }
    }
}


data class IbrChapter(
    var id: String = "",
    var title: String = "",
    var description: String = "",
    var durationMinutes: Int = 0,
    var type: String = "VIDEO", // VIDEO, AUDIO, TEXT
    var videoUrl: String = "", // URL to video stream or YouTube
    var audioUrl: String = "", // URL to audio stream
    var textContent: String = "", // For TEXT type
    var studyPdfUrl: String = "", // PDF opcional para conteúdo de estudo
    var studyDocxUrl: String = "", // Word .docx opcional para conteúdo de estudo
    var accessMode: String = "FREE", // FREE, AFTER_PREVIOUS, MANUAL_LOCKED
    var isYoutube: Boolean = false,
    var youtubeId: String = "" // if Youtube link
)

data class IbrCourse(
    var id: String = "",
    var title: String = "",
    var theme: String = "", // e.g., "Teologia", "História Bíblica", "Vida Cristã"
    var description: String = "",
    var imageUrl: String = "",
    var accessMode: String = "AUTO", // AUTO, UNLOCKED, LOCKED
    var chapters: List<IbrChapter> = emptyList()
)

data class IbrProgress(
    var courseId: String = "",
    var chapterId: String = "",
    var lastPositionSeconds: Int = 0,
    var totalDurationSeconds: Int = 0,
    var isCompleted: Boolean = false
)

val ibrCoursesState = mutableStateListOf<IbrCourse>()

val ibrProgressState = mutableStateListOf<IbrProgress>()



enum class ThemeMode { SYSTEM, LIGHT, DARK }

object SettingsManager {
    private const val PREFS_NAME = "micrhema_settings_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_OFFLINE_MODE = "offline_mode"

    fun getThemeMode(context: android.content.Context): ThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val modeStr = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        return try { ThemeMode.valueOf(modeStr) } catch (e: Exception) { ThemeMode.SYSTEM }
    }

    fun setThemeMode(context: android.content.Context, mode: ThemeMode) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun isOfflineMode(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_OFFLINE_MODE, false)
    }

    fun setOfflineMode(context: android.content.Context, isOffline: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_OFFLINE_MODE, isOffline).apply()
    }
}

val currentThemeMode = androidx.compose.runtime.mutableStateOf(ThemeMode.SYSTEM)
val isOfflineModeState = androidx.compose.runtime.mutableStateOf(false)

data class AdminAppSettings(
    var notificationsEnabled: Boolean = true,
    var showDonationsTab: Boolean = true,
    var bannerRotationSeconds: Long = 6L,
    var forceUpdateEnabled: Boolean = false,
    var minimumVersionName: String = "",
    var updatedAt: Long = 0L
)

val adminAppSettingsState = androidx.compose.runtime.mutableStateOf(AdminAppSettings())

fun loadAdminAppSettings() {
    runCatching {
        val prefs = com.google.firebase.FirebaseApp.getInstance().applicationContext
            .getSharedPreferences("micrhema_update_policy", android.content.Context.MODE_PRIVATE)
        adminAppSettingsState.value = adminAppSettingsState.value.copy(
            forceUpdateEnabled = prefs.getBoolean("enabled", false),
            minimumVersionName = prefs.getString("minimum", "").orEmpty())
    }
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) return
    com.google.firebase.Firebase.firestore.collection("settings").document("app")
        .addSharedSnapshotListener("content:settings:app") { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) return@addSharedSnapshotListener
            val settings = AdminAppSettings(
                notificationsEnabled = snapshot.getBoolean("notificationsEnabled") ?: true,
                showDonationsTab = snapshot.getBoolean("showDonationsTab") ?: true,
                bannerRotationSeconds = (snapshot.getLong("bannerRotationSeconds") ?: 6L).coerceIn(3L, 12L),
                forceUpdateEnabled = snapshot.getBoolean("forceUpdateEnabled") ?: false,
                minimumVersionName = snapshot.getString("minimumVersionName").orEmpty(),
                updatedAt = snapshot.getLong("updatedAt") ?: 0L
            )
            adminAppSettingsState.value = settings
            runCatching {
                com.google.firebase.FirebaseApp.getInstance().applicationContext
                    .getSharedPreferences("micrhema_update_policy", android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean("enabled", settings.forceUpdateEnabled)
                    .putString("minimum", settings.minimumVersionName).apply()
            }
            runCatching {
                com.google.firebase.FirebaseApp.getInstance().applicationContext
                    .getSharedPreferences("micrhema_admin_settings", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("notificationsEnabled", settings.notificationsEnabled)
                    .apply()
            }
        }
}

fun saveAdminAppSettings(
    settings: AdminAppSettings,
    onSuccess: () -> Unit = {},
    onFailure: (Exception) -> Unit = {}
) {
    val persistedSettings = settings.copy(updatedAt = System.currentTimeMillis())
    adminAppSettingsState.value = persistedSettings
    runCatching {
        com.google.firebase.FirebaseApp.getInstance().applicationContext
            .getSharedPreferences("micrhema_admin_settings", android.content.Context.MODE_PRIVATE)
            .edit()
            .putBoolean("notificationsEnabled", persistedSettings.notificationsEnabled)
            .apply()
    }
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) {
        onFailure(IllegalStateException("Firebase não configurado"))
        return
    }
    com.google.firebase.Firebase.firestore.collection("settings").document("app").set(
        mapOf(
            "notificationsEnabled" to persistedSettings.notificationsEnabled,
            "showDonationsTab" to persistedSettings.showDonationsTab,
            "bannerRotationSeconds" to persistedSettings.bannerRotationSeconds.coerceIn(3L, 12L),
            "updatedAt" to persistedSettings.updatedAt
        ),
        com.google.firebase.firestore.SetOptions.merge()
    ).addOnSuccessListener { onSuccess() }
        .addOnFailureListener { onFailure(it) }
}

data class ContentBook(
    var id: String = "",
    var title: String = "",
    var author: String = "",
    var coverUrl: String = "",
    var contentText: String = "",
    var bookUrl: String = "",
    var isCached: Boolean = false,
    var progress: Float = 0f,
    var lastPosition: Long = 0L,
    var type: String = "livro",
    var content: String = "",
    var mediaUrl: String = "",
    var isApproved: Boolean = true
)

data class ContentAudio(
    var id: String = "",
    var title: String = "",
    var artist: String = "",
    var audioUrl: String = "",
    var coverUrl: String = "",
    var isCached: Boolean = false,
    var progress: Float = 0f,
    var lastPosition: Long = 0L,
    var type: String = "audio",
    var content: String = "",
    var mediaUrl: String = "",
    var isApproved: Boolean = true
)

data class ContentVideo(
    var id: String = "",
    var title: String = "",
    var description: String = "",
    var videoUrl: String = "",
    var thumbnailUrl: String = "",
    var isCached: Boolean = false,
    var progress: Float = 0f,
    var lastPosition: Long = 0L,
    var type: String = "video",
    var content: String = "",
    var mediaUrl: String = "",
    var isApproved: Boolean = true
)

data class AlbumPhoto(
    var url: String = "",
    var caption: String = ""
)

data class ContentPhotoAlbum(
    var id: String = "",
    var title: String = "",
    var description: String = "",
    var coverUrl: String? = null,
    var photos: List<AlbumPhoto> = emptyList(),
    var driveFolderUrl: String = "",
    var coverScale: Float = 1f,
    var coverOffsetX: Float = 0f,
    var coverOffsetY: Float = 0f,
    var coverFit: Boolean = false
)


val vipBooksState = androidx.compose.runtime.mutableStateListOf<ContentBook>()
val vipAudiosState = androidx.compose.runtime.mutableStateListOf<ContentAudio>()
val vipVideosState = androidx.compose.runtime.mutableStateListOf<ContentVideo>()
val vipAlbumsState = androidx.compose.runtime.mutableStateListOf<ContentPhotoAlbum>()
val vipCoursesState = androidx.compose.runtime.mutableStateListOf<IbrCourse>()

val contentBooksState = androidx.compose.runtime.mutableStateListOf<ContentBook>()
val contentAudiosState = androidx.compose.runtime.mutableStateListOf<ContentAudio>()
val contentVideosState = androidx.compose.runtime.mutableStateListOf<ContentVideo>()
val contentAlbumsState = androidx.compose.runtime.mutableStateListOf<ContentPhotoAlbum>()
val serviceVideosState = androidx.compose.runtime.mutableStateListOf<ServiceVideoModel>()

fun loadContentFromFirebase(context: Context) {
    val appContext = context.applicationContext
    if (!ContentPreferenceManager.shouldAcceptAutomaticUpdate()) return
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        try {
            val db = Firebase.firestore
            GlobalStateManager.initializeRealtimeUpdates(appContext)
            loadAdminAppSettings()

            // FREE CONTENT
            db.collection("conteudos_books").addSharedSnapshotListener("content:conteudos_books") { snapshot, e ->
                if (e != null || snapshot == null) return@addSharedSnapshotListener
                val list = snapshot.documents.mapNotNull { try { it.toObject(ContentBook::class.java) } catch(ex: Exception) { null } }
                contentBooksState.replaceContentsIfChanged(list)
                ContentPreferenceManager.preloadImages(appContext, list.map { it.coverUrl })
                ContentPreferenceManager.backupIfEnabled(appContext)
            }
            db.collection("discipulado_pdfs")
                .addSharedSnapshotListener("content:discipulado_pdfs") { snapshot, e ->
                    if (e != null || snapshot == null) return@addSharedSnapshotListener
                    val list = snapshot.documents
                        .mapNotNull { document ->
                            runCatching { document.toObject(DiscipuladoPdf::class.java) }
                                .getOrNull()
                                ?.also { if (it.id.isBlank()) it.id = document.id }
                        }
                        .filter { it.isPublished }
                        .sortedWith(compareBy<DiscipuladoPdf> { it.order }.thenByDescending { it.createdAt })
                    discipuladoPdfsState.replaceContentsIfChanged(list)
                    ContentPreferenceManager.preloadImages(appContext, list.map { it.coverUrl })
                    ContentPreferenceManager.backupIfEnabled(appContext)
                }

            // Each content collection already has its own realtime listener. A global
            // sync_trigger previously downloaded every collection at startup and after
            // each devotional edit. Keep full server refresh only for user actions.
            var audiosInitialized = false
            db.collection("conteudos_audios").addSharedSnapshotListener("content:conteudos_audios") { snapshot, e ->
                if (e != null || snapshot == null) return@addSharedSnapshotListener
                val list = snapshot.documents.mapNotNull { try { it.toObject(ContentAudio::class.java) } catch(ex: Exception) { null } }
                if (!audiosInitialized) {
                    NotificationHelper.rememberMediaIds(appContext, list.map { it.id })
                    audiosInitialized = true
                } else {
                    val knownIds = context.getSharedPreferences("micrhema_prefs", Context.MODE_PRIVATE)
                        .getStringSet("notified_media_ids", emptySet()) ?: emptySet()
                    snapshot.documentChanges
                        .filter { it.type == com.google.firebase.firestore.DocumentChange.Type.ADDED && it.document.id !in knownIds }
                        .forEach { change ->
                            NotificationHelper.showNotification(
                                context = context,
                                title = "Novo áudio em Mídia",
                                message = change.document.getString("title") ?: "Novo áudio disponível",
                                category = NotificationHelper.Category.MEDIA,
                                respectPreferences = true,
                                destinationDocumentId = change.document.id,
                                notificationData = mapOf("collection" to "conteudos_audios")
                            )
                            NotificationHelper.rememberMediaIds(appContext, listOf(change.document.id))
                        }
                }
                contentAudiosState.replaceContentsIfChanged(list)
                ContentPreferenceManager.preloadImages(appContext, list.map { it.coverUrl })
                ContentPreferenceManager.backupIfEnabled(appContext)
            }
            db.collection("conteudos_albums").addSharedSnapshotListener("content:conteudos_albums") { snapshot, e ->
                if (e != null || snapshot == null) return@addSharedSnapshotListener
                val list = snapshot.documents.mapNotNull { try { it.toObject(ContentPhotoAlbum::class.java) } catch(ex: Exception) { null } }
                contentAlbumsState.replaceContentsIfChanged(list)
                ContentPreferenceManager.backupIfEnabled(appContext)
            }
            
            // IBR CONTENT
            db.collection("vip_books").addSharedSnapshotListener("content:vip_books") { snapshot, e ->
                if (e != null || snapshot == null) return@addSharedSnapshotListener
                val list = snapshot.documents.mapNotNull { try { it.toObject(ContentBook::class.java) } catch(ex: Exception) { null } }
                vipBooksState.replaceContentsIfChanged(list)
            }
            db.collection("vip_audios").addSharedSnapshotListener("content:vip_audios") { snapshot, e ->
                if (e != null || snapshot == null) return@addSharedSnapshotListener
                val list = snapshot.documents.mapNotNull { try { it.toObject(ContentAudio::class.java) } catch(ex: Exception) { null } }
                vipAudiosState.replaceContentsIfChanged(list)
            }
                        db.collection("vip_albums").addSharedSnapshotListener("content:vip_albums") { snapshot, e ->
                if (e != null || snapshot == null) return@addSharedSnapshotListener
                val list = snapshot.documents.mapNotNull { try { it.toObject(ContentPhotoAlbum::class.java) } catch(ex: Exception) { null } }
                vipAlbumsState.replaceContentsIfChanged(list)
            }
            db.collection("vip_courses").addSharedSnapshotListener("content:vip_courses") { snapshot, e ->
            if (e != null || snapshot == null) return@addSharedSnapshotListener
            val list = snapshot.documents.mapNotNull { try { it.toObject(IbrCourse::class.java) } catch(e: Exception) { null } }
            vipCoursesState.replaceContentsIfChanged(list)
        }
        
        db.collection("settings").document("about").addSharedSnapshotListener("content:settings:about") { snapshot, e ->
            if (e != null || snapshot == null || !snapshot.exists()) return@addSharedSnapshotListener
            pastorNameState.value = snapshot.getString("pastorName") ?: pastorNameState.value
            pastorTitleState.value = snapshot.getString("pastorTitle") ?: pastorTitleState.value
            missionTaglineState.value = snapshot.getString("missionTagline") ?: missionTaglineState.value
            rhemaMeaningState.value = snapshot.getString("rhemaMeaning") ?: rhemaMeaningState.value
        }
        
        db.collection("app_tabs").addSharedSnapshotListener("content:app_tabs") { snapshot, e ->
            if (e != null || snapshot == null) return@addSharedSnapshotListener
            val list = snapshot.documents.mapNotNull { try { it.toObject(AppTab::class.java) } catch(ex: Exception) { null } }
            val normalizedTabs = ensureDiscipuladoTab(list)
            appTabsState.replaceContentsIfChanged(normalizedTabs.sortedBy { it.order })
        }
        
        db.collection("equipe").orderBy("order").addSharedSnapshotListener("content:equipe") { snapshot, e ->
            if (e != null || snapshot == null) return@addSharedSnapshotListener
            val list = snapshot.documents.mapNotNull { try { it.toObject(TeamMember::class.java) } catch(ex: Exception) { null } }
            teamMembersState.replaceContentsIfChanged(list)
        }
        
                
                
                
                
        // Pedidos de oração são carregados por PrayerRepository:
        // o usuário lê somente os próprios pedidos e o ADM lê a fila completa.
        
        db.collection("ibr_courses").addSharedSnapshotListener("content:ibr_courses") { snapshot, e ->
            if (e != null || snapshot == null) return@addSharedSnapshotListener
            val list = snapshot.documents.mapNotNull { try { it.toObject(IbrCourse::class.java) } catch(ex: Exception) { null } }
            ibrCoursesState.replaceContentsIfChanged(list)
        }
        
                
    } catch (e: Exception) {
        android.util.Log.e("Data", "Firestore not initialized or error", e)
    }
}

}

data class TeamMember(
    var id: String = "",
    var name: String = "",
    var role: String = "",
    var imageUrl: String = "",
    var order: Int = 0,
    var category: String = "Pastores",
    var title: String = "",
    var type: String = "equipe",
    var content: String = "",
    var mediaUrl: String = "",
    var isApproved: Boolean = true
)

val teamMembersState = androidx.compose.runtime.mutableStateListOf<TeamMember>(
    TeamMember(id = "team_1", name = "Evaldo e Denilza", role = "Pastores", category = "Pastoral", order = 1, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000506-55fe455fe5/IMG_2580.jpeg?ph=bf16b0ed3a"),
    TeamMember(id = "team_2", name = "Pb Alessandro e Silvana", role = "Presbíteros", category = "Pastoral", order = 2, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000508-0cca70cca9/IMG_2582.jpeg?ph=bf16b0ed3a"),
    TeamMember(id = "team_3", name = "Dac. Rosemeiry", role = "Diaconisa", category = "Diaconato", order = 3, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000494-ee984ee985/1000030995.png?ph=bf16b0ed3a"),
    TeamMember(id = "team_4", name = "Pr Alexsandro e Pra Antônia", role = "Pastores", category = "Pastoral", order = 4, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000510-454a6454a9/IMG_2584.jpeg?ph=bf16b0ed3a"),
    TeamMember(id = "team_5", name = "Júlia", role = "Líder de Jovens", category = "Liderança", order = 5, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000498-5503255034/1000031100.png?ph=bf16b0ed3a"),
    TeamMember(id = "team_6", name = "Dac. Priscila e Josineide", role = "Dirigentes do circulo de Oração", category = "Liderança", order = 6, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000530-d79abd79ad/IMG-20260215-WA0022.jpeg?ph=bf16b0ed3a"),
    TeamMember(id = "team_7", name = "Edimara de Andrade", role = "Líder", category = "Liderança", order = 7, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000514-e45b9e45bb/IMG_2586.jpeg?ph=bf16b0ed3a"),
    TeamMember(id = "team_8", name = "Josineide e Lucineide", role = "Líderes", category = "Liderança", order = 8, imageUrl = "https://bf16b0ed3a.cbaul-cdnwnd.com/33d00cab3ecde9380e3cf364b55ce6c5/200000528-69b4a69b4c/IMG-20260210-WA0080.jpeg?ph=bf16b0ed3a")
)



enum class TabContentType {
    SYSTEM, WEBVIEW, EXTERNAL, NATIVE, PHOTOS, VIDEOS, LINKS, MIXED
}

data class CustomTabContent(
    var id: String = "",
    var title: String = "",
    var subtitle: String = "",
    var fileUrl: String = "",
    var type: String = "" // "PDF", "VIDEO", "PHOTO", "MUSIC"
)

data class DiscipuladoPdf(
    var id: String = "",
    var title: String = "",
    var subtitle: String = "",
    var description: String = "",
    var category: String = "Estudos bíblicos",
    var coverUrl: String = "",
    var storagePath: String = "",
    var fileUrl: String = "",
    var fileType: String = "pdf",
    var pageCount: Int = 0,
    var order: Int = 0,
    @get:com.google.firebase.firestore.PropertyName("isPublished")
    @set:com.google.firebase.firestore.PropertyName("isPublished")
    var isPublished: Boolean = true,
    var scheduledPublishAt: Long = 0,
    var releaseNotificationPending: Boolean = false,
    var releaseNotificationState: String = "",
    var releaseNotificationLeaseUntil: String = "",
    var publishedAt: Long = 0,
    var createdAt: Long = System.currentTimeMillis()
)

val discipuladoPdfsState = androidx.compose.runtime.mutableStateListOf<DiscipuladoPdf>()

data class AppTab(
    var id: String = "",
    var title: String = "",
    var iconName: String = "",
    var isPrivate: Boolean = false,
    var isVisible: Boolean = true,
    var showInBottomBar: Boolean = true,
    var order: Int = 0,
    var type: TabContentType = TabContentType.SYSTEM,
    var systemRoute: String? = null,
    var webUrl: String = "",
    var customContents: List<CustomTabContent> = emptyList()
)

enum class ContentType {
    BOOK, AUDIO, VIDEO, ALBUM
}

data class RecentlyViewedItem(
    var id: String = "",
    var title: String = "",
    var subtitle: String = "",
    var imageUrl: String = "",
    var type: ContentType = ContentType.BOOK,
    var isCached: Boolean = false,
    var progress: Float = 0f
)

val recentlyViewedState = androidx.compose.runtime.mutableStateListOf<RecentlyViewedItem>()

fun addRecentlyViewed(context: Context, item: RecentlyViewedItem) {
    if (!currentSettingsState.value.trackPlaybackHistory) return
    recentlyViewedState.removeAll { it.id == item.id && it.type == item.type }
    recentlyViewedState.add(0, item)
    if (recentlyViewedState.size > 10) recentlyViewedState.removeAt(recentlyViewedState.lastIndex)
    ContentPreferenceManager.backupIfEnabled(context)
}

val appTabsState = androidx.compose.runtime.mutableStateListOf<AppTab>()

fun ensureDiscipuladoTab(tabs: List<AppTab>): List<AppTab> {
    if (tabs.any { it.id == "discipulado_tab" || it.systemRoute == Screen.Discipulado.route }) {
        return tabs.map { tab ->
            if (tab.id == "discipulado_tab" || tab.systemRoute == Screen.Discipulado.route)
                tab.copy(isPrivate = false, isVisible = true, type = TabContentType.SYSTEM, systemRoute = Screen.Discipulado.route)
            else tab
        }
    }
    val insertOrder = (tabs.firstOrNull { it.systemRoute == Screen.Ibr.route }?.order ?: 4) + 1
    val shifted = tabs.map { tab ->
        if (tab.order >= insertOrder) tab.copy(order = tab.order + 1) else tab
    }.toMutableList()
    shifted.add(AppTab("discipulado_tab", "Discipulado", "MenuBook", false, true, false, insertOrder, TabContentType.SYSTEM, Screen.Discipulado.route))
    return shifted
}

fun initializeTabs() {
    if (appTabsState.isNotEmpty()) return
    val defaultTabs = listOf(
        AppTab("1", "Início", "Home", false, true, true, 0, TabContentType.SYSTEM, Screen.Home.route),
        AppTab("bible_tab", "Bíblia", "MenuBook", false, true, true, 1, TabContentType.SYSTEM, "bible"),
        AppTab("2", "Cultos", "DateRange", false, true, true, 2, TabContentType.SYSTEM, Screen.Services.route),
        AppTab("3", "Devocionais", "Book", false, true, false, 3, TabContentType.SYSTEM, Screen.Devotionals.route),
        AppTab("4", "Cursos IBR", "School", false, true, false, 4, TabContentType.SYSTEM, Screen.Ibr.route),
        AppTab("discipulado_tab", "Discipulado", "MenuBook", false, true, false, 5, TabContentType.SYSTEM, Screen.Discipulado.route),
        AppTab("5", "Mídia", "PlayArrow", false, true, false, 6, TabContentType.SYSTEM, Screen.Content.route),
        AppTab("6", "Pedidos de Oração", "Favorite", false, true, true, 7, TabContentType.SYSTEM, Screen.Prayer.route),
        AppTab("plans_tab", "Planos", "List", false, true, false, 8, TabContentType.SYSTEM, "plans"),
        AppTab("team_tab", "Equipe", "Groups", false, true, false, 9, TabContentType.SYSTEM, Screen.Team.route),
        AppTab("7", "Membros", "Person", false, true, false, 10, TabContentType.SYSTEM, Screen.Members.route),
        AppTab("8", "Sobre", "Info", false, true, false, 11, TabContentType.SYSTEM, Screen.About.route),
        AppTab("settings_tab", "Configurações", "Settings", false, true, false, 12, TabContentType.SYSTEM, Screen.Settings.route),
        AppTab("10", "Dízimos e Ofertas", "VolunteerActivism", false, true, false, 13, TabContentType.SYSTEM, Screen.Donations.route),
        AppTab("admin_tab", "Área ADM", "Lock", false, true, false, 14, TabContentType.SYSTEM, Screen.Admin.route)
    )
    appTabsState.addAll(defaultTabs)
}

fun loadTeamMembersFromFirebase() {
    //
}


fun syncIbrProgressToFirestore(progress: IbrProgress) {
    val userId = loggedInMemberState.value?.id ?: return
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("users").document(userId).collection("ibrProgress").document("${progress.courseId}_${progress.chapterId}")
        .set(progress)
        .addOnFailureListener { e -> e.printStackTrace() }
}

private var ibrProgressListener: com.google.firebase.firestore.ListenerRegistration? = null
private var ibrProgressOwner: String? = null
private var ibrProgressGeneration = 0L

fun loadIbrProgressFromFirestore() {
    val userId = loggedInMemberState.value?.id?.takeIf { it.isNotBlank() }
    if (userId == ibrProgressOwner && ibrProgressListener != null) return
    ibrProgressListener?.remove()
    ibrProgressListener = null
    val generation = ++ibrProgressGeneration
    if (userId != ibrProgressOwner || userId == null) ibrProgressState.clear()
    ibrProgressOwner = userId
    if (userId == null) return

    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    ibrProgressListener = db.collection("users").document(userId).collection("ibrProgress")
        .addSnapshotListener { snapshot, error ->
            if (generation != ibrProgressGeneration || loggedInMemberState.value?.id != userId) return@addSnapshotListener
            if (error != null) {
                // Allow a later explicit/member refresh to retry the same listener.
                ibrProgressListener?.remove()
                ibrProgressListener = null
                return@addSnapshotListener
            }
            if (snapshot == null) return@addSnapshotListener
            val list = snapshot.documents.mapNotNull { runCatching { it.toObject(IbrProgress::class.java) }.getOrNull() }
            ibrProgressState.replaceContentsIfChanged(list)
        }
}

fun addContentBook(item: ContentBook) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_books").document(item.id).set(item)
            .addOnSuccessListener { NotificationDispatcher.enqueue("all_users", "Foi adicionado o livro", item.title, "conteudos_books", item.id) }
    }
}
fun removeContentBook(item: ContentBook) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_books").document(item.id).delete()
    }
}

fun addContentAudio(item: ContentAudio) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_audios").document(item.id).set(item)
            .addOnSuccessListener { NotificationDispatcher.enqueue("all_users", "Foi adicionado um áudio em mídia", item.title, "conteudos_audios", item.id) }
    }
}
fun removeContentAudio(item: ContentAudio) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_audios").document(item.id).delete()
    }
}

fun addContentVideo(item: ContentVideo) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_videos").document(item.id).set(item)
            .addOnSuccessListener { NotificationDispatcher.enqueue("all_users", "Foi adicionado o vídeo", item.title, "conteudos_videos", item.id) }
    }
}
fun removeContentVideo(item: ContentVideo) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_videos").document(item.id).delete()
    }
}

fun addContentPhotoAlbum(item: ContentPhotoAlbum) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_albums").document(item.id).set(item)
    }
}
fun removeContentPhotoAlbum(item: ContentPhotoAlbum) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("conteudos_albums").document(item.id).delete()
    }
}

fun addIbrCourse(item: IbrCourse, notifyUsers: Boolean = true) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("ibr_courses").document(item.id).set(item)
            .addOnSuccessListener { if (notifyUsers) NotificationDispatcher.enqueue("ibr_users", "Novo conteúdo IBR disponível", item.title, "ibr_courses", item.id) }
    }
}
fun removeIbrCourse(item: IbrCourse) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("ibr_courses").document(item.id).delete()
    }
}

fun addServiceVideo(item: ServiceVideoModel) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("cultos").document(item.id).set(item)
    }
}
fun removeServiceVideo(item: ServiceVideoModel) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("cultos").document(item.id).delete()
    }
}

fun addDevotional(context: android.content.Context, item: Devotional) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("devocionais").document(item.id).set(item)
            .addOnSuccessListener {
                android.widget.Toast.makeText(context, "Devocional salvo com sucesso!", android.widget.Toast.LENGTH_SHORT).show()
                NotificationDispatcher.enqueue("all_users", "Novo devocional disponível", item.title, "devocionais", item.id)
                // Update timestamp for GlobalStateManager
                Firebase.firestore.collection("settings").document("sync_trigger").set(mapOf("timestamp" to System.currentTimeMillis()))
            }
            .addOnFailureListener { e ->
                android.widget.Toast.makeText(context, "Erro ao salvar: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
    }
}
fun removeDevotional(context: android.content.Context, item: Devotional) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("devocionais").document(item.id).delete()
            .addOnSuccessListener {
                android.widget.Toast.makeText(context, "Removido com sucesso!", android.widget.Toast.LENGTH_SHORT).show()
                Firebase.firestore.collection("settings").document("sync_trigger").set(mapOf("timestamp" to System.currentTimeMillis()))
            }
            .addOnFailureListener { e ->
                android.widget.Toast.makeText(context, "Erro ao remover: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
    }
}

fun addChurchService(item: ChurchService) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("cultos_agenda").document(item.id).set(item)
            .addOnSuccessListener { NotificationDispatcher.enqueue("all_users", "Hoje tem ${item.title}", "Confira a programação e os horários.", "cultos_agenda", item.id) }
    }
}
fun removeChurchService(item: ChurchService) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("cultos_agenda").document(item.id).delete()
    }
}

fun removeBibleNews(item: BibleNews) {
    if (isOfflineModeState.value) return
    val db = com.google.firebase.Firebase.firestore
    db.collection("bible_news").document(item.id.toString()).delete()
}

fun addBibleNews(item: BibleNews) {
    if (isOfflineModeState.value) return
    val db = com.google.firebase.Firebase.firestore
    db.collection("bible_news").document(item.id.toString()).set(BibleNewsEditorial.decorate(item))
}

fun addChurchEvent(item: ChurchEvent) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("events").document(item.id).set(item)
    }
}
fun removeChurchEvent(item: ChurchEvent) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("events").document(item.id).delete()
    }
}

fun addCarouselItem(item: CarouselItem) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("carousel_items").document(item.id).set(item)
    }
}
fun removeCarouselItem(item: CarouselItem) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("carousel_items").document(item.id).delete()
    }
}

fun addPrayerRequest(
    item: PrayerRequest,
    onSuccess: () -> Unit = {},
    onFailure: (Exception) -> Unit = {}
) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) {
        onFailure(IllegalStateException("Firebase não configurado"))
        return
    }
    Firebase.firestore.collection("prayer_requests").document(item.id).set(item)
        .addOnSuccessListener { onSuccess() }
        .addOnFailureListener { onFailure(it) }
}
fun removePrayerRequest(item: PrayerRequest) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("prayer_requests").document(item.id).delete()
    }
}

fun addAppTab(item: AppTab) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("app_tabs").document(item.id).set(item)
    }
}
fun removeAppTab(item: AppTab) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isNotEmpty()) {
        Firebase.firestore.collection("app_tabs").document(item.id).delete()
    }
}



val bibleNewsState = androidx.compose.runtime.mutableStateListOf<BibleNews>()
val biblePlansState = androidx.compose.runtime.mutableStateListOf<PlanCategory>().apply { addAll(PlansData.categories) }
val planSyncErrorState = androidx.compose.runtime.mutableStateOf("")
val dailyNewsNotificationIdState = androidx.compose.runtime.mutableStateOf<Int?>(null)

fun loadDailyNewsNotificationSelection() {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) return
    com.google.firebase.Firebase.firestore.collection("settings").document("daily_news")
        .addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
            dailyNewsNotificationIdState.value = snapshot.getLong("selectedNewsId")?.toInt()
        }
}

fun selectDailyNewsNotification(news: BibleNews, onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) {
        onFailure(IllegalStateException("Firebase não configurado"))
        return
    }
    com.google.firebase.Firebase.firestore.collection("settings").document("daily_news").set(
        mapOf(
            "selectedNewsId" to news.id,
            "title" to news.title,
            "summary" to news.summary,
            "content" to news.content,
            "updatedAt" to System.currentTimeMillis()
        ),
        com.google.firebase.firestore.SetOptions.merge()
    ).addOnSuccessListener {
        dailyNewsNotificationIdState.value = news.id
        onSuccess()
    }.addOnFailureListener { onFailure(it) }
}

fun clearDailyNewsNotification(onSuccess: () -> Unit = {}, onFailure: (Exception) -> Unit = {}) {
    if (com.aistudio.micrhema.BuildConfig.FIREBASE_PROJECT_ID.isEmpty()) {
        onFailure(IllegalStateException("Firebase não configurado"))
        return
    }
    com.google.firebase.Firebase.firestore.collection("settings").document("daily_news")
        .delete()
        .addOnSuccessListener {
            dailyNewsNotificationIdState.value = null
            onSuccess()
        }
        .addOnFailureListener { onFailure(it) }
}

fun syncBibleNewsAndPlans() {
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    loadDailyNewsNotificationSelection()
    
    // Sync News: a Home e a Central carregam somente a primeira página.
    BibleNewsPagination.start()
    
    // Sync Plans
    db.collection("bible_plans").addSharedSnapshotListener("content:bible_plans") { snapshot, e ->
        if (e != null || snapshot == null) {
            planSyncErrorState.value = "Listener erro: $e"
            return@addSharedSnapshotListener
        }
        val firstDocThemes = snapshot.documents.firstOrNull()?.get("themes") as? List<*>
        val needsUpdate = snapshot.isEmpty || (firstDocThemes != null && firstDocThemes.size < 37)
        if (needsUpdate) {
            PlansData.categories.forEach { cat ->
                db.collection("bible_plans").document(cat.name).set(mapOf(
                    "name" to cat.name,
                    "color" to cat.color.value.toLong(),
                    "themes" to cat.themes.map { theme ->
                        mapOf(
                            "title" to theme.title,
                            "content" to theme.content,
                            "verses" to theme.verses,
                            "imageUrl" to theme.imageUrl
                        )
                    }
                ))
            }
            biblePlansState.replaceContentsIfChanged(PlansData.categories)
        } else {
            val list = snapshot.documents.mapNotNull { doc ->
                try {
                    val name = doc.getString("name") ?: ""
                    val colorValue = doc.getLong("color") ?: 0L
                    val themesList = doc.get("themes") as? List<Map<String, Any>> ?: emptyList()
                    val themes = themesList.map { t ->
                        PlanTheme(
                            title = t["title"] as? String ?: "",
                            content = t["content"] as? String ?: "",
                            verses = t["verses"] as? List<String> ?: emptyList(),
                            imageUrl = t["imageUrl"] as? String ?: ""
                        )
                    }
                    PlanCategory(name, androidx.compose.ui.graphics.Color(colorValue.toULong()), themes)
                } catch (ex: Exception) { android.util.Log.e("BIBLE_PLANS_SYNC", "Error parsing plan", ex); planSyncErrorState.value = ex.toString(); null }
            }
            biblePlansState.replaceContentsIfChanged(list)
        }
    }
}


data class FavoriteItem(
    val id: String = "",
    val type: String = "", // "bible" or "devotional"
    val reference: String = "",
    val text: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

val favoriteItemsState = androidx.compose.runtime.mutableStateListOf<FavoriteItem>()

fun loadFavoritesFromFirestore() {
    if (!currentSettingsState.value.syncFavorites) return
    val userId = loggedInMemberState.value?.id ?: return
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("users").document(userId).collection("favorites")
        .addSnapshotListener { snapshot, e ->
            if (!currentSettingsState.value.syncFavorites || e != null || snapshot == null) return@addSnapshotListener
            val list = snapshot.documents.mapNotNull { 
                try { it.toObject(FavoriteItem::class.java) } catch(ex: Exception) { null } 
            }
            val merged = (favoriteItemsState.toList() + list)
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }
            favoriteItemsState.replaceContentsIfChanged(merged)
        }
}

fun addFavorite(item: FavoriteItem) {
    favoriteItemsState.removeAll { it.id == item.id }
    favoriteItemsState.add(0, item)
    if (!currentSettingsState.value.syncFavorites) return
    val userId = loggedInMemberState.value?.id ?: return
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("users").document(userId).collection("favorites").document(item.id)
        .set(item)
}

fun removeFavorite(itemId: String) {
    favoriteItemsState.removeAll { it.id == itemId }
    if (!currentSettingsState.value.syncFavorites) return
    val userId = loggedInMemberState.value?.id ?: return
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("users").document(userId).collection("favorites").document(itemId)
        .delete()
}


val homeBannersState = androidx.compose.runtime.mutableStateListOf<String>("https://images.unsplash.com/photo-1544427920-c49ccfb85579?auto=format&fit=crop&q=80&w=800")

val pixKeyState = androidx.compose.runtime.mutableStateOf("")
val pixQrCodeUrlState = androidx.compose.runtime.mutableStateOf("")

fun loadDonationsFromFirestore() {
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("settings").document("donations").addSharedSnapshotListener("content:settings:donations") { snapshot, e ->
        if (e != null || snapshot == null || !snapshot.exists()) return@addSharedSnapshotListener
        pixKeyState.value = snapshot.getString("pixKey") ?: ""
        pixQrCodeUrlState.value = snapshot.getString("qrCodeUrl") ?: ""
    }
}

fun saveDonationsToFirestore(pixKey: String, qrCodeUrl: String) {
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("settings").document("donations").set(mapOf(
        "pixKey" to pixKey,
        "qrCodeUrl" to qrCodeUrl
    ))
}


fun loadBannersFromFirestore() {
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("settings").document("home_banners").addSharedSnapshotListener("content:settings:home_banners") { snapshot, e ->
        if (e != null || snapshot == null || !snapshot.exists()) return@addSharedSnapshotListener
        val list = snapshot.get("urls") as? List<String>
        if (list != null && list.isNotEmpty()) {
            homeBannersState.replaceContentsIfChanged(list)
        }
    }
}

fun saveBannersToFirestore(urls: List<String>) {
    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
    db.collection("settings").document("home_banners").set(mapOf("urls" to urls))
}

fun convertGoogleDriveUrl(url: String): String {
    return GoogleDriveService.getDirectDownloadLink(url)
}



suspend fun refreshHomeData() {
    try {
        val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
        val source = com.google.firebase.firestore.Source.SERVER

        try {
            val bannersSnapshot = db.collection("carousel_items").get(source).await()
            val list = bannersSnapshot.documents.mapNotNull { try { it.toObject(CarouselItem::class.java) } catch(ex: Exception) { null } }
            if (list.isNotEmpty() || bannersSnapshot.isEmpty) {
                carouselItemsState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val devotionalsSnapshot = db.collection("devocionais").get(source).await()
            val list = devotionalsSnapshot.documents.mapNotNull { doc ->
                try {
                    val id = doc.id
                    val title = doc.getString("title") ?: ""
                    val date = doc.getString("date") ?: ""
                    val verse = doc.getString("verse") ?: ""
                    val verseReference = doc.getString("verseReference") ?: ""
                    val content = doc.getString("content") ?: ""
                    val likes = doc.getLong("likes")?.toInt() ?: 0
                    val type = doc.getString("type") ?: "devocional"
                    val mediaUrl = doc.getString("mediaUrl") ?: ""
                    val isApproved = doc.getBoolean("isApproved") ?: true
                    val timestamp = doc.getLong("timestamp") ?: 0L
                    Devotional(id, title, date, verse, verseReference, content, likes, type, mediaUrl, isApproved, timestamp)
                } catch(ex: Exception) { null }
            }
            if (list.isNotEmpty() || devotionalsSnapshot.isEmpty) {
                devotionalsState.replaceContentsIfChanged(list.sortedByDescending { it.timestamp })
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            BibleNewsPagination.refresh()
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val servicesSnapshot = db.collection("cultos_agenda").get(source).await()
            val list = servicesSnapshot.documents.mapNotNull { try { it.toObject(ChurchService::class.java) } catch(ex: Exception) { null } }
            if (list.isNotEmpty() || servicesSnapshot.isEmpty) {
                weeklyServicesState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val plansSnapshot = db.collection("bible_plans").get(source).await()
            val list = plansSnapshot.documents.mapNotNull { doc ->
                try {
                    val name = doc.getString("name") ?: ""
                    val colorValue = doc.getLong("color") ?: 0L
                    val themesList = doc.get("themes") as? List<Map<String, Any>> ?: emptyList()
                    val themes = themesList.map { t ->
                        PlanTheme(
                            title = t["title"] as? String ?: "",
                            content = t["content"] as? String ?: "",
                            verses = (t["verses"] as? List<*>)?.map { it.toString() } ?: emptyList(),
                            imageUrl = t["imageUrl"] as? String ?: ""
                        )
                    }
                    PlanCategory(name, androidx.compose.ui.graphics.Color(colorValue.toULong()), themes)
                } catch (ex: Exception) { null }
            }
            if (list.isNotEmpty() || plansSnapshot.isEmpty) {
                biblePlansState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val videosSnapshot = db.collection("conteudos_videos").get(source).await()
            val list = videosSnapshot.documents.mapNotNull { try { it.toObject(ContentVideo::class.java) } catch(ex: Exception) { null } }
            if (list.isNotEmpty() || videosSnapshot.isEmpty) {
                contentVideosState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val audiosSnapshot = db.collection("conteudos_audios").get(source).await()
            val list = audiosSnapshot.documents.mapNotNull { try { it.toObject(ContentAudio::class.java) } catch(ex: Exception) { null } }
            if (list.isNotEmpty() || audiosSnapshot.isEmpty) {
                contentAudiosState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val booksSnapshot = db.collection("conteudos_books").get(source).await()
            val list = booksSnapshot.documents.mapNotNull { try { it.toObject(ContentBook::class.java) } catch(ex: Exception) { null } }
            if (list.isNotEmpty() || booksSnapshot.isEmpty) {
                contentBooksState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        try {
            val albumsSnapshot = db.collection("conteudos_albums").get(source).await()
            val list = albumsSnapshot.documents.mapNotNull { try { it.toObject(ContentPhotoAlbum::class.java) } catch(ex: Exception) { null } }
            if (list.isNotEmpty() || albumsSnapshot.isEmpty) {
                contentAlbumsState.replaceContentsIfChanged(list)
            }
        } catch (e: Exception) { e.printStackTrace() }

        val currentMember = loggedInMemberState.value
        if (currentMember != null) {
            try {
                val memberSnapshot = db.collection("acessos_pendentes").document(currentMember.id).get(source).await()
                if (memberSnapshot.exists()) {
                    val id = memberSnapshot.id
                    val name = memberSnapshot.getString("name") ?: ""
                    val phone = memberSnapshot.getString("phone") ?: ""
                    val rawIsApproved = memberSnapshot.getBoolean("isApproved") ?: false
                    val effectiveApproved = rawIsApproved
                    val isIbr = memberSnapshot.getBoolean("isIbr") ?: false
                    val email = memberSnapshot.getString("email") ?: ""
                    val isAdmin = memberSnapshot.getBoolean("isAdmin") ?: false
                    val ibrCertificateUrl = memberSnapshot.getString("ibrCertificateUrl") ?: ""
                    val ibrCertificateStoragePath = memberSnapshot.getString("ibrCertificateStoragePath") ?: ""
                    val status = if (effectiveApproved || isIbr) "aprovado" else "pendente"
                    val title = memberSnapshot.getString("title") ?: ""
                    val type = memberSnapshot.getString("type") ?: "acesso"
                    val content = memberSnapshot.getString("content") ?: ""
                    val mediaUrl = memberSnapshot.getString("mediaUrl") ?: ""
                    val remoteProfilePhotoUrl = memberSnapshot.getString("profilePhotoUrl") ?: ""
                    val avatarId = memberSnapshot.getString("avatarId").orEmpty().ifBlank { DEFAULT_BIBLICAL_AVATAR_ID }
                    val unlockedBadgeIds = (memberSnapshot.get("unlockedBadgeIds") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        ?.ifEmpty { listOf(DEFAULT_BIBLICAL_BADGE_ID) }
                        ?: listOf(DEFAULT_BIBLICAL_BADGE_ID)
                    val equippedBadgeId = memberSnapshot.getString("equippedBadgeId").orEmpty().ifBlank { DEFAULT_BIBLICAL_BADGE_ID }
                    val badgeActivityIds = (memberSnapshot.get("badgeActivityIds") as? Map<*, *>).orEmpty().mapNotNull { (key, value) ->
                        val activity = key?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        activity to ((value as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList())
                    }.toMap()
                    val supabaseStoragePath = memberSnapshot.getString("supabaseStoragePath") ?: ""
                    val profilePhotoUrl = remoteProfilePhotoUrl.takeIf { it.isNotBlank() }
                        ?: currentMember.profilePhotoUrl
                    val address = memberSnapshot.getString("address") ?: ""
                    val birthDate = memberSnapshot.getString("birthDate") ?: ""
                    val createdAt = memberSnapshot.getLong("createdAt") ?: 0L
                    val updatedAt = memberSnapshot.getLong("updatedAt") ?: 0L
                    val updatedMember = MemberRequest(
                        id = id, 
                        name = name, 
                        phone = phone, 
                        email = email,
                        isApproved = effectiveApproved, 
                        isVip = false, 
                        isIbr = isIbr,
                        isAdmin = isAdmin,
                        ibrCertificateUrl = ibrCertificateUrl,
                        ibrCertificateStoragePath = ibrCertificateStoragePath,
                        status = status,
                        title = title,
                        type = type,
                        content = content,
                        mediaUrl = mediaUrl,
                        profilePhotoUrl = profilePhotoUrl,
                        avatarId = avatarId,
                        unlockedBadgeIds = unlockedBadgeIds,
                        equippedBadgeId = equippedBadgeId,
                        badgeActivityIds = badgeActivityIds,
                        supabaseStoragePath = supabaseStoragePath,
                        address = address,
                        birthDate = birthDate,
                        createdAt = createdAt,
                        updatedAt = updatedAt
                    )
                    loggedInMemberState.value = updatedMember
                }
            } catch (e: Exception) { e.printStackTrace() }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
suspend fun forceRefreshData() {
    try {
        kotlinx.coroutines.delay(1000)
        com.google.firebase.firestore.FirebaseFirestore.getInstance().enableNetwork().await()
        refreshHomeData()
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
