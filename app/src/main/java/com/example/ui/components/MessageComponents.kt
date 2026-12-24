package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.GlassCodeBlock
import com.example.ui.theme.GlassJarvisBubble
import com.example.ui.theme.GlassUserBubble
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianBorderBright
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun UserMessageBubble(
    text: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.End,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.jarvis_user_label),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)
        )
        Surface(
            color = GlassUserBubble,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            border = BorderStroke(1.dp, ObsidianBorderBright.copy(alpha = 0.7f)),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            SelectionContainer {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
fun JarvisMessageBubble(
    message: ChatMessageEntity,
    isSpeakingThis: Boolean,
    onCopy: () -> Unit,
    onToggleSpeak: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(ArcCyan)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.jarvis_ai_label),
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyan
            )
        }

        Surface(
            color = GlassJarvisBubble,
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            border = BorderStroke(1.dp, if (isSpeakingThis) ArcCyan.copy(alpha = 0.75f) else ObsidianBorder),
            modifier = Modifier.fillMaxWidth(0.95f)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 4.dp)) {
                FormattedAiContent(content = message.content)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    IconButton(
                        onClick = onToggleSpeak,
                        modifier = Modifier.testTag("message_speak_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = if (isSpeakingThis) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(
                                if (isSpeakingThis) R.string.jarvis_cd_stop_speak else R.string.jarvis_cd_speak
                            ),
                            tint = if (isSpeakingThis) ArcCyan else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.testTag("message_copy_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.jarvis_cd_copy),
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun JarvisStreamingBubble(
    partialText: String?,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (partialText.isNullOrBlank()) {
                    stringResource(R.string.jarvis_status_thinking)
                } else {
                    stringResource(R.string.jarvis_ai_label)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }

        Surface(
            color = GlassJarvisBubble,
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(0.95f)
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (partialText.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.jarvis_thinking_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    FormattedAiContent(content = "$partialText ▍")
                }
            }
        }
    }
}

@Composable
fun JarvisErrorCard(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = AlertCoral,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (canRetry) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = ArcCyan),
                    modifier = Modifier.testTag("retry_prompt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.jarvis_cd_retry),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private sealed interface ContentSegment {
    data class TextSegment(val text: String) : ContentSegment
    data class CodeSegment(val language: String, val code: String) : ContentSegment
}

@Composable
private fun FormattedAiContent(content: String) {
    val segments = remember(content) { splitCodeBlocks(content) }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            segments.forEach { segment ->
                when (segment) {
                    is ContentSegment.TextSegment -> {
                        val styled = remember(segment.text) { buildFormattedAnnotatedString(segment.text) }
                        Text(
                            text = styled,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    }
                    is ContentSegment.CodeSegment -> {
                        Surface(
                            color = GlassCodeBlock,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                if (segment.language.isNotBlank()) {
                                    Text(
                                        text = segment.language.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ArcCyan,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                Text(
                                    text = segment.code.trimEnd(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                                    ),
                                    color = TextPrimary,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun splitCodeBlocks(raw: String): List<ContentSegment> {
    val result = mutableListOf<ContentSegment>()
    val regex = Regex("```([a-zA-Z0-9_+#.-]*)\\n?([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > lastIndex) {
            val textBefore = raw.substring(lastIndex, match.range.first).trim()
            if (textBefore.isNotEmpty()) {
                result.add(ContentSegment.TextSegment(textBefore))
            }
        }
        val lang = match.groupValues[1].trim()
        val code = match.groupValues[2]
        result.add(ContentSegment.CodeSegment(lang, code))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val tail = raw.substring(lastIndex).trim()
        if (tail.isNotEmpty()) {
            result.add(ContentSegment.TextSegment(tail))
        }
    }
    if (result.isEmpty() && raw.isNotBlank()) {
        result.add(ContentSegment.TextSegment(raw.trim()))
    }
    return result
}

private fun buildFormattedAnnotatedString(raw: String): AnnotatedString {
    val normalized = raw
        .replace(Regex("(?m)^#{1,3}\\s+(.+)$"), "**$1**")
        .replace(Regex("(?m)^[*-]\\s+"), "• ")

    val tokenRegex = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`")
    return buildAnnotatedString {
        var cursor = 0
        for (match in tokenRegex.findAll(normalized)) {
            if (match.range.first > cursor) {
                append(normalized.substring(cursor, match.range.first))
            }
            val boldText = match.groups[1]?.value
            val codeText = match.groups[2]?.value
            when {
                boldText != null -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = TextPrimary))
                    append(boldText)
                    pop()
                }
                codeText != null -> {
                    pushStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = ArcCyan,
                            background = GlassCodeBlock
                        )
                    )
                    append(" $codeText ")
                    pop()
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < normalized.length) {
            append(normalized.substring(cursor))
        }
    }
}
