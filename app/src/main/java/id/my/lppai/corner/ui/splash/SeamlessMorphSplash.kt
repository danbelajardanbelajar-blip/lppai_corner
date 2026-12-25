package id.my.lppai.corner.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import id.my.lppai.corner.theme.isAppInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import id.my.lppai.corner.R
import id.my.lppai.corner.theme.EmeraldPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Splash screen berurutan:
 * 1) Glass Badge & Shimmer Sweep di tengah layar ("LPPAI Corner" • "Unisda Lamongan").
 * 2) Setelah kilauan selesai, lanjut Seamless Header Morph ke posisi logo header HomeScreen.
 */
@Composable
fun SeamlessMorphSplashOverlay(
    targetLogoBounds: Rect?,
    onFinished: () -> Unit,
) {
    val density = LocalDensity.current
    val isDark = isAppInDarkTheme()

    val logoPop = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val glassAlpha = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(-0.6f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(18f) }
    val morphProgress = remember { Animatable(0f) }
    val backdropAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Tahap 1: Glass Badge & Logo muncul
        launch { logoAlpha.animateTo(1f, animationSpec = tween(260)) }
        launch { glassAlpha.animateTo(1f, animationSpec = tween(280)) }
        launch {
            logoPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(120)
            launch { titleAlpha.animateTo(1f, animationSpec = tween(260)) }
            launch { titleOffsetY.animateTo(0f, animationSpec = tween(280, easing = FastOutSlowInEasing)) }
        }

        // Kilauan diagonal (Shimmer Sweep) melintasi Glass Badge satu kali
        delay(260)
        shimmerProgress.animateTo(
            targetValue = 1.6f,
            animationSpec = tween(durationMillis = 620, easing = LinearEasing)
        )

        // Tahap 2 (berurutan setelah shimmer selesai): Glass & judul memudar, lalu Seamless Header Morph
        launch { glassAlpha.animateTo(0f, animationSpec = tween(220)) }
        launch { titleAlpha.animateTo(0f, animationSpec = tween(200)) }
        launch { titleOffsetY.animateTo(-14f, animationSpec = tween(220, easing = FastOutSlowInEasing)) }
        launch {
            delay(80)
            backdropAlpha.animateTo(0f, animationSpec = tween(380, easing = FastOutSlowInEasing))
        }

        morphProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )

        onFinished()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val startSizeDp = 104.dp
        val endSizeDp = 42.dp
        val badgeSizeDp = 136.dp
        val startSizePx = with(density) { startSizeDp.toPx() }
        val badgeSizePx = with(density) { badgeSizeDp.toPx() }

        val rootWidthPx = with(density) { maxWidth.toPx() }
        val rootHeightPx = with(density) { maxHeight.toPx() }

        val startLeftPx = (rootWidthPx - startSizePx) / 2f
        val startTopPx = (rootHeightPx - startSizePx) / 2f - with(density) { 24.dp.toPx() }

        val badgeLeftPx = (rootWidthPx - badgeSizePx) / 2f
        val badgeTopPx = (rootHeightPx - badgeSizePx) / 2f - with(density) { 24.dp.toPx() }

        val t = morphProgress.value
        val currentSizeDp = lerp(startSizeDp, endSizeDp, t)
        val currentCornerDp = lerp(22.dp, 12.dp, t)

        val targetLeftPx = targetLogoBounds?.left ?: startLeftPx
        val targetTopPx = targetLogoBounds?.top ?: startTopPx

        val currentLeftPx = startLeftPx + (targetLeftPx - startLeftPx) * t
        val currentTopPx = startTopPx + (targetTopPx - startTopPx) * t

        val fallbackLogoAlpha = if (targetLogoBounds == null) backdropAlpha.value else 1f

        // Latar belakang splash
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(backdropAlpha.value)
                .background(MaterialTheme.colorScheme.background)
        )

        // Wadah Glassmorphic Badge di belakang logo (hanya tampil pada Tahap 1)
        val badgeShape = RoundedCornerShape(30.dp)
        val badgeFill = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.88f)
        val badgeBorder = if (isDark) Color.White.copy(alpha = 0.18f) else EmeraldPrimary.copy(alpha = 0.20f)
        Box(
            modifier = Modifier
                .offset { IntOffset(badgeLeftPx.roundToInt(), badgeTopPx.roundToInt()) }
                .size(badgeSizeDp)
                .graphicsLayer {
                    scaleX = logoPop.value
                    scaleY = logoPop.value
                    alpha = glassAlpha.value
                }
                .shadow(elevation = 14.dp, shape = badgeShape, ambientColor = EmeraldPrimary, spotColor = EmeraldPrimary)
                .clip(badgeShape)
                .background(badgeFill)
                .border(1.dp, badgeBorder, badgeShape)
        )

        // Teks judul di bawah Glass Badge
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = 74.dp)
                .graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value
                }
        ) {
            Text(
                text = "LPPAI Corner",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Unisda Lamongan",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = EmeraldPrimary
            )
        }

        // Logo LPPAI yang mendapat efek shimmer lalu morph ke header HomeScreen
        val sProg = shimmerProgress.value
        val shimmerBrush = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.65f),
                Color.Transparent
            ),
            start = Offset(sProg * startSizePx - startSizePx * 0.4f, 0f),
            end = Offset(sProg * startSizePx + startSizePx * 0.4f, startSizePx)
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(currentLeftPx.roundToInt(), currentTopPx.roundToInt()) }
                .size(currentSizeDp)
                .graphicsLayer {
                    scaleX = logoPop.value
                    scaleY = logoPop.value
                    alpha = logoAlpha.value * fallbackLogoAlpha
                }
                .clip(RoundedCornerShape(currentCornerDp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_unisda),
                contentDescription = "Logo LPPAI Corner",
                modifier = Modifier.fillMaxSize()
            )
            if (glassAlpha.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(glassAlpha.value)
                        .background(shimmerBrush)
                )
            }
        }
    }
}
