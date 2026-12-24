package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.HistoryBottomSheet
import com.example.ui.components.JarvisCoreOrb
import com.example.ui.components.JarvisErrorCard
import com.example.ui.components.JarvisMessageBubble
import com.example.ui.components.JarvisStatusBadge
import com.example.ui.components.JarvisStreamingBubble
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.UserMessageBubble
import com.example.ui.components.VoiceModeOverlay
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanDim
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.ReactorTeal
import com.example.ui.theme.TextOnAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun JarvisScreen(
    viewModel: JarvisViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var pendingVoiceModeAfterPermission by remember { mutableStateOf(false) }

    val micDeniedMessage = stringResource(R.string.jarvis_mic_permission_denied)
    val copiedToast = stringResource(R.string.jarvis_copied_toast)

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingVoiceModeAfterPermission) {
                viewModel.setVoiceModeOpen(true)
                pendingVoiceModeAfterPermission = false
            }
            viewModel.startVoiceListening()
        } else {
            pendingVoiceModeAfterPermission = false
            viewModel.showNotice(micDeniedMessage)
        }
    }

    fun requestVoiceStart(openVoiceMode: Boolean = false) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            if (openVoiceMode) viewModel.setVoiceModeOpen(true)
            viewModel.startVoiceListening()
        } else {
            pendingVoiceModeAfterPermission = openVoiceMode
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun handleOrbTap() {
        when {
            uiState.isListening -> viewModel.stopVoiceListening()
            uiState.isSpeaking -> viewModel.stopSpeaking()
            uiState.isGenerating -> viewModel.stopGeneration()
            else -> requestVoiceStart(openVoiceMode = false)
        }
    }

    fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Jarvis Answer", text))
        viewModel.showNotice(copiedToast)
    }

    LaunchedEffect(uiState.noticeMessage) {
        val msg = uiState.noticeMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearNotice()
    }

    LaunchedEffect(uiState.messages.size, uiState.generationState) {
        val totalItems = uiState.messages.size +
            (if (uiState.isGenerating) 1 else 0) +
            (if (uiState.generationState is GenerationState.Error) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_jarvis_hud_bg_1797731407538),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (uiState.messages.isEmpty()) 0.52f else 0.24f)
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(bottom = 84.dp)
                )
            }
        ) { innerPadding ->
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .widthIn(max = 720.dp)
            ) {
                JarvisTopHudBar(
                    coreState = uiState.coreState,
                    autoSpeak = uiState.autoSpeak,
                    hasActiveMessages = uiState.messages.isNotEmpty(),
                    onHistoryClick = { viewModel.setHistorySheetOpen(true) },
                    onToggleAutoSpeak = { viewModel.toggleAutoSpeak() },
                    onNewChatClick = { viewModel.startNewSession() },
                    onSettingsClick = { viewModel.setSettingsSheetOpen(true) }
                )

                // Compact live orb strip when conversation has started
                AnimatedVisibility(
                    visible = uiState.messages.isNotEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    CompactCoreStrip(
                        uiState = uiState,
                        onOrbClick = { handleOrbTap() },
                        onOpenVoiceMode = {
                            if (!uiState.isListening && !uiState.isSpeaking && !uiState.isGenerating) {
                                requestVoiceStart(openVoiceMode = true)
                            } else {
                                viewModel.setVoiceModeOpen(true)
                            }
                        }
                    )
                }

                // Main content area: Hero Orb Welcome OR Conversation Stream
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (uiState.messages.isEmpty() && !uiState.isGenerating && uiState.generationState !is GenerationState.Error) {
                        WelcomeCoreView(
                            uiState = uiState,
                            onOrbClick = { handleOrbTap() },
                            onPromptSelected = { prompt ->
                                keyboardController?.hide()
                                viewModel.sendMessage(prompt.query, fromVoice = false)
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 20.dp
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("conversation_list")
                        ) {
                            items(
                                items = uiState.messages,
                                key = { it.id }
                            ) { message ->
                                if (message.role == "user") {
                                    UserMessageBubble(text = message.content)
                                } else {
                                    JarvisMessageBubble(
                                        message = message,
                                        isSpeakingThis = uiState.isSpeaking && uiState.speakingMessageId == message.id,
                                        onCopy = { copyToClipboard(message.content) },
                                        onToggleSpeak = {
                                            viewModel.toggleSpeakMessage(message.id, message.content)
                                        }
                                    )
                                }
                            }

                            when (val gen = uiState.generationState) {
                                is GenerationState.Loading -> {
                                    item(key = "streaming_loading") {
                                        JarvisStreamingBubble(partialText = null)
                                    }
                                }
                                is GenerationState.Streaming -> {
                                    item(key = "streaming_text") {
                                        JarvisStreamingBubble(partialText = gen.partialText)
                                    }
                                }
                                is GenerationState.Error -> {
                                    item(key = "error_card") {
                                        JarvisErrorCard(
                                            message = gen.message,
                                            canRetry = uiState.lastFailedPrompt != null,
                                            onRetry = { viewModel.retryLastPrompt() }
                                        )
                                    }
                                }
                                GenerationState.Idle -> Unit
                            }
                        }
                    }
                }

                // Live transcript strip when listening in chat view
                AnimatedVisibility(visible = uiState.isListening) {
                    Surface(
                        color = ReactorTeal.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ReactorTeal.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = ReactorTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.partialTranscript.ifBlank {
                                    stringResource(R.string.jarvis_listening_hint)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Bottom Command Dock
                CommandInputDock(
                    inputText = uiState.inputText,
                    isListening = uiState.isListening,
                    isGenerating = uiState.isGenerating,
                    onInputChange = { viewModel.updateInputText(it) },
                    onSend = {
                        keyboardController?.hide()
                        viewModel.sendMessage(fromVoice = false)
                    },
                    onStopGeneration = { viewModel.stopGeneration() },
                    onMicClick = {
                        if (uiState.isListening) {
                            viewModel.stopVoiceListening()
                        } else {
                            requestVoiceStart(openVoiceMode = false)
                        }
                    },
                    onVoiceModeClick = {
                        if (!uiState.isListening && !uiState.isSpeaking && !uiState.isGenerating) {
                            requestVoiceStart(openVoiceMode = true)
                        } else {
                            viewModel.setVoiceModeOpen(true)
                        }
                    }
                )
            }
            }
        }

        if (uiState.isHistorySheetOpen) {
            HistoryBottomSheet(
                sessions = uiState.sessions,
                activeSessionId = uiState.activeSessionId,
                onSelectSession = { viewModel.selectSession(it) },
                onDeleteSession = { viewModel.deleteSession(it) },
                onNewSession = { viewModel.startNewSession() },
                onClearAll = { viewModel.clearAllHistory() },
                onDismiss = { viewModel.setHistorySheetOpen(false) }
            )
        }

        if (uiState.isSettingsSheetOpen) {
            SettingsBottomSheet(
                autoSpeak = uiState.autoSpeak,
                speechRate = uiState.speechRate,
                voiceLocale = uiState.voiceLocale,
                onToggleAutoSpeak = { viewModel.toggleAutoSpeak() },
                onSpeechRateChange = { viewModel.setSpeechRate(it) },
                onVoiceLocaleSelected = { viewModel.setVoiceLocale(it) },
                onDismiss = { viewModel.setSettingsSheetOpen(false) }
            )
        }

        VoiceModeOverlay(
            uiState = uiState,
            onOrbClick = { handleOrbTap() },
            onClose = { viewModel.setVoiceModeOpen(false) }
        )
    }
}

