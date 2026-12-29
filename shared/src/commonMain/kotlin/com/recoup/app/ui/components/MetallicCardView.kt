package com.recoup.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardScorecard
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs

/**
 * Full-size polaroid-framed illustrated look-alike credit card for the Cards stack
 * and Card Detail header. Avoids real issuer logos, using clean geometric facets,
 * a subtle brushed sheen, EMV chip, translucent pastel washi tape, and a gold star
 * sticker when the card breaks even on its annual fee.
 */
@Composable
fun MetallicCardView(
    scorecard: CardScorecard,
    cardholderName: String? = null,
    showTrueValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    showWashiTape: Boolean = true,
    tiltDegrees: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val card = scorecard.userCard
    val recouped = if (showTrueValue) scorecard.trueValueRecouped else scorecard.faceValueRecouped
    val netFee = if (showTrueValue) scorecard.netEffectiveFeeTrue else scorecard.netEffectiveFeeFace
    val rawRatio = if (showTrueValue) scorecard.trueRecoupmentRatio else scorecard.faceRecoupmentRatio
    val isCovered = netFee <= 0.0

    val animatedProgress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "polaroidCardProgress",
    )

    val polaroidBg = if (colors.isDark) Color(0xFF282D36) else Color(0xFFFFFFFF)
    val polaroidBorder = if (colors.isDark) Color(0xFF3E4654) else Color(0xFFE6E1D7)
    val tapeColor = washiColorForCard(card.cardFinish, colors.washiMint, colors.washiLavender, colors.washiPeach, colors.washiButter)
    val tapeTilt = if (tiltDegrees >= 0f) -22f else 22f
    val tapeAlign = if (tiltDegrees >= 0f) Alignment.TopStart else Alignment.TopEnd
    val tapeOffsetX = if (tiltDegrees >= 0f) 10.dp else (-10).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (showWashiTape) 8.dp else 0.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .rotate(tiltDegrees)
                .shadow(
                    elevation = if (colors.isDark) 6.dp else 4.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = Color.Black.copy(alpha = 0.08f),
                    spotColor = Color.Black.copy(alpha = 0.10f),
                )
                .then(
                    if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
                ),
            shape = RoundedCornerShape(14.dp),
            color = polaroidBg,
            border = BorderStroke(1.dp, polaroidBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Illustrated look-alike card art (no real bank logos)
                IllustratedCardArt(
                    accentColorHex = card.accentColorHex,
                    secondaryColorHex = card.secondaryColorHex,
                    finish = card.cardFinish,
                    cornerTag = cardTierTag(card.customName, card.cardFinish),
                    feeLabel = "${formatCurrency(scorecard.effectiveAnnualFee)}/yr",
                    cardholderName = cardholderName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp),
                )

                // Polaroid chin: clean card name + understated recoupment bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = card.customName,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.2).sp,
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (showTrueValue) {
                                    "${formatCurrency(recouped)} / ${formatCurrency(scorecard.effectiveAnnualFee)} true value"
                                } else {
                                    "${formatCurrency(recouped)} / ${formatCurrency(scorecard.effectiveAnnualFee)} recouped"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val badgeText = when {
                            isCovered && abs(netFee) < 0.5 -> "Fee covered"
                            isCovered -> "${formatSignedCurrency(abs(netFee))} ahead"
                            else -> "${formatCurrency(netFee)} left"
                        }
                        val badgeBg = if (isCovered) colors.emeraldContainer else colors.amberContainer
                        val badgeFg = if (isCovered) colors.emerald else colors.amber

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(badgeBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = badgeFg,
                                maxLines = 1,
                            )
                        }
                    }

                    // Clean minimal progress track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.subtleSurface),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceAtLeast(if (recouped > 0.0) 0.03f else 0f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (isCovered) colors.emerald else colors.sapphire),
                        )
                    }
                }
            }
        }

        // Translucent pastel washi tape strip holding the polaroid
        if (showWashiTape) {
            WashiTapeStrip(
                color = tapeColor,
                rotationDegrees = tapeTilt,
                width = 58.dp,
                height = 16.dp,
                modifier = Modifier
                    .align(tapeAlign)
                    .offset(x = tapeOffsetX, y = (-7).dp),
            )
        }

        // Gold star sticker when annual fee is broken even
        if (isCovered) {
            GoldStarSticker(
                size = 28.dp,
                rotationDegrees = 12f,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-8).dp),
            )
        }
    }
}

/**
 * Side-by-side taped Polaroid mini card used on the Overview scrapbook page.
 */
