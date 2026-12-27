package com.aistudio.micrhema
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind

import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.launch

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    CenterAlignedTopAppBar(
        title = title,
        navigationIcon = navigationIcon,
        actions = actions,
        modifier = modifier,
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        )
    )
}

@Composable
fun GlassNavigationBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    NavigationBar(
        modifier = modifier.clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
            content = content
        )
    }
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: (@Composable () -> Unit)? = null,
    label: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    colors: androidx.compose.material3.TextFieldColors? = null,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp)
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        label = label,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = shape,
        maxLines = maxLines,
        colors = colors ?: OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
        )
    )
}

@Composable
fun LocalUploadField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    mimeType: String,
    targetUid: String? = null,
    modifier: Modifier = Modifier
) {
    val isUploading = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val uploadProgress = androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri: android.net.Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            isUploading.value = true
            coroutineScope.launch {
                try {
                    uploadProgress.floatValue = 0f
                    val url = com.aistudio.micrhema.StorageHelper.uploadFile(
                        context = context,
                        uri = uri,
                        path = "uploads",
                        onProgress = { progress -> uploadProgress.floatValue = progress.coerceIn(0f, 1f) },
                        targetUid = targetUid,
                        mimeTypeHint = mimeType
                    )
                    if (!url.isNullOrBlank()) {
                        onValueChange(url)
                        android.widget.Toast.makeText(context, "Arquivo enviado com sucesso.", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        android.widget.Toast.makeText(context, "Não foi possível enviar o arquivo. Verifique o acesso administrativo e a conexão.", android.widget.Toast.LENGTH_LONG).show()
                    }
                } catch (error: Exception) {
                    android.util.Log.e("LocalUploadField", "Falha no upload do arquivo selecionado", error)
                    android.widget.Toast.makeText(
                        context,
                        "Não foi possível enviar o arquivo: ${error.message ?: "verifique a conexão e tente novamente"}",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                } finally {
                    isUploading.value = false
                    uploadProgress.floatValue = 0f
                }
            }
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text("Cole uma URL legada ou selecione um arquivo") },
        modifier = modifier.fillMaxWidth(),
        trailingIcon = {
            if (isUploading.value) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { uploadProgress.floatValue }, modifier = Modifier.size(32.dp), strokeWidth = 2.dp)
                    Text("${(uploadProgress.floatValue * 100).toInt()}%", fontSize = 10.sp)
                }
            } else {
                IconButton(onClick = { launcher.launch(if (mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document") {
                    arrayOf(mimeType, "application/msword")
                } else arrayOf(mimeType)) }) {
                    Icon(Icons.Default.Add, contentDescription = "Upload")
                }
            }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
        )
    )
}

@Composable
fun shimmerBrush(showShimmer: Boolean = true, targetValue: Float = 1000f): androidx.compose.ui.graphics.Brush {
    return if (showShimmer) {
        val shimmerColors = listOf(
            Color.LightGray.copy(alpha = 0.6f),
            Color.LightGray.copy(alpha = 0.2f),
            Color.LightGray.copy(alpha = 0.6f),
        )
        val transition = androidx.compose.animation.core.rememberInfiniteTransition()
        val translateAnimation = transition.animateFloat(
            initialValue = 0f,
            targetValue = targetValue,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(800),
                repeatMode = androidx.compose.animation.core.RepeatMode.Restart
            )
        )
        androidx.compose.ui.graphics.Brush.linearGradient(
            colors = shimmerColors,
            start = androidx.compose.ui.geometry.Offset.Zero,
            end = androidx.compose.ui.geometry.Offset(x = translateAnimation.value, y = translateAnimation.value)
        )
    } else {
        androidx.compose.ui.graphics.Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.Transparent),
            start = androidx.compose.ui.geometry.Offset.Zero,
            end = androidx.compose.ui.geometry.Offset.Zero
        )
    }
}

