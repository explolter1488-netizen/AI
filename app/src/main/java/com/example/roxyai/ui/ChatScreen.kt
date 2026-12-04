package com.example.roxyai.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.roxyai.data.*
import com.example.roxyai.ui.components.*
import com.example.roxyai.ui.theme.LiquidPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val quickPrompts = listOf(
    "Привет, Roxy! Чем ты можешь помочь?",
    "Придумай крутую идею для мобильного приложения",
    "Объясни квантовую запутанность простыми словами"
)

private fun reasoningIcon(level: ReasoningLevel): ImageVector = when (level) {
    ReasoningLevel.FAST -> Icons.Rounded.Bolt
    ReasoningLevel.BALANCED -> Icons.Rounded.AutoAwesome
    ReasoningLevel.DEEP -> Icons.Rounded.Psychology
    ReasoningLevel.ULTRA -> Icons.Rounded.LocalFireDepartment
}

@Composable
fun ChatScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var settings by remember { mutableStateOf(AiRepository.loadSettings(context)) }
    val messages = remember {
        mutableStateListOf<ChatMessage>().apply {
            addAll(AiRepository.loadMessages(context))
        }
    }

    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(settings.apiKey.isBlank()) }
    var showModelPicker by remember { mutableStateOf(false) }

    fun updateSettings(updated: ApiSettings) {
        settings = updated
        AiRepository.saveSettings(context, updated)
    }

    fun cycleReasoningLevel() {
        val all = ReasoningLevel.entries
        val nextIndex = (all.indexOf(settings.reasoningLevel) + 1) % all.size
        updateSettings(settings.copy(reasoningLevelId = all[nextIndex].id))
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank() || isLoading) return
        if (settings.apiKey.isBlank()) {
            showSettings = true
            return
        }

        inputText = ""
        messages.add(ChatMessage(role = "user", content = text))
        AiRepository.saveMessages(context, messages)
        val snapshot = messages.toList()
        val activeSettings = settings
        isLoading = true

        scope.launch {
            try {
                val result = AiRepository.askRoxy(activeSettings, snapshot)
                messages.add(
                    ChatMessage(
                        role = "assistant",
                        content = result.content,
                        thought = result.thought,
                        modelTag = activeSettings.displayModel.name,
                        reasoningTag = activeSettings.reasoningLevel.title
                    )
                )
                AiRepository.saveMessages(context, messages)
            } catch (e: Exception) {
                messages.add(
                    ChatMessage(
                        role = "error",
                        content = "Ошибка подключения: ${e.message ?: "нет ответа от сервера"}"
                    )
                )
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(messages.size, isLoading) {
        val targetIndex = messages.size + if (isLoading) 1 else 0
        if (targetIndex > 0) {
            listState.animateScrollToItem(targetIndex - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Live obsidian + violet + crimson liquid aurora canvas
        LiquidAuroraBackground()

        // Main screen layout
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Floating Liquid Glass Header with Roxy branding & tappable fake model badge
            RoxyTopBar(
                displayModel = settings.displayModel,
                reasoningLevel = settings.reasoningLevel,
                hasKey = settings.apiKey.isNotBlank(),
                hasMessages = messages.isNotEmpty(),
                onOpenModelPicker = { showModelPicker = true },
                onClear = {
                    messages.clear()
                    AiRepository.saveMessages(context, emptyList())
                },
                onOpenSettings = { showSettings = true }
            )

            // Chat area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    RoxyEmptyState(
                        hasKey = settings.apiKey.isNotBlank(),
                        displayModel = settings.displayModel,
                        reasoningLevel = settings.reasoningLevel,
                        onOpenSettings = { showSettings = true },
                        onOpenModelPicker = { showModelPicker = true },
                        onPromptClick = { prompt -> sendMessage(prompt) }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = 10.dp,
                            bottom = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = messages,
                            key = { it.id }
                        ) { msg ->
                            AnimatedMessageBubble(
                                message = msg,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween<Float>(280),
                                    placementSpec = spring<IntOffset>(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            )
                        }

                        if (isLoading) {
                            item(key = "typing_indicator") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.Start
                                ) {
                                    LiquidTypingIndicator(
                                        statusText = settings.reasoningLevel.thinkingStatus,
                                        accentCrimson = settings.reasoningLevel.accentCrimson
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Liquid Controls Row (Fake Model selector + 1-tap Reasoning Level switcher)
            RoxyControlStrip(
                displayModel = settings.displayModel,
                reasoningLevel = settings.reasoningLevel,
                onOpenModelPicker = { showModelPicker = true },
                onCycleReasoning = { cycleReasoningLevel() }
            )

            // Floating Liquid Glass Input Bar
            LiquidInputDock(
                value = inputText,
                onValueChange = { inputText = it },
                isLoading = isLoading,
                onSend = { sendMessage(inputText) }
            )
        }

        // Animated Liquid Glass Model & Reasoning Selector Overlay
        AnimatedVisibility(
            visible = showModelPicker,
            enter = fadeIn(tween(220)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f)
        ) {
            LiquidModelAndReasoningOverlay(
                selectedModelId = settings.displayModelId,
                selectedReasoning = settings.reasoningLevel,
                onSelectModel = { modelOption ->
                    updateSettings(settings.copy(displayModelId = modelOption.id))
                },
                onSelectReasoning = { level ->
                    updateSettings(settings.copy(reasoningLevelId = level.id))
                },
                onDismiss = { showModelPicker = false }
            )
        }

        // Animated Liquid Glass API Settings Overlay
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(240)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f)
        ) {
            LiquidSettingsOverlay(
                initialSettings = settings,
                onDismiss = { showSettings = false },
                onSave = { updated ->
                    updateSettings(updated)
                    showSettings = false
                }
            )
        }
    }
}

@Composable
private fun RoxyTopBar(
    displayModel: DisplayModelOption,
    reasoningLevel: ReasoningLevel,
    hasKey: Boolean,
    hasMessages: Boolean,
    onOpenModelPicker: () -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        cornerRadius = 26.dp,
        animatedSheen = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenModelPicker)
                    .padding(end = 6.dp)
            ) {
                // Glowing liquid orb avatar
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.ElectricPurple,
                                    LiquidPalette.CrimsonRed
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = LiquidPalette.SpecularLavender.copy(alpha = 0.68f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = LiquidPalette.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Roxy",
                            style = MaterialTheme.typography.titleMedium,
                            color = LiquidPalette.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (reasoningLevel.accentCrimson) {
                                        LiquidPalette.CrimsonRed.copy(alpha = 0.30f)
                                    } else {
                                        LiquidPalette.ElectricPurple.copy(alpha = 0.30f)
                                    }
                                )
                                .border(
                                    width = 0.8.dp,
                                    color = if (reasoningLevel.accentCrimson) {
                                        LiquidPalette.SoftRoseRed.copy(alpha = 0.55f)
                                    } else {
                                        LiquidPalette.NeonViolet.copy(alpha = 0.50f)
                                    },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = reasoningLevel.title,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (reasoningLevel.accentCrimson) {
                                    LiquidPalette.SoftRoseRed
                                } else {
                                    LiquidPalette.SpecularLavender
                                }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        !hasKey -> LiquidPalette.NeonRed
                                        displayModel.accentCrimson -> LiquidPalette.CrimsonRed
                                        else -> LiquidPalette.NeonViolet
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasKey) displayModel.name else "Нужен API-ключ",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasKey) LiquidPalette.TextSecondary else LiquidPalette.SoftRoseRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Выбрать модель",
                            tint = LiquidPalette.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedVisibility(
                    visible = hasMessages,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    LiquidIconButton(
                        onClick = onClear,
                        size = 40.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Очистить чат",
                            tint = LiquidPalette.SoftRoseRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                LiquidIconButton(
                    onClick = onOpenSettings,
                    size = 40.dp,
                    accentGradient = !hasKey
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Настройки API",
                        tint = LiquidPalette.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RoxyControlStrip(
    displayModel: DisplayModelOption,
    reasoningLevel: ReasoningLevel,
    onOpenModelPicker: () -> Unit,
    onCycleReasoning: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Model selector liquid pill
        LiquidChip(
            onClick = onOpenModelPicker,
            accentCrimson = displayModel.accentCrimson,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (displayModel.accentCrimson) LiquidPalette.SoftRoseRed else LiquidPalette.NeonViolet,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = displayModel.name,
                style = MaterialTheme.typography.labelMedium,
                color = LiquidPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = LiquidPalette.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }

        // 1-tap Reasoning Level liquid pill
        LiquidChip(
            onClick = onCycleReasoning,
            selected = reasoningLevel == ReasoningLevel.DEEP || reasoningLevel == ReasoningLevel.ULTRA,
            accentCrimson = reasoningLevel.accentCrimson,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = reasoningIcon(reasoningLevel),
                contentDescription = null,
                tint = if (reasoningLevel.accentCrimson) LiquidPalette.TextPrimary else LiquidPalette.NeonViolet,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Рассуждение: ${reasoningLevel.title}",
                style = MaterialTheme.typography.labelMedium,
                color = LiquidPalette.TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RoxyEmptyState(
    hasKey: Boolean,
    displayModel: DisplayModelOption,
    reasoningLevel: ReasoningLevel,
    onOpenSettings: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onPromptClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LiquidHeroOrb()

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Roxy",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = LiquidPalette.TextPrimary,
            letterSpacing = (-0.6).sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (hasKey) {
                "Активна ${displayModel.name} • режим «${reasoningLevel.title}»"
            } else {
                "Добавь API-ключ в настройках, чтобы оживить Roxy."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = LiquidPalette.TextSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(22.dp))

        if (!hasKey) {
            LiquidChip(
                onClick = onOpenSettings,
                selected = true,
                shape = RoundedCornerShape(22.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = LiquidPalette.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Подключить API-ключ",
                    style = MaterialTheme.typography.titleMedium,
                    color = LiquidPalette.TextPrimary
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                quickPrompts.forEach { prompt ->
                    LiquidChip(
                        onClick = { onPromptClick(prompt) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = LiquidPalette.NeonViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidPalette.TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                LiquidChip(
                    onClick = onOpenModelPicker,
                    accentCrimson = true,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = LiquidPalette.SoftRoseRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Выбрать модель и уровень рассуждения",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidPalette.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedMessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var showThought by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    var appeared by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(message.id) { appeared = true }

    val animProgress by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "msg_enter"
    )

    val isUser = message.role == "user"
    val isError = message.role == "error"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = animProgress.coerceIn(0f, 1f)
                translationY = (1f - animProgress) * 28f
                val s = 0.94f + 0.06f * animProgress
                scaleX = s
                scaleY = s
            },
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            val bubbleShape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = 22.dp,
                bottomEnd = 6.dp
            )
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(bubbleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                LiquidPalette.RoyalPurple.copy(alpha = 0.86f),
                                LiquidPalette.CrimsonRed.copy(alpha = 0.78f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                LiquidPalette.SpecularLavender.copy(alpha = 0.68f),
                                LiquidPalette.SoftRoseRed.copy(alpha = 0.45f)
                            )
                        ),
                        shape = bubbleShape
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LiquidPalette.TextPrimary
                    )
                }
            }
        } else {
            LiquidGlassSurface(
                modifier = Modifier.widthIn(max = 326.dp),
                cornerRadius = 22.dp,
                accentCrimson = isError,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (isError) "ОШИБКА" else "ROXY",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isError) LiquidPalette.NeonRed else LiquidPalette.NeonViolet,
                                fontWeight = FontWeight.Bold
                            )
                            if (!isError && message.modelTag.isNotBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                val meta = buildString {
                                    append(message.modelTag)
                                    if (message.reasoningTag.isNotBlank()) {
                                        append(" • ")
                                        append(message.reasoningTag)
                                    }
                                }
                                Text(
                                    text = meta,
                                    fontSize = 11.sp,
                                    color = LiquidPalette.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Копировать",
                            tint = if (copied) LiquidPalette.NeonViolet else LiquidPalette.TextMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    clipboard.setText(AnnotatedString(message.content))
                                    copied = true
                                }
                        )
                    }

                    // Collapsible Liquid Glass Reasoning / Thought Block (for Deep & Ultra modes)
                    if (!isError && message.thought.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiquidPalette.VoidBlack.copy(alpha = 0.45f))
                                .border(
                                    width = 0.8.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            LiquidPalette.CrimsonRed.copy(alpha = 0.45f),
                                            LiquidPalette.ElectricPurple.copy(alpha = 0.35f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { showThought = !showThought }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = LiquidPalette.SoftRoseRed,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Ход мыслей Roxy",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = LiquidPalette.SoftRoseRed
                                    )
                                }
                                Icon(
                                    imageVector = if (showThought) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                    tint = LiquidPalette.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            AnimatedVisibility(visible = showThought) {
                                SelectionContainer {
                                    Text(
                                        text = message.thought,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        color = LiquidPalette.TextSecondary,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    SelectionContainer {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isError) LiquidPalette.SoftRoseRed else LiquidPalette.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidInputDock(
    value: String,
    onValueChange: (String) -> Unit,
    isLoading: Boolean,
    onSend: () -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        cornerRadius = 28.dp,
        animatedSheen = true,
        contentPadding = PaddingValues(start = 18.dp, end = 8.dp, top = 7.dp, bottom = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp, max = 120.dp)
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "Спроси у Roxy...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = LiquidPalette.TextMuted
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = LiquidPalette.TextPrimary
                    ),
                    cursorBrush = SolidColor(LiquidPalette.NeonRed),
                    maxLines = 5
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            val canSend = value.isNotBlank() && !isLoading
            LiquidIconButton(
                onClick = onSend,
                enabled = canSend,
                accentGradient = canSend,
                size = 44.dp
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = LiquidPalette.NeonViolet
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Отправить",
                        tint = LiquidPalette.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Liquid Glass Modal Overlay for selecting the (fake) AI model and Reasoning Level.
 */
@Composable
private fun LiquidModelAndReasoningOverlay(
    selectedModelId: String,
    selectedReasoning: ReasoningLevel,
    onSelectModel: (DisplayModelOption) -> Unit,
    onSelectReasoning: (ReasoningLevel) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidPalette.VoidBlack.copy(alpha = 0.80f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 16.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            cornerRadius = 28.dp,
            animatedSheen = true,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Интеллект Roxy",
                            style = MaterialTheme.typography.titleLarge,
                            color = LiquidPalette.TextPrimary
                        )
                        Text(
                            text = "Выбери модель и глубину рассуждений",
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidPalette.TextSecondary
                        )
                    }
                    LiquidIconButton(onClick = onDismiss, size = 36.dp) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = LiquidPalette.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Reasoning Level Selector Section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "УРОВЕНЬ РАССУЖДЕНИЯ",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = LiquidPalette.SoftRoseRed,
                        letterSpacing = 0.8.sp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReasoningLevel.entries.forEach { level ->
                            val isSelected = level == selectedReasoning
                            LiquidChip(
                                onClick = { onSelectReasoning(level) },
                                selected = isSelected,
                                accentCrimson = level.accentCrimson,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = reasoningIcon(level),
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        LiquidPalette.TextPrimary
                                    } else if (level.accentCrimson) {
                                        LiquidPalette.SoftRoseRed
                                    } else {
                                        LiquidPalette.NeonViolet
                                    },
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = level.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidPalette.TextPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = selectedReasoning.description,
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidPalette.TextSecondary
                    )
                }

                HorizontalDivider(
                    color = LiquidPalette.RoyalPurple.copy(alpha = 0.35f),
                    thickness = 1.dp
                )

                // Fake Neural Network Models List
                Text(
                    text = "МОДЕЛЬ НЕЙРОСЕТИ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = LiquidPalette.NeonViolet,
                    letterSpacing = 0.8.sp
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AiRepository.displayModels.forEach { option ->
                        val isSelected = option.id == selectedModelId
                        val cardShape = RoundedCornerShape(20.dp)
                        val bg = if (isSelected) {
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.ElectricPurple.copy(alpha = 0.42f),
                                    LiquidPalette.CrimsonRed.copy(alpha = 0.34f),
                                    LiquidPalette.VoidBlack.copy(alpha = 0.72f)
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.GlassBaseDark.copy(alpha = 0.70f),
                                    LiquidPalette.VoidBlack.copy(alpha = 0.78f)
                                )
                            )
                        }
                        val border = if (isSelected) {
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.SpecularLavender.copy(alpha = 0.85f),
                                    LiquidPalette.NeonRed.copy(alpha = 0.75f)
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.RoyalPurple.copy(alpha = 0.38f),
                                    LiquidPalette.CrimsonRed.copy(alpha = 0.22f)
                                )
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(bg)
                                .border(
                                    width = if (isSelected) 1.3.dp else 1.dp,
                                    brush = border,
                                    shape = cardShape
                                )
                                .clickable { onSelectModel(option) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LiquidPalette.TextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (option.accentCrimson) {
                                                    LiquidPalette.CrimsonRed.copy(alpha = 0.32f)
                                                } else {
                                                    LiquidPalette.ElectricPurple.copy(alpha = 0.32f)
                                                }
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = option.badge,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (option.accentCrimson) {
                                                LiquidPalette.SoftRoseRed
                                            } else {
                                                LiquidPalette.SpecularLavender
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${option.vendor} • ${option.tagline}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidPalette.TextSecondary
                                )
                            }

                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    LiquidPalette.ElectricPurple,
                                                    LiquidPalette.CrimsonRed
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Выбрано",
                                        tint = LiquidPalette.TextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Done button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.ElectricPurple,
                                    LiquidPalette.CrimsonRed
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = LiquidPalette.SpecularLavender.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Готово",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidPalette.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidSettingsOverlay(
    initialSettings: ApiSettings,
    onDismiss: () -> Unit,
    onSave: (ApiSettings) -> Unit
) {
    var apiKey by remember { mutableStateOf(initialSettings.apiKey) }
    var apiUrl by remember { mutableStateOf(initialSettings.apiUrl) }
    var realModel by remember { mutableStateOf(initialSettings.realModel) }
    var systemPrompt by remember { mutableStateOf(initialSettings.systemPrompt) }
    var showKey by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiquidPalette.VoidBlack.copy(alpha = 0.80f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 18.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            cornerRadius = 28.dp,
            animatedSheen = true,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Настройки Roxy",
                            style = MaterialTheme.typography.titleLarge,
                            color = LiquidPalette.TextPrimary
                        )
                        Text(
                            text = "Реальный API-движок (все запросы идут сюда)",
                            style = MaterialTheme.typography.labelMedium,
                            color = LiquidPalette.TextSecondary
                        )
                    }
                    LiquidIconButton(onClick = onDismiss, size = 36.dp) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = LiquidPalette.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Quick backend provider presets
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Пресеты движка",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiquidPalette.TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiRepository.backendPresets.forEach { preset ->
                            val isSelected = apiUrl.trim() == preset.url
                            LiquidChip(
                                onClick = {
                                    apiUrl = preset.url
                                    realModel = preset.model
                                },
                                selected = isSelected,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LiquidPalette.TextPrimary
                                )
                            }
                        }
                    }
                }

                LiquidTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = "API Key",
                    placeholder = "Вставь ключ (например, с aistudio.google.com)",
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Показать ключ",
                                tint = LiquidPalette.NeonViolet
                            )
                        }
                    }
                )

                LiquidTextField(
                    value = realModel,
                    onValueChange = { realModel = it },
                    label = "Реальная модель API",
                    placeholder = AiRepository.DEFAULT_REAL_MODEL
                )

                LiquidTextField(
                    value = apiUrl,
                    onValueChange = { apiUrl = it },
                    label = "Endpoint URL",
                    placeholder = AiRepository.DEFAULT_URL
                )

                LiquidTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = "Дополнительный характер Roxy",
                    placeholder = AiRepository.DEFAULT_SYSTEM_PROMPT,
                    singleLine = false,
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    LiquidPalette.ElectricPurple,
                                    LiquidPalette.CrimsonRed
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = LiquidPalette.SpecularLavender.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable {
                            onSave(
                                initialSettings.copy(
                                    apiKey = apiKey,
                                    apiUrl = apiUrl,
                                    realModel = realModel,
                                    systemPrompt = systemPrompt
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Сохранить",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidPalette.TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = singleLine,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LiquidPalette.NeonRed,
            unfocusedBorderColor = LiquidPalette.RoyalPurple.copy(alpha = 0.55f),
            focusedContainerColor = LiquidPalette.VoidBlack.copy(alpha = 0.52f),
            unfocusedContainerColor = LiquidPalette.VoidBlack.copy(alpha = 0.40f),
            focusedTextColor = LiquidPalette.TextPrimary,
            unfocusedTextColor = LiquidPalette.TextPrimary,
            cursorColor = LiquidPalette.NeonRed,
            focusedLabelColor = LiquidPalette.SoftRoseRed,
            unfocusedLabelColor = LiquidPalette.TextSecondary,
            focusedPlaceholderColor = LiquidPalette.TextMuted,
            unfocusedPlaceholderColor = LiquidPalette.TextMuted
        )
    )
}
