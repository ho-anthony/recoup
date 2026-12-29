package com.recoup.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs

/**
 * Concentric dual circular arc gauge drawn with Compose Canvas:
 * - Outer ring: Face Value Recouped (emerald / gold gradient) vs Effective Annual Fee
 * - Inner ring: True Value Recouped (sapphire / champagne gradient) vs Effective Annual Fee
 *
 * Includes a bold center readout and optional dual-valuation legend underneath.
 */
@Composable
fun DualRecoupmentRing(
    faceRecouped: Double,
    trueRecouped: Double,
    effectiveAnnualFee: Double,
    modifier: Modifier = Modifier,
    size: Dp = 204.dp,
    centerLabel: String? = null,
    showLegend: Boolean = true,
) {
    val colors = RecoupTheme.colors

    val faceRatio = when {
        effectiveAnnualFee > 0.0 -> (faceRecouped / effectiveAnnualFee).toFloat().coerceAtLeast(0f)
        faceRecouped > 0.0 -> 1f
        else -> 0f
    }
    val trueRatio = when {
        effectiveAnnualFee > 0.0 -> (trueRecouped / effectiveAnnualFee).toFloat().coerceAtLeast(0f)
        trueRecouped > 0.0 -> 1f
        else -> 0f
    }

    val animatedFaceSweep by animateFloatAsState(
        targetValue = (faceRatio.coerceIn(0f, 1f)) * 360f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "faceRingSweep",
    )
    val animatedTrueSweep by animateFloatAsState(
        targetValue = (trueRatio.coerceIn(0f, 1f)) * 360f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "trueRingSweep",
    )

    val netFace = effectiveAnnualFee - faceRecouped
    val isFeeCovered = netFace <= 0.0

    val outerTrackColor = if (colors.isDark) Color(0xFF1D2638) else Color(0xFFE2E8F0)
    val innerTrackColor = if (colors.isDark) Color(0xFF172031) else Color(0xFFE9EFF6)
    val outerStart = colors.gold
    val outerEnd = colors.emerald
    val innerStart = colors.sapphire
    val innerEnd = colors.goldSoft

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val outerStrokePx = 13.dp.toPx()
                val ringGapPx = 7.dp.toPx()
                val innerStrokePx = 9.dp.toPx()

                val outerInset = outerStrokePx / 2f + 2.dp.toPx()
                val outerDiameter = this.size.minDimension - (outerInset * 2f)
                val outerTopLeft = Offset(outerInset, outerInset)
                val outerArcSize = Size(outerDiameter, outerDiameter)

                val innerInset = outerInset + (outerStrokePx / 2f) + ringGapPx + (innerStrokePx / 2f)
                val innerDiameter = (this.size.minDimension - (innerInset * 2f)).coerceAtLeast(1f)
                val innerTopLeft = Offset(innerInset, innerInset)
                val innerArcSize = Size(innerDiameter, innerDiameter)

                // Outer track (Face Value)
                drawArc(
                    color = outerTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerArcSize,
                    style = Stroke(width = outerStrokePx, cap = StrokeCap.Round),
                )

                // Inner track (True Value)
                drawArc(
                    color = innerTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerArcSize,
                    style = Stroke(width = innerStrokePx, cap = StrokeCap.Round),
                )

                // Outer active progress arc (Face Value)
                if (animatedFaceSweep > 0.5f) {
                    // Soft glow halo
                    drawArc(
                        color = outerEnd.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
                        startAngle = -90f,
                        sweepAngle = animatedFaceSweep,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = outerStrokePx + 6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to outerEnd,
                            0.45f to outerStart,
                            0.75f to outerEnd,
                            1.0f to outerEnd,
                        ),
                        startAngle = -90f,
                        sweepAngle = animatedFaceSweep,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerArcSize,
                        style = Stroke(width = outerStrokePx, cap = StrokeCap.Round),
                    )
                }

                // Inner active progress arc (True Value)
                if (animatedTrueSweep > 0.5f) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to innerEnd,
                            0.35f to innerStart,
                            0.75f to innerStart,
                            1.0f to innerEnd,
                        ),
                        startAngle = -90f,
                        sweepAngle = animatedTrueSweep,
                        useCenter = false,
                        topLeft = innerTopLeft,
                        size = innerArcSize,
                        style = Stroke(width = innerStrokePx, cap = StrokeCap.Round),
                    )
                }
            }

            // Bold center readout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 28.dp),
            ) {
                if (!centerLabel.isNullOrBlank()) {
                    Text(
                        text = centerLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
                Text(
                    text = formatPercent(faceRatio),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isFeeCovered) colors.emerald else colors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Text(
                    text = "${formatCurrency(faceRecouped)} / ${formatCurrency(effectiveAnnualFee)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))

                val netLabel = when {
                    isFeeCovered && abs(netFace) < 0.5 -> "Fee covered"
                    isFeeCovered -> "${formatSignedCurrency(abs(netFace))} ahead"
                    else -> "${formatCurrency(netFace)} left"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (isFeeCovered) colors.emeraldContainer else colors.amberContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = netLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isFeeCovered) colors.emerald else colors.amber,
                        maxLines = 1,
                    )
                }
            }
        }

        if (showLegend) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChartLegendItem(
                    color = colors.emerald,
                    label = "Face Value",
                    value = formatCurrency(faceRecouped),
                )
                ChartLegendItem(
                    color = colors.sapphire,
                    label = "True Value",
                    value = formatCurrency(trueRecouped),
                )
            }
        }
    }
}

