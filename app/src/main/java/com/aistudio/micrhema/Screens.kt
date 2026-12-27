package com.aistudio.micrhema
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background

import androidx.compose.ui.unit.sp


import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable

@Composable
fun MembersScreen() {
    val member = loggedInMemberState.value
    if (member == null) LoginScreen(onLoginSuccess = {})
    else MemberCentralScreen(member)
}

@Composable
fun AdminScreen(initialSection: String? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val loggedIn = loggedInMemberState.value
    var isAuthenticated by adminAuthenticatedState

    LaunchedEffect(loggedIn) {
        if (loggedIn?.isAdmin == true) {
            isAuthenticated = true
        }
    }

    fun activateRemoteAdminSession(auth: com.google.firebase.auth.FirebaseAuth) {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) return
        com.google.firebase.firestore.FirebaseFirestore.getInstance()
            .collection("acessos_pendentes")
            .document(uid)
            .set(
                mapOf(
                    "name" to "Administrador",
                    "email" to "admin@micrhema.app",
                    "firebaseUid" to uid,
                    "isApproved" to true,
                    "isIbr" to false,
                    "isAdmin" to true,
                    "isVip" to false,
                    "status" to "aprovado",
                    "updatedAt" to System.currentTimeMillis()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            .addOnSuccessListener {
                MemberManager.syncFromFirestore(context)
                PrayerRepository.startAdminListener()
            }
            .addOnFailureListener { error ->
                android.util.Log.e("AdminScreen", "A sessão Firebase foi autenticada, mas o documento admin foi recusado", error)
            }
    }

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) {
            val firebaseAuth = com.google.firebase.auth.FirebaseAuth.getInstance()
            val adminEmail = "admin@micrhema.app"
            if (firebaseAuth.currentUser?.email == adminEmail) {
                activateRemoteAdminSession(firebaseAuth)
            } else {
                firebaseAuth.signOut()
                firebaseAuth.signInWithEmailAndPassword(adminEmail, "igreja10")
                    .addOnSuccessListener { activateRemoteAdminSession(firebaseAuth) }
                    .addOnFailureListener {
                        firebaseAuth.createUserWithEmailAndPassword(adminEmail, "igreja10")
                            .addOnSuccessListener { activateRemoteAdminSession(firebaseAuth) }
                            .addOnFailureListener { error ->
                                android.util.Log.e("AdminScreen", "Falha ao autenticar a sessão remota do administrador", error)
                            }
                    }
            }
        }
    }

    LaunchedEffect(isAuthenticated) {
        runCatching {
            val messaging = com.google.firebase.messaging.FirebaseMessaging.getInstance()
            if (isAuthenticated) messaging.subscribeToTopic("prayer_admins")
            else messaging.unsubscribeFromTopic("prayer_admins")
        }.onFailure {
            android.util.Log.w("AdminScreen", "Não foi possível atualizar o tópico de oração do ADM", it)
        }
    }

    val adminUiPrefs = remember {
        context.getSharedPreferences("micrhema_admin_ui", android.content.Context.MODE_PRIVATE)
    }
    var adminFontScale by remember {
        mutableFloatStateOf(
            adminUiPrefs.getFloat("admin_font_scale", 1f).coerceIn(0.8f, 1.5f)
        )
    }

    fun updateAdminFontScale(value: Float) {
        val normalized = value.coerceIn(0.8f, 1.5f)
        adminFontScale = normalized
        adminUiPrefs.edit().putFloat("admin_font_scale", normalized).apply()
    }

    val appColorScheme = MaterialTheme.colorScheme
    val baseTypography = MaterialTheme.typography
    val adminTypography = Typography(
        displayLarge = baseTypography.displayLarge.copy(fontSize = baseTypography.displayLarge.fontSize * adminFontScale),
        displayMedium = baseTypography.displayMedium.copy(fontSize = baseTypography.displayMedium.fontSize * adminFontScale),
        displaySmall = baseTypography.displaySmall.copy(fontSize = baseTypography.displaySmall.fontSize * adminFontScale),
        headlineLarge = baseTypography.headlineLarge.copy(fontSize = baseTypography.headlineLarge.fontSize * adminFontScale),
        headlineMedium = baseTypography.headlineMedium.copy(fontSize = baseTypography.headlineMedium.fontSize * adminFontScale),
        headlineSmall = baseTypography.headlineSmall.copy(fontSize = baseTypography.headlineSmall.fontSize * adminFontScale),
        titleLarge = baseTypography.titleLarge.copy(fontSize = baseTypography.titleLarge.fontSize * adminFontScale),
        titleMedium = baseTypography.titleMedium.copy(fontSize = baseTypography.titleMedium.fontSize * adminFontScale),
        titleSmall = baseTypography.titleSmall.copy(fontSize = baseTypography.titleSmall.fontSize * adminFontScale),
        bodyLarge = baseTypography.bodyLarge.copy(fontSize = baseTypography.bodyLarge.fontSize * adminFontScale),
        bodyMedium = baseTypography.bodyMedium.copy(fontSize = baseTypography.bodyMedium.fontSize * adminFontScale),
        bodySmall = baseTypography.bodySmall.copy(fontSize = baseTypography.bodySmall.fontSize * adminFontScale),
        labelLarge = baseTypography.labelLarge.copy(fontSize = baseTypography.labelLarge.fontSize * adminFontScale),
        labelMedium = baseTypography.labelMedium.copy(fontSize = baseTypography.labelMedium.fontSize * adminFontScale),
        labelSmall = baseTypography.labelSmall.copy(fontSize = baseTypography.labelSmall.fontSize * adminFontScale)
    )

    MaterialTheme(
        colorScheme = appColorScheme,
        typography = adminTypography
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (isAuthenticated) {
                    AdminResponsiveTopBar(
                        title = "Painel Administrativo",
                        fontScale = adminFontScale,
                        onDecreaseFont = { updateAdminFontScale(adminFontScale - 0.1f) },
                        onIncreaseFont = { updateAdminFontScale(adminFontScale + 0.1f) },
                        onExit = {
                            isAuthenticated = false
                            adminPrayerTargetState.value = null
                            runCatching {
                                com.google.firebase.messaging.FirebaseMessaging.getInstance().unsubscribeFromTopic("prayer_admins")
                                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                            }
                        }
                    )
                }
            }
        ) { paddingValues ->
            if (!isAuthenticated) {
                var username by remember { mutableStateOf("") }
                var password by remember { mutableStateOf("") }
                var error by remember { mutableStateOf("") }
                var isSigningIn by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Acesso Restrito", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Entre com o usuário e a senha de administrador:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; error = "" },
                        label = { Text("Usuário") },
                        singleLine = true,
                        enabled = !isSigningIn,
                        modifier = Modifier.fillMaxWidth(0.8f)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; error = "" },
                        label = { Text("Senha") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                        singleLine = true,
                        isError = error.isNotEmpty(),
                        enabled = !isSigningIn,
                        modifier = Modifier.fillMaxWidth(0.8f)
                    )
                    if (error.isNotEmpty()) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        enabled = !isSigningIn,
                        onClick = {
                            if (loggedIn?.isAdmin == true) {
                                isAuthenticated = true
                                return@Button
                            }
                            if (username.trim().lowercase() != "admin" || password != "igreja10") {
                                error = "Informe o usuário admin e a senha correta."
                                return@Button
                            }

                            isSigningIn = true
                            error = ""
                            val firebaseAuth = com.google.firebase.auth.FirebaseAuth.getInstance()
                            val adminEmail = "admin@micrhema.app"
                            val finishAdminLogin: () -> Unit = {
                                val uid = firebaseAuth.currentUser?.uid
                                if (uid.isNullOrBlank()) {
                                    isSigningIn = false
                                    error = "O Firebase não retornou o UID do administrador."
                                } else {
                                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                        .collection("acessos_pendentes")
                                        .document(uid)
                                        .set(
                                            mapOf(
                                                "name" to "Administrador",
                                                "phone" to "",
                                                "email" to adminEmail,
                                                "firebaseUid" to uid,
                                                "isApproved" to true,
                                                "isIbr" to false,
                                                "isAdmin" to true,
                                                "isVip" to false,
                                                "status" to "aprovado",
                                                "updatedAt" to System.currentTimeMillis()
                                            ),
                                            com.google.firebase.firestore.SetOptions.merge()
                                        )
                                        .addOnSuccessListener {
                                            isSigningIn = false
                                            isAuthenticated = true
                                            MemberManager.syncFromFirestore(context)
                                        }
                                        .addOnFailureListener { firestoreError ->
                                            isSigningIn = false
                                            error = "O Firebase autenticou, mas recusou o cadastro do administrador: ${firestoreError.message ?: "verifique as regras do Firestore"}"
                                        }
                                }
                            }
                            val signIn = firebaseAuth.signInWithEmailAndPassword(adminEmail, password)
                            signIn.addOnSuccessListener { finishAdminLogin() }
                                .addOnFailureListener {
                                    firebaseAuth.createUserWithEmailAndPassword(adminEmail, password)
                                        .addOnSuccessListener { finishAdminLogin() }
                                        .addOnFailureListener { createError ->
                                            isSigningIn = false
                                            error = "O Firebase não autenticou o administrador: ${createError.message ?: "verifique o provedor Email/Senha"}"
                                        }
                                }
                        },
                        modifier = Modifier.fillMaxWidth(0.8f)
                    ) {
                        if (isSigningIn) CircularProgressIndicator(modifier = Modifier.size(18.dp)) else Text("Entrar")
                    }
                }
                return@Scaffold
            }

            var currentSection by remember {
                mutableStateOf(if (!adminPrayerTargetState.value.isNullOrBlank()) AdminSection.PRAYERS else if (initialSection == "members") AdminSection.MEMBERS else AdminSection.DASHBOARD)
            }
            var openNewDevotionalOnEnter by remember { mutableStateOf(false) }

            LaunchedEffect(initialSection) {
                if (initialSection == "members") currentSection = AdminSection.MEMBERS
            }
            LaunchedEffect(adminPrayerTargetState.value) {
                if (!adminPrayerTargetState.value.isNullOrBlank()) currentSection = AdminSection.PRAYERS
            }

            BackHandler(enabled = currentSection != AdminSection.DASHBOARD) {
                if (currentSection == AdminSection.PRAYERS) adminPrayerTargetState.value = null
                currentSection = AdminSection.DASHBOARD
            }

            if (currentSection == AdminSection.DASHBOARD) {
                AdminDashboard(
                    onNavigate = { currentSection = it },
                    onNewDevotional = {
                        openNewDevotionalOnEnter = true
                        currentSection = AdminSection.DEVOTIONALS
                    },
                    paddingValues = paddingValues
                )
            } else {
                val sectionName = when(currentSection) {
                    AdminSection.DEVOTIONALS -> "Devocionais"
                    AdminSection.NEWS -> "Notícias"
                    AdminSection.MEDIA -> "Mídia"
                    AdminSection.PLANS -> "Planos Bíblicos"
                    AdminSection.IBR -> "Instituto Bíblico Rhema"
                    AdminSection.DISCIPULADO -> "Discipulado"
                    AdminSection.SERVICES -> "Cultos"
                    AdminSection.BANNERS -> "Destaques"
                    AdminSection.LIVE -> "Transmissão ao vivo"
                    AdminSection.DONATIONS -> "Dízimos e Ofertas"
                    AdminSection.PRAYERS -> "Pedidos de Oração"
                    AdminSection.TEAM -> "Equipe"
                    AdminSection.MEMBERS -> "Membros"
                    AdminSection.MEMBER_CENTRAL -> "Central de Membros"
                    AdminSection.PROFILES -> "Perfis dos Membros"
                    AdminSection.TABS -> "Abas do Aplicativo"
                    AdminSection.SETTINGS -> "Configurações"
                    AdminSection.ABOUT -> "Sobre"
                    else -> ""
                }

                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    AdminSectionBackHeader(sectionName = sectionName) {
                        if (currentSection == AdminSection.PRAYERS) adminPrayerTargetState.value = null
                        currentSection = AdminSection.DASHBOARD
                    }

                    Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                        when (currentSection) {
                            AdminSection.TABS -> AdminTabsScreen()
                            AdminSection.PLANS -> EditPlansSection()
                            AdminSection.SERVICES -> EditServicesSectionV2()
                            AdminSection.DEVOTIONALS -> EditDevotionalsSection(
                                openNewOnEnter = openNewDevotionalOnEnter,
                                onNewOpened = { openNewDevotionalOnEnter = false }
                            )
                            AdminSection.NEWS -> EditNewsSection()
                            AdminSection.MEDIA -> EditMediaSection()
                            AdminSection.IBR -> EditVipSection()
                            AdminSection.DISCIPULADO -> EditDiscipuladoSection()
                            AdminSection.TEAM -> EditTeamSection()
                            AdminSection.MEMBERS -> EditMembersSection()
                            AdminSection.MEMBER_CENTRAL -> AdminMemberCentralScreen()
                            AdminSection.ABOUT -> EditAboutSection()
                            AdminSection.BANNERS -> EditBannersSection()
                            AdminSection.LIVE -> EditLiveStreamSection()
                            AdminSection.SETTINGS -> EditSettingsSection()
                            AdminSection.DONATIONS -> EditDonationsSection()
                            AdminSection.PROFILES -> EditProfilesSection()
                            AdminSection.PRAYERS -> AdminPrayerRequestsScreen(adminPrayerTargetState.value)
                            else -> {}
                        }
                    }
                }
            }
        }
    }
}