package eu.siacs.conversations.ui.compose.theme

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Shared backdrop capture state for real-time GPU flat frosted glass blur on Android 12+ (API 31+),
 * with hardware saturation vibrancy lift on API 33+ and clean translucent fallback on API 26–30.
 */
@Stable
class SnikketGlassBackdropState internal constructor(
    internal val graphicsLayer: GraphicsLayer,
) {
    internal var sourcePositionInRoot by mutableStateOf(Offset.Zero)
    internal var sourceSize by mutableStateOf(IntSize.Zero)
    internal var hasRecorded by mutableStateOf(false)
    internal var isRecording: Boolean = false
}

@Composable
fun rememberSnikketGlassBackdropState(): SnikketGlassBackdropState {
    val graphicsLayer = rememberGraphicsLayer()
    return remember(graphicsLayer) { SnikketGlassBackdropState(graphicsLayer) }
}

val LocalGlassBackdropState = compositionLocalOf<SnikketGlassBackdropState?> { null }

/**
 * Marks a composable subtree as the live backdrop source behind sibling floating frosted glass
 * chrome (floating bottom dock, floating top pills, floating chat composer, call dock).
 */
fun Modifier.snikketGlassBackdropSource(
    state: SnikketGlassBackdropState,
): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return this
    }
    return this
        .onGloballyPositioned { coords ->
            state.sourcePositionInRoot = coords.positionInRoot()
            state.sourceSize = coords.size
        }
        .drawWithContent {
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (w > 0 && h > 0 && !state.graphicsLayer.isReleased) {
                state.isRecording = true
                try {
                    state.graphicsLayer.record(size = IntSize(w, h)) {
                        this@drawWithContent.drawContent()
                    }
                    state.hasRecorded = true
                } finally {
                    state.isRecording = false
                }
                drawLayer(state.graphicsLayer)
            } else {
                drawContent()
            }
        }
}

/**
 * Clean, flat modern frosted glass modifier (best-practice glassmorphism):
 * - **API 33+**: Live GPU Gaussian blur chained with hardware `ColorMatrix` vibrancy (`1.22x` saturation)
 *   + single flat uniform translucent fill + crisp `0.5dp` uniform hairline border.
 * - **API 31–32**: Live GPU Gaussian blur + uniform translucent fill + `0.5dp` hairline border.
 * - **API 26–30**: Flat translucent fallback + `0.5dp` hairline border.
 *
 * Strictly NO 3D bevels, NO fish-eye distortion, NO vertical white gloss gradients, NO heavy shadows.
 */