@Composable
private fun JarvisTopHudBar(
    coreState: JarvisCoreState,
    autoSpeak: Boolean,
    hasActiveMessages: Boolean,
    onHistoryClick: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onNewChatClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        IconButton(
            onClick = onHistoryClick,
            modifier = Modifier.testTag("history_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = stringResource(R.string.jarvis_cd_history),
                tint = TextPrimary
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.jarvis_brand_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ArcCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            color = when (coreState) {
                                JarvisCoreState.LISTENING -> ReactorTeal
                                JarvisCoreState.THINKING -> PulseAmber
                                JarvisCoreState.ERROR -> MaterialTheme.colorScheme.error
                                else -> ArcCyan
                            },
                            shape = CircleShape
                        )
                )
            }
            Text(
                text = stringResource(R.string.jarvis_brand_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }

        IconButton(
            onClick = onToggleAutoSpeak,
            modifier = Modifier.testTag("auto_speak_toggle_button")
        ) {
            Icon(
                imageVector = if (autoSpeak) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                contentDescription = stringResource(
                    if (autoSpeak) R.string.jarvis_cd_auto_speak_on else R.string.jarvis_cd_auto_speak_off
                ),
                tint = if (autoSpeak) ArcCyan else TextSecondary
            )
        }

        if (hasActiveMessages) {
            IconButton(
                onClick = onNewChatClick,
                modifier = Modifier.testTag("new_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddComment,
                    contentDescription = stringResource(R.string.jarvis_cd_new_chat),
                    tint = TextPrimary
                )
            }
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.testTag("settings_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.jarvis_cd_settings),
                tint = TextSecondary
            )
        }
    }
}

