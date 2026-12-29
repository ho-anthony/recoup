package com.recoup.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.recoup.app.domain.model.BenefitCadence
import com.recoup.app.domain.model.BenefitCategory
import com.recoup.app.domain.model.BenefitStatus
import com.recoup.app.domain.model.CardScorecard
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.state.CustomBenefitDraft
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.components.BenefitListRow
import com.recoup.app.ui.components.CadenceBadge
import com.recoup.app.ui.components.DualProgressBar
import com.recoup.app.ui.components.EnrollmentPill
import com.recoup.app.ui.components.MetallicCardView
import com.recoup.app.ui.components.formatAnniversaryDate
import com.recoup.app.ui.components.formatCurrency
import com.recoup.app.ui.components.formatSignedCurrency
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs

private enum class CreditCadenceGroup(val label: String) {
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    SEMI_ANNUAL("Semi-Annual"),
    ANNUAL("Annual"),
    MULTI_YEAR("Multi-Year"),
}

private enum class CustomCadenceKind(val label: String) {
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly"),
    SEMI_ANNUAL("Semi-Annual"),
    CALENDAR_YEAR("Calendar Year"),
    ANNIVERSARY_YEAR("Cardmember Year"),
    MULTI_YEAR("Multi-Year"),
}

@Composable
fun CardDetailScreen(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    val scorecard = state.selectedCardScorecard

    if (scorecard == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Card not found",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = actions::closeCardDetail) {
                Text("Back to Cards")
            }
        }
        return
    }

    val card = scorecard.userCard
    val cardholderName = state.cardholderNamesById[card.cardholderId]

    var showEditCardDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var showAddBenefitDialog by remember { mutableStateOf(false) }
    var hiddenExpanded by remember { mutableStateOf(false) }

    val groupedCredits = remember(scorecard.creditStatuses) {
        val buckets = linkedMapOf<CreditCadenceGroup, MutableList<BenefitStatus>>()
        CreditCadenceGroup.entries.forEach { buckets[it] = mutableListOf() }
        scorecard.creditStatuses.forEach { status ->
            val group = when (status.benefit.cadence) {
                is BenefitCadence.Monthly -> CreditCadenceGroup.MONTHLY
                is BenefitCadence.Quarterly -> CreditCadenceGroup.QUARTERLY
                is BenefitCadence.SemiAnnual -> CreditCadenceGroup.SEMI_ANNUAL
                is BenefitCadence.CalendarYear, is BenefitCadence.AnniversaryYear -> CreditCadenceGroup.ANNUAL
                is BenefitCadence.MultiYear -> CreditCadenceGroup.MULTI_YEAR
                BenefitCadence.Ongoing -> CreditCadenceGroup.ANNUAL
            }
            buckets.getValue(group).add(status)
        }
        buckets.filterValues { it.isNotEmpty() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        // Top App Bar
        Surface(
            color = colors.surface,
            border = BorderStroke(0.dp, Color.Transparent),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = actions::closeCardDetail,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Back",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                    }

                    Text(
                        text = card.customName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        TextButton(
                            onClick = { showEditCardDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit Card",
                                tint = if (colors.isDark) colors.gold else colors.sapphire,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (colors.isDark) colors.gold else colors.sapphire,
                            )
                        }

                        TextButton(
                            onClick = { showDeleteConfirmDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete Card",
                                tint = colors.coral,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Delete",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.coral,
                            )
                        }
                    }
                }
                HorizontalDivider(color = colors.divider)
            }
        }

        // Scrollable detail content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero MetallicCardView
            item(key = "detail_hero_card") {
                MetallicCardView(
                    scorecard = scorecard,
                    cardholderName = cardholderName,
                    showTrueValue = false,
                )
            }

            // "Keep or Cancel?" Scorecard
            item(key = "detail_scorecard") {
                KeepOrCancelScorecard(
                    scorecard = scorecard,
                    windowMode = state.settings.windowMode,
                    onSelectWindowMode = actions::setWindowMode,
                    onEditFeesClick = { showEditCardDialog = true },
                )
            }

            // Statement Credits Section Header
            item(key = "credits_section_header") {
                val totalCredits = scorecard.creditStatuses.size
                val usedCredits = scorecard.creditStatuses.count { it.isFullyUsed }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Statement Credits",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "$usedCredits / $totalCredits used",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }

            if (groupedCredits.isEmpty()) {
                item(key = "credits_empty") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Text(
                            text = "No statement credits tracked on this card yet. Tap \"+ Add Custom Benefit\" below to add one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                groupedCredits.forEach { (group, statuses) ->
                    item(key = "cadence_group_${group.name}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = group.label.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.gold,
                            )
                            Text(
                                text = "${statuses.size} ${if (statuses.size == 1) "credit" else "credits"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                            )
                        }
                    }

                    items(
                        items = statuses,
                        key = { "credit_${it.benefit.id}" },
                    ) { status ->
                        BenefitListRow(
                            status = status,
                            onQuickToggleUsed = {
                                actions.quickToggleBenefitUsed(card.id, status.benefit.id)
                            },
                            onClickLearnMore = {
                                actions.openBenefitDetail(card.id, status.benefit.id)
                            },
                            onToggleEnrolled = if (status.benefit.enrollmentRequired) {
                                {
                                    actions.toggleBenefitEnrolled(
                                        card.id,
                                        status.benefit.id,
                                        !status.isEnrolled,
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            // Ongoing Perks & Protections Section
            item(key = "ongoing_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ongoing Perks & Protections",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${scorecard.ongoingPerkStatuses.size} perks",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }

            if (scorecard.ongoingPerkStatuses.isEmpty()) {
                item(key = "ongoing_empty") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Text(
                            text = "No ongoing perks listed for this card.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(
                    items = scorecard.ongoingPerkStatuses,
                    key = { "perk_${it.benefit.id}" },
                ) { perkStatus ->
                    OngoingPerkRow(
                        status = perkStatus,
                        onToggleEnrolled = {
                            actions.toggleBenefitEnrolled(
                                card.id,
                                perkStatus.benefit.id,
                                !perkStatus.isEnrolled,
                            )
                        },
                        onClickLearnMore = {
                            actions.openBenefitDetail(card.id, perkStatus.benefit.id)
                        },
                    )
                }
            }

            // "+ Add Custom Benefit" CTA
            item(key = "add_custom_benefit_cta") {
                OutlinedButton(
                    onClick = { showAddBenefitDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (colors.isDark) colors.gold else colors.sapphire),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.gold else colors.sapphire,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Custom Benefit",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (colors.isDark) colors.gold else colors.sapphire,
                    )
                }
            }

            // Hidden Benefits expandable section
            if (state.selectedCardHiddenBenefits.isNotEmpty()) {
                item(key = "hidden_benefits_section") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { hiddenExpanded = !hiddenExpanded }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Hidden Benefits (${state.selectedCardHiddenBenefits.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textSecondary,
                                    )
                                }
                                Icon(
                                    imageVector = if (hiddenExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (hiddenExpanded) "Collapse" else "Expand",
                                    tint = colors.textMuted,
                                )
                            }

                            if (hiddenExpanded) {
                                HorizontalDivider(color = colors.divider)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    state.selectedCardHiddenBenefits.forEach { hidden ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.subtleSurface)
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Text(
                                                    text = hidden.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                CadenceBadge(label = hidden.cadence.shortLabel())
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            TextButton(
                                                onClick = {
                                                    actions.setBenefitHidden(card.id, hidden.id, false)
                                                },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Restore,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Restore")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "detail_bottom_spacer") {
                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    }

    // Edit Card Fees & Renewal Dialog
    if (showEditCardDialog) {
        EditCardFeesDialog(
            state = state,
            scorecard = scorecard,
            onSave = { name, holderId, baseFee, auFee, retention, month, day ->
                actions.updateCardFeesAndMeta(
                    cardId = card.id,
                    customName = name,
                    cardholderId = holderId,
                    baseAnnualFee = baseFee,
                    authorizedUserFee = auFee,
                    retentionOfferCredit = retention,
                    anniversaryMonth = month,
                    anniversaryDay = day,
                )
                showEditCardDialog = false
            },
            onDismiss = { showEditCardDialog = false },
        )
    }

    // Delete Card Confirmation Dialog
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Card?") },
            text = {
                Text(
                    "Remove \"${card.customName}\" from your portfolio? All logged redemptions and custom benefits for this card will also be removed.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        actions.deleteCard(card.id)
                        actions.closeCardDetail()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Delete Card")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    // Add Custom Benefit Dialog
    if (showAddBenefitDialog) {
        AddCustomBenefitDialog(
            onSave = { draft ->
                actions.saveCustomBenefit(card.id, draft)
                showAddBenefitDialog = false
            },
            onDismiss = { showAddBenefitDialog = false },
        )
    }
}

@Composable
private fun KeepOrCancelScorecard(
    scorecard: CardScorecard,
    windowMode: RecoupmentWindowMode,
    onSelectWindowMode: (RecoupmentWindowMode) -> Unit,
    onEditFeesClick: () -> Unit,
) {
    val colors = RecoupTheme.colors
    val card = scorecard.userCard

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Title + active window label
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
                        text = "Keep or Cancel? Scorecard",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "${scorecard.windowLabel} • Renews ${formatAnniversaryDate(card.anniversaryMonth, card.anniversaryDay)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }

            // Window toggle pill: Anniversary Year / Calendar Year
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.subtleSurface)
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WindowModePill(
                    label = "Anniversary Year",
                    selected = windowMode == RecoupmentWindowMode.ANNIVERSARY_YEAR,
                    onClick = { onSelectWindowMode(RecoupmentWindowMode.ANNIVERSARY_YEAR) },
                    modifier = Modifier.weight(1f),
                )
                WindowModePill(
                    label = "Calendar Year",
                    selected = windowMode == RecoupmentWindowMode.CALENDAR_YEAR,
                    onClick = { onSelectWindowMode(RecoupmentWindowMode.CALENDAR_YEAR) },
                    modifier = Modifier.weight(1f),
                )
            }

            // Effective Annual Fee breakdown + Edit Fees & Renewal button
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.subtleSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Effective Annual Fee Breakdown",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                    )
                    Text(
                        text = "Base ${formatCurrency(card.baseAnnualFee)} + AU ${formatCurrency(card.authorizedUserFee)} - Retention ${formatCurrency(card.retentionOfferCredit)} = ${formatCurrency(scorecard.effectiveAnnualFee)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                    )
                    OutlinedButton(
                        onClick = onEditFeesClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Edit Fees & Renewal",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // DualProgressBar comparing Face Value vs True Value
            DualProgressBar(
                faceRecouped = scorecard.faceValueRecouped,
                trueRecouped = scorecard.trueValueRecouped,
                effectiveAnnualFee = scorecard.effectiveAnnualFee,
            )

            // Net Effective Fee Verdict Badge (Face Value + True Value)
            val isFaceProfitable = scorecard.isFeeRecoupedFace
            val faceVerdictBg = if (isFaceProfitable) colors.emeraldContainer else colors.amberContainer
            val faceVerdictFg = if (isFaceProfitable) colors.emerald else colors.amber
            val faceVerdictText = when {
                isFaceProfitable && abs(scorecard.netEffectiveFeeFace) < 0.5 ->
                    "Keep: Annual fee fully covered (Face Value)"
                isFaceProfitable ->
                    "Profitable: ${formatSignedCurrency(abs(scorecard.netEffectiveFeeFace))} ahead"
                else ->
                    "${formatCurrency(scorecard.netEffectiveFeeFace)} remaining to break even"
            }

            val trueVerdictText = when {
                scorecard.isFeeRecoupedTrue && abs(scorecard.netEffectiveFeeTrue) < 0.5 ->
                    "True Value: Fee covered ($0 net effective fee)"
                scorecard.isFeeRecoupedTrue ->
                    "True Value: Profitable ${formatSignedCurrency(abs(scorecard.netEffectiveFeeTrue))} ahead"
                else ->
                    "True Value: ${formatCurrency(scorecard.netEffectiveFeeTrue)} net effective fee remaining"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(faceVerdictBg)
                    .border(1.dp, faceVerdictFg.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = faceVerdictText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = faceVerdictFg,
                )
                Text(
                    text = trueVerdictText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (scorecard.isFeeRecoupedTrue) colors.emerald else colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun WindowModePill(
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
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OngoingPerkRow(
    status: BenefitStatus,
    onToggleEnrolled: () -> Unit,
    onClickLearnMore: () -> Unit,
) {
    val colors = RecoupTheme.colors
    val benefit = status.benefit
    val hasCustomValuation = status.trueValueMax > 0.0

    Surface(
        onClick = onClickLearnMore,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = benefit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CadenceBadge(label = benefit.category.displayName)
                        if (benefit.enrollmentRequired) {
                            EnrollmentPill(
                                enrollmentRequired = true,
                                isEnrolled = status.isEnrolled,
                                onToggle = onToggleEnrolled,
                            )
                        } else {
                            // Activation toggle pill for ongoing perks
                            val actBg = if (status.isEnrolled) colors.emeraldContainer else colors.subtleSurface
                            val actFg = if (status.isEnrolled) colors.emerald else colors.textSecondary
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(actBg)
                                    .border(0.75.dp, actFg.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
                                    .clickable(onClick = onToggleEnrolled)
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = if (status.isEnrolled) "Activated ✓" else "Mark Activated",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = actFg,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // $0 default or custom personal valuation badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (hasCustomValuation) colors.sapphireContainer else colors.subtleSurface)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (hasCustomValuation) {
                            "Valued ${formatCurrency(status.trueValueMax)}"
                        } else {
                            "$0 default"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (hasCustomValuation) colors.sapphire else colors.textMuted,
                    )
                }
            }

            if (benefit.shortSummary.isNotBlank()) {
                Text(
                    text = benefit.shortSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Learn more",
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

                Text(
                    text = if (hasCustomValuation) "Custom valuation" else "Tap to value & view guide",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                )
            }
        }
    }
}

@Composable
private fun EditCardFeesDialog(
    state: RecoupUiState,
    scorecard: CardScorecard,
    onSave: (
        customName: String,
        cardholderId: String,
        baseAnnualFee: Double,
        authorizedUserFee: Double,
        retentionOfferCredit: Double,
        anniversaryMonth: Int,
        anniversaryDay: Int,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RecoupTheme.colors
    val card = scorecard.userCard

    var nameInput by remember { mutableStateOf(card.customName) }
    var cardholderId by remember { mutableStateOf(card.cardholderId) }
    var baseFeeInput by remember { mutableStateOf(formatPlainNumber(card.baseAnnualFee)) }
    var auFeeInput by remember { mutableStateOf(formatPlainNumber(card.authorizedUserFee)) }
    var retentionInput by remember { mutableStateOf(formatPlainNumber(card.retentionOfferCredit)) }
    var month by remember { mutableStateOf(card.anniversaryMonth) }
    var dayInput by remember { mutableStateOf(card.anniversaryDay.toString()) }

    val baseFee = baseFeeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val auFee = auFeeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val retention = retentionInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effectiveFee = (baseFee + auFee - retention).coerceAtLeast(0.0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Edit Fees & Renewal",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    TextButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Close")
                    }
                }
                HorizontalDivider(color = colors.divider)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Card Nickname") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    CardholderSelectorSection(
                        profiles = state.cardholderProfiles,
                        selectedId = cardholderId,
                        onSelect = { cardholderId = it },
                    )

                    OutlinedTextField(
                        value = baseFeeInput,
                        onValueChange = { baseFeeInput = sanitizeDecimalInput(it) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Base Annual Fee ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = auFeeInput,
                            onValueChange = { auFeeInput = sanitizeDecimalInput(it) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("AU Fee ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                        )
                        OutlinedTextField(
                            value = retentionInput,
                            onValueChange = { retentionInput = sanitizeDecimalInput(it) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            label = { Text("Retention Offer ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Effective Annual Fee",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                            Text(
                                text = formatCurrency(effectiveFee),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.gold,
                            )
                        }
                    }

                    AnniversaryDateSection(
                        selectedMonth = month,
                        dayInput = dayInput,
                        onSelectMonth = { month = it },
                        onDayInputChange = { dayInput = it },
                    )
                }

                HorizontalDivider(color = colors.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val finalName = nameInput.trim().ifEmpty { card.customName }
                            val safeDay = (dayInput.toIntOrNull() ?: card.anniversaryDay).coerceIn(1, 31)
                            onSave(finalName, cardholderId, baseFee, auFee, retention, month, safeDay)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Save Changes")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCustomBenefitDialog(
    onSave: (CustomBenefitDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RecoupTheme.colors
    var title by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(BenefitCategory.TRAVEL) }
    var isOngoing by remember { mutableStateOf(false) }
    var cadenceKind by remember { mutableStateOf(CustomCadenceKind.MONTHLY) }
    var amountInput by remember { mutableStateOf("20") }
    var cycleYearsInput by remember { mutableStateOf("4") }
    var enrollmentRequired by remember { mutableStateOf(false) }
    var howToStepsText by remember { mutableStateOf("") }
    var merchantsText by remember { mutableStateOf("") }
    var gotchasText by remember { mutableStateOf("") }
    var termsUrl by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Add Custom Benefit",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    TextButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Close")
                    }
                }
                HorizontalDivider(color = colors.divider)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            validationError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Benefit Title *") },
                        placeholder = { Text("e.g. $25 Monthly Rideshare Credit") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3,
                        label = { Text("Short Summary") },
                        placeholder = { Text("Brief overview of what this benefit covers") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    // Category selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            BenefitCategory.entries.forEach { cat ->
                                val selected = cat == category
                                val bg = when {
                                    selected && colors.isDark -> colors.gold
                                    selected && !colors.isDark -> colors.sapphire
                                    else -> colors.surface
                                }
                                val fg = when {
                                    selected && colors.isDark -> Color(0xFF14110A)
                                    selected && !colors.isDark -> Color.White
                                    else -> colors.textSecondary
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(bg)
                                        .border(1.dp, if (selected) bg else colors.cardBorder, RoundedCornerShape(50))
                                        .clickable { category = cat }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = cat.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = fg,
                                    )
                                }
                            }
                        }
                    }

                    // Ongoing non-dollar perk toggle
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ongoing Non-Dollar Perk",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "e.g. Lounge access, hotel status, or insurance",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                            Switch(
                                checked = isOngoing,
                                onCheckedChange = { isOngoing = it },
                            )
                        }
                    }

                    if (!isOngoing) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Reset Cadence",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CustomCadenceKind.entries.forEach { kind ->
                                    val selected = kind == cadenceKind
                                    val bg = when {
                                        selected && colors.isDark -> colors.gold
                                        selected && !colors.isDark -> colors.sapphire
                                        else -> colors.surface
                                    }
                                    val fg = when {
                                        selected && colors.isDark -> Color(0xFF14110A)
                                        selected && !colors.isDark -> Color.White
                                        else -> colors.textSecondary
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg)
                                            .border(1.dp, if (selected) bg else colors.cardBorder, RoundedCornerShape(10.dp))
                                            .clickable { cadenceKind = kind }
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = kind.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = fg,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = { amountInput = sanitizeDecimalInput(it) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("Allowance per Period ($)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                if (cadenceKind == CustomCadenceKind.MULTI_YEAR) {
                                    OutlinedTextField(
                                        value = cycleYearsInput,
                                        onValueChange = { cycleYearsInput = it.filter { ch -> ch.isDigit() }.take(2) },
                                        modifier = Modifier.weight(0.7f),
                                        singleLine = true,
                                        label = { Text("Every N Years") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Enrollment Required toggle
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enrollment Required",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = "Remind me to activate in issuer portal before spending",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )
                            }
                            Switch(
                                checked = enrollmentRequired,
                                onCheckedChange = { enrollmentRequired = it },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = howToStepsText,
                        onValueChange = { howToStepsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("How-to-Trigger Steps (one per line)") },
                        placeholder = { Text("Enroll in issuer portal\nPay directly with card") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    OutlinedTextField(
                        value = merchantsText,
                        onValueChange = { merchantsText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Qualifying Merchants (comma-separated)") },
                        placeholder = { Text("Uber, Lyft, Resy") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    OutlinedTextField(
                        value = gotchasText,
                        onValueChange = { gotchasText = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        label = { Text("Fine Print & Gotchas (one per line)") },
                        placeholder = { Text("Gift cards excluded\nUnused balance does not roll over") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    OutlinedTextField(
                        value = termsUrl,
                        onValueChange = { termsUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Official Terms URL (optional)") },
                        placeholder = { Text("https://...") },
                        shape = RoundedCornerShape(12.dp),
                    )

                    if (validationError != null) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.coral,
                        )
                    }
                }

                HorizontalDivider(color = colors.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val trimmedTitle = title.trim()
                            if (trimmedTitle.isEmpty()) {
                                validationError = "Please enter a benefit title."
                                return@Button
                            }
                            val amount = amountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            if (!isOngoing && amount <= 0.0) {
                                validationError = "Please enter a dollar allowance greater than $0."
                                return@Button
                            }
                            val cycleYears = (cycleYearsInput.toIntOrNull() ?: 4).coerceIn(2, 10)
                            val cadence = if (isOngoing) {
                                BenefitCadence.Ongoing
                            } else {
                                when (cadenceKind) {
                                    CustomCadenceKind.MONTHLY -> BenefitCadence.Monthly(amount = amount)
                                    CustomCadenceKind.QUARTERLY -> BenefitCadence.Quarterly(amountPerQuarter = amount)
                                    CustomCadenceKind.SEMI_ANNUAL -> BenefitCadence.SemiAnnual(amountPerHalf = amount)
                                    CustomCadenceKind.CALENDAR_YEAR -> BenefitCadence.CalendarYear(amount = amount)
                                    CustomCadenceKind.ANNIVERSARY_YEAR -> BenefitCadence.AnniversaryYear(amount = amount)
                                    CustomCadenceKind.MULTI_YEAR -> BenefitCadence.MultiYear(
                                        amount = amount,
                                        cycleYears = cycleYears,
                                    )
                                }
                            }
                            val steps = howToStepsText
                                .lineSequence()
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .toList()
                            val merchants = merchantsText
                                .split(",")
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            val gotchas = gotchasText
                                .lineSequence()
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .toList()

                            onSave(
                                CustomBenefitDraft(
                                    title = trimmedTitle,
                                    shortSummary = summary.trim().ifEmpty { trimmedTitle },
                                    category = category,
                                    cadence = cadence,
                                    isNonDollarPerk = isOngoing,
                                    enrollmentRequired = enrollmentRequired,
                                    howToTriggerSteps = steps,
                                    qualifyingMerchants = merchants,
                                    finePrintGotchas = gotchas,
                                    officialTermsUrl = termsUrl.trim(),
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Save Benefit")
                    }
                }
            }
        }
    }
}
