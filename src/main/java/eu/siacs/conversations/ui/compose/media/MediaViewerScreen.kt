package eu.siacs.conversations.ui.compose.media

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import eu.siacs.conversations.data.SnikketRepository
import eu.siacs.conversations.ui.compose.theme.SnikketGlassIconButton
import eu.siacs.conversations.ui.compose.theme.SnikketGlassTopBar
import eu.siacs.conversations.ui.compose.theme.SystemBarsAppearanceEffect
import eu.siacs.conversations.ui.compose.theme.rememberSnikketGlassBackdropState
import eu.siacs.conversations.ui.compose.theme.snikketGlassBackdropSource
import java.io.File

@Composable
fun MediaViewerScreen(
    conversationUuid: String,
    initialMessageUuid: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allMedia by SnikketRepository.observeSharedMedia(conversationUuid)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val visualItems = remember(allMedia) { allMedia.filter { !it.isAudio } }

    val initialPage = remember(visualItems, initialMessageUuid) {
        visualItems.indexOfFirst { it.messageUuid == initialMessageUuid }.coerceAtLeast(0)
    }

    val backdrop = rememberSnikketGlassBackdropState()

    // White system bar icons over full-black media viewer even in Light Mode
    SystemBarsAppearanceEffect(
        lightStatusBars = false,
        lightNavigationBars = false,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .snikketGlassBackdropSource(backdrop),
        ) {
            if (visualItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Media unavailable", color = Color.White.copy(alpha = 0.7f))
                }
            } else {
                val pagerState = rememberPagerState(
                    initialPage = initialPage,
                    pageCount = { visualItems.size },
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) { page ->
                    val item = visualItems[page]
                    var scale by remember(page) { mutableFloatStateOf(1f) }
                    var offset by remember(page) { mutableStateOf(Offset.Zero) }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(page) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = newScale
                                    offset = if (newScale > 1f) offset + pan else Offset.Zero
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = File(item.filePath),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                ),
                        )
                    }
                }
            }
        }

        SnikketGlassTopBar(
            backdropState = backdrop,
            fadeColor = Color.Black,
            forceDark = true,
            navigationIcon = {
                SnikketGlassIconButton(
                    onClick = onBack,
                    forceDark = true,
                    backdropState = backdrop,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            title = {
                val current = visualItems.getOrNull(initialPage)
                Column {
                    Text(
                        text = current?.senderName ?: "Media",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    if (visualItems.isNotEmpty()) {
                        Text(
                            text = "${visualItems.size} items",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
