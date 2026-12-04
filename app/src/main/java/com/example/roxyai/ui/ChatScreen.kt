package com.example.roxyai.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.roxyai.data.*
import com.example.roxyai.ui.components.*
import com.example.roxyai.ui.theme.RoxyPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class StarterCard(
    val title: String,
    val prompt: String,
    val icon: ImageVector
)

private val starterCards = listOf(
    StarterCard(
        title = "Познакомиться",
        prompt = "Привет, Roxy! Расскажи, что ты умеешь.",
        icon = Icons.Rounded.AutoAwesome
    ),
    StarterCard(
        title = "Идея проекта",
        prompt = "Придумай оригинальную идею для мобильного приложения.",
        icon = Icons.Rounded.Lightbulb
    ),
    StarterCard(
        title = "Написать код",
        prompt = "Напиши чистый пример функции на Kotlin для работы со списками.",
        icon = Icons.Rounded.Code
    ),
    StarterCard(
        title = "Объяснить просто",
        prompt = "Объясни квантовую физику простыми словами за 5 предложений.",
        icon = Icons.Rounded.Psychology
    )
)

private fun reasoningIcon(level: ReasoningLevel): ImageVector = when (level) {
    ReasoningLevel.FAST -> Icons.Rounded.Bolt
    ReasoningLevel.BALANCED -> Icons.Rounded.AutoAwesome
    ReasoningLevel.DEEP -> Icons.Rounded.Psychology
    ReasoningLevel.ULTRA -> Icons.Rounded.Diamond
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
    var showSettings by remember { mutableStateOf(false) }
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
                        content = e.message ?: "Нет ответа от сервера"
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

    // Pure OLED Black root container
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoxyPalette.PureBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Minimalist Edge-to-Edge OLED Top Header
            RoxyHeaderBar(
                displayModel = settings.displayModel,
                hasMessages = messages.isNotEmpty(),
                onOpenModelPicker = { showModelPicker = true },
                onClear = {
                    messages.clear()
                    AiRepository.saveMessages(context, emptyList())
                },
                onOpenSettings = { showSettings = true }
            )

            // Main Chat Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    RoxyWelcomeScreen(
                        displayModel = settings.displayModel,
                        reasoningLevel = settings.reasoningLevel,
                        onOpenModelPicker = { showModelPicker = true },
                        onPromptClick = { sendMessage(it) }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 14.dp,
                            bottom = 18.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = messages,
                            key = { it.id }
                        ) { msg ->
                            RoxyMessageItem(
                                message = msg,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween<Float>(260),
                                    placementSpec = spring<IntOffset>(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            )
                        }

                        if (isLoading) {
                            item(key = "thinking_indicator") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.Start
                                ) {
                                    RoxyThinkingIndicator(
                                        statusText = settings.reasoningLevel.thinkingStatus
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Unified Modern Composer Dock (Input + Model Pill + Reasoning Pill + Send CTA)
            RoxyComposerDock(
                value = inputText,
                onValueChange = { inputText = it },
                displayModel = settings.displayModel,
                reasoningLevel = settings.reasoningLevel,
                isLoading = isLoading,
                onOpenModelPicker = { showModelPicker = true },
                onCycleReasoning = { cycleReasoningLevel() },
                onSend = { sendMessage(inputText) }
            )
        }

        // Slide-up Bottom Sheet: Model & Reasoning Picker
        AnimatedVisibility(
            visible = showModelPicker,
            enter = fadeIn(tween(200)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { it / 2 })
        ) {
            RoxyModelSheet(
                selectedModelId = settings.displayModelId,
                selectedReasoning = settings.reasoningLevel,
                onSelectModel = { option ->
                    updateSettings(settings.copy(displayModelId = option.id))
                },
                onSelectReasoning = { level ->
                    updateSettings(settings.copy(reasoningLevelId = level.id))
                },
                onDismiss = { showModelPicker = false }
            )
        }

        // Slide-up Bottom Sheet: API Settings
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(tween(200)) + slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { it / 2 })
        ) {
            RoxySettingsSheet(
                initialSettings = settings,
                onResetDefaults = {
                    val defaults = AiRepository.defaultSettings().copy(
                        displayModelId = settings.displayModelId,
                        reasoningLevelId = settings.reasoningLevelId
                    )
                    updateSettings(defaults)
                    showSettings = false
                },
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
private fun RoxyHeaderBar(
    displayModel: DisplayModelOption,
    hasMessages: Boolean,
    onOpenModelPicker: () -> Unit,
    onClear: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RoxyPalette.PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Pure Purple monogram tile + Pure White Roxy title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenModelPicker
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(RoxyPalette.PurePurple),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "R",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = RoxyPalette.PureWhite
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Roxy",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoxyPalette.PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(RoxyPalette.BrightPurple)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = displayModel.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = RoxyPalette.White60,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Выбрать модель",
                            tint = RoxyPalette.White60,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // Right: Clean black glass square icon tiles with crisp white icons
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedVisibility(
                    visible = hasMessages,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    RoxyIconTile(
                        onClick = onClear,
                        tone = RoxyButtonTone.BLACK,
                        size = 38.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Новый чат",
                            tint = RoxyPalette.PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                RoxyIconTile(
                    onClick = onOpenSettings,
                    tone = RoxyButtonTone.BLACK,
                    size = 38.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Настройки",
                        tint = RoxyPalette.PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Crisp hairline divider
        HorizontalDivider(
            thickness = 1.dp,
            color = RoxyPalette.White10
        )
    }
}

@Composable
private fun RoxyWelcomeScreen(
    displayModel: DisplayModelOption,
    reasoningLevel: ReasoningLevel,
    onOpenModelPicker: () -> Unit,
    onPromptClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RoxyCoreEmblem()

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Roxy",
            style = MaterialTheme.typography.headlineSmall,
            color = RoxyPalette.PureWhite,
            fontSize = 32.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Separate Black & Purple status badges
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoxyPill(
                onClick = onOpenModelPicker,
                tone = RoxyButtonTone.BLACK,
                purpleBorder = true,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = displayModel.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = RoxyPalette.PureWhite
                )
            }

            RoxyPill(
                onClick = onOpenModelPicker,
                tone = RoxyButtonTone.PURPLE,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = reasoningIcon(reasoningLevel),
                    contentDescription = null,
                    tint = RoxyPalette.PureWhite,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = reasoningLevel.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = RoxyPalette.PureWhite
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Modern 2x2 Editorial Starter Grid
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            starterCards.chunked(2).forEach { rowCards ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowCards.forEach { card ->
                        StarterGridTile(
                            card = card,
                            onClick = { onPromptClick(card.prompt) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarterGridTile(
    card: StarterCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed = interactionSource.collectIsPressedAsState().value
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_scale"
    )

    RoxyGlassCard(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        cornerRadius = 18.dp,
        fillColor = RoxyPalette.SurfaceBlack,
        purpleOutline = false,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RoxyPalette.ElevatedBlack)
                    .border(1.dp, RoxyPalette.PurePurple, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = card.icon,
                    contentDescription = null,
                    tint = RoxyPalette.BrightPurple,
                    modifier = Modifier.size(17.dp)
                )
            }

            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                color = RoxyPalette.PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = card.prompt,
                style = MaterialTheme.typography.labelMedium,
                color = RoxyPalette.White60,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun RoxyMessageItem(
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
                translationY = (1f - animProgress) * 24f
            },
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            // Solid Pure Purple user message bubble with Pure White text (zero gradients, zero red)
            val shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 6.dp
            )
            Box(
                modifier = Modifier
                    .widthIn(max = 305.dp)
                    .clip(shape)
                    .background(RoxyPalette.PurePurple)
                    .border(1.dp, RoxyPalette.BrightPurple, shape)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = RoxyPalette.PureWhite
                    )
                }
            }
        } else {
            // Roxy or Error card: Pure Black elevated glass card with distinct purple or white border
            RoxyGlassCard(
                modifier = Modifier.fillMaxWidth(0.95f),
                cornerRadius = 20.dp,
                fillColor = RoxyPalette.SurfaceBlack,
                purpleOutline = !isError,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column {
                    // Header line
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isError) RoxyPalette.PureWhite else RoxyPalette.PurePurple),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isError) {
                                    Icon(
                                        imageVector = Icons.Rounded.PriorityHigh,
                                        contentDescription = null,
                                        tint = RoxyPalette.PureBlack,
                                        modifier = Modifier.size(14.dp)
                                    )
                                } else {
                                    Text(
                                        text = "R",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = RoxyPalette.PureWhite
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = if (isError) "ОШИБКА" else "Roxy",
                                style = MaterialTheme.typography.labelMedium,
                                color = RoxyPalette.PureWhite,
                                fontWeight = FontWeight.Bold
                            )

                            if (!isError && message.modelTag.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                val meta = buildString {
                                    append(message.modelTag)
                                    if (message.reasoningTag.isNotBlank()) {
                                        append(" • ")
                                        append(message.reasoningTag)
                                    }
                                }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoxyPalette.White60,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = "Копировать",
                            tint = if (copied) RoxyPalette.BrightPurple else RoxyPalette.White60,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable {
                                    clipboard.setText(AnnotatedString(message.content))
                                    copied = true
                                }
                        )
                    }

                    // Collapsible Reasoning / Thought block (pure black + purple accent rail + white text)
                    if (!isError && message.thought.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(RoxyPalette.PureBlack)
                                .border(1.dp, RoxyPalette.White16, RoundedCornerShape(14.dp))
                                .clickable { showThought = !showThought }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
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
                                        tint = RoxyPalette.BrightPurple,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Ход мыслей Roxy",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = RoxyPalette.PureWhite
                                    )
                                }
                                Icon(
                                    imageVector = if (showThought) {
                                        Icons.Rounded.KeyboardArrowUp
                                    } else {
                                        Icons.Rounded.KeyboardArrowDown
                                    },
                                    contentDescription = null,
                                    tint = RoxyPalette.White60,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            AnimatedVisibility(visible = showThought) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .heightIn(min = 24.dp)
                                            .background(RoxyPalette.PurePurple)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    SelectionContainer {
                                        Text(
                                            text = message.thought,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontStyle = FontStyle.Italic,
                                            color = RoxyPalette.White80
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    SelectionContainer {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isError) RoxyPalette.White80 else RoxyPalette.PureWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoxyComposerDock(
    value: String,
    onValueChange: (String) -> Unit,
    displayModel: DisplayModelOption,
    reasoningLevel: ReasoningLevel,
    isLoading: Boolean,
    onOpenModelPicker: () -> Unit,
    onCycleReasoning: () -> Unit,
    onSend: () -> Unit
) {
    val hasText = value.isNotBlank()

    RoxyGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        cornerRadius = 24.dp,
        fillColor = RoxyPalette.SurfaceBlack,
        purpleOutline = hasText,
        contentPadding = PaddingValues(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Text input line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp, max = 120.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "Спроси у Roxy...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = RoxyPalette.White35
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = RoxyPalette.PureWhite
                    ),
                    cursorBrush = SolidColor(RoxyPalette.BrightPurple),
                    maxLines = 5
                )
            }

            // Bottom composer toolbar: Model pill + Reasoning pill + High-contrast White Send CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    RoxyPill(
                        onClick = onOpenModelPicker,
                        tone = RoxyButtonTone.BLACK,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = RoxyPalette.BrightPurple,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = displayModel.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = RoxyPalette.PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val isDeepMode = reasoningLevel == ReasoningLevel.DEEP ||
                        reasoningLevel == ReasoningLevel.ULTRA
                    RoxyPill(
                        onClick = onCycleReasoning,
                        tone = if (isDeepMode) RoxyButtonTone.PURPLE else RoxyButtonTone.BLACK,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = reasoningIcon(reasoningLevel),
                            contentDescription = null,
                            tint = if (isDeepMode) RoxyPalette.PureWhite else RoxyPalette.BrightPurple,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = reasoningLevel.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = RoxyPalette.PureWhite,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                val canSend = hasText && !isLoading
                RoxyIconTile(
                    onClick = onSend,
                    enabled = canSend,
                    tone = when {
                        isLoading -> RoxyButtonTone.PURPLE
                        canSend -> RoxyButtonTone.WHITE
                        else -> RoxyButtonTone.BLACK
                    },
                    shape = CircleShape,
                    size = 40.dp
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = RoxyPalette.PureWhite
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Отправить",
                            tint = if (canSend) RoxyPalette.PureBlack else RoxyPalette.White35,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Modern OLED Bottom Sheet for selecting fake AI models & Reasoning Levels.
 */
@Composable
private fun RoxyModelSheet(
    selectedModelId: String,
    selectedReasoning: ReasoningLevel,
    onSelectModel: (DisplayModelOption) -> Unit,
    onSelectReasoning: (ReasoningLevel) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoxyPalette.PureBlack.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(RoxyPalette.SurfaceBlack)
                .border(
                    width = 1.dp,
                    color = RoxyPalette.White16,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(RoxyPalette.White35)
            )

            // Sheet title row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Интеллект Roxy",
                        style = MaterialTheme.typography.titleLarge,
                        color = RoxyPalette.PureWhite
                    )
                    Text(
                        text = "Модель и уровень рассуждения",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoxyPalette.White60
                    )
                }

                RoxyIconTile(
                    onClick = onDismiss,
                    tone = RoxyButtonTone.BLACK,
                    size = 36.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = RoxyPalette.PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Reasoning Level 4-option segmented selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "УРОВЕНЬ РАССУЖДЕНИЯ",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoxyPalette.BrightPurple
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoxyPalette.PureBlack)
                        .border(1.dp, RoxyPalette.White16, RoundedCornerShape(16.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReasoningLevel.entries.forEach { level ->
                        val isSelected = level == selectedReasoning
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) RoxyPalette.PurePurple else RoxyPalette.PureBlack
                                )
                                .clickable { onSelectReasoning(level) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) RoxyPalette.PureWhite else RoxyPalette.White60,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = selectedReasoning.description,
                    style = MaterialTheme.typography.labelMedium,
                    color = RoxyPalette.White60
                )
            }

            HorizontalDivider(thickness = 1.dp, color = RoxyPalette.White10)

            // Fake Models List
            Text(
                text = "МОДЕЛЬ НЕЙРОСЕТИ",
                style = MaterialTheme.typography.labelSmall,
                color = RoxyPalette.BrightPurple
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiRepository.displayModels.forEach { option ->
                    val isSelected = option.id == selectedModelId
                    val cardShape = RoundedCornerShape(16.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(
                                if (isSelected) RoxyPalette.ElevatedBlack else RoxyPalette.PureBlack
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) RoxyPalette.PurePurple else RoxyPalette.White10,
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
                                    color = RoxyPalette.PureWhite
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (isSelected) RoxyPalette.PurePurple else RoxyPalette.SubtleBlack
                                        )
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = option.badge,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RoxyPalette.PureWhite
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${option.vendor} • ${option.tagline}",
                                style = MaterialTheme.typography.labelMedium,
                                color = RoxyPalette.White60
                            )
                        }

                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(RoxyPalette.PureWhite),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Выбрано",
                                    tint = RoxyPalette.PureBlack,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            // High-contrast Pure White CTA button with Pure Black text
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(RoxyPalette.PureWhite)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Готово",
                    style = MaterialTheme.typography.titleMedium,
                    color = RoxyPalette.PureBlack,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Modern OLED Bottom Sheet for API Engine Settings (pre-configured with built-in Gemini key).
 */
@Composable
private fun RoxySettingsSheet(
    initialSettings: ApiSettings,
    onResetDefaults: () -> Unit,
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
            .background(RoxyPalette.PureBlack.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(RoxyPalette.SurfaceBlack)
                .border(
                    width = 1.dp,
                    color = RoxyPalette.White16,
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(RoxyPalette.White35)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Настройки Roxy",
                        style = MaterialTheme.typography.titleLarge,
                        color = RoxyPalette.PureWhite
                    )
                    Text(
                        text = "API-ключ Gemini уже встроен",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoxyPalette.BrightPurple
                    )
                }

                RoxyIconTile(
                    onClick = onDismiss,
                    tone = RoxyButtonTone.BLACK,
                    size = 36.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = RoxyPalette.PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Backend provider presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiRepository.backendPresets.forEach { preset ->
                    val isSelected = apiUrl.trim() == preset.url && realModel.trim() == preset.model
                    RoxyPill(
                        onClick = {
                            apiUrl = preset.url
                            realModel = preset.model
                            if (preset.url == AiRepository.DEFAULT_URL) {
                                apiKey = AiRepository.DEFAULT_API_KEY
                            }
                        },
                        tone = if (isSelected) RoxyButtonTone.PURPLE else RoxyButtonTone.BLACK,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = RoxyPalette.PureWhite
                        )
                    }
                }
            }

            RoxyTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = "API Key",
                placeholder = "Встроенный ключ Gemini",
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Показать ключ",
                            tint = RoxyPalette.PureWhite
                        )
                    }
                }
            )

            RoxyTextField(
                value = realModel,
                onValueChange = { realModel = it },
                label = "Реальная модель API",
                placeholder = AiRepository.DEFAULT_REAL_MODEL
            )

            RoxyTextField(
                value = apiUrl,
                onValueChange = { apiUrl = it },
                label = "Endpoint URL",
                placeholder = AiRepository.DEFAULT_URL
            )

            RoxyTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                label = "Характер Roxy",
                placeholder = AiRepository.DEFAULT_SYSTEM_PROMPT,
                singleLine = false,
                maxLines = 3
            )

            // Action buttons row: Reset (Black+White) + Save (Pure Purple)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoxyPalette.PureBlack)
                        .border(1.dp, RoxyPalette.White16, RoundedCornerShape(16.dp))
                        .clickable(onClick = onResetDefaults),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Сбросить",
                        style = MaterialTheme.typography.titleMedium,
                        color = RoxyPalette.PureWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(RoxyPalette.PurePurple)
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
                        color = RoxyPalette.PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RoxyTextField(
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
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RoxyPalette.PurePurple,
            unfocusedBorderColor = RoxyPalette.White16,
            focusedContainerColor = RoxyPalette.PureBlack,
            unfocusedContainerColor = RoxyPalette.PureBlack,
            focusedTextColor = RoxyPalette.PureWhite,
            unfocusedTextColor = RoxyPalette.PureWhite,
            cursorColor = RoxyPalette.BrightPurple,
            focusedLabelColor = RoxyPalette.BrightPurple,
            unfocusedLabelColor = RoxyPalette.White60,
            focusedPlaceholderColor = RoxyPalette.White35,
            unfocusedPlaceholderColor = RoxyPalette.White35
        )
    )
}
