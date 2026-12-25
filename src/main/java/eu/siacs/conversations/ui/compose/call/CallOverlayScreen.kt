package eu.siacs.conversations.ui.compose.call

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.services.CallIntegration
import eu.siacs.conversations.ui.compose.components.SnikketAvatar
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class CallUiState(
    val contactName: String = "",
    val contactHandle: String = "",
    val avatarSeed: String = "",
    val statusText: String = "Connecting…",
    val durationText: String? = null,
    val isPulsing: Boolean = true,
    val isVideoCall: Boolean = false,
    val isRemoteVideoShowing: Boolean = false,
    val isVideoEnabled: Boolean = false,
    val isCameraSwitchable: Boolean = false,
    val isMicEnabled: Boolean = true,
    val selectedAudioDevice: CallIntegration.AudioDevice = CallIntegration.AudioDevice.EARPIECE,
    val canSwitchAudioDevice: Boolean = true,
    val isConnected: Boolean = false,
    val isIncomingCall: Boolean = false,
    val isIncomingVideoUpgrade: Boolean = false,
    val isEndCard: Boolean = false,
    val canRetry: Boolean = false,
    val canSwitchToChat: Boolean = false,
    val canUpgradeToVideo: Boolean = false,
    val canShowDialpad: Boolean = false,
    val isPictureInPicture: Boolean = false,
    val controlsVisible: Boolean = true,
)

interface CallOverlayActions {
    fun onAcceptCall()
    fun onRejectCall()
    fun onEndCall()
    fun onToggleMic()
    fun onToggleSpeaker()
    fun onToggleVideo()
    fun onSwitchCamera()
    fun onUpgradeToVideo()
    fun onAcceptVideoUpgrade()
    fun onRejectVideoUpgrade()
    fun onRetryCall()
    fun onOpenChat()
    fun onExit()
    fun onSendDtmf(digit: String)
    fun onTapSurface()
}

object CallOverlayHost {
    @JvmStatic
    fun attach(
        composeView: ComposeView,
        stateFlow: StateFlow<CallUiState>,
        actions: CallOverlayActions,
    ) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            SnikketTheme(darkTheme = true) {
                val state by stateFlow.collectAsStateWithLifecycle()
                CallOverlayScreen(state = state, actions = actions)
            }
        }
    }
}

