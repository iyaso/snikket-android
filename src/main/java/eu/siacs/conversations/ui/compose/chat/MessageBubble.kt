package eu.siacs.conversations.ui.compose.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallMissedOutgoing
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.siacs.conversations.data.DeliveryStatus
import eu.siacs.conversations.data.MessageUi
import eu.siacs.conversations.data.ReactionGroupUi
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.theme.SnikketGlassPill
import eu.siacs.conversations.ui.compose.theme.SnikketThemeDefaults
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MessageBubbleItem(
    message: MessageUi,
    isGroup: Boolean,
    isPlayingAudio: Boolean,
    audioPositionMs: Long = 0L,
    audioDurationOverrideMs: Long = 0L,
    onReply: () -> Unit,
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onMediaClick: (String) -> Unit,
    onAudioToggle: () -> Unit,
    onRetryFailed: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (message.isStatusMessage) {
        SystemEventPill(text = message.body, modifier = modifier)
        return
    }
    if (message.isCallEvent) {
        CallEventPill(
            text = message.body.ifBlank { if (message.isOutgoing) "Outgoing call" else "Incoming call" },
            time = message.formattedTime,
            isOutgoing = message.isOutgoing,
            isSuccessful = message.callSuccessful,
            modifier = modifier,
        )
        return
    }

    val chatColors = SnikketThemeDefaults.chatColors
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    var triggeredHaptic by remember { mutableStateOf(false) }
    val replyThresholdPx = 120f

    // Exact snikket-ios bubble radii: Radius.bubble = 18dp, Radius.bubbleTail = 6dp
    val big = 18.dp
    val small = 6.dp
    val topStart = if (!message.isOutgoing && message.groupedWithPrev) small else big
    val bottomStart = if (!message.isOutgoing && !message.groupedWithNext) small else big
    val topEnd = if (message.isOutgoing && message.groupedWithPrev) small else big
    val bottomEnd = if (message.isOutgoing && !message.groupedWithNext) small else big
    val bubbleShape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomEnd = bottomEnd,
        bottomStart = bottomStart,
    )

    val bubbleBg = if (message.isOutgoing) chatColors.outgoingBubble else chatColors.incomingBubble
    val contentColor = if (message.isOutgoing) chatColors.outgoingOnBubble else chatColors.incomingOnBubble
    val metaColor = if (message.isOutgoing) chatColors.outgoingMeta else chatColors.incomingMeta

    val topPad = if (message.groupedWithPrev) 1.5.dp else 5.dp
    val bottomPad = if (message.groupedWithNext) 1.5.dp else 5.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = topPad, bottom = bottomPad)
            .pointerInput(message.uuid) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(dragOffset.value) >= replyThresholdPx * 0.85f) {
                            onReply()
                        }
                        triggeredHaptic = false
                        scope.launch {
                            dragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        triggeredHaptic = false
                        scope.launch { dragOffset.animateTo(0f) }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (dragOffset.value + dragAmount).coerceIn(-160f, 0f)
                        scope.launch { dragOffset.snapTo(next) }
                        if (!triggeredHaptic && abs(next) >= replyThresholdPx * 0.85f) {
                            triggeredHaptic = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                )
            },
    ) {
        // Swipe-to-reply Liquid Glass indicator revealed on right edge
        val revealAlpha = (abs(dragOffset.value) / replyThresholdPx).coerceIn(0f, 1f)
        if (revealAlpha > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .alpha(revealAlpha)
                    .size(34.dp)
                    .snikketGlassSurface(shape = CircleShape, tint = MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = "Reply",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragOffset.value.roundToInt(), 0) },
            horizontalAlignment = if (message.isOutgoing) Alignment.End else Alignment.Start,
        ) {
            // Clean flat modern chat bubbles (zero 3D gradients or heavy shadows)
            val bubbleMod = if (message.isOutgoing) {
                Modifier
                    .clip(bubbleShape)
                    .background(bubbleBg)
            } else {
                Modifier
                    .clip(bubbleShape)
                    .background(bubbleBg)
                    .border(
                        width = 0.5.dp,
                        color = chatColors.incomingBubbleBorder,
                        shape = bubbleShape,
                    )
            }

            val hasVisualMedia = (message.isImage || message.isVideo) && message.filePath != null
            val hasCaption = message.body.isNotBlank() && !SnikketRepository.isSerializedMediaMetadata(message.body)
            val isCaptionlessVisualMedia = hasVisualMedia && !hasCaption && message.quotedBody.isNullOrBlank() &&
                !(isGroup && !message.isOutgoing && !message.groupedWithPrev)

            Box(
                modifier = Modifier
                    .widthIn(min = 76.dp, max = 304.dp)
                    .then(bubbleMod)
                    .combinedClickable(
                        onClick = {
                            if (message.deliveryStatus == DeliveryStatus.FAILED) {
                                onRetryFailed()
                            } else if (hasVisualMedia) {
                                onMediaClick(message.uuid)
                            } else if (message.isAudio && (message.filePath != null || message.canDownload || message.isDownloading)) {
                                onAudioToggle()
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        },
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (isCaptionlessVisualMedia) 3.dp else 12.dp,
                        vertical = if (isCaptionlessVisualMedia) 3.dp else 8.dp,
                    ),
                ) {
                    // Sender name inside group chats
                    if (isGroup && !message.isOutgoing && !message.groupedWithPrev) {
                        val nameColor = chatColors.avatarPalette[
                            abs(message.senderName.hashCode()) % chatColors.avatarPalette.size
                        ]
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = nameColor,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }

                    // Quoted reply block
                    if (!message.quotedBody.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (message.isOutgoing) {
                                        Color.White.copy(alpha = 0.14f)
                                    } else {
                                        contentColor.copy(alpha = 0.06f)
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (message.isOutgoing) Color.White.copy(alpha = 0.8f) else chatColors.replyBarAccent),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = message.quotedBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Media / Audio / File / Text content
                    when {
                        hasVisualMedia -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(if (isCaptionlessVisualMedia) 15.dp else 12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                AsyncImage(
                                    model = File(message.filePath!!),
                                    contentDescription = if (message.isVideo) "Video" else "Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize(),
                                )
                                if (message.isVideo) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(48.dp)
                                            .snikketGlassSurface(shape = CircleShape, forceDark = true),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play video",
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp),
                                        )
                                    }
                                }
                                // Sleek translucent timestamp overlay on captionless photos/videos
                                if (!hasCaption) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.50f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (message.isEdited) {
                                            Text(
                                                text = "edited",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.88f),
                                                fontSize = 10.sp,
                                            )
                                        }
                                        Text(
                                            text = message.formattedTime,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontSize = 10.5.sp,
                                        )
                                        if (message.isOutgoing) {
                                            BubbleStatusTick(status = message.deliveryStatus, tint = Color.White)
                                        }
                                    }
                                }
                            }
                            if (hasCaption) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = message.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor,
                                )
                            }
                        }

                        message.isImage || message.isVideo -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(contentColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (message.isDownloading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = contentColor,
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (message.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (message.isVideo) "Video" else "Photo",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = contentColor,
                                    )
                                    val sub = when {
                                        message.isDownloading -> "Downloading…"
                                        message.fileSize > 0 -> formatFileSize(message.fileSize)
                                        else -> "Media attachment"
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = metaColor,
                                    )
                                }
                            }
                        }

                        message.isAudio -> {
                            val effectiveDurationMs = if (isPlayingAudio && audioDurationOverrideMs > 0L) {
                                audioDurationOverrideMs
                            } else {
                                message.audioDurationMs
                            }
                            VoiceNoteContent(
                                isPlaying = isPlayingAudio,
                                isDownloading = message.isDownloading,
                                needsDownload = message.filePath == null && message.canDownload,
                                durationMs = effectiveDurationMs,
                                positionMs = if (isPlayingAudio) audioPositionMs else 0L,
                                contentColor = contentColor,
                                accentColor = if (message.isOutgoing) Color.White else MaterialTheme.colorScheme.primary,
                                onTogglePlay = onAudioToggle,
                            )
                        }

                        message.isFile -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(contentColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = message.filePath?.substringAfterLast("/") ?: "Attachment",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (message.fileSize > 0) {
                                        Text(
                                            text = formatFileSize(message.fileSize),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = metaColor,
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            Text(
                                text = message.body,
                                style = MaterialTheme.typography.bodyLarge,
                                color = contentColor,
                            )
                        }
                    }

                    if (!(hasVisualMedia && !hasCaption)) {
                        Spacer(modifier = Modifier.height(3.dp))

                        // Compact inline timestamp + delivery ticks
                        Row(
                            modifier = Modifier.align(Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (message.isEdited) {
                                Text(
                                    text = "edited",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = metaColor,
                                    fontSize = 10.sp,
                                )
                            }
                            Text(
                                text = message.formattedTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor,
                                fontSize = 10.5.sp,
                            )
                            if (message.isOutgoing) {
                                BubbleStatusTick(status = message.deliveryStatus, tint = metaColor)
                            }
                        }
                    }
                }
            }

            // Reaction pills underneath bubble
            if (message.reactions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    message.reactions.forEach { reaction ->
                        ReactionPill(
                            reaction = reaction,
                            onClick = { onToggleReaction(reaction.emoji) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceNoteContent(
    isPlaying: Boolean,
    isDownloading: Boolean,
    needsDownload: Boolean,
    durationMs: Long,
    positionMs: Long,
    contentColor: Color,
    accentColor: Color,
    onTogglePlay: () -> Unit,
) {
    val bars = remember { listOf(10, 18, 26, 14, 24, 30, 16, 22, 28, 12, 20, 26, 14, 18, 12) }
    val progressFraction = if (isPlaying && durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val activeBarCount = if (isPlaying) {
        (progressFraction * bars.size).roundToInt().coerceIn(1, bars.size)
    } else {
        0
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .widthIn(min = 190.dp)
            .padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.2f))
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            if (isDownloading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = accentColor,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = when {
                        isPlaying -> Icons.Rounded.Pause
                        needsDownload -> Icons.Rounded.Download
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = when {
                        isPlaying -> "Pause voice note"
                        needsDownload -> "Download voice note"
                        else -> "Play voice note"
                    },
                    tint = accentColor,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(30.dp),
            ) {
                bars.forEachIndexed { idx, h ->
                    val alpha = if (isPlaying && idx < activeBarCount) 0.95f else 0.42f
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(contentColor.copy(alpha = alpha)),
                    )
                }
            }
            val durationLabel = when {
                isDownloading -> "Downloading…"
                needsDownload && durationMs <= 0L -> "Tap to download"
                isPlaying && durationMs > 0L ->
                    "${formatAudioDuration(positionMs, roundUp = false)} / ${formatAudioDuration(durationMs, roundUp = true)}"
                isPlaying -> formatAudioDuration(positionMs, roundUp = false)
                durationMs > 0L -> formatAudioDuration(durationMs, roundUp = true)
                else -> "--:--"
            }
            Text(
                text = durationLabel,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f),
            )
        }
    }
}

private fun formatAudioDuration(durationMs: Long, roundUp: Boolean): String {
    val totalSecs = if (roundUp) {
        ((durationMs + 500L) / 1000L).coerceAtLeast(1L)
    } else {
        (durationMs / 1000L).coerceAtLeast(0L)
    }
    val hours = totalSecs / 3600L
    val mins = (totalSecs % 3600L) / 60L
    val secs = totalSecs % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

@Composable
private fun ReactionPill(
    reaction: ReactionGroupUi,
    onClick: () -> Unit,
) {
    val borderColor = if (reaction.reactedByMe) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .snikketGlassSurface(
                shape = CircleShape,
                tint = if (reaction.reactedByMe) MaterialTheme.colorScheme.primary else null,
            )
            .then(
                if (reaction.reactedByMe) {
                    Modifier.border(1.dp, borderColor, CircleShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = reaction.emoji, fontSize = 13.sp)
        if (reaction.count > 1) {
            Text(
                text = reaction.count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BubbleStatusTick(status: DeliveryStatus, tint: Color) {
    val chatColors = SnikketThemeDefaults.chatColors
    when (status) {
        DeliveryStatus.SENDING -> Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = "Sending",
            tint = tint,
            modifier = Modifier.size(13.dp),
        )
        DeliveryStatus.SENT -> Icon(
            imageVector = Icons.Rounded.Done,
            contentDescription = "Sent",
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        DeliveryStatus.DELIVERED -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Delivered",
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        DeliveryStatus.READ -> Icon(
            imageVector = Icons.Rounded.DoneAll,
            contentDescription = "Read",
            tint = chatColors.readCheck,
            modifier = Modifier.size(14.dp),
        )
        DeliveryStatus.FAILED -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Failed",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(14.dp),
        )
        DeliveryStatus.RECEIVED -> Unit
    }
}

@Composable
fun DateHeaderPill(label: String, modifier: Modifier = Modifier) {
    val chatColors = SnikketThemeDefaults.chatColors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        SnikketGlassPill(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = chatColors.datePillText,
            )
        }
    }
}

@Composable
private fun SystemEventPill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        SnikketGlassPill(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CallEventPill(
    text: String,
    time: String,
    isOutgoing: Boolean,
    isSuccessful: Boolean,
    modifier: Modifier = Modifier,
) {
    val icon = when {
        isOutgoing && isSuccessful -> Icons.AutoMirrored.Rounded.CallMade
        isOutgoing -> Icons.AutoMirrored.Rounded.CallMissedOutgoing
        isSuccessful -> Icons.AutoMirrored.Rounded.CallReceived
        else -> Icons.AutoMirrored.Rounded.CallMissed
    }
    val iconTint = when {
        !isOutgoing && !isSuccessful -> MaterialTheme.colorScheme.error
        isSuccessful -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        SnikketGlassPill(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "$text · $time",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    }
}