fun Modifier.snikketGlassSurface(
    shape: Shape = RoundedCornerShape(20.dp),
    backdropState: SnikketGlassBackdropState? = null,
    tint: Color? = null,
    forceDark: Boolean = false,
    blurRadius: Dp = 20.dp,
    shadowElevation: Dp = 3.dp,
    borderWidth: Dp = 0.5.dp,
): Modifier = composed {
    val glassColors = SnikketThemeDefaults.glassColors
    val isDark = SnikketThemeDefaults.isDarkTheme
    val resolvedBackdrop = backdropState ?: LocalGlassBackdropState.current
    val supportsLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && resolvedBackdrop != null

    val blurLayer = if (supportsLiveBlur) rememberGraphicsLayer() else null
    val vibrancyFilter = remember {
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.22f) })
    }
    var targetPosInRoot by remember { mutableStateOf(Offset.Zero) }

    val liveFill = if (forceDark) glassColors.darkOverlayLiveFill else glassColors.liveBlurFill
    val fallbackFill = if (forceDark) glassColors.darkOverlayFallbackFill else glassColors.fallbackFill
    val borderColor = if (forceDark) glassColors.darkOverlayBorder else glassColors.hairlineBorder
    val effectiveShadow = if (isDark || forceDark) 0.dp else shadowElevation

    val shadowModifier = if (effectiveShadow > 0.dp) {
        Modifier.shadow(
            elevation = effectiveShadow,
            shape = shape,
            ambientColor = glassColors.ambientShadow,
            spotColor = glassColors.ambientShadow,
        )
    } else {
        Modifier
    }

    this
        .then(shadowModifier)
        .onGloballyPositioned { coords ->
            if (supportsLiveBlur) {
                targetPosInRoot = coords.positionInRoot()
            }
        }
        .clip(shape)
        .drawWithContent {
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()

            if (supportsLiveBlur &&
                blurLayer != null &&
                !resolvedBackdrop.isRecording &&
                resolvedBackdrop.hasRecorded &&
                resolvedBackdrop.sourceSize.width > 0 &&
                resolvedBackdrop.sourceSize.height > 0 &&
                !resolvedBackdrop.graphicsLayer.isReleased &&
                !blurLayer.isReleased &&
                w > 1 &&
                h > 1
            ) {
                val blurPx = blurRadius.toPx().coerceAtLeast(1f)
                blurLayer.renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val blur = AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                    val vibrancy = AndroidRenderEffect.createColorFilterEffect(vibrancyFilter)
                    AndroidRenderEffect.createChainEffect(vibrancy, blur).asComposeRenderEffect()
                } else {
                    BlurEffect(blurPx, blurPx, TileMode.Mirror)
                }
                blurLayer.clip = true
                blurLayer.record(size = IntSize(w, h)) {
                    translate(
                        left = resolvedBackdrop.sourcePositionInRoot.x - targetPosInRoot.x,
                        top = resolvedBackdrop.sourcePositionInRoot.y - targetPosInRoot.y,
                    ) {
                        drawLayer(resolvedBackdrop.graphicsLayer)
                    }
                }
                drawLayer(blurLayer)
                drawRect(color = liveFill)
            } else {
                drawRect(color = fallbackFill)
            }

            if (tint != null) {
                drawRect(color = tint.copy(alpha = if (forceDark) 0.22f else 0.12f))
            }

            drawContent()
        }
        .then(
            if (borderWidth > 0.dp) {
                Modifier.border(width = borderWidth, color = borderColor, shape = shape)
            } else {
                Modifier
            },
        )
}

/**
 * Clean flat inset-grouped card (`#FFFFFF` Light / `#1C1C1E` Dark) for content sections on solid
 * backgrounds (Settings, Contacts, Profile, Permissions, Invite, Backup).
 * Always sets `LocalContentColor` to `onSurface` so text/icons never lose contrast.
 */
@Composable
fun SnikketGroupedCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = SnikketThemeDefaults.isDarkTheme
    val baseBg = if (isDark) DarkSurfaceContainer else LightSurface
    val cardBg = if (tint != null) {
        tint.copy(alpha = if (isDark) 0.18f else 0.10f)
    } else {
        baseBg
    }
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(cardBg)
            .border(0.5.dp, borderColor, shape)
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

/**
 * Serene, minimalist chat wallpaper gradient (soft sky/lavender/mint in Light Mode; deep obsidian/indigo
 * in Dark Mode) — clean backdrop that lets floating frosted glass chrome shine without visual clutter.
 */
@Composable
fun SnikketChatWallpaper(
    modifier: Modifier = Modifier,
) {
    val chatColors = SnikketThemeDefaults.chatColors
    val isDark = SnikketThemeDefaults.isDarkTheme
    val colors = chatColors.wallpaperColors

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = colors,
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isDark) Color(0x281D5BB8) else Color(0x529FD6FF),
                    Color.Transparent,
                ),
                center = Offset(w * 0.2f, h * 0.2f),
                radius = w * 0.72f,
            ),
            center = Offset(w * 0.2f, h * 0.2f),
            radius = w * 0.72f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isDark) Color(0x245633B5) else Color(0x4AC8B6FF),
                    Color.Transparent,
                ),
                center = Offset(w * 0.85f, h * 0.55f),
                radius = w * 0.74f,
            ),
            center = Offset(w * 0.85f, h * 0.55f),
            radius = w * 0.74f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isDark) Color(0x20108578) else Color(0x4AA3EBE2),
                    Color.Transparent,
                ),
                center = Offset(w * 0.25f, h * 0.85f),
                radius = w * 0.68f,
            ),
            center = Offset(w * 0.25f, h * 0.85f),
            radius = w * 0.68f,
        )
    }
}

