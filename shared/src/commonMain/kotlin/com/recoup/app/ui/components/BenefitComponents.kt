package com.recoup.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirlineSeatReclineExtra
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalActivity
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.BenefitStatus
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs

/**
 * Pill badge signaling expiration urgency or completed usage.
 */
@Composable
fun UrgencyBadge(
    daysRemaining: Int,
    isFullyUsed: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors

    val (bg, fg, label, showCheck) = when {
        isFullyUsed -> Quadruple(colors.emeraldContainer, colors.emerald, "Used", true)
        daysRemaining <= 7 -> Quadruple(
            colors.coralContainer,
            colors.coral,
            formatDaysRemaining(daysRemaining),
            false,
        )
        daysRemaining <= 14 -> Quadruple(
            colors.amberContainer,
            colors.amber,
            formatDaysRemaining(daysRemaining),
            false,
        )
        else -> Quadruple(
            colors.subtleSurface,
            colors.textSecondary,
            formatDaysRemaining(daysRemaining),
            false,
        )
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (showCheck) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
        } else if (daysRemaining <= 14) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Compact subtle chip indicating a benefit's reset cadence.
 */
@Composable
fun CadenceBadge(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(colors.subtleSurface)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}

/**
 * Interactive or display-only enrollment status pill for activation-required benefits.
 */
@Composable
fun EnrollmentPill(
    enrollmentRequired: Boolean,
    isEnrolled: Boolean,
    onToggle: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!enrollmentRequired) return

    val colors = RecoupTheme.colors
    val shape = RoundedCornerShape(6.dp)
    val bg = if (isEnrolled) colors.emeraldContainer else colors.amberContainer
    val fg = if (isEnrolled) colors.emerald else colors.amber
    val text = if (isEnrolled) "Enrolled ✓" else "Enroll req."

    val clickMod = if (onToggle != null) {
        Modifier.clickable(onClick = onToggle)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(clickMod)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (!isEnrolled) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(11.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
        )
    }
}

/**
 * Horizontal scrollable pill bar for filtering portfolio views by household cardholder.
 */
@Composable
fun CardholderFilterRow(
    profiles: List<CardholderProfile>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 0.dp),
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterPillChip(
            label = "All",
            selected = selectedId == null,
            onClick = { onSelect(null) },
        )
        profiles.forEach { profile ->
            FilterPillChip(
                label = profile.name,
                selected = selectedId == profile.id,
                onClick = { onSelect(profile.id) },
            )
        }
    }
}