private val CallRed = Color(0xFFE53935)
private val CallGreen = Color(0xFF22C55E)
private val FrostedSurface = Color(0x38FFFFFF)
private val FrostedSurfaceActive = Color(0xE6FFFFFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallOverlayScreen(
    state: CallUiState,
    actions: CallOverlayActions,
    modifier: Modifier = Modifier,
) {
    if (state.isPictureInPicture) {
        // Minimal clean PiP overlay
        if (!state.isRemoteVideoShowing) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B1622)),
                contentAlignment = Alignment.Center,
            ) {
                SnikketAvatar(
                    name = state.contactName.ifBlank { "Call" },
                    seed = state.avatarSeed.ifBlank { state.contactName },
                    size = 56.dp,
                )
            }
        }
        return
    }

    var showDialpad by remember { mutableStateOf(false) }

    val bgModifier = if (state.isRemoteVideoShowing) {
        Modifier
    } else {
        Modifier.background(
            Brush.verticalGradient(
                listOf(
                    Color(0xFF0D1D30),
                    Color(0xFF132942),
                    Color(0xFF0A1420),
                )
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(bgModifier)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = actions::onTapSurface,
            ),
    ) {
        // Subtle scrims when remote video is visible so controls remain legible
        if (state.isRemoteVideoShowing && state.controlsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xAA000000), Color.Transparent)
                        )
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC000000))
                        )
                    ),
            )
        }

        // Top Bar
        AnimatedVisibility(
            visible = !state.isRemoteVideoShowing || state.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Encryption pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x28FFFFFF),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "End-to-end encrypted",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.canShowDialpad) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x28FFFFFF),
                        ) {
                            IconButton(onClick = { showDialpad = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.Dialpad,
                                    contentDescription = "Keypad",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                    if (state.canSwitchToChat) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x28FFFFFF),
                        ) {
                            IconButton(onClick = actions::onOpenChat) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                                    contentDescription = "Open chat",
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Video Call Compact Top Name/Duration Overlay
        if (state.isRemoteVideoShowing && state.controlsVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = state.contactName.ifBlank { state.contactHandle },
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!state.durationText.isNullOrBlank()) {
                    Text(
                        text = state.durationText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
        }

        // Audio / Connecting / Ringing / Ended Center Hero
        if (!state.isRemoteVideoShowing) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .padding(bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PulsingAvatarHero(
                    name = state.contactName.ifBlank { state.contactHandle.ifBlank { "Snikket" } },
                    seed = state.avatarSeed.ifBlank { state.contactHandle },
                    isPulsing = state.isPulsing,
                )

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = state.contactName.ifBlank { state.contactHandle },
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (!state.durationText.isNullOrBlank()) {
                    Text(
                        text = state.durationText,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Color(0xFF93C5FD),
                    )
                } else {
                    Text(
                        text = state.statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Incoming Video Upgrade Banner
        if (state.isIncomingVideoUpgrade) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xE618293D),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 148.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Switch to video?",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                        )
                        Text(
                            text = "${state.contactName} turned on video",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallCircleAction(
                            icon = Icons.Rounded.Close,
                            contentDesc = "Decline video",
                            bg = CallRed,
                            tint = Color.White,
                            onClick = actions::onRejectVideoUpgrade,
                        )
                        SmallCircleAction(
                            icon = Icons.Rounded.Videocam,
                            contentDesc = "Accept video",
                            bg = CallGreen,
                            tint = Color.White,
                            onClick = actions::onAcceptVideoUpgrade,
                        )
                    }
                }
            }
        }

        // Bottom Controls Dock
        AnimatedVisibility(
            visible = !state.isRemoteVideoShowing || state.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            when {
                state.isIncomingCall -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallActionCircle(
                            icon = Icons.Rounded.CallEnd,
                            label = "Decline",
                            background = CallRed,
                            iconTint = Color.White,
                            size = 68.dp,
                            onClick = actions::onRejectCall,
                        )
                        CallActionCircle(
                            icon = if (state.isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            label = "Accept",
                            background = CallGreen,
                            iconTint = Color.White,
                            size = 68.dp,
                            onClick = actions::onAcceptCall,
                        )
                    }
                }

                state.isEndCard -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallActionCircle(
                            icon = Icons.Rounded.Close,
                            label = "Close",
                            background = FrostedSurface,
                            iconTint = Color.White,
                            size = 60.dp,
                            onClick = actions::onExit,
                        )
                        if (state.canRetry) {
                            CallActionCircle(
                                icon = Icons.Rounded.Refresh,
                                label = "Call Again",
                                background = CallGreen,
                                iconTint = Color.White,
                                size = 64.dp,
                                onClick = actions::onRetryCall,
                            )
                        }
                        if (state.canSwitchToChat) {
                            CallActionCircle(
                                icon = Icons.AutoMirrored.Rounded.Chat,
                                label = "Message",
                                background = MaterialTheme.colorScheme.primary,
                                iconTint = Color.White,
                                size = 60.dp,
                                onClick = actions::onOpenChat,
                            )
                        }
                    }
                }

                else -> {
                    // Active / Calling / Ringing frosted Telegram-style dock
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = Color(0x4A0A1420),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Speaker / Audio Route (for audio calls) OR Flip Camera (for video calls)
                            if (state.isVideoCall) {
                                val camBg by animateColorAsState(
                                    if (!state.isVideoEnabled) FrostedSurfaceActive else FrostedSurface,
                                    label = "cam_bg",
                                )
                                CallActionCircle(
                                    icon = if (state.isVideoEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                    label = if (state.isVideoEnabled) "Camera" else "Cam Off",
                                    background = camBg,
                                    iconTint = if (!state.isVideoEnabled) Color(0xFF0E1621) else Color.White,
                                    size = 54.dp,
                                    onClick = actions::onToggleVideo,
                                )
                                if (state.isCameraSwitchable) {
                                    CallActionCircle(
                                        icon = Icons.Rounded.FlipCameraAndroid,
                                        label = "Flip",
                                        background = FrostedSurface,
                                        iconTint = Color.White,
                                        size = 54.dp,
                                        onClick = actions::onSwitchCamera,
                                    )
                                }
                            } else {
                                val isSpeaker = state.selectedAudioDevice == CallIntegration.AudioDevice.SPEAKER_PHONE
                                val speakerIcon = when (state.selectedAudioDevice) {
                                    CallIntegration.AudioDevice.SPEAKER_PHONE -> Icons.AutoMirrored.Rounded.VolumeUp
                                    CallIntegration.AudioDevice.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    CallIntegration.AudioDevice.WIRED_HEADSET -> Icons.Rounded.HeadsetMic
                                    else -> Icons.AutoMirrored.Rounded.VolumeOff
                                }
                                val speakerLabel = when (state.selectedAudioDevice) {
                                    CallIntegration.AudioDevice.SPEAKER_PHONE -> "Speaker"
                                    CallIntegration.AudioDevice.BLUETOOTH -> "Bluetooth"
                                    CallIntegration.AudioDevice.WIRED_HEADSET -> "Headset"
                                    else -> "Speaker"
                                }
                                val speakerBg by animateColorAsState(
                                    if (isSpeaker) FrostedSurfaceActive else FrostedSurface,
                                    label = "spk_bg",
                                )
                                CallActionCircle(
                                    icon = speakerIcon,
                                    label = speakerLabel,
                                    background = speakerBg,
                                    iconTint = if (isSpeaker) Color(0xFF0E1621) else Color.White,
                                    size = 54.dp,
                                    onClick = actions::onToggleSpeaker,
                                )
                                if (state.canUpgradeToVideo) {
                                    CallActionCircle(
                                        icon = Icons.Rounded.Videocam,
                                        label = "Video",
                                        background = FrostedSurface,
                                        iconTint = Color.White,
                                        size = 54.dp,
                                        onClick = actions::onUpgradeToVideo,
                                    )
                                }
                            }

                            // Mute Mic
                            val muted = !state.isMicEnabled
                            val micBg by animateColorAsState(
                                if (muted) FrostedSurfaceActive else FrostedSurface,
                                label = "mic_bg",
                            )
                            CallActionCircle(
                                icon = if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (muted) "Unmute" else "Mute",
                                background = micBg,
                                iconTint = if (muted) Color(0xFF0E1621) else Color.White,
                                size = 54.dp,
                                onClick = actions::onToggleMic,
                            )

                            // Hang Up
                            CallActionCircle(
                                icon = Icons.Rounded.CallEnd,
                                label = "End",
                                background = CallRed,
                                iconTint = Color.White,
                                size = 60.dp,
                                onClick = actions::onEndCall,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialpad) {
        ModalBottomSheet(
            onDismissRequest = { showDialpad = false },
            containerColor = Color(0xFF17212B),
        ) {
            DtmfKeypadSheet(
                onKeyPress = actions::onSendDtmf,
            )
        }
    }
}

@Composable
private fun PulsingAvatarHero(
    name: String,
    seed: String,
    isPulsing: Boolean,
) {
    val infinite = rememberInfiniteTransition(label = "call_pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_scale",
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.36f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_alpha",
    )

    Box(
        modifier = Modifier.size(168.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isPulsing) {
            Box(
                modifier = Modifier
                    .size(118.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(Color(0xFF64A9FF).copy(alpha = pulseAlpha)),
            )
        }
        SnikketAvatar(
            name = name,
            seed = seed,
            size = 118.dp,
        )
    }
}

@Composable
private fun CallActionCircle(
    icon: ImageVector,
    label: String,
    background: Color,
    iconTint: Color,
    size: Dp,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = background,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(size * 0.46f),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun SmallCircleAction(
    icon: ImageVector,
    contentDesc: String,
    bg: Color,
    tint: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = contentDesc, tint = tint)
        }
    }
}

@Composable
private fun DtmfKeypadSheet(
    onKeyPress: (String) -> Unit,
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#"),
    )
    var entered by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp)
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = entered.ifEmpty { "Keypad" },
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
            color = Color.White,
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                row.forEach { digit ->
                    Surface(
                        shape = CircleShape,
                        color = Color(0x28FFFFFF),
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .clickable {
                                entered += digit
                                onKeyPress(digit)
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CallOverlayConnectedPreview() {
    SnikketTheme(darkTheme = true) {
        CallOverlayScreen(
            state = CallUiState(
                contactName = "Maya Lin",
                contactHandle = "maya@chat.example.org",
                avatarSeed = "maya",
                statusText = "Connected",
                durationText = "02:14",
                isPulsing = false,
                isConnected = true,
                canUpgradeToVideo = true,
                canShowDialpad = true,
                canSwitchToChat = true,
            ),
            actions = object : CallOverlayActions {
                override fun onAcceptCall() {}
                override fun onRejectCall() {}
                override fun onEndCall() {}
                override fun onToggleMic() {}
                override fun onToggleSpeaker() {}
                override fun onToggleVideo() {}
                override fun onSwitchCamera() {}
                override fun onUpgradeToVideo() {}
                override fun onAcceptVideoUpgrade() {}
                override fun onRejectVideoUpgrade() {}
                override fun onRetryCall() {}
                override fun onOpenChat() {}
                override fun onExit() {}
                override fun onSendDtmf(digit: String) {}
                override fun onTapSurface() {}
            },
        )
    }
}