@Composable
fun PolaroidMiniCard(
    scorecard: CardScorecard,
    cardholderName: String? = null,
    tiltDegrees: Float = -2.5f,
    tapeColor: Color = RecoupTheme.colors.washiMint,
    tapeAtStart: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val card = scorecard.userCard
    val isCovered = scorecard.netEffectiveFeeFace <= 0.0
    val polaroidBg = if (colors.isDark) Color(0xFF282D36) else Color(0xFFFFFFFF)
    val polaroidBorder = if (colors.isDark) Color(0xFF3E4654) else Color(0xFFE6E1D7)

    Box(
        modifier = modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp, bottom = 4.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .rotate(tiltDegrees)
                .shadow(
                    elevation = if (colors.isDark) 5.dp else 3.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color.Black.copy(alpha = 0.07f),
                    spotColor = Color.Black.copy(alpha = 0.09f),
                )
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(10.dp),
            color = polaroidBg,
            border = BorderStroke(1.dp, polaroidBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                IllustratedCardArt(
                    accentColorHex = card.accentColorHex,
                    secondaryColorHex = card.secondaryColorHex,
                    finish = card.cardFinish,
                    cornerTag = cardTierTag(card.customName, card.cardFinish),
                    feeLabel = null,
                    cardholderName = null,
                    compact = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.586f),
                )

                Text(
                    text = card.customName,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    ),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        WashiTapeStrip(
            color = tapeColor,
            rotationDegrees = if (tapeAtStart) -26f else 24f,
            width = 48.dp,
            height = 14.dp,
            modifier = Modifier
                .align(if (tapeAtStart) Alignment.TopStart else Alignment.TopEnd)
                .offset(x = if (tapeAtStart) (-6).dp else 6.dp, y = (-5).dp),
        )

        if (isCovered) {
            GoldStarSticker(
                size = 22.dp,
                rotationDegrees = 10f,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 2.dp),
            )
        }
    }
}

/**
 * Clean geometric look-alike credit card face without any real bank logos.
 */
