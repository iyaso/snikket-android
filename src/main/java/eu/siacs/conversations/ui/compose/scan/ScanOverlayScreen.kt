package eu.siacs.conversations.ui.compose.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import eu.siacs.conversations.ui.compose.theme.SnikketTheme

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

    Box(modifier = modifier.fillMaxSize()) {
        // Top bar with Close, Title pill, and Flash toggle
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0x66000000),
            ) {
                IconButton(onClick = actions::onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close scanner",
                        tint = Color.White,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0x66000000),
            ) {
                Text(
                    text = "Scan QR Code",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            Surface(
                shape = CircleShape,
                color = if (torchOn) Color(0xE6FFFFFF) else Color(0x66000000),
            ) {
                IconButton(
                    onClick = {
                        torchOn = !torchOn
                        actions.onToggleTorch(torchOn)
                    },
                ) {
                    Icon(
                        imageVector = if (torchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (torchOn) "Turn off flashlight" else "Turn on flashlight",
                        tint = if (torchOn) Color(0xFF0E1621) else Color.White,
                    )
                }
            }
        }

        // Bottom hint pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0x7A000000),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 36.dp),
        ) {
            Text(
                text = "Point at an invite or contact QR code",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.94f),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}
