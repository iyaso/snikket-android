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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import eu.siacs.conversations.ui.compose.theme.BusyRed
import eu.siacs.conversations.ui.compose.theme.OnlineGreen
import eu.siacs.conversations.ui.compose.theme.SnikketBlue
import eu.siacs.conversations.ui.compose.theme.SnikketGlassCard
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassPill
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.SystemBarsAppearanceEffect
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface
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

private val FrostedActiveWhite = Color(0xF0FFFFFF)
private val FrostedInactiveGlass = Color(0x2BFFFFFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallOverlayScreen(
    state: CallUiState,
    actions: CallOverlayActions,
    modifier: Modifier = Modifier,
) {
    if (state.isPictureInPicture) {
        if (!state.isRemoteVideoShowing) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color(0xFF080D1A)),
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
    val callBackdrop = rememberSnikketGlassBackdropState()

    SystemBarsAppearanceEffect(
        lightStatusBars = false,
        lightNavigationBars = false,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = actions::onTapSurface,
            ),
    ) {
        // Backdrop layer matching iOS CallOverlayView atmospheric gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(callBackdrop),
        ) {
            if (!state.isRemoteVideoShowing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0D1729), // iOS (0.05, 0.09, 0.16)
                                    Color(0xFF080D1A), // iOS (0.03, 0.05, 0.10)
                                    Color.Black,
                                ),
                            ),
                        ),
                )
            }

            // Center Hero sits inside backdrop source so floating dock/pills blur softly if overlapping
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

                    Spacer(modifier = Modifier.height(24.dp))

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
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    } else {
                        Text(
                            text = state.statusText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.74f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // Subtle scrims when remote video is visible so glass controls remain crisp
        if (state.isRemoteVideoShowing && state.controlsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0xB8000000))),
                    ),
            )
        }

        // Liquid Glass Top Bar (mirrors iOS CallOverlayView topBar)
        AnimatedVisibility(
            visible = !state.isRemoteVideoShowing || state.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SnikketGlassPill(
                    backdropState = callBackdrop,
                    forceDark = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = OnlineGreen,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Encrypted Call",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.canShowDialpad) {
                        SnikketGlassIconButton(
                            onClick = { showDialpad = true },
                            forceDark = true,
                            backdropState = callBackdrop,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dialpad,
                                contentDescription = "Keypad",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    if (state.canSwitchToChat) {
                        SnikketGlassIconButton(
                            onClick = actions::onOpenChat,
                            forceDark = true,
                            backdropState = callBackdrop,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                contentDescription = "Open chat",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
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
                    .padding(top = 66.dp),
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

        // Incoming Video Upgrade Liquid Glass Card
        if (state.isIncomingVideoUpgrade) {
            SnikketGlassCard(
                shape = RoundedCornerShape(22.dp),
                backdropState = callBackdrop,
                forceDark = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 148.dp)
                    .fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallCircleAction(
                            icon = Icons.Rounded.Close,
                            contentDesc = "Decline video",
                            bg = BusyRed,
                            tint = Color.White,
                            onClick = actions::onRejectVideoUpgrade,
                        )
                        SmallCircleAction(
                            icon = Icons.Rounded.Videocam,
                            contentDesc = "Accept video",
                            bg = OnlineGreen,
                            tint = Color.White,
                            onClick = actions::onAcceptVideoUpgrade,
                        )
                    }
                }
            }
        }

        // Bottom Liquid Glass Control Dock (matches iOS CallOverlayView controlDock)
        AnimatedVisibility(
            visible = !state.isRemoteVideoShowing || state.controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 28.dp),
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
                            background = BusyRed,
                            iconTint = Color.White,
                            size = 66.dp,
                            onClick = actions::onRejectCall,
                        )
                        CallActionCircle(
                            icon = if (state.isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            label = "Accept",
                            background = OnlineGreen,
                            iconTint = Color.White,
                            size = 66.dp,
                            onClick = actions::onAcceptCall,
                        )
                    }
                }

                state.isEndCard -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .snikketGlassSurface(
                                shape = RoundedCornerShape(28.dp),
                                backdropState = callBackdrop,
                                forceDark = true,
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CallActionCircle(
                            icon = Icons.Rounded.Close,
                            label = "Close",
                            background = FrostedInactiveGlass,
                            iconTint = Color.White,
                            size = 58.dp,
                            onClick = actions::onExit,
                        )
                        if (state.canRetry) {
                            CallActionCircle(
                                icon = Icons.Rounded.Refresh,
                                label = "Call Again",
                                background = OnlineGreen,
                                iconTint = Color.White,
                                size = 60.dp,
                                onClick = actions::onRetryCall,
                            )
                        }
                        if (state.canSwitchToChat) {
                            CallActionCircle(
                                icon = Icons.AutoMirrored.Rounded.Chat,
                                label = "Message",
                                background = SnikketBlue,
                                iconTint = Color.White,
                                size = 58.dp,
                                onClick = actions::onOpenChat,
                            )
                        }
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .snikketGlassSurface(
                                shape = RoundedCornerShape(28.dp),
                                backdropState = callBackdrop,
                                forceDark = true,
                                blurRadius = 26.dp,
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.isVideoCall) {
                            val camBg by animateColorAsState(
                                if (!state.isVideoEnabled) FrostedActiveWhite else FrostedInactiveGlass,
                                label = "cam_bg",
                            )
                            CallActionCircle(
                                icon = if (state.isVideoEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                label = if (state.isVideoEnabled) "Camera" else "Cam Off",
                                background = camBg,
                                iconTint = if (!state.isVideoEnabled) Color.Black else Color.White,
                                size = 56.dp,
                                onClick = actions::onToggleVideo,
                            )
                            if (state.isCameraSwitchable) {
                                CallActionCircle(
                                    icon = Icons.Rounded.FlipCameraAndroid,
                                    label = "Flip",
                                    background = FrostedInactiveGlass,
                                    iconTint = Color.White,
                                    size = 56.dp,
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
                                if (isSpeaker) FrostedActiveWhite else FrostedInactiveGlass,
                                label = "spk_bg",
                            )
                            CallActionCircle(
                                icon = speakerIcon,
                                label = speakerLabel,
                                background = speakerBg,
                                iconTint = if (isSpeaker) Color.Black else Color.White,
                                size = 56.dp,
                                onClick = actions::onToggleSpeaker,
                            )
                            if (state.canUpgradeToVideo) {
                                CallActionCircle(
                                    icon = Icons.Rounded.Videocam,
                                    label = "Video",
                                    background = FrostedInactiveGlass,
                                    iconTint = Color.White,
                                    size = 56.dp,
                                    onClick = actions::onUpgradeToVideo,
                                )
                            }
                        }

                        val muted = !state.isMicEnabled
                        val micBg by animateColorAsState(
                            if (muted) FrostedActiveWhite else FrostedInactiveGlass,
                            label = "mic_bg",
                        )
                        CallActionCircle(
                            icon = if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            label = if (muted) "Unmute" else "Mute",
                            background = micBg,
                            iconTint = if (muted) Color.Black else Color.White,
                            size = 56.dp,
                            onClick = actions::onToggleMic,
                        )

                        CallActionCircle(
                            icon = Icons.Rounded.CallEnd,
                            label = "End",
                            background = BusyRed,
                            iconTint = Color.White,
                            size = 60.dp,
                            onClick = actions::onEndCall,
                        )
                    }
                }
            }
        }
    }

    if (showDialpad) {
        ModalBottomSheet(
            onDismissRequest = { showDialpad = false },
            containerColor = Color(0xFF141821),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            DtmfKeypadSheet(onKeyPress = actions::onSendDtmf)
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
        targetValue = 1.44f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_scale",
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.34f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_alpha",
    )

    Box(
        modifier = Modifier.size(172.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle ambient SnikketBlue glow matching iOS CallOverlayView voiceHero
        Box(
            modifier = Modifier
                .size(164.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(SnikketBlue.copy(alpha = 0.24f), Color.Transparent),
                    ),
                ),
        )
        if (isPulsing) {
            Box(
                modifier = Modifier
                    .size(118.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(SnikketBlue.copy(alpha = pulseAlpha)),
            )
        }
        Box(
            modifier = Modifier
                .size(140.dp)
                .border(1.5.dp, Color.White.copy(alpha = 0.14f), CircleShape),
        )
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
                    modifier = Modifier.size(size * 0.45f),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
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
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .snikketGlassSurface(shape = CircleShape, forceDark = true)
                            .clickable {
                                entered += digit
                                onKeyPress(digit)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = digit,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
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
                avatarSeed = "maya@chat.example.org",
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