/**
 * Subtle atmospheric backdrop for Onboarding.
 */
@Composable
fun SnikketAnimatedAuroraBackdrop(
    modifier: Modifier = Modifier,
) {
    val isDark = SnikketThemeDefaults.isDarkTheme
    val bg = MaterialTheme.colorScheme.background

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    SnikketBlue.copy(alpha = if (isDark) 0.22f else 0.14f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.28f, h * 0.16f),
                radius = w * 0.75f,
            ),
            center = Offset(w * 0.28f, h * 0.16f),
            radius = w * 0.75f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF7C3AED).copy(alpha = if (isDark) 0.16f else 0.10f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.82f, h * 0.36f),
                radius = w * 0.70f,
            ),
            center = Offset(w * 0.82f, h * 0.36f),
            radius = w * 0.70f,
        )
    }
}

/**
 * Flat frosted glass card for floating cards over rich/atmospheric backdrops (Onboarding, Call upgrade).
 * Always provides `LocalContentColor`.
 */
@Composable
fun SnikketGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backdropState: SnikketGlassBackdropState? = LocalGlassBackdropState.current,
    tint: Color? = null,
    forceDark: Boolean = false,
    shadowElevation: Dp = 2.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val fgColor = if (forceDark) Color.White else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .snikketGlassSurface(
                shape = shape,
                backdropState = backdropState,
                tint = tint,
                forceDark = forceDark,
                shadowElevation = shadowElevation,
            )
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            content()
        }
    }
}

/**
 * Flat frosted glass capsule pill for date separators, connection banners, call status, and scanner hints.
 * Always provides `LocalContentColor`.
 */
@Composable
fun SnikketGlassPill(
    modifier: Modifier = Modifier,
    backdropState: SnikketGlassBackdropState? = LocalGlassBackdropState.current,
    tint: Color? = null,
    forceDark: Boolean = false,
    shadowElevation: Dp = 2.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val fgColor = if (forceDark) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .snikketGlassSurface(
                shape = CircleShape,
                backdropState = backdropState,
                tint = tint,
                forceDark = forceDark,
                shadowElevation = shadowElevation,
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides fgColor) {
            content()
        }
    }
}

/**
 * Clean flat primary capsule button with gentle spring press feedback (zero 3D gloss/bevel/heavy shadow).
 */
@Composable
fun SnikketPrimaryGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "primary_btn_scale",
    )

    Row(
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 50.dp)
            .clip(shape)
            .background(if (enabled) tint else tint.copy(alpha = 0.42f))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White.copy(alpha = if (enabled) 1f else 0.75f)) {
            content()
        }
    }
}

/**
 * Clean flat secondary capsule button with spring press feedback.
 */
@Composable
fun SnikketSecondaryGlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
    forceDark: Boolean = false,
    shape: Shape = CircleShape,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "secondary_btn_scale",
    )

    val labelColor = when {
        forceDark -> Color.White.copy(alpha = if (enabled) 0.95f else 0.45f)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.42f)
    }

    Row(
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 48.dp)
            .snikketGlassSurface(
                shape = shape,
                tint = tint,
                forceDark = forceDark,
                shadowElevation = 0.dp,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides labelColor) {
            content()
        }
    }
}

/**
 * Clean flat circular frosted glass icon button with subtle spring press scale.
 */