@Composable
private fun CompactCoreStrip(
    uiState: JarvisUiState,
    onOrbClick: () -> Unit,
    onOpenVoiceMode: () -> Unit
) {
    Surface(
        color = ObsidianSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            JarvisCoreOrb(
                state = uiState.coreState,
                rmsLevel = uiState.speechRmsLevel,
                size = 52.dp,
                contentDescriptionText = stringResource(
                    if (uiState.isListening) R.string.jarvis_cd_mic_stop else R.string.jarvis_cd_mic_start
                ),
                onClick = onOrbClick,
                testTag = "compact_core_orb"
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                JarvisStatusBadge(coreState = uiState.coreState)
            }
            IconButton(
                onClick = onOpenVoiceMode,
                modifier = Modifier.testTag("open_voice_mode_strip_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.jarvis_cd_voice_mode),
                    tint = ArcCyan
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeCoreView(
    uiState: JarvisUiState,
    onOrbClick: () -> Unit,
    onPromptSelected: (StarterPrompt) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        JarvisStatusBadge(coreState = uiState.coreState)
        Spacer(modifier = Modifier.height(14.dp))

        JarvisCoreOrb(
            state = uiState.coreState,
            rmsLevel = uiState.speechRmsLevel,
            size = 188.dp,
            contentDescriptionText = stringResource(
                if (uiState.isListening) R.string.jarvis_cd_mic_stop else R.string.jarvis_cd_mic_start
            ),
            onClick = onOrbClick,
            testTag = "hero_core_orb"
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.jarvis_welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.jarvis_welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 360.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryPill(label = stringResource(R.string.jarvis_badge_no_login))
            TelemetryPill(label = stringResource(R.string.jarvis_badge_voice))
            TelemetryPill(label = stringResource(R.string.jarvis_badge_multilingual))
        }

        Spacer(modifier = Modifier.height(24.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DefaultStarterPrompts.chunked(2).forEach { rowPrompts ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowPrompts.forEach { prompt ->
                        StarterPromptCard(
                            prompt = prompt,
                            onClick = { onPromptSelected(prompt) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowPrompts.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryPill(label: String) {
    Surface(
        color = ArcCyanDim.copy(alpha = 0.28f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.35f))
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = ArcCyan,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun StarterPromptCard(
    prompt: StarterPrompt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurfaceElevated.copy(alpha = 0.85f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = modifier
            .testTag("starter_prompt_${prompt.id}")
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = prompt.category,
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = prompt.label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CommandInputDock(
    inputText: String,
    isListening: Boolean,
    isGenerating: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    onMicClick: () -> Unit,
    onVoiceModeClick: () -> Unit
) {
    val canSend = inputText.isNotBlank()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.92f), ObsidianVoid)
                )
            )
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Surface(
            color = ObsidianSurface.copy(alpha = 0.96f),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(
                1.dp,
                when {
                    isListening -> ReactorTeal
                    canSend -> ArcCyan.copy(alpha = 0.65f)
                    else -> ObsidianBorder
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
            ) {
                IconButton(
                    onClick = onMicClick,
                    modifier = Modifier.testTag("mic_input_button")
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(
                            if (isListening) R.string.jarvis_cd_mic_stop else R.string.jarvis_cd_mic_start
                        ),
                        tint = if (isListening) ReactorTeal else ArcCyan
                    )
                }

                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 12.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = stringResource(R.string.jarvis_input_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                        cursorBrush = SolidColor(ArcCyan),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (canSend) onSend()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("question_input_field")
                    )
                }

                if (isGenerating) {
                    Surface(
                        onClick = onStopGeneration,
                        shape = CircleShape,
                        color = PulseAmber,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("stop_generation_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.jarvis_cd_stop_generation),
                                tint = TextOnAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                } else if (canSend) {
                    Surface(
                        onClick = onSend,
                        shape = CircleShape,
                        color = ArcCyan,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_question_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.jarvis_cd_send),
                                tint = TextOnAccent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = onVoiceModeClick,
                        shape = CircleShape,
                        color = ArcCyanDim.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("open_voice_mode_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.jarvis_cd_voice_mode),
                                tint = ArcCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