@Composable
private fun IllustratedCardArt(
    accentColorHex: String,
    secondaryColorHex: String,
    finish: CardFinish,
    cornerTag: String,
    feeLabel: String?,
    cardholderName: String?,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val primaryColor = parseHexColor(accentColorHex, fallback = Color(0xFF28344A))
    val secondaryColor = parseHexColor(secondaryColorHex, fallback = Color(0xFF101622))
    val primaryLuminance = perceivedLuminance(primaryColor)
    val avgLuminance = (primaryLuminance + perceivedLuminance(secondaryColor)) * 0.5f
    val isLightSurface = finish == CardFinish.PLATINUM ||
        finish == CardFinish.PEARL ||
        primaryLuminance > 0.58f ||
        avgLuminance > 0.50f

    val foregroundPrimary = if (isLightSurface) Color(0xFF1F2B3D) else Color(0xFFF8FAFC)
    val foregroundMuted = if (isLightSurface) Color(0xFF475569) else Color(0xFFD6E0EC)
    val pillBg = if (isLightSurface) Color(0x181F2B3D) else Color(0x28000000)
    val pillBorder = if (isLightSurface) Color(0x2E1F2B3D) else Color(0x33FFFFFF)
    val sheenColor = sheenColorForFinish(finish, isLightSurface)
    val midHighlight = blendColors(primaryColor, sheenColor, if (isLightSurface) 0.20f else 0.16f)
    val shape = RoundedCornerShape(if (compact) 7.dp else 10.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(primaryColor, midHighlight, secondaryColor),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            )
            .border(
                width = 0.75.dp,
                color = if (isLightSurface) Color(0x400F172A) else Color(0x30FFFFFF),
                shape = shape,
            ),
    ) {
        // Subtle geometric intersecting lines & brushed finish (inspired by modern look-alike cards)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val lineColor = if (isLightSurface) {
                Color(0xFF334155).copy(alpha = 0.14f)
            } else {
                Color.White.copy(alpha = 0.14f)
            }
            val lineWidth = if (compact) 1.dp.toPx() else 1.25.dp.toPx()

            // Intersecting geometric rays on right half
            val hub = Offset(w * 0.72f, h * 0.48f)
            drawLine(lineColor, Offset(w * 0.44f, 0f), Offset(w * 0.92f, h), lineWidth)
            drawLine(lineColor, Offset(w * 0.68f, 0f), Offset(w * 0.48f, h), lineWidth)
            drawLine(lineColor, Offset(w * 0.36f, h * 0.56f), Offset(w, h * 0.28f), lineWidth)
            drawLine(lineColor, hub, Offset(w, h * 0.74f), lineWidth)

            // Soft diagonal sheen
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sheenColor.copy(alpha = if (isLightSurface) 0.22f else 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.25f, h * 0.20f),
                    radius = w * 0.60f,
                ),
                radius = w * 0.60f,
                center = Offset(w * 0.25f, h * 0.20f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 10.dp else 16.dp, vertical = if (compact) 8.dp else 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!cardholderName.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .border(0.75.dp, pillBorder, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = foregroundPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = cardholderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = foregroundPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (!feeLabel.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(pillBg)
                                .border(0.75.dp, pillBorder, RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = feeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = foregroundPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(2.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
            ) {
                MetallicEmvChip(
                    finish = finish,
                    width = if (compact) 22.dp else 36.dp,
                    height = if (compact) 16.dp else 25.dp,
                )
                if (!compact) {
                    ContactlessWaveIcon(
                        color = foregroundMuted.copy(alpha = 0.85f),
                        size = 16.dp,
                    )
                }
            }

            Text(
                text = cornerTag,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = if (compact) 1.0.sp else 1.5.sp,
                    fontSize = if (compact) 8.5.sp else 10.5.sp,
                ),
                color = foregroundMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Compact card selection chip for Onboarding and the Add Card catalog picker.
 */
@Composable
fun CompactCardChip(
    template: CardTemplate,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (isSelected) colors.sapphire else colors.cardBorder
    val containerColor = if (isSelected) {
        colors.sapphireContainer.copy(alpha = if (colors.isDark) 0.65f else 0.75f)
    } else {
        colors.surface
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiniMetallicCardSwatch(
                accentColorHex = template.accentColorHex,
                secondaryColorHex = template.secondaryColorHex,
                finish = template.cardFinish,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = template.issuer,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                    Text(
                        text = "${formatCurrency(template.annualFee)}/yr",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.sapphire,
                    )
                    val creditCount = template.benefits.count { !it.isNonDollarPerk }
                    if (creditCount > 0) {
                        Text(
                            text = "• $creditCount coupons",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Selection circle indicator
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.sapphire else colors.subtleSurface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) colors.sapphire else colors.cardBorder,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

/**
 * Compact card summary chip for portfolio strips.
 */
@Composable
fun CompactCardChip(
    scorecard: CardScorecard,
    cardholderName: String? = null,
    showTrueValue: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val card = scorecard.userCard
    val recouped = if (showTrueValue) scorecard.trueValueRecouped else scorecard.faceValueRecouped
    val netFee = if (showTrueValue) scorecard.netEffectiveFeeTrue else scorecard.netEffectiveFeeFace
    val ratio = (if (showTrueValue) scorecard.trueRecoupmentRatio else scorecard.faceRecoupmentRatio).coerceIn(0f, 1f)
    val isCovered = netFee <= 0.0

    val animatedProgress by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "compactChipProgress",
    )

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniMetallicCardSwatch(
                    accentColorHex = card.accentColorHex,
                    secondaryColorHex = card.secondaryColorHex,
                    finish = card.cardFinish,
                    width = 44.dp,
                    height = 29.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = card.customName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildString {
                        append(card.issuer)
                        if (!cardholderName.isNullOrBlank()) {
                            append(" • ")
                            append(cardholderName)
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val pillText = when {
                    isCovered && abs(netFee) < 0.5 -> "Covered"
                    isCovered -> formatSignedCurrency(abs(netFee))
                    else -> "${formatCurrency(netFee)} left"
                }
                val pillBg = if (isCovered) colors.emeraldContainer else colors.amberContainer
                val pillFg = if (isCovered) colors.emerald else colors.amber

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(pillBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = pillFg,
                        maxLines = 1,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${formatCurrency(recouped)} of ${formatCurrency(scorecard.effectiveAnnualFee)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = formatPercent(
                            if (showTrueValue) scorecard.trueRecoupmentRatio else scorecard.faceRecoupmentRatio,
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isCovered) colors.emerald else colors.textPrimary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.subtleSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceAtLeast(if (recouped > 0.0) 0.03f else 0f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (isCovered) colors.emerald else colors.sapphire),
                    )
                }
            }
        }
    }
}

/**
 * Miniature card swatch used inside [CompactCardChip] and list headers.
 */
@Composable
fun MiniMetallicCardSwatch(
    accentColorHex: String,
    secondaryColorHex: String,
    finish: CardFinish = CardFinish.OBSIDIAN,
    width: Dp = 50.dp,
    height: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val primary = parseHexColor(accentColorHex, fallback = Color(0xFF28344A))
    val secondary = parseHexColor(secondaryColorHex, fallback = Color(0xFF101622))
    val shape = RoundedCornerShape(7.dp)

    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(primary, secondary),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            )
            .border(0.75.dp, Color(0x40FFFFFF), shape),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val chipW = size.width * 0.24f
            val chipH = size.height * 0.28f
            val chipColor = if (finish == CardFinish.PLATINUM || finish == CardFinish.PEARL || finish == CardFinish.TITANIUM) {
                Color(0xFFE2E8F0)
            } else {
                Color(0xFFE5C76B)
            }
            drawRoundRect(
                color = chipColor.copy(alpha = 0.9f),
                topLeft = Offset(size.width * 0.14f, size.height * 0.36f),
                size = Size(chipW, chipH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun MetallicEmvChip(
    finish: CardFinish,
    width: Dp = 36.dp,
    height: Dp = 25.dp,
    modifier: Modifier = Modifier,
) {
    val useSilverChip = finish == CardFinish.PLATINUM ||
        finish == CardFinish.TITANIUM ||
        finish == CardFinish.PEARL

    val chipLight = if (useSilverChip) Color(0xFFF1F5F9) else Color(0xFFF3DFA2)
    val chipMid = if (useSilverChip) Color(0xFFCBD5E1) else Color(0xFFD6B254)
    val chipDark = if (useSilverChip) Color(0xFF94A3B8) else Color(0xFFA68128)
    val traceColor = if (useSilverChip) Color(0x88334155) else Color(0x88523B0A)

    Canvas(modifier = modifier.size(width = width, height = height)) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(chipLight, chipMid, chipDark),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = traceColor,
            cornerRadius = corner,
            style = Stroke(width = 0.9.dp.toPx()),
        )

        val traceStroke = 0.75.dp.toPx()
        drawLine(traceColor, Offset(0f, h * 0.34f), Offset(w, h * 0.34f), traceStroke)
        drawLine(traceColor, Offset(0f, h * 0.66f), Offset(w, h * 0.66f), traceStroke)
        drawLine(traceColor, Offset(w * 0.32f, 0f), Offset(w * 0.32f, h), traceStroke)
        drawLine(traceColor, Offset(w * 0.68f, 0f), Offset(w * 0.68f, h), traceStroke)
        drawRoundRect(
            color = traceColor,
            topLeft = Offset(w * 0.33f, h * 0.26f),
            size = Size(w * 0.34f, h * 0.48f),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            style = Stroke(width = traceStroke),
        )
    }
}

@Composable
private fun ContactlessWaveIcon(
    color: Color,
    size: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        val center = Offset(x = this.size.width * 0.15f, y = this.size.height * 0.5f)
        val radii = listOf(this.size.width * 0.28f, this.size.width * 0.52f, this.size.width * 0.76f)
        radii.forEach { r ->
            drawArc(
                color = color,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = stroke,
            )
        }
    }
}

private fun cardTierTag(cardName: String, finish: CardFinish): String {
    val upper = cardName.uppercase()
    return when {
        "RESERVE" in upper -> "RESERVE"
        "PREFERRED" in upper -> "PREFERRED"
        "PLATINUM" in upper -> "PLATINUM"
        "GOLD" in upper -> "GOLD"
        "VENTURE" in upper -> "VENTURE"
        "ASPIRE" in upper -> "ASPIRE"
        "BRILLIANT" in upper -> "BRILLIANT"
        "BLUE CASH" in upper -> "EVERYDAY"
        else -> finish.name.replace('_', ' ')
    }
}

private fun washiColorForCard(
    finish: CardFinish,
    mint: Color,
    lavender: Color,
    peach: Color,
    butter: Color,
): Color = when (finish) {
    CardFinish.SAPPHIRE, CardFinish.COBALT, CardFinish.EMERALD -> mint
    CardFinish.PLATINUM, CardFinish.TITANIUM, CardFinish.PEARL, CardFinish.OBSIDIAN -> lavender
    CardFinish.ROSE_GOLD, CardFinish.CRIMSON -> peach
    CardFinish.GOLD -> butter
}

private fun sheenColorForFinish(finish: CardFinish, isLightSurface: Boolean): Color = when (finish) {
    CardFinish.GOLD -> Color(0xFFFFE699)
    CardFinish.ROSE_GOLD -> Color(0xFFFFD1C1)
    CardFinish.PLATINUM, CardFinish.PEARL, CardFinish.TITANIUM -> Color(0xFFFFFFFF)
    CardFinish.SAPPHIRE, CardFinish.COBALT -> Color(0xFF93C5FD)
    CardFinish.EMERALD -> Color(0xFF6EE7B7)
    CardFinish.CRIMSON -> Color(0xFFFDA4AF)
    CardFinish.OBSIDIAN -> if (isLightSurface) Color(0xFFFFFFFF) else Color(0xFFD4AF37)
}
