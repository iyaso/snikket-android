package eu.siacs.conversations.ui.compose.invite

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.siacs.conversations.data.AppPreferencesStore
import eu.siacs.conversations.data.ThemeMode
import eu.siacs.conversations.services.BarcodeProvider
import eu.siacs.conversations.ui.compose.theme.SnikketBlue
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassTopBar
import eu.siacs.conversations.ui.compose.theme.SnikketGroupedCard
import eu.siacs.conversations.ui.compose.theme.SnikketPrimaryGlassButton
import eu.siacs.conversations.ui.compose.theme.SnikketSecondaryGlassButton
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class InviteFriendUiState(
    val isLoading: Boolean = true,
    val title: String = "Invite a Friend",
    val subtitle: String = "",
    val domain: String = "",
    val shareableLink: String = "",
    val qrPayload: String = "",
    val isFallbackContactQr: Boolean = false,
    val errorMessage: String? = null,
)

interface InviteFriendActions {
    fun onBack()
    fun onShare()
    fun onRetry()
    fun onScanQrCode()
}

object InviteFriendHost {
    @JvmStatic
    fun attach(
        composeView: ComposeView,
        stateFlow: StateFlow<InviteFriendUiState>,
        actions: InviteFriendActions,
    ) {
        AppPreferencesStore.init(composeView.context)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            val prefs by AppPreferencesStore.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SnikketTheme(darkTheme = isDark) {
                val state by stateFlow.collectAsStateWithLifecycle()
                InviteFriendScreen(state = state, actions = actions)
            }
        }
    }
}

@Composable
fun InviteFriendScreen(
    state: InviteFriendUiState,
    actions: InviteFriendActions,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val effectiveQrPayload = state.qrPayload.ifBlank { state.shareableLink }
    val qrBitmap: Bitmap? = remember(effectiveQrPayload) {
        if (effectiveQrPayload.isBlank()) {
            null
        } else {
            runCatching {
                BarcodeProvider.create2dBarcodeBitmap(
                    effectiveQrPayload,
                    720,
                    AndroidColor.BLACK,
                    AndroidColor.WHITE,
                )
            }.getOrNull()
        }
    }

    val backdrop = rememberSnikketGlassBackdropState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(backdrop)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.isLoading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator(strokeWidth = 3.dp)
                        Text(
                            text = "Creating your personal invite…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                state.errorMessage != null -> {
                    Column(
                        modifier = Modifier.widthIn(max = 320.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .padding(18.dp)
                                    .size(32.dp),
                            )
                        }
                        Text(
                            text = "Couldn't create invite",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        SnikketSecondaryGlassButton(onClick = actions::onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Try Again", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(top = statusTop + 76.dp, bottom = navBottom + 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Clean flat grouped QR card (mirrors iOS InviteFriendSheetView)
                        SnikketGroupedCard(
                            shape = RoundedCornerShape(26.dp),
                            contentPadding = PaddingValues(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(Color.White)
                                        .border(
                                            width = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(22.dp),
                                        )
                                        .padding(18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (qrBitmap != null) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "Invite QR Code",
                                            modifier = Modifier
                                                .size(224.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(224.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(Color(0xFFF2F2F7)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonAdd,
                                                contentDescription = null,
                                                tint = SnikketBlue,
                                                modifier = Modifier.size(56.dp),
                                            )
                                        }
                                    }
                                }

                                if (state.domain.isNotBlank()) {
                                    Spacer(Modifier.height(14.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                            .padding(horizontal = 14.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = state.domain,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }

                                Spacer(Modifier.height(14.dp))

                                Text(
                                    text = if (state.isFallbackContactQr) {
                                        "Scan to chat with you"
                                    } else {
                                        "Invite friends to join you"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    text = state.subtitle.ifBlank {
                                        "Friends can scan this QR code or tap your link to create an account and connect with you."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Link preview card
                        if (state.shareableLink.isNotBlank()) {
                            SnikketGroupedCard(
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 380.dp),
                            ) {
                                Text(
                                    text = state.shareableLink,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                        }

                        // Primary + Secondary Liquid Glass Action Buttons (matches iOS)
                        SnikketPrimaryGlassButton(
                            onClick = actions::onShare,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Share Invite",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        SnikketSecondaryGlassButton(
                            onClick = {
                                if (state.shareableLink.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(state.shareableLink))
                                    copied = true
                                }
                            },
                            enabled = state.shareableLink.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (copied) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (copied) "Copied!" else "Copy Invite Link",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        SnikketSecondaryGlassButton(
                            onClick = actions::onScanQrCode,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 380.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Scan QR Code",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        SnikketGlassTopBar(
            backdropState = backdrop,
            fadeColor = MaterialTheme.colorScheme.background,
            navigationIcon = {
                SnikketGlassIconButton(
                    onClick = actions::onBack,
                    backdropState = backdrop,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            title = {
                Text(
                    text = state.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            actions = {
                SnikketGlassIconButton(
                    onClick = actions::onScanQrCode,
                    backdropState = backdrop,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "Scan QR Code",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun InviteFriendPreview() {
    SnikketTheme {
        InviteFriendScreen(
            state = InviteFriendUiState(
                isLoading = false,
                domain = "chat.example.org",
                shareableLink = "https://chat.example.org/invite/abc123xyz",
                qrPayload = "xmpp:alex@chat.example.org?roster;preauth=abc123xyz;ibr=y",
                subtitle = "Your friend can scan this code or tap your link to create an account on chat.example.org and start chatting.",
            ),
            actions = object : InviteFriendActions {
                override fun onBack() {}
                override fun onShare() {}
                override fun onRetry() {}
                override fun onScanQrCode() {}
            },
        )
    }
}
