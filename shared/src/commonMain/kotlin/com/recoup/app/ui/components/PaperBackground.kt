package com.recoup.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean dotted notebook paper background used across Recoup screens.
 * Renders warm off-white paper with delicate dot grid in light mode,
 * or soft Night Desk charcoal paper in dark mode.
 */
@Composable
fun DotGridPaperBackground(
    modifier: Modifier = Modifier,
    dotSpacing: Dp = 20.dp,
    dotRadius: Dp = 1.15.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = RecoupTheme.colors
    val dotColor = colors.dotGrid
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .drawWithCache {
                val spacingPx = dotSpacing.toPx()
                val diameterPx = dotRadius.toPx() * 2f
                val startOffset = spacingPx * 0.5f
                val points = ArrayList<Offset>()
                var y = startOffset
                while (y < size.height) {
                    var x = startOffset
                    while (x < size.width) {
                        points.add(Offset(x, y))
                        x += spacingPx
                    }
                    y += spacingPx
                }
                onDrawBehind {
                    drawPoints(
                        points = points,
                        pointMode = PointMode.Points,
                        color = dotColor,
                        strokeWidth = diameterPx,
                        cap = StrokeCap.Round,
                    )
                }
            },
    ) {
        content()
    }
}

/**
 * Subtle translucent pastel washi tape strip for polaroid card corners.
 */
@Composable
fun WashiTapeStrip(
    color: Color,
    rotationDegrees: Float = -24f,
    width: Dp = 56.dp,
    height: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .width(width)
            .height(height)
            .rotate(rotationDegrees),
    ) {
        val w = size.width
        val h = size.height
        val tooth = 2.dp.toPx()
        val path = Path().apply {
            moveTo(tooth, 0f)
            lineTo(w - tooth, 0f)
            lineTo(w, h * 0.25f)
            lineTo(w - tooth, h * 0.5f)
            lineTo(w, h * 0.75f)
            lineTo(w - tooth, h)
            lineTo(tooth, h)
            lineTo(0f, h * 0.75f)
            lineTo(tooth, h * 0.5f)
            lineTo(0f, h * 0.25f)
            close()
        }
        drawPath(path = path, color = color.copy(alpha = 0.72f))
        // Subtle matte paper sheen line
        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(tooth * 2, h * 0.28f),
            end = Offset(w - tooth * 2, h * 0.28f),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

/**
 * Understated slanted teal-emerald "REDEEMED" rubber stamp with a spring thump
 * animation when a coupon transitions into the redeemed state.
 */
@Composable
fun RedeemedStamp(
    text: String = "REDEEMED",
    color: Color = RecoupTheme.colors.emerald,
    rotationDegrees: Float = -7f,
    animateIn: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scale = remember(animateIn) { Animatable(if (animateIn) 1.65f else 1f) }
    val alpha = remember(animateIn) { Animatable(if (animateIn) 0.2f else 0.90f) }

    LaunchedEffect(animateIn) {
        if (animateIn) {
            alpha.animateTo(0.92f, animationSpec = tween(160, easing = FastOutSlowInEasing))
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .rotate(rotationDegrees)
            .scale(scale.value)
            .alpha(alpha.value)
            .background(color.copy(alpha = 0.06f), shape)
            .border(width = 1.5.dp, color = color.copy(alpha = 0.78f), shape = shape)
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .border(width = 0.75.dp, color = color.copy(alpha = 0.45f), shape = RoundedCornerShape(4.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.0.sp,
                    fontSize = 9.5.sp,
                ),
                color = color.copy(alpha = 0.92f),
                maxLines = 1,
            )
        }
    }
}

/**
 * Cute die-cut gold star sticker with soft white paper border (used beside the
 * Recoup wordmark and when a card breaks even on its annual fee).
 */
@Composable
fun GoldStarSticker(
    size: Dp = 26.dp,
    rotationDegrees: Float = 10f,
    modifier: Modifier = Modifier,
) {
    val goldMain = Color(0xFFE6BE53)
    val goldShadow = Color(0xFFCFA02E)
    val colors = RecoupTheme.colors
    val outlineColor = if (colors.isDark) Color(0xFF333842) else Color.White

    Canvas(
        modifier = modifier
            .size(size)
            .rotate(rotationDegrees),
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.44f
        val innerR = outerR * 0.48f
        val starPath = Path()

        for (i in 0 until 10) {
            val angleRad = (-90.0 + i * 36.0) * PI / 180.0
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (r * cos(angleRad)).toFloat()
            val y = cy + (r * sin(angleRad)).toFloat()
            if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
        }
        starPath.close()

        // Subtle sticker shadow
        drawPath(
            path = starPath,
            color = Color.Black.copy(alpha = if (colors.isDark) 0.30f else 0.12f),
            style = Stroke(width = 6.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        // White die-cut border
        drawPath(
            path = starPath,
            color = outlineColor,
            style = Stroke(width = 4.5.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round),
        )
        // Gold fill
        drawPath(path = starPath, color = goldMain)
        // Subtle lower bevel highlight
        drawPath(
            path = starPath,
            color = goldShadow.copy(alpha = 0.55f),
            style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round),
        )
    }
}

/**
 * Lightweight celebratory confetti burst rendered with Compose Canvas when a card
 * breaks even on its annual fee.
 */
@Composable
fun ConfettiBurst(
    trigger: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    val pieces = remember {
        listOf(
            ConfettiSpec(0.12f, -0.85f, 0.35f, Color(0xFFE6BE53), 18f),
            ConfettiSpec(0.24f, -1.05f, 0.15f, Color(0xFF2E856E), -22f),
            ConfettiSpec(0.36f, -0.92f, -0.25f, Color(0xFFD45E52), 30f),
            ConfettiSpec(0.48f, -1.15f, 0.08f, Color(0xFF8DA6C7), -15f),
            ConfettiSpec(0.60f, -0.96f, 0.28f, Color(0xFFE6BE53), 42f),
            ConfettiSpec(0.72f, -1.08f, -0.18f, Color(0xFF2E856E), -36f),
            ConfettiSpec(0.84f, -0.88f, -0.32f, Color(0xFFF3A79B), 24f),
            ConfettiSpec(0.30f, -0.78f, 0.42f, Color(0xFF9FBCE0), -28f),
            ConfettiSpec(0.68f, -0.80f, -0.40f, Color(0xFFF2D06B), 16f),
            ConfettiSpec(0.52f, -1.02f, 0.22f, Color(0xFF5BB89A), -20f),
        )
    }

    LaunchedEffect(trigger) {
        if (trigger) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = LinearEasing),
            )
        }
    }

    if (progress.value <= 0f || progress.value >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value
        val fade = (1f - t).coerceIn(0f, 1f)
        pieces.forEach { piece ->
            val startX = size.width * piece.startXFraction
            val startY = size.height * 0.48f
            val x = startX + piece.driftX * size.width * t * 0.4f
            val y = startY + (piece.velocityY * size.height * t * 0.55f) + (0.65f * size.height * t * t)
            rotate(degrees = piece.rotation * t * 6f, pivot = Offset(x, y)) {
                drawRect(
                    color = piece.color.copy(alpha = fade * 0.92f),
                    topLeft = Offset(x - 4.dp.toPx(), y - 2.5.dp.toPx()),
                    size = Size(8.dp.toPx(), 5.dp.toPx()),
                )
            }
        }
    }
}

private data class ConfettiSpec(
    val startXFraction: Float,
    val velocityY: Float,
    val driftX: Float,
    val color: Color,
    val rotation: Float,
)