/**
 * Sleek horizontal dual-track progress bar comparing Face Value vs True Value against the
 * effective annual fee, with integrated legends and percentages.
 */
@Composable
fun DualProgressBar(
    faceRecouped: Double,
    trueRecouped: Double,
    effectiveAnnualFee: Double,
    modifier: Modifier = Modifier,
    faceLabel: String = "Face Value",
    trueLabel: String = "True Value",
    showAmounts: Boolean = true,
) {
    val colors = RecoupTheme.colors

    val faceRatio = when {
        effectiveAnnualFee > 0.0 -> (faceRecouped / effectiveAnnualFee).toFloat().coerceAtLeast(0f)
        faceRecouped > 0.0 -> 1f
        else -> 0f
    }
    val trueRatio = when {
        effectiveAnnualFee > 0.0 -> (trueRecouped / effectiveAnnualFee).toFloat().coerceAtLeast(0f)
        trueRecouped > 0.0 -> 1f
        else -> 0f
    }

    val animatedFace by animateFloatAsState(
        targetValue = faceRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "dualBarFace",
    )
    val animatedTrue by animateFloatAsState(
        targetValue = trueRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 780, easing = FastOutSlowInEasing),
        label = "dualBarTrue",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Track 1: Face Value
        ProgressTrackRow(
            dotColor = colors.emerald,
            label = faceLabel,
            amountText = if (showAmounts) {
                "${formatCurrency(faceRecouped)} / ${formatCurrency(effectiveAnnualFee)}"
            } else {
                null
            },
            percentText = formatPercent(faceRatio),
            percentColor = if (faceRatio >= 1f) colors.emerald else colors.textPrimary,
            progress = animatedFace,
            hasNonZeroValue = faceRecouped > 0.0,
            barBrush = Brush.horizontalGradient(listOf(colors.gold, colors.emerald)),
            trackColor = colors.subtleSurface,
            barHeight = 8.dp,
        )

        // Track 2: True Value
        ProgressTrackRow(
            dotColor = colors.sapphire,
            label = trueLabel,
            amountText = if (showAmounts) {
                "${formatCurrency(trueRecouped)} / ${formatCurrency(effectiveAnnualFee)}"
            } else {
                null
            },
            percentText = formatPercent(trueRatio),
            percentColor = if (trueRatio >= 1f) colors.emerald else colors.textSecondary,
            progress = animatedTrue,
            hasNonZeroValue = trueRecouped > 0.0,
            barBrush = Brush.horizontalGradient(listOf(colors.sapphire, colors.goldSoft)),
            trackColor = colors.subtleSurface,
            barHeight = 7.dp,
        )
    }
}

/**
 * Clean Copilot Money-style KPI tile displaying a label, formatted dollar or percentage figure,
 * concise subtitle, and optional color accent & icon.
 */
@Composable
fun MetricTile(
    title: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val tileContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (accentColor != null) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor ?: colors.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                ),
                color = accentColor ?: colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.cardBorder),
            content = tileContent,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = colors.surface,
            border = BorderStroke(1.dp, colors.cardBorder),
            content = tileContent,
        )
    }
}

@Composable
private fun ChartLegendItem(
    color: Color,
    label: String,
    value: String,
) {
    val colors = RecoupTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
        )
    }
}

@Composable
private fun ProgressTrackRow(
    dotColor: Color,
    label: String,
    amountText: String?,
    percentText: String,
    percentColor: Color,
    progress: Float,
    hasNonZeroValue: Boolean,
    barBrush: Brush,
    trackColor: Color,
    barHeight: Dp,
) {
    val colors = RecoupTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (amountText != null) {
                    Text(
                        text = amountText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
                Text(
                    text = percentText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = percentColor,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(50))
                .background(trackColor),
        ) {
            val clampedFraction = progress.coerceAtLeast(if (hasNonZeroValue) 0.025f else 0f)
            if (clampedFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedFraction)
                        .height(barHeight)
                        .clip(RoundedCornerShape(50))
                        .background(barBrush),
                )
            }
        }
    }
}