@Composable
fun SkeletonItem(
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
    height: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp.Unspecified,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)
) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "skeleton")
    val phase = transition.animateFloat(
        initialValue = 0f, targetValue = 1000f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(800),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ), label = "skeleton_phase"
    )
    val colors = remember { listOf(Color.LightGray.copy(alpha = .6f), Color.LightGray.copy(alpha = .2f), Color.LightGray.copy(alpha = .6f)) }
    Box(
        modifier = modifier
            .then(if (width != androidx.compose.ui.unit.Dp.Unspecified) Modifier.width(width) else Modifier)
            .then(if (height != androidx.compose.ui.unit.Dp.Unspecified) Modifier.height(height) else Modifier)
            .clip(shape)
            .drawBehind {
                drawRect(androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = colors,
                    start = androidx.compose.ui.geometry.Offset.Zero,
                    end = androidx.compose.ui.geometry.Offset(phase.value, phase.value)
                ))
            }
    )
}

/** Use the same icon in the drawer, mobile bar and administration preview. */
internal fun micNavigationIcon(item: AppTab): androidx.compose.ui.graphics.vector.ImageVector =
    when (NavigationPresentation.route(item)) {
        "home" -> Icons.Default.Home
        "bible" -> Icons.Default.MenuBook
        "devocionais" -> Icons.Default.Book
        "services" -> Icons.Default.DateRange
        "prayer" -> Icons.Default.VolunteerActivism
        "ibr" -> Icons.Default.School
        "discipulado" -> Icons.Default.MenuBook
        "content" -> Icons.Default.PlayCircle
        "members" -> Icons.Default.Group
        "equipe" -> Icons.Default.Badge
        "donations" -> Icons.Default.Favorite
        "settings" -> Icons.Default.Settings
        "about" -> Icons.Default.Info
        "admin" -> Icons.Default.AdminPanelSettings
        else -> when (item.iconName) {
            "MenuBook" -> Icons.Default.MenuBook
            "Church" -> Icons.Default.Church
            "School" -> Icons.Default.School
            "PlayArrow" -> Icons.Default.PlayArrow
            "VolunteerActivism" -> Icons.Default.VolunteerActivism
            else -> getIconFromName(item.iconName)
        }
    }

@Composable
internal fun MicDrawerTab(item: AppTab, section: String?, label: String = item.title, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationDrawerItem(
        icon = { Icon(micNavigationIcon(item), contentDescription = null) },
        label = { Text(label) },
        selected = section == NavigationPresentation.route(item),
        onClick = onClick,
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = colors.primaryContainer,
            selectedIconColor = colors.onPrimaryContainer,
            selectedTextColor = colors.onPrimaryContainer,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = colors.onSurface,
            unselectedTextColor = colors.onSurface
        ),
        modifier = Modifier.padding(horizontal = 8.dp)
    )
}

@Composable
fun FloatingNavigationBar(
    items: List<AppTab>,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val lightGold = currentSettingsState.value.accentColor == AccentColor.GOLD &&
        colors.surface.luminance() > 0.5f
    val barColor = if (lightGold) Color(0xFFF0E1CD) else colors.surfaceVariant
    val normalColor = if (lightGold) Color(0xFF131B2E) else colors.onSurfaceVariant
    val selectedColor = if (lightGold) Color(0xFF131B2E) else colors.primary
    val selectedText = if (lightGold) Color(0xFFFFE8A3) else colors.onPrimary
    val barItems = items.take(NavigationPresentation.MAX_BOTTOM_TABS)
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = if (preview) 0.dp else 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(24.dp),
        color = barColor,
        contentColor = normalColor,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(4.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            barItems.forEach { item ->
                val route = NavigationPresentation.route(item)
                val isSelected = NavigationPresentation.section(currentRoute) == route
                MicBottomItem(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    label = NavigationPresentation.bottomLabel(item),
                    fullLabel = item.title,
                    icon = micNavigationIcon(item),
                    selected = isSelected,
                    background = if (isSelected) selectedColor else Color.Transparent,
                    foreground = if (isSelected) selectedText else normalColor,
                    enabled = !preview,
                    onClick = { onNavigate(route) }
                )
            }
            MicBottomItem(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "Mais",
                fullLabel = "Mais opções",
                icon = Icons.Default.Apps,
                selected = false,
                background = Color.Transparent,
                foreground = normalColor,
                enabled = !preview,
                onClick = onMenuClick
            )
        }
    }
}

@Composable
private fun MicBottomItem(
    modifier: Modifier,
    label: String,
    fullLabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    background: Color,
    foreground: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .selectable(selected = selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = fullLabel }
            .heightIn(min = 56.dp)
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = foreground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
