package com.example.roxyai.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
    val chats = remember {
        mutableStateListOf<ChatSession>().apply {
            addAll(AiRepository.loadChats(context))
        }
    }
    var activeChatId by remember {
        val saved = AiRepository.loadActiveChatId(context)
        val initialId = chats.firstOrNull { it.id == saved }?.id ?: chats.first().id
        mutableStateOf(initialId)
    }

    val activeChat = chats.firstOrNull { it.id == activeChatId } ?: chats.first()
    val messages = activeChat.messages

    var inputText by remember { mutableStateOf("") }
    val pendingAttachments = remember { mutableStateListOf<ChatAttachment>() }
    var isLoading by remember { mutableStateOf(false) }
    var loadingStatus by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(settings.apiKey.isBlank()) }
    var showModelPicker by remember { mutableStateOf(false) }
    var showMainMenu by remember { mutableStateOf(false) }
    var showAttachBar by remember { mutableStateOf(false) }

    fun persistChats() {
        AiRepository.saveChats(context, chats.toList())
        AiRepository.saveActiveChatId(context, activeChatId)
    }

    fun updateSettings(updated: ApiSettings) {
        settings = updated
        AiRepository.saveSettings(context, updated)
    }

    fun cycleReasoningLevel() {
        val all = ReasoningLevel.entries
        val nextIndex = (all.indexOf(settings.reasoningLevel) + 1) % all.size
        updateSettings(settings.copy(reasoningLevelId = all[nextIndex].id))
    }

    fun createNewChat() {
        if (isLoading) return
        if (activeChat.messages.isEmpty()) {
            showMainMenu = false
            return
        }
        val fresh = ChatSession()
        chats.add(0, fresh)
        activeChatId = fresh.id
        pendingAttachments.clear()
        inputText = ""
        showMainMenu = false
        persistChats()
    }

    fun selectChat(chatId: String) {
        if (isLoading) return
        activeChatId = chatId
        pendingAttachments.clear()
        showMainMenu = false
        AiRepository.saveActiveChatId(context, chatId)
    }

    fun deleteChat(chatId: String) {
        if (isLoading) return
        val index = chats.indexOfFirst { it.id == chatId }
        if (index == -1) return
        val removed = chats.removeAt(index)
        AiRepository.deleteChatAttachmentFiles(removed)
        if (chats.isEmpty()) {
            val fresh = ChatSession()
            chats.add(fresh)
            activeChatId = fresh.id
        } else if (activeChatId == chatId) {
            activeChatId = chats.first().id
        }
        persistChats()
    }

    fun appendMessageToChat(chatId: String, msg: ChatMessage, newTitleIfEmpty: String? = null) {
        val idx = chats.indexOfFirst { it.id == chatId }
        if (idx == -1) return
        val current = chats[idx]
        val updatedTitle = if (current.messages.isEmpty() && !newTitleIfEmpty.isNullOrBlank()) {
            newTitleIfEmpty
        } else {
            current.title
        }
        val updatedSession = current.copy(
            title = updatedTitle,
            updatedAt = System.currentTimeMillis(),
            messages = current.messages + msg
        )
        chats.removeAt(idx)
        chats.add(0, updatedSession)
        persistChats()
    }

    fun upsertMessageInChat(chatId: String, msg: ChatMessage, persist: Boolean = false) {
        val idx = chats.indexOfFirst { it.id == chatId }
        if (idx == -1) return
        val current = chats[idx]
        val existingIdx = current.messages.indexOfFirst { it.id == msg.id }
        val updatedMessages = if (existingIdx >= 0) {
            current.messages.toMutableList().apply { set(existingIdx, msg) }
        } else {
            current.messages + msg
        }
        chats[idx] = current.copy(
            updatedAt = System.currentTimeMillis(),
            messages = updatedMessages
        )
        if (persist) persistChats()
    }

    fun handlePickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        showAttachBar = false
        scope.launch {
            uris.forEach { uri ->
                val imported = AiRepository.importAttachment(context, uri)
                if (imported != null) {
                    pendingAttachments.add(imported)
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        handlePickedUris(uris)
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        handlePickedUris(uris)
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        val attached = pendingAttachments.toList()
        if ((text.isBlank() && attached.isEmpty()) || isLoading) return
        if (settings.apiKey.isBlank()) {
            showSettings = true
            return
        }

        val targetChatId = activeChat.id
        val activeSettings = settings
        val activeModel = activeSettings.displayModel

        inputText = ""
        pendingAttachments.clear()
        showAttachBar = false

        val userMsg = ChatMessage(
            role = "user",
            content = text,
            attachments = attached
        )
        val autoTitle = AiRepository.generateChatTitle(text, attached)
        appendMessageToChat(targetChatId, userMsg, newTitleIfEmpty = autoTitle)

        val snapshot = chats.firstOrNull { it.id == targetChatId }?.messages.orEmpty()
        val streamingMsgId = java.util.UUID.randomUUID().toString()
        isLoading = true
        loadingStatus = "${activeModel.shortName} ${activeSettings.reasoningLevel.statusVerb}"

        scope.launch {
            try {
                val finalResult = AiRepository.streamAi(
                    settings = activeSettings,
                    history = snapshot,
                    onStatusUpdate = { status -> loadingStatus = status },
                    onPartial = { partial ->
                        if (partial.content.isNotBlank() || partial.thought.isNotBlank()) {
                            upsertMessageInChat(
                                targetChatId,
                                ChatMessage(
                                    id = streamingMsgId,
                                    role = "assistant",
                                    content = partial.content,
                                    thought = partial.thought,
                                    modelTag = activeModel.name,
                                    modelInitial = activeModel.initial,
                                    reasoningTag = activeSettings.reasoningLevel.title
                                ),
                                persist = false
                            )
                        }
                    }
                )
                upsertMessageInChat(
                    targetChatId,
                    ChatMessage(
                        id = streamingMsgId,
                        role = "assistant",
                        content = finalResult.content.ifBlank { "..." },
                        thought = finalResult.thought,
                        modelTag = activeModel.name,
                        modelInitial = activeModel.initial,
                        reasoningTag = activeSettings.reasoningLevel.title
                    ),
                    persist = true
                )
            } catch (e: Exception) {
                appendMessageToChat(
                    targetChatId,
                    ChatMessage(
                        role = "error",
                        content = e.message ?: "Нет ответа от сервера"
                    )
                )
            } finally {
                isLoading = false
                loadingStatus = ""
            }
        }
    }

    LaunchedEffect(activeChatId, messages.size, messages.lastOrNull()?.content?.length, isLoading) {
        val targetIndex = messages.size + if (isLoading) 1 else 0
        if (targetIndex > 0) {
            listState.scrollToItem(targetIndex - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Pure OLED black with subtle bottom purple ambient glow
        RoxyAmbientBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Minimalist Top Bar matching reference (33995.jpg)
            MinimalTopBar(
                displayModel = settings.displayModel,
                onOpenMenu = { showMainMenu = true },
                onOpenModelPicker = { showModelPicker = true },
                onNewChat = { createNewChat() },
                onOpenSettings = { showSettings = true }
            )

            // Main Chat / Welcome Area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    // Clean centered welcome matching 33995.jpg
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        RoxySparkleEmblem()
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Есть новые идеи?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = RoxyPalette.PureWhite
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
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
                                    fadeInSpec = tween<Float>(220),
                                    placementSpec = spring<IntOffset>(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            )
                        }

                        if (isLoading && (messages.lastOrNull()?.role != "assistant" || messages.lastOrNull()?.content.isNullOrBlank())) {
                            item(key = "thinking_indicator") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.Start
                                ) {
                                    RoxyThinkingIndicator(
                                        statusText = loadingStatus.ifBlank {
                                            "${settings.displayModel.shortName} ${settings.reasoningLevel.statusVerb}"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mode Tabs above input bar ("Чат" / "Задача" matching 33995.jpg)
            ModeSelectorRow(
                selectedMode = settings.workMode,
                onSelectMode = { mode ->
                    updateSettings(settings.copy(workModeId = mode.id))
                }
            )

            // Sleek Rounded Pill Input Bar matching 33995.jpg
            MinimalInputBar(
                value = inputText,
                onValueChange = { inputText = it },
                attachments = pendingAttachments,
                onRemoveAttachment = { att -> pendingAttachments.remove(att) },
                showAttachBar = showAttachBar,
                onToggleAttachBar = { showAttachBar = !showAttachBar },
                onPickPhotos = { photoPickerLauncher.launch("image/*") },
                onPickFiles = { filePickerLauncher.launch(arrayOf("*/*")) },
                reasoningLevel = settings.reasoningLevel,
                isLoading = isLoading,
                onCycleReasoning = { cycleReasoningLevel() },
                onSend = { sendMessage(inputText) }
            )
        }

        // Full-Screen Dark Menu matching 33994.jpg
        AnimatedVisibility(
            visible = showMainMenu,
            enter = fadeIn(tween(180)) + slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(tween(150)) + slideOutHorizontally(targetOffsetX = { -it })
        ) {
            FullScreenRoxyMenu(
                chats = chats,
                activeChatId = activeChat.id,
                activeModel = settings.displayModel,
                onNewChat = { createNewChat() },
                onSelectChat = { selectChat(it) },
                onDeleteChat = { deleteChat(it) },
                onOpenModels = {
                    showMainMenu = false
                    showModelPicker = true
                },
                onOpenSettings = {
                    showMainMenu = false
                    showSettings = true
                },
                onDismiss = { showMainMenu = false }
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
                onResetEngineOnly = {
                    updateSettings(
                        settings.copy(
                            apiUrl = AiRepository.DEFAULT_URL,
                            realModel = AiRepository.DEFAULT_REAL_MODEL
                        )
                    )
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

/**
 * Clean minimal top bar matching 33995.jpg:
 * [=]  Model Name v               [New Chat]  (R)
 */
@Composable
private fun MinimalTopBar(
    displayModel: DisplayModelOption,
    onOpenMenu: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Minimalist 2-line hamburger icon
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenMenu),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = "Меню",
                    tint = RoxyPalette.PureWhite,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Tappable Model Name + Chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenModelPicker)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = displayModel.name,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = RoxyPalette.PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Выбрать модель",
                    tint = RoxyPalette.White60,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quick New Chat compose icon
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onNewChat),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Новый чат",
                    tint = RoxyPalette.PureWhite,
                    modifier = Modifier.size(21.dp)
                )
            }

            // Circular Avatar Button -> Opens Settings
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(RoxyPalette.ElevatedBlack)
                    .border(1.5.dp, RoxyPalette.PurePurple, CircleShape)
                    .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "R",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RoxyPalette.PureWhite
                )
            }
        }
    }
}

