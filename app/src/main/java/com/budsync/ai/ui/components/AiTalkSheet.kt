package com.budsync.ai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.budsync.ai.model.AiChatMessage
import com.budsync.ai.model.AiVoiceState
import com.budsync.ai.model.ChatRole
import com.budsync.ai.ui.theme.AccentAmber
import com.budsync.ai.ui.theme.AccentCyan
import com.budsync.ai.ui.theme.AccentEmerald
import com.budsync.ai.ui.theme.AccentRose
import com.budsync.ai.ui.theme.AccentViolet
import com.budsync.ai.ui.theme.BgCard
import com.budsync.ai.ui.theme.BgCardElevated
import com.budsync.ai.ui.theme.BgDeep
import com.budsync.ai.ui.theme.BorderSubtle
import com.budsync.ai.ui.theme.TextMuted
import com.budsync.ai.ui.theme.TextPrimary
import com.budsync.ai.ui.theme.TextSecondary

@Composable
fun AiTalkDialog(
    state: AiVoiceState,
    initialApiKey: String,
    onDismiss: () -> Unit,
    onToggleListen: () -> Unit,
    onSendText: (String) -> Unit,
    onClearChat: () -> Unit,
    onSpeakRepliesChange: (Boolean) -> Unit,
    onContinuousModeChange: (Boolean) -> Unit,
    onUseEarbudsMicChange: (Boolean) -> Unit,
    onSaveApiSettings: (apiKey: String, baseUrl: String, model: String) -> Unit,
    onClearApiKey: () -> Unit
) {
    if (!state.isOpen) return

    var draft by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            color = BgDeep,
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(color = BgCard, border = BorderStroke(1.dp, BorderSubtle)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(AccentViolet.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AccentViolet,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "AI Talk (Earbuds)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (state.hasApiKey) {
                                        "Nemotron Connected"
                                    } else {
                                        "Offline commands • Tap gear for key"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.hasApiKey) AccentEmerald else AccentAmber
                                )
                            }
                        }
                        Row {
                            IconButton(onClick = { showSettings = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Nemotron API Settings",
                                    tint = AccentCyan
                                )
                            }
                            IconButton(onClick = onClearChat) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Clear chat",
                                    tint = TextSecondary
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = TextPrimary
                                )
                            }
                        }
                    }
                }

                // Quick setup banner when no API key is saved
                if (!state.hasApiKey) {
                    Surface(
                        color = AccentAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .clickable { showSettings = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tap to add your Nemotron API key locally on this phone",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentAmber,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "SETUP",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Messages list
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        ChatBubble(msg)
                    }
                    if (state.isThinking) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(BgCardElevated)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = AccentViolet,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Thinking...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Quick voice prompt chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "What's my battery?",
                        "Turn on bass boost",
                        "Switch to transparency",
                        "Volume up",
                        "Find my earbuds",
                        "Tell me a quick fact"
                    ).forEach { prompt ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = BgCard,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSendText(prompt) }
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                // Toggle chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.speakReplies,
                        onClick = { onSpeakRepliesChange(!state.speakReplies) },
                        label = { Text("Speak Replies") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentEmerald.copy(alpha = 0.2f),
                            selectedLabelColor = AccentEmerald
                        )
                    )
                    FilterChip(
                        selected = state.continuousMode,
                        onClick = { onContinuousModeChange(!state.continuousMode) },
                        label = { Text("Auto-Loop") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentViolet.copy(alpha = 0.2f),
                            selectedLabelColor = AccentViolet
                        )
                    )
                    FilterChip(
                        selected = state.useEarbudsMic,
                        onClick = { onUseEarbudsMicChange(!state.useEarbudsMic) },
                        label = { Text("Earbuds Mic") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan.copy(alpha = 0.2f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }

                // Live status & partial transcript + Big Mic Button + Text Input
                Surface(color = BgCard, border = BorderStroke(1.dp, BorderSubtle)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val statusColor = when {
                            state.isListening -> AccentCyan
                            state.isSpeaking -> AccentEmerald
                            state.errorMessage != null -> AccentRose
                            else -> TextSecondary
                        }
                        Text(
                            text = if (state.partialTranscript.isNotBlank()) {
                                "\"${state.partialTranscript}\""
                            } else {
                                state.errorMessage ?: state.statusText
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            maxLines = 2
                        )

                        // Pulsing Mic Button
                        val pulse = rememberInfiniteTransition(label = "micPulse")
                        val scale by pulse.animateFloat(
                            initialValue = 1f,
                            targetValue = if (state.isListening) 1.12f else 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(650, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "micScale"
                        )

                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .scale(scale)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        state.isListening -> AccentRose
                                        state.isSpeaking -> AccentEmerald
                                        else -> AccentCyan
                                    }
                                )
                                .clickable { onToggleListen() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (state.isListening) "Stop listening" else "Start talking",
                                tint = if (state.isListening) Color.White else Color(0xFF042029),
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        // Text input row fallback
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                placeholder = { Text("Or type a message...", fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentCyan,
                                    unfocusedBorderColor = BorderSubtle,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (draft.isNotBlank()) {
                                            onSendText(draft)
                                            draft = ""
                                        }
                                    }
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = AccentCyan,
                                modifier = Modifier.size(46.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (draft.isNotBlank()) {
                                            onSendText(draft)
                                            draft = ""
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send",
                                        tint = Color(0xFF042029)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        NemotronSettingsDialog(
            initialApiKey = initialApiKey,
            initialBaseUrl = state.apiBaseUrl,
            initialModel = state.modelName,
            onDismiss = { showSettings = false },
            onSave = { k, u, m ->
                onSaveApiSettings(k, u, m)
                showSettings = false
            },
            onClearKey = {
                onClearApiKey()
                showSettings = false
            }
        )
    }
}

@Composable
private fun ChatBubble(message: AiChatMessage) {
    val isUser = message.role == ChatRole.USER
    val isSystem = message.role == ChatRole.SYSTEM

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = when {
            isUser -> Arrangement.End
            isSystem -> Arrangement.Center
            else -> Arrangement.Start
        }
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> AccentCyan.copy(alpha = 0.22f)
                isSystem -> BgCard
                message.isCommand -> AccentEmerald.copy(alpha = 0.14f)
                else -> BgCardElevated
            },
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> AccentCyan.copy(alpha = 0.45f)
                    message.isCommand -> AccentEmerald.copy(alpha = 0.45f)
                    else -> BorderSubtle
                }
            ),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (message.isCommand) {
                    Text(
                        text = "EARBUD COMMAND",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentEmerald
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isSystem) TextSecondary else TextPrimary
                )
            }
        }
    }
}

@Composable
private fun NemotronSettingsDialog(
    initialApiKey: String,
    initialBaseUrl: String,
    initialModel: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onClearKey: () -> Unit
) {
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var baseUrl by remember { mutableStateOf(initialBaseUrl) }
    var model by remember { mutableStateOf(initialModel) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BgCard,
        title = { Text("Nemotron API Settings", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Your API key is saved privately on this phone only (never uploaded to GitHub).",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentEmerald
                )

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("NVIDIA Nemotron API Key") },
                    placeholder = { Text("nvapi-...") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = TextSecondary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "nvidia/nemotron-3.5-lightning-30b-a3b" to "Lightning 3.5",
                        "nvidia/nemotron-3.5-bolt-e4b" to "Bolt E4B",
                        "nvidia/nemotron-3-nano-omni-30b-a3b-reasoning" to "Nano Omni"
                    ).forEach { (id, label) ->
                        FilterChip(
                            selected = model == id,
                            onClick = { model = id },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(apiKey, baseUrl, model) },
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan)
            ) {
                Text("Save", color = Color(0xFF042029), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialApiKey.isNotBlank()) {
                    TextButton(onClick = onClearKey) {
                        Text("Clear Key", color = AccentRose)
                    }
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}