/**
 * Modern rounded ticket-stub coupon card:
 * - Clean white paper card with delicate border & subtle shadow
 * - Category icon, benefit title, soft pastel pills (`Cadence`, `Enrollment`, `2d left`)
 * - Vertical perforated dotted line with top & bottom semicircle cutout notches
 * - Right stub showing `EXP. 2d` / `CLAIM` / `USED • $15` and 1-tap toggle
 * - Understated slanted teal-emerald `REDEEMED` stamp with spring thump animation when used
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BenefitListRow(
    status: BenefitStatus,
    onQuickToggleUsed: () -> Unit,
    onClickLearnMore: () -> Unit,
    modifier: Modifier = Modifier,
    cardNameBadge: String? = null,
    onToggleEnrolled: (() -> Unit)? = null,
) {
    val colors = RecoupTheme.colors
    val benefit = status.benefit
    val isDollarBenefit = !benefit.isNonDollarPerk && status.faceAllowance > 0.0
    val isPartial = isDollarBenefit && status.faceUsed > 0.0 && !status.isFullyUsed
    val hasTrueValueOverride = isDollarBenefit && abs(status.trueValueMax - status.faceAllowance) > 0.01

    var wasFullyUsed by remember(benefit.id) { mutableStateOf(status.isFullyUsed) }
    var animateStamp by remember(benefit.id) { mutableStateOf(false) }
    LaunchedEffect(status.isFullyUsed) {
        if (status.isFullyUsed && !wasFullyUsed) {
            animateStamp = true
        } else if (!status.isFullyUsed) {
            animateStamp = false
        }
        wasFullyUsed = status.isFullyUsed
    }

    val animatedProgress by animateFloatAsState(
        targetValue = status.progressFraction,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "couponRowProgress",
    )

    val couponShape = RoundedCornerShape(14.dp)
    val contentAlpha = if (status.isFullyUsed && isDollarBenefit) 0.72f else 1f
    val borderColor = when {
        status.isFullyUsed && isDollarBenefit -> colors.emerald.copy(alpha = 0.30f)
        status.isExpiringSoon && isDollarBenefit -> colors.coral.copy(alpha = 0.32f)
        else -> colors.cardBorder
    }

    Surface(
        onClick = onClickLearnMore,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 2.dp else 1.5.dp,
                shape = couponShape,
                ambientColor = Color.Black.copy(alpha = 0.05f),
                spotColor = Color.Black.copy(alpha = 0.06f),
            ),
        shape = couponShape,
        color = colors.surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Main Coupon Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(contentAlpha),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    // Clean category icon
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.subtleSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = categoryIcon(benefit.category),
                            contentDescription = null,
                            tint = if (status.isFullyUsed) colors.textMuted else colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (!cardNameBadge.isNullOrBlank()) {
                            Text(
                                text = cardNameBadge.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    fontSize = 9.5.sp,
                                ),
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Text(
                            text = benefit.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            CadenceBadge(label = benefit.cadence.shortLabel())
                            if (isDollarBenefit && !status.isFullyUsed && status.daysRemaining <= 14) {
                                UrgencyBadge(
                                    daysRemaining = status.daysRemaining,
                                    isFullyUsed = false,
                                )
                            }
                            EnrollmentPill(
                                enrollmentRequired = benefit.enrollmentRequired,
                                isEnrolled = status.isEnrolled,
                                onToggle = onToggleEnrolled,
                            )
                        }

                        // Subtle progress hairline when partially used or true-value overridden
                        if (isDollarBenefit && (isPartial || hasTrueValueOverride)) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${formatCurrency(status.faceUsed)} / ${formatCurrency(status.faceAllowance)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = if (status.isFullyUsed) colors.emerald else colors.textSecondary,
                                    )
                                    if (hasTrueValueOverride) {
                                        Text(
                                            text = "True ${formatCurrency(status.trueValueMax)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.sapphire,
                                        )
                                    }
                                }
                                if (isPartial) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(colors.subtleSurface),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(animatedProgress.coerceAtLeast(0.04f))
                                                .height(4.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(colors.gold),
                                        )
                                    }
                                }
                            }
                        } else if (!isDollarBenefit && benefit.shortSummary.isNotBlank()) {
                            Text(
                                text = benefit.shortSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Understated slanted teal-emerald REDEEMED stamp when fully used
                if (isDollarBenefit && status.isFullyUsed) {
                    RedeemedStamp(
                        text = "REDEEMED",
                        color = colors.emerald,
                        rotationDegrees = -7f,
                        animateIn = animateStamp,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp),
                    )
                }
            }

            // Perforated dotted vertical divider with top/bottom cutout notches
            PerforatedCouponDivider(
                notchColor = colors.background,
                dashColor = colors.cardBorder,
                modifier = Modifier
                    .fillMaxHeight()
                    .width(12.dp),
            )

            // Right Coupon Stub (1-tap action for dollar credits, badge for perks)
            val stubClickModifier = if (isDollarBenefit) {
                Modifier.clickable(onClick = onQuickToggleUsed)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .width(86.dp)
                    .fillMaxHeight()
                    .background(
                        if (status.isFullyUsed && isDollarBenefit) {
                            colors.emeraldContainer.copy(alpha = 0.55f)
                        } else {
                            Color.Transparent
                        },
                    )
                    .then(stubClickModifier)
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isDollarBenefit) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val stubTop = when {
                            status.isFullyUsed -> "USED • ${formatCurrency(status.faceUsed)}"
                            isPartial -> "FINISH"
                            status.daysRemaining <= 14 -> "EXP. ${status.daysRemaining}d"
                            else -> "CLAIM"
                        }
                        val stubColor = when {
                            status.isFullyUsed -> colors.emerald
                            status.daysRemaining <= 7 -> colors.coral
                            else -> colors.textSecondary
                        }
                        Icon(
                            imageVector = if (status.isFullyUsed) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.RadioButtonUnchecked
                            },
                            contentDescription = if (status.isFullyUsed) "Used" else "Mark Used",
                            tint = if (status.isFullyUsed) colors.emerald else colors.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stubTop,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.35.sp,
                                fontSize = 9.5.sp,
                            ),
                            color = stubColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = if (status.trueValueMax > 0.0) {
                                formatCurrency(status.trueValueMax)
                            } else {
                                "PERK"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.sapphire,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp,
                            ),
                            color = colors.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Delicate vertical dashed perforation line with tiny semicircle notch cutouts
 * at the top and bottom edges matching the notebook paper background.
 */
@Composable
private fun PerforatedCouponDivider(
    notchColor: Color,
    dashColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val centerX = size.width / 2f
        val notchRadius = 5.5.dp.toPx()

        // Vertical dotted line
        drawLine(
            color = dashColor,
            start = Offset(centerX, notchRadius + 2.dp.toPx()),
            end = Offset(centerX, size.height - notchRadius - 2.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
        )

        // Top & bottom cutout notches
        drawCircle(
            color = notchColor,
            radius = notchRadius,
            center = Offset(centerX, 0f),
        )
        drawCircle(
            color = notchColor,
            radius = notchRadius,
            center = Offset(centerX, size.height),
        )
    }
}

private fun categoryIcon(category: BenefitCategory): ImageVector = when (category) {
    BenefitCategory.TRAVEL -> Icons.Rounded.Flight
    BenefitCategory.DINING -> Icons.Rounded.Restaurant
    BenefitCategory.LIFESTYLE -> Icons.Rounded.Star
    BenefitCategory.ENTERTAINMENT -> Icons.Rounded.LocalActivity
    BenefitCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    BenefitCategory.PROTECTION -> Icons.Rounded.Security
    BenefitCategory.LOUNGE -> Icons.Rounded.AirlineSeatReclineExtra
    BenefitCategory.STATUS -> Icons.Rounded.WorkspacePremium
    BenefitCategory.OTHER -> Icons.Rounded.CardGiftcard
}

@Composable
private fun FilterPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = RecoupTheme.colors
    val shape = RoundedCornerShape(50)
    val bg = when {
        selected && colors.isDark -> colors.gold
        selected && !colors.isDark -> colors.sapphire
        else -> colors.surface
    }
    val fg = when {
        selected && colors.isDark -> Color(0xFF1E170A)
        selected && !colors.isDark -> Color.White
        else -> colors.textSecondary
    }
    val border = if (selected) bg else colors.cardBorder

    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
