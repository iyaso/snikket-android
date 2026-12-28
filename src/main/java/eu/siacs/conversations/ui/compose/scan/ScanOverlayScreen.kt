package eu.siacs.conversations.ui.compose.scan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.siacs.conversations.ui.compose.theme.AwayAmber
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassPill
import eu.siacs.conversations.ui.compose.theme.SnikketTheme
import eu.siacs.conversations.ui.compose.theme.SystemBarsAppearanceEffect
import eu.siacs.conversations.ui.compose.theme.snikketGlassSurface

interface ScanOverlayActions {
    fun onClose()
    fun onToggleTorch(enabled: Boolean)
}

object ScanOverlayHost {
    @JvmStatic
    fun attach(
        composeView: ComposeView,
        actions: ScanOverlayActions,
    ) {
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        composeView.setContent {
            SnikketTheme(darkTheme = true) {
                ScanOverlayChrome(actions = actions)
            }
        }
    }
}

@Composable
fun ScanOverlayChrome(
    actions: ScanOverlayActions,
    modifier: Modifier = Modifier,
) {
    var torchOn by remember { mutableStateOf(false) }

    SystemBarsAppearanceEffect(
        lightStatusBars = false,
        lightNavigationBars = false,
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Top bar with Close glass circle and Title glass pill
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SnikketGlassIconButton(
                onClick = actions::onClose,
                forceDark = true,
                size = 44.dp,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close scanner",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp),
                )
            }

            SnikketGlassPill(
                forceDark = true,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = "Scan QR Code",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }

            Spacer(modifier = Modifier.size(44.dp))
        }

        // Bottom Liquid Glass hint + Flash toggle capsule (mirrors iOS QRScannerSheetView)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SnikketGlassPill(
                forceDark = true,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "Point at an invite or contact QR",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                )
            }

            Row(
                modifier = Modifier
                    .snikketGlassSurface(
                        shape = CircleShape,
                        tint = if (torchOn) AwayAmber else null,
                        forceDark = true,
                    )
                    .clickable {
                        torchOn = !torchOn
                        actions.onToggleTorch(torchOn)
                    }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = if (torchOn) "Turn off flashlight" else "Turn on flashlight",
                    tint = if (torchOn) AwayAmber else Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (torchOn) "Flash On" else "Flash",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
            }
        }
    }
}
