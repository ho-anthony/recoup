package com.recoup.app.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.recoup.app.state.MainTab
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.components.BenefitListRow
import com.recoup.app.ui.components.CardholderFilterRow
import com.recoup.app.ui.components.formatCurrency
import com.recoup.app.ui.theme.RecoupTheme

/**
 * "Use It or Lose It" deadline radar screen:
 * - Header with "Export .ics" calendar reminder button
 * - Household CardholderFilterRow + Expiring Soon / All Unused Credits segmented toggle
 * - Unclaimed dollar value summary card
 * - Urgency-sorted LazyColumn of BenefitListRow items with 1-tap Mark Used, Enrollment toggle,
 *   and Learn More detail sheet trigger
 * - Celebratory empty state when all credits are captured
 */
@Composable
fun ExpiringSoonScreen(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val items = state.portfolio.expiringSoonItems
    val totalUnclaimed = items.sumOf { it.benefitStatus.faceRemaining }
    val urgentWithinWeek = items.count { it.benefitStatus.daysRemaining <= 7 }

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
            contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Export .ics button
            item(key = "expiring_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Use It or Lose It",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Prioritized by nearest reset deadline",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    OutlinedButton(
                        onClick = actions::exportExpiringIcs,
                        enabled = items.isNotEmpty(),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (items.isNotEmpty()) colors.gold.copy(alpha = 0.55f) else colors.cardBorder,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (colors.isDark) colors.goldSoft else colors.sapphire,
                        ),
                        modifier = Modifier.testTag("expiring_export_ics_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Export calendar reminders",
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Export .ics",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }

            // Cardholder Filter Row
            if (state.cardholderProfiles.size > 1) {
                item(key = "expiring_cardholder_filter") {
                    CardholderFilterRow(
                        profiles = state.cardholderProfiles,
                        selectedId = state.selectedCardholderFilterId,
                        onSelect = actions::selectCardholderFilter,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier.testTag("expiring_cardholder_filter"),
                    )
                }
            }

            // Expiring Soon vs All Unused Credits Segmented Toggle
            item(key = "expiring_mode_toggle") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExpiringFilterTab(
                        label = "Expiring Soon",
                        selected = !state.showAllUnusedInExpiring,
                        onClick = { actions.toggleShowAllUnusedExpiring(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expiring_filter_urgent"),
                    )
                    ExpiringFilterTab(
                        label = "All Unused Credits",
                        selected = state.showAllUnusedInExpiring,
                        onClick = { actions.toggleShowAllUnusedExpiring(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expiring_filter_all_unused"),
                    )
                }
            }

            // Unclaimed Dollar Value Summary Bar
            if (state.portfolio.cardScorecards.isNotEmpty()) {
                item(key = "expiring_summary_bar") {
                    val hasAtRisk = items.isNotEmpty()
                    val accent = when {
                        urgentWithinWeek > 0 -> colors.coral
                        hasAtRisk -> colors.amber
                        else -> colors.emerald
                    }
                    val accentBg = when {
                        urgentWithinWeek > 0 -> colors.coralContainer
                        hasAtRisk -> colors.amberContainer
                        else -> colors.emeraldContainer
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accentBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (hasAtRisk) {
                                        Icons.Rounded.NotificationsActive
                                    } else {
                                        Icons.Rounded.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = if (hasAtRisk) {
                                        "${formatCurrency(totalUnclaimed)} unclaimed across ${items.size} ${if (items.size == 1) "credit" else "credits"}"
                                    } else {
                                        "$0 unclaimed — all clear!"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = when {
                                        urgentWithinWeek > 0 ->
                                            "$urgentWithinWeek ${if (urgentWithinWeek == 1) "credit expires" else "credits expire"} within 7 days"
                                        hasAtRisk ->
                                            "Tap any credit to see how to trigger it or mark used in 1 tap"
                                        else ->
                                            "Every tracked statement credit in this view is already captured."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (urgentWithinWeek > 0) colors.coral else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Empty States or Urgency-Sorted Credit List
            if (items.isEmpty()) {
                item(key = "expiring_empty_state") {
                    if (state.portfolio.cardScorecards.isEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 30.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "No Cards Tracked Yet",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "Add your credit cards to automatically surface expiring monthly, quarterly, semi-annual, and annual credits.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = { actions.selectTab(MainTab.CARDS) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (colors.isDark) colors.gold else colors.sapphire,
                                        contentColor = if (colors.isDark) Color(0xFF14110A) else Color.White,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Cards")
                                }
                            }
                        }
                    } else {
                        // Celebratory All Caught Up Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.4f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(colors.emeraldContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "All credits used",
                                        tint = colors.emerald,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }

                                Text(
                                    text = "All Credits Captured!",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = if (state.showAllUnusedInExpiring) {
                                        "Zero unused statement credits left across your active cards. You're getting maximum value out of every annual fee."
                                    } else {
                                        "Nothing is expiring soon across your wallet. Switch to All Unused Credits to plan ahead for later resets."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                )

                                if (!state.showAllUnusedInExpiring) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedButton(
                                        onClick = { actions.toggleShowAllUnusedExpiring(true) },
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.cardBorder),
                                    ) {
                                        Text(
                                            text = "View All Unused Credits",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = items,
                    key = { "${it.userCardId}_${it.benefitStatus.benefit.id}" },
                ) { item ->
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
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("expiring_item_${item.benefitStatus.benefit.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpiringFilterTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val bg = when {
        selected && colors.isDark -> colors.gold
        selected && !colors.isDark -> colors.sapphire
        else -> Color.Transparent
    }
    val fg = when {
        selected && colors.isDark -> Color(0xFF14110A)
        selected && !colors.isDark -> Color.White
        else -> colors.textSecondary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
        )
    }
}
