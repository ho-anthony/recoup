package com.recoup.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.state.MainTab
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.components.BenefitListRow
import com.recoup.app.ui.components.CardholderFilterRow
import com.recoup.app.ui.components.ConfettiBurst
import com.recoup.app.ui.components.GoldStarSticker
import com.recoup.app.ui.components.MiniMetallicCardSwatch
import com.recoup.app.ui.components.PolaroidMiniCard
import com.recoup.app.ui.components.formatCurrency
import com.recoup.app.ui.components.formatPercent
import com.recoup.app.ui.components.formatSignedCurrency
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs

/**
 * Modern stationery scrapbook + coupon-book tracker overview:
 * - Bold "Recoup" wordmark with gold star sticker & Anniversary/Calendar window pill
 * - Clean horizontal progress bar showing "$X / $Y recouped" & percentage
 * - Side-by-side taped Polaroid look-alike cards (or scrollable row for 3+ cards)
 * - Clean ticket-stub coupon stack for Active Benefits / Expiring Soon
 * - Subtle confetti celebration when portfolio fees are fully covered
 */
@Composable
fun OverviewScreen(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val portfolio = state.portfolio
    val cardholderNames = state.cardholderNamesById
    val isAnniversaryWindow = state.settings.windowMode == RecoupmentWindowMode.ANNIVERSARY_YEAR

    val faceRatio = when {
        portfolio.totalEffectiveAnnualFees > 0.0 -> (portfolio.totalFaceRecouped / portfolio.totalEffectiveAnnualFees).toFloat()
        portfolio.totalFaceRecouped > 0.0 -> 1f
        else -> 0f
    }
    val isAhead = portfolio.cardScorecards.isNotEmpty() && portfolio.netFeeFace <= 0.0
    val animatedProgress by animateFloatAsState(
        targetValue = faceRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "overviewProgress",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(top = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header: Bold "Recoup" + cute Gold Star Sticker | Window toggle pill
            item(key = "overview_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Recoup",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.8).sp,
                                ),
                                color = colors.textPrimary,
                            )
                            GoldStarSticker(
                                size = 24.dp,
                                rotationDegrees = 12f,
                            )
                        }

                        // Window Mode Toggle Pill
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.surface)
                                .border(1.dp, colors.cardBorder, RoundedCornerShape(50))
                                .clickable {
                                    val nextMode = if (isAnniversaryWindow) {
                                        RecoupmentWindowMode.CALENDAR_YEAR
                                    } else {
                                        RecoupmentWindowMode.ANNIVERSARY_YEAR
                                    }
                                    actions.setWindowMode(nextMode)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("overview_window_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Switch recoupment window",
                                tint = colors.sapphire,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (isAnniversaryWindow) "Anniversary Yr" else "Calendar Yr",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = colors.textPrimary,
                            )
                        }
                    }

                    // Clean minimal horizontal progress bar & summary line (matching mockup)
                    if (portfolio.cardScorecards.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.cardBorder.copy(alpha = 0.72f)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(
                                            animatedProgress.coerceAtLeast(
                                                if (portfolio.totalFaceRecouped > 0.0) 0.03f else 0f,
                                            ),
                                        )
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isAhead) colors.emerald else colors.sapphire),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = formatCurrency(portfolio.totalFaceRecouped),
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = colors.textPrimary,
                                        )
                                        Text(
                                            text = "/ ${formatCurrency(portfolio.totalEffectiveAnnualFees)} recouped",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Normal,
                                            ),
                                            color = colors.textSecondary,
                                        )
                                    }
                                    val subtitle = buildString {
                                        append(formatPercent(faceRatio))
                                        append(" of annual fees covered")
                                        if (abs(portfolio.totalTrueRecouped - portfolio.totalFaceRecouped) > 0.5) {
                                            append(" • True ")
                                            append(formatCurrency(portfolio.totalTrueRecouped))
                                        }
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }

                                val pillText = when {
                                    isAhead && abs(portfolio.netFeeFace) < 0.5 -> "Covered!"
                                    isAhead -> "${formatSignedCurrency(abs(portfolio.netFeeFace))} ahead"
                                    else -> "${formatCurrency(portfolio.netFeeFace)} left"
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isAhead) colors.emeraldContainer else colors.amberContainer)
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = pillText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isAhead) colors.emerald else colors.amber,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Cardholder Filter Row (Player 2)
            if (state.cardholderProfiles.size > 1) {
                item(key = "cardholder_filter") {
                    CardholderFilterRow(
                        profiles = state.cardholderProfiles,
                        selectedId = state.selectedCardholderFilterId,
                        onSelect = actions::selectCardholderFilter,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier.testTag("overview_cardholder_filter"),
                    )
                }
            }

            if (portfolio.cardScorecards.isEmpty()) {
                item(key = "overview_empty_state") {
                    OverviewEmptyPortfolioCard(
                        isFiltered = state.selectedCardholderFilterId != null,
                        onClearFilter = { actions.selectCardholderFilter(null) },
                        onAddCard = { actions.selectTab(MainTab.CARDS) },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            } else {
                // Taped Polaroid Card Showcase (two-up side-by-side like the mockup, or scrolling for 3+)
                item(key = "polaroid_cards_showcase") {
                    val tapePalette = listOf(
                        colors.washiMint,
                        colors.washiLavender,
                        colors.washiPeach,
                        colors.washiButter,
                    )
                    if (portfolio.cardScorecards.size == 1) {
                        val sc = portfolio.cardScorecards.first()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 44.dp),
                        ) {
                            PolaroidMiniCard(
                                scorecard = sc,
                                cardholderName = cardholderNames[sc.userCard.cardholderId],
                                tiltDegrees = -1.5f,
                                tapeColor = colors.washiMint,
                                tapeAtStart = true,
                                onClick = { actions.openCardDetail(sc.userCard.id) },
                                modifier = Modifier.testTag("overview_card_${sc.userCard.id}"),
                            )
                        }
                    } else if (portfolio.cardScorecards.size == 2) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            portfolio.cardScorecards.forEachIndexed { index, sc ->
                                PolaroidMiniCard(
                                    scorecard = sc,
                                    cardholderName = cardholderNames[sc.userCard.cardholderId],
                                    tiltDegrees = if (index == 0) -2.2f else 2.2f,
                                    tapeColor = tapePalette[index % tapePalette.size],
                                    tapeAtStart = index == 0,
                                    onClick = { actions.openCardDetail(sc.userCard.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("overview_card_${sc.userCard.id}"),
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(
                                items = portfolio.cardScorecards,
                                key = { _, sc -> sc.userCard.id },
                            ) { index, sc ->
                                PolaroidMiniCard(
                                    scorecard = sc,
                                    cardholderName = cardholderNames[sc.userCard.cardholderId],
                                    tiltDegrees = if (index % 2 == 0) -2.2f else 2.2f,
                                    tapeColor = tapePalette[index % tapePalette.size],
                                    tapeAtStart = index % 2 == 0,
                                    onClick = { actions.openCardDetail(sc.userCard.id) },
                                    modifier = Modifier
                                        .width(168.dp)
                                        .testTag("overview_card_${sc.userCard.id}"),
                                )
                            }
                        }
                    }
                }

                // Active Benefits / Expiring Soon Coupon Stack Header
                item(key = "active_benefits_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Active Benefits",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = colors.textPrimary,
                            )
                            if (portfolio.expiringSoonItems.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.coralContainer)
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = "${portfolio.expiringSoonItems.size} soon",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = colors.coral,
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = { actions.selectTab(MainTab.EXPIRING_SOON) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("overview_see_all_expiring"),
                        ) {
                            Text(
                                text = "See All",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (colors.isDark) colors.goldSoft else colors.sapphire,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = if (colors.isDark) colors.goldSoft else colors.sapphire,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                val previewCredits = if (portfolio.expiringSoonItems.isNotEmpty()) {
                    portfolio.expiringSoonItems.take(6)
                } else {
                    emptyList()
                }

                if (previewCredits.isEmpty()) {
                    item(key = "active_benefits_empty") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.emeraldContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.emerald,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "All caught up!",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "No urgent coupons expiring soon.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = previewCredits,
                        key = { _, item -> "${item.userCardId}_${item.benefitStatus.benefit.id}" },
                    ) { _, item ->
                        BenefitListRow(
                            status = item.benefitStatus,
                            cardNameBadge = item.cardName,
                            onQuickToggleUsed = {
                                actions.quickToggleBenefitUsed(
                                    item.userCardId,
                                    item.benefitStatus.benefit.id,
                                )
                            },
                            onClickLearnMore = {
                                actions.openBenefitDetail(
                                    item.userCardId,
                                    item.benefitStatus.benefit.id,
                                )
                            },
                            onToggleEnrolled = {
                                actions.toggleBenefitEnrolled(
                                    item.userCardId,
                                    item.benefitStatus.benefit.id,
                                    !item.benefitStatus.isEnrolled,
                                )
                            },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }

        // Celebratory confetti burst when annual fees are covered
        ConfettiBurst(
            trigger = isAhead,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun OverviewEmptyPortfolioCard(
    isFiltered: Boolean,
    onClearFilter: () -> Unit,
    onAddCard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                MiniMetallicCardSwatch(
                    accentColorHex = "#CBD5E1",
                    secondaryColorHex = "#475569",
                    finish = CardFinish.PLATINUM,
                    width = 62.dp,
                    height = 40.dp,
                )
                MiniMetallicCardSwatch(
                    accentColorHex = "#1E3A5F",
                    secondaryColorHex = "#0F1E33",
                    finish = CardFinish.SAPPHIRE,
                    width = 62.dp,
                    height = 40.dp,
                )
            }

            Text(
                text = if (isFiltered) {
                    "No cards for this cardholder"
                } else {
                    "Start your coupon book"
                },
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (isFiltered) {
                    "Switch back to All or add a card under this profile to track benefits."
                } else {
                    "Add your cards to see annual fee progress, expiring coupons, and guides."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )

            Button(
                onClick = if (isFiltered) onClearFilter else onAddCard,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (colors.isDark) colors.gold else colors.sapphire,
                    contentColor = if (colors.isDark) Color(0xFF1E170A) else Color.White,
                ),
                modifier = Modifier.testTag("overview_add_first_card"),
            ) {
                if (!isFiltered) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isFiltered) "Show All Cards" else "Add Your First Card",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