/**
 * Centered "Чат" / "Задача" pill row directly above the input dock (matching 33995.jpg).
 */
@Composable
private fun ModeSelectorRow(
    selectedMode: WorkMode,
    onSelectMode: (WorkMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        WorkMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) RoxyPalette.ElevatedBlack else RoxyPalette.PureBlack.copy(alpha = 0f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected) RoxyPalette.White16 else RoxyPalette.PureBlack.copy(alpha = 0f),
                        shape = RoundedCornerShape(50)
                    )
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.title,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = if (isSelected) RoxyPalette.PureWhite else RoxyPalette.White60
                )
            }
        }
    }
}

/**
 * Sleek rounded pill input dock matching 33995.jpg:
 * [ + ]   Спросить...    [Reasoning Icon]  [Purple/White Send Circle]
 */
@Composable
private fun MinimalInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    attachments: List<ChatAttachment>,
    onRemoveAttachment: (ChatAttachment) -> Unit,
    showAttachBar: Boolean,
    onToggleAttachBar: () -> Unit,
    onPickPhotos: () -> Unit,
    onPickFiles: () -> Unit,
    reasoningLevel: ReasoningLevel,
    isLoading: Boolean,
    onCycleReasoning: () -> Unit,
    onSend: () -> Unit
) {
    val hasPayload = value.isNotBlank() || attachments.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick Attach Bar when "+" is tapped
        AnimatedVisibility(visible = showAttachBar) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RoxyPill(
                    onClick = onPickPhotos,
                    tone = RoxyButtonTone.BLACK,
                    purpleBorder = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = RoxyPalette.BrightPurple,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Фото / Галерея",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoxyPalette.PureWhite
                    )
                }

                RoxyPill(
                    onClick = onPickFiles,
                    tone = RoxyButtonTone.BLACK,
                    purpleBorder = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = RoxyPalette.PureWhite,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Файл / Документ",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoxyPalette.PureWhite
                    )
                }
            }
        }

        // Pending Attachments Preview
        if (attachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                attachments.forEach { att ->
                    AttachmentPreviewChip(
                        attachment = att,
                        onRemove = { onRemoveAttachment(att) }
                    )
                }
            }
        }

        // Main rounded capsule input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(RoxyPalette.ElevatedBlack)
                .border(
                    width = 1.dp,
                    color = if (hasPayload || showAttachBar) RoxyPalette.PurePurple else RoxyPalette.White10,
                    shape = RoundedCornerShape(32.dp)
                )
                .padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left "+" attach button
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAttachBar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (showAttachBar) Icons.Rounded.Close else Icons.Rounded.Add,
                    contentDescription = "Прикрепить",
                    tint = RoxyPalette.PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Text input field
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = 120.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "Спросить...",
                        fontSize = 17.sp,
                        color = RoxyPalette.White60
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        color = RoxyPalette.PureWhite
                    ),
                    cursorBrush = SolidColor(RoxyPalette.BrightPurple),
                    maxLines = 5
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Quick Reasoning Level icon button (cycles Fast -> Balanced -> Deep -> Ultra)
            val isDeep = reasoningLevel == ReasoningLevel.DEEP || reasoningLevel == ReasoningLevel.ULTRA
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCycleReasoning),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = reasoningIcon(reasoningLevel),
                    contentDescription = "Уровень рассуждения: ${reasoningLevel.title}",
                    tint = if (isDeep) RoxyPalette.BrightPurple else RoxyPalette.White80,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Right circular Purple/White Send CTA (matching the circular right button in 33995.jpg)
            val canSend = hasPayload && !isLoading
            RoxyIconTile(
                onClick = onSend,
                enabled = canSend,
                tone = when {
                    isLoading -> RoxyButtonTone.PURPLE
                    canSend -> RoxyButtonTone.WHITE
                    else -> RoxyButtonTone.PURPLE
                },
                shape = CircleShape,
                size = 42.dp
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
                        tint = if (canSend) RoxyPalette.PureBlack else RoxyPalette.PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Full-Screen Minimalist Menu matching 33994.jpg:
 * Top: Roxy   [Search] [X]
 * Actions: Новый чат / Модели / Настройки
 * Section: Все  + list of chats with rounded active highlight
 * Footer: (R) Roxy AI / PRO    [Gear]
 */
@Composable
private fun FullScreenRoxyMenu(
    chats: List<ChatSession>,
    activeChatId: String,
    activeModel: DisplayModelOption,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onDeleteChat: (String) -> Unit,
    onOpenModels: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredChats = remember(chats.toList(), searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) chats.toList()
        else chats.filter { session ->
            session.title.lowercase().contains(q) ||
                session.messages.any { it.content.lowercase().contains(q) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RoxyPalette.PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top header row: Title + Search + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isSearching) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoxyPalette.ElevatedBlack)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Поиск по чатам...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoxyPalette.White60
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = RoxyPalette.PureWhite),
                        cursorBrush = SolidColor(RoxyPalette.BrightPurple)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                IconButton(onClick = {
                    searchQuery = ""
                    isSearching = false
                }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть поиск",
                        tint = RoxyPalette.PureWhite
                    )
                }
            } else {
                Text(
                    text = "Roxy",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = RoxyPalette.PureWhite
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { isSearching = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Поиск",
                            tint = RoxyPalette.PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = RoxyPalette.PureWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Clean vertical menu actions matching 33994.jpg
        MenuActionRow(
            icon = Icons.Rounded.Edit,
            label = "Новый чат",
            onClick = onNewChat
        )
        MenuActionRow(
            icon = Icons.Rounded.AutoAwesome,
            label = "Модели (${activeModel.name})",
            onClick = onOpenModels
        )
        MenuActionRow(
            icon = Icons.Rounded.Tune,
            label = "Настройки API и характера",
            onClick = onOpenSettings
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Section header "Все"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Все",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = RoxyPalette.White60
            )
            Text(
                text = "${filteredChats.size}",
                fontSize = 13.sp,
                color = RoxyPalette.White35
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Chat list matching 33994.jpg (rounded pill highlight for active chat)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(items = filteredChats, key = { it.id }) { session ->
                val isActive = session.id == activeChatId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (isActive) RoxyPalette.ElevatedBlack else RoxyPalette.PureBlack
                        )
                        .clickable { onSelectChat(session.id) }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = session.title,
                        fontSize = 16.sp,
                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                        color = if (isActive) RoxyPalette.PureWhite else RoxyPalette.White80,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить чат",
                        tint = RoxyPalette.White35,
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { onDeleteChat(session.id) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom Profile / Settings Footer matching 33994.jpg
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onOpenSettings)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(RoxyPalette.ElevatedBlack)
                        .border(2.dp, RoxyPalette.PurePurple, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "R",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = RoxyPalette.PureWhite
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Roxy AI",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = RoxyPalette.PureWhite
                    )
                    Text(
                        text = "PRO",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = RoxyPalette.White60
                    )
                }
            }

            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Настройки",
                    tint = RoxyPalette.White80,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RoxyPalette.PureWhite,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            color = RoxyPalette.PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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

    val isUser = message.role == "user"
    val isError = message.role == "error"

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            val shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 6.dp
            )
            Column(
                modifier = Modifier.widthIn(max = 305.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (message.attachments.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        message.attachments.forEach { att ->
                            AttachmentPreviewChip(attachment = att)
                        }
                    }
                }

                if (message.content.isNotBlank()) {
                    Box(
                        modifier = Modifier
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
                }
            }
        } else {
            val senderName = if (isError) "ОШИБКА" else message.modelTag.ifBlank { "Roxy" }
            val senderInitial = message.modelInitial.ifBlank { "R" }

            RoxyGlassCard(
                modifier = Modifier.fillMaxWidth(0.96f),
                cornerRadius = 20.dp,
                fillColor = RoxyPalette.SurfaceBlack,
                purpleOutline = !isError,
                contentPadding = PaddingValues(16.dp)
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
                                        text = senderInitial,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = RoxyPalette.PureWhite
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = RoxyPalette.PureWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (!isError && message.reasoningTag.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "• ${message.reasoningTag}",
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
                                        text = "Ход мыслей",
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

                    if (message.content.isNotBlank()) {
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
}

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
                        text = "Выбор модели",
                        style = MaterialTheme.typography.titleLarge,
                        color = RoxyPalette.PureWhite
                    )
                    Text(
                        text = "Личность модели и уровень рассуждения",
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

@Composable
private fun RoxySettingsSheet(
    initialSettings: ApiSettings,
    onResetEngineOnly: () -> Unit,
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
                        text = "Настройки",
                        style = MaterialTheme.typography.titleLarge,
                        color = RoxyPalette.PureWhite
                    )
                    Text(
                        text = "API-движок и характер (ключ сохраняется)",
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
                placeholder = "Вставь рабочий ключ (из Google AI Studio)",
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
                label = "Характер ИИ",
                placeholder = AiRepository.DEFAULT_SYSTEM_PROMPT,
                singleLine = false,
                maxLines = 3
            )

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
                        .clickable(onClick = onResetEngineOnly),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Сброс URL",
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