@Composable
fun SnikketGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 42.dp,
    tint: Color? = null,
    forceDark: Boolean = false,
    backdropState: SnikketGlassBackdropState? = LocalGlassBackdropState.current,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glass_icon_scale",
    )

    val contentColor = if (forceDark) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .scale(scale)
            .size(size)
            .snikketGlassSurface(
                shape = CircleShape,
                backdropState = backdropState,
                tint = tint,
                forceDark = forceDark,
                blurRadius = 18.dp,
                shadowElevation = 2.dp,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor.copy(alpha = if (enabled) 1f else 0.4f)) {
            content()
        }
    }
}

/**
 * Floating flat-glass header with matching canvas edge fade (`fadeColor` defaults to `background`
 * so `#F2F2F7` screens never get a mismatched white top strip).
 */
@Composable
fun SnikketGlassTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    backdropState: SnikketGlassBackdropState? = LocalGlassBackdropState.current,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    centerTitle: Boolean = false,
    forceDark: Boolean = false,
    fadeColor: Color = MaterialTheme.colorScheme.background,
) {
    val resolvedFade = if (forceDark) Color.Black else fadeColor
    val fgColor = if (forceDark) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to resolvedFade.copy(alpha = 0.88f),
                        0.70f to resolvedFade.copy(alpha = 0.55f),
                        1.0f to Color.Transparent,
                    ),
                ),
            )
            .statusBarsPadding()
            .height(60.dp)
            .padding(horizontal = 14.dp),
    ) {
        if (navigationIcon != null) {
            Box(
                modifier = Modifier.align(Alignment.CenterStart),
                contentAlignment = Alignment.CenterStart,
            ) {
                CompositionLocalProvider(LocalContentColor provides fgColor) {
                    navigationIcon()
                }
            }
        }

        Box(
            modifier = Modifier
                .align(if (centerTitle) Alignment.Center else Alignment.CenterStart)
                .padding(
                    start = if (!centerTitle && navigationIcon != null) 54.dp else 4.dp,
                    end = if (!centerTitle) 96.dp else 0.dp,
                ),
            contentAlignment = if (centerTitle) Alignment.Center else Alignment.CenterStart,
        ) {
            CompositionLocalProvider(LocalContentColor provides fgColor) {
                title()
            }
        }

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides fgColor) {
                actions()
            }
        }
    }
}

/**
 * Modern flat frosted-glass popup menu rendered in-window so it receives real live GPU backdrop blur
 * (`RenderEffect` + vibrancy) over the underlying screen, with spring scale-in animation from top-end.
 */
@Composable
fun SnikketGlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    backdropState: SnikketGlassBackdropState? = LocalGlassBackdropState.current,
    topOffset: Dp = 60.dp,
    endPadding: Dp = 12.dp,
    menuWidth: Dp = 228.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = expanded) {
        onDismissRequest()
    }

    val isDark = SnikketThemeDefaults.isDarkTheme
    // Extra subtle veil over the frosted glass so menu labels stay razor-sharp over busy photos/bubbles
    val readabilityVeil = if (isDark) {
        Color(0xFF1C1C1E).copy(alpha = 0.28f)
    } else {
        Color.White.copy(alpha = 0.28f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismissRequest,
                    ),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = scaleIn(
                initialScale = 0.86f,
                transformOrigin = TransformOrigin(0.92f, 0f),
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 520f),
            ) + fadeIn(animationSpec = tween(140)),
            exit = scaleOut(
                targetScale = 0.90f,
                transformOrigin = TransformOrigin(0.92f, 0f),
                animationSpec = tween(110),
            ) + fadeOut(animationSpec = tween(110)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = topOffset, end = endPadding),
        ) {
            Column(
                modifier = Modifier
                    .width(menuWidth)
                    .snikketGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        backdropState = backdropState,
                        blurRadius = 28.dp,
                        shadowElevation = 4.dp,
                    )
                    .background(readabilityVeil)
                    .padding(vertical = 6.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    content()
                }
            }
        }
    }
}

@Composable
fun SnikketGlassMenuItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
) {
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun SnikketGlassMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    )
}
