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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.LaunchedEffect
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
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.components.CadenceBadge
import com.recoup.app.ui.components.UrgencyBadge
import com.recoup.app.ui.components.formatCurrency
import com.recoup.app.ui.components.formatDaysRemaining
import com.recoup.app.ui.components.formatMonthDay
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BenefitDetailSheet(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val status = state.selectedBenefitStatus ?: return
    val ref = state.selectedBenefitRef ?: return
    val colors = RecoupTheme.colors
    val benefit = status.benefit
    val userCardId = ref.userCardId

    val ownerCard = remember(state.portfolio.cardScorecards, userCardId) {
        state.portfolio.cardScorecards.firstOrNull { it.userCard.id == userCardId }?.userCard
    }
    val isCustomBenefit = remember(ownerCard, benefit.id) {
        ownerCard?.customBenefits?.any { it.id == benefit.id } == true
    }
    val existingOverride = ownerCard?.benefitOverrides?.get(benefit.id)
    val isDollarCredit = !benefit.isNonDollarPerk && status.faceAllowance > 0.0

    val multiYearCadence = benefit.cadence as? BenefitCadence.MultiYear
    val cycleYears = multiYearCadence?.cycleYears?.coerceAtLeast(1) ?: 1
    val isAmortizedMultiYear = multiYearCadence != null && state.settings.amortizeMultiYearCredits
    val inputAllowance = if (isDollarCredit) {
        status.currentPeriod.totalAllowance.takeIf { it > 0.0 } ?: status.faceAllowance
    } else {
        0.0
    }
    val inputUsed = if (isAmortizedMultiYear) {
        (status.faceUsed * cycleYears).coerceAtMost(inputAllowance)
    } else {
        status.faceUsed
    }

    var amountInput by remember(userCardId, benefit.id, inputUsed) {
        mutableStateOf(
            if (inputUsed > 0.0) formatPlainNumber(inputUsed) else "",
        )
    }
    var usageNoteInput by remember(userCardId, benefit.id) {
        mutableStateOf("")
    }

    val initialValuationText = remember(userCardId, benefit.id, existingOverride?.personalValuationOverride, status.trueValueMax) {
        val explicit = existingOverride?.personalValuationOverride
        when {
            explicit != null -> formatPlainNumber(explicit)
            !isDollarCredit && status.trueValueMax > 0.0 -> formatPlainNumber(status.trueValueMax)
            isDollarCredit && abs(status.trueValueMax - status.faceAllowance) > 0.01 -> {
                val restored = if (isAmortizedMultiYear) status.trueValueMax * cycleYears else status.trueValueMax
                formatPlainNumber(restored)
            }
            else -> ""
        }
    }
    var valuationInput by remember(userCardId, benefit.id) { mutableStateOf(initialValuationText) }
    var notesInput by remember(userCardId, benefit.id) { mutableStateOf(status.personalNotes) }
    var usageSavedHint by remember(userCardId, benefit.id) { mutableStateOf<String?>(null) }
    var valuationSavedHint by remember(userCardId, benefit.id) { mutableStateOf<String?>(null) }
    var showDeleteCustomConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(inputUsed) {
        amountInput = if (inputUsed > 0.0) formatPlainNumber(inputUsed) else ""
    }
    LaunchedEffect(status.personalNotes) {
        notesInput = status.personalNotes
    }

    val parsedValuation = valuationInput.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.coerceAtLeast(0.0)
    val effectiveCycleTrueMax = when {
        parsedValuation != null -> parsedValuation
        isDollarCredit -> inputAllowance
        else -> 0.0
    }
    val effectiveTrueMax = if (isAmortizedMultiYear) {
        effectiveCycleTrueMax / cycleYears
    } else {
        effectiveCycleTrueMax
    }
    val liveProjectedTrueUsed = when {
        isDollarCredit && status.faceAllowance > 0.0 ->
            effectiveTrueMax * (status.faceUsed / status.faceAllowance).coerceIn(0.0, 1.0)
        !isDollarCredit -> effectiveTrueMax
        else -> 0.0
    }

    Dialog(
        onDismissRequest = actions::closeBenefitDetail,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = colors.background,
            border = BorderStroke(1.dp, colors.cardBorder),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Sheet Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val cardBadge = state.selectedBenefitCardName?.takeIf { it.isNotBlank() }
                        ?: ownerCard?.customName
                        ?: "Card Benefit"
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(50))
                            .background(colors.goldContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = cardBadge.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        onClick = actions::closeBenefitDetail,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Close",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                    }
                }
                HorizontalDivider(color = colors.divider)

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Title, badges, exact period dates & short summary
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = benefit.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CadenceBadge(label = benefit.cadence.shortLabel())
                            CadenceBadge(label = benefit.category.displayName)
                            if (isDollarCredit) {
                                UrgencyBadge(
                                    daysRemaining = status.daysRemaining,
                                    isFullyUsed = status.isFullyUsed,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.sapphireContainer)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Ongoing Perk",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.sapphire,
                                    )
                                }
                            }
                        }

                        // Exact period dates + live countdown
                        val periodLine = if (isDollarCredit) {
                            val startText = formatMonthDay(status.currentPeriod.startDate)
                            val endText = formatMonthDay(status.currentPeriod.endDate)
                            val countdown = formatDaysRemaining(status.daysRemaining)
                            "$startText – $endText • $countdown (${status.currentPeriod.label})"
                        } else {
                            "Active Year-Round • ${status.currentPeriod.label}"
                        }
                        Text(
                            text = periodLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (status.isExpiringSoon && isDollarCredit) colors.coral else colors.textSecondary,
                        )

                        if (benefit.shortSummary.isNotBlank()) {
                            Text(
                                text = benefit.shortSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    // Enrollment Action Panel (prominent when enrollmentRequired)
                    if (benefit.enrollmentRequired) {
                        val enrolled = status.isEnrolled
                        val bannerBg = if (enrolled) colors.emeraldContainer else colors.amberContainer
                        val bannerFg = if (enrolled) colors.emerald else colors.amber

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = bannerBg,
                            border = BorderStroke(1.dp, bannerFg.copy(alpha = 0.40f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (enrolled) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = bannerFg,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = if (enrolled) {
                                                    "Enrolled in Issuer Portal"
                                                } else {
                                                    "Action Required: Enroll Before Spending"
                                                },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = bannerFg,
                                            )
                                            Text(
                                                text = if (enrolled) {
                                                    "You marked this benefit as enrolled."
                                                } else {
                                                    "Enroll in your issuer portal first so qualifying charges trigger the credit."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textPrimary,
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Switch(
                                        checked = enrolled,
                                        onCheckedChange = { checked ->
                                            actions.toggleBenefitEnrolled(userCardId, benefit.id, checked)
                                        },
                                    )
                                }

                                if (!benefit.enrollmentUrl.isNullOrBlank()) {
                                    Button(
                                        onClick = { actions.openExternalUrl(benefit.enrollmentUrl) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = bannerFg,
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open Enrollment Portal")
                                    }
                                }
                            }
                        }
                    }

                    // Interactive Usage Panel (for dollar credits)
                    if (isDollarCredit) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Period Usage",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                    )
                                    Text(
                                        text = "${formatCurrency(status.faceUsed, showCents = status.faceUsed % 1.0 != 0.0)} / ${formatCurrency(status.faceAllowance, showCents = status.faceAllowance % 1.0 != 0.0)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (status.isFullyUsed) colors.emerald else colors.gold,
                                    )
                                }

                                // Progress track
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(colors.subtleSurface),
                                ) {
                                    if (status.progressFraction > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(status.progressFraction.coerceAtLeast(0.03f))
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(if (status.isFullyUsed) colors.emerald else colors.gold),
                                        )
                                    }
                                }

                                Text(
                                    text = if (status.isFullyUsed) {
                                        "Fully used for ${status.currentPeriod.label}"
                                    } else {
                                        "${formatCurrency(status.faceRemaining, showCents = status.faceRemaining % 1.0 != 0.0)} remaining in ${status.currentPeriod.label}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                )

                                // Quick 1-tap Mark Fully Used / Reset to $0
                                Button(
                                    onClick = {
                                        actions.quickToggleBenefitUsed(userCardId, benefit.id)
                                        usageSavedHint = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (status.isFullyUsed) colors.subtleSurface else colors.emerald,
                                        contentColor = if (status.isFullyUsed) colors.textPrimary else Color.White,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = if (status.isFullyUsed) Icons.Rounded.RestartAlt else Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (status.isFullyUsed) "Reset to $0" else "Mark Fully Used",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }

                                HorizontalDivider(color = colors.divider)

                                // Partial Amount Entry + Quick Step Chips
                                Text(
                                    text = if (isAmortizedMultiYear) {
                                        "Log Full-Cycle Amount (${formatCurrency(inputAllowance)} / ${cycleYears}yr, amortized ${formatCurrency(status.faceAllowance)}/yr)"
                                    } else {
                                        "Log Partial or Exact Amount"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val steps = listOf(
                                        "25%" to 0.25,
                                        "50%" to 0.50,
                                        "75%" to 0.75,
                                        "Full" to 1.0,
                                    )
                                    steps.forEach { (label, factor) ->
                                        val stepAmount = inputAllowance * factor
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.subtleSurface)
                                                .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    amountInput = formatPlainNumber(stepAmount)
                                                    usageSavedHint = null
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.textPrimary,
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = amountInput,
                                    onValueChange = {
                                        amountInput = sanitizeDecimalInput(it)
                                        usageSavedHint = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = {
                                        Text(
                                            if (isAmortizedMultiYear) {
                                                "Full-Cycle Amount Used ($)"
                                            } else {
                                                "Amount Used ($)"
                                            },
                                        )
                                    },
                                    placeholder = { Text("0 to ${formatPlainNumber(inputAllowance)}") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                )

                                OutlinedTextField(
                                    value = usageNoteInput,
                                    onValueChange = { usageNoteInput = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Redemption Note (optional)") },
                                    placeholder = { Text("e.g. Uber Eats order, Delta seat selection") },
                                    shape = RoundedCornerShape(12.dp),
                                )

                                if (usageSavedHint != null) {
                                    Text(
                                        text = usageSavedHint!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.emerald,
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        val parsed = amountInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                        actions.setBenefitAmountUsed(
                                            userCardId = userCardId,
                                            benefitId = benefit.id,
                                            amountUsed = parsed,
                                            note = usageNoteInput.trim(),
                                        )
                                        usageNoteInput = ""
                                        usageSavedHint = "Usage saved (${formatCurrency(parsed, showCents = parsed % 1.0 != 0.0)})"
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text(
                                        text = "Save Usage",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    // Personal Valuation & Notes Panel
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Personal Valuation & Notes",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "How much is this credit actually worth to you? Leave blank to use face value; ongoing perks default to $0.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )

                            // Quick valuation presets
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (isDollarCredit) {
                                    ValuationPresetChip(
                                        label = "Face",
                                        onClick = {
                                            valuationInput = ""
                                            valuationSavedHint = null
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ValuationPresetChip(
                                        label = "75%",
                                        onClick = {
                                            valuationInput = formatPlainNumber(inputAllowance * 0.75)
                                            valuationSavedHint = null
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ValuationPresetChip(
                                        label = "50%",
                                        onClick = {
                                            valuationInput = formatPlainNumber(inputAllowance * 0.50)
                                            valuationSavedHint = null
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ValuationPresetChip(
                                        label = "$0",
                                        onClick = {
                                            valuationInput = "0"
                                            valuationSavedHint = null
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    listOf(0.0, 50.0, 100.0, 200.0).forEach { preset ->
                                        ValuationPresetChip(
                                            label = formatCurrency(preset),
                                            onClick = {
                                                valuationInput = formatPlainNumber(preset)
                                                valuationSavedHint = null
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = valuationInput,
                                onValueChange = {
                                    valuationInput = sanitizeDecimalInput(it)
                                    valuationSavedHint = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = {
                                    Text(
                                        when {
                                            isAmortizedMultiYear -> "Personal True Value (Full ${cycleYears}-Yr Cycle, $)"
                                            isDollarCredit -> "Personal True Value per Period ($)"
                                            else -> "Personal Annual True Value ($)"
                                        },
                                    )
                                },
                                placeholder = {
                                    Text(
                                        if (isDollarCredit) {
                                            "Blank = Face Value (${formatCurrency(inputAllowance)})"
                                        } else {
                                            "Default $0"
                                        },
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp),
                            )

                            // Live proportional True Value calculation callout
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.sapphireContainer,
                                border = BorderStroke(1.dp, colors.sapphire.copy(alpha = 0.30f)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = when {
                                            isAmortizedMultiYear ->
                                                "Live Annualized True Value: ${formatCurrency(liveProjectedTrueUsed, showCents = liveProjectedTrueUsed % 1.0 != 0.0)}/yr of ${formatCurrency(effectiveTrueMax, showCents = effectiveTrueMax % 1.0 != 0.0)}/yr"
                                            isDollarCredit ->
                                                "Live True Value Recouped: ${formatCurrency(liveProjectedTrueUsed, showCents = liveProjectedTrueUsed % 1.0 != 0.0)} of ${formatCurrency(effectiveTrueMax, showCents = effectiveTrueMax % 1.0 != 0.0)}"
                                            else ->
                                                "Annual True Value Counted: ${formatCurrency(liveProjectedTrueUsed)}"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.sapphire,
                                    )
                                    if (isDollarCredit) {
                                        Text(
                                            text = "Scales proportionally with your current period usage (${(status.progressFraction * 100).toInt()}% used).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = notesInput,
                                onValueChange = {
                                    notesInput = it
                                    valuationSavedHint = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 4,
                                label = { Text("Personal Notes") },
                                placeholder = { Text("Store strategy notes, airline selection, or reminders...") },
                                shape = RoundedCornerShape(12.dp),
                            )

                            if (valuationSavedHint != null) {
                                Text(
                                    text = valuationSavedHint!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.emerald,
                                )
                            }

                            Button(
                                onClick = {
                                    actions.updateBenefitValuationAndNotes(
                                        userCardId = userCardId,
                                        benefitId = benefit.id,
                                        personalValuation = parsedValuation,
                                        personalNotes = notesInput.trim(),
                                    )
                                    valuationSavedHint = "Valuation & notes saved"
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "Save Notes & Valuation",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }

                    // Practical "How to Trigger It" Guide
                    if (benefit.howToTriggerSteps.isNotEmpty() || benefit.qualifyingMerchants.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "How to Trigger It",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )

                                benefit.howToTriggerSteps.forEachIndexed { idx, step ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.subtleSurface)
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(if (colors.isDark) colors.goldContainer else colors.sapphireContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (colors.isDark) colors.gold else colors.sapphire,
                                            )
                                        }
                                        Text(
                                            text = step,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                if (benefit.qualifyingMerchants.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Qualifying Merchants & Partners",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textSecondary,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            benefit.qualifyingMerchants.forEach { merchant ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(colors.subtleSurface)
                                                        .border(1.dp, colors.cardBorder, RoundedCornerShape(50))
                                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                                ) {
                                                    Text(
                                                        text = merchant,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.textPrimary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Fine Print, Exclusions & Gotchas
                    if (benefit.finePrintGotchas.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.amberContainer,
                            border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.42f)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = colors.amber,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "Fine Print, Exclusions & Gotchas",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colors.amber,
                                    )
                                }

                                benefit.finePrintGotchas.forEach { gotcha ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = "•",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.coral,
                                        )
                                        Text(
                                            text = gotcha,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Official Issuer Links
                    if (benefit.officialTermsUrl.isNotBlank() || !benefit.enrollmentUrl.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Official Issuer Links",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                if (benefit.officialTermsUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { actions.openExternalUrl(benefit.officialTermsUrl) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("View Official Issuer Terms")
                                    }
                                }
                                if (!benefit.enrollmentUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { actions.openExternalUrl(benefit.enrollmentUrl) },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Open Enrollment Page")
                                    }
                                }
                            }
                        }
                    }

                    // Past Redemption History
                    if (isDollarCredit || status.pastRedemptions.isNotEmpty()) {
                        val sortedHistory = remember(status.pastRedemptions) {
                            status.pastRedemptions.sortedByDescending { it.usedAtIsoDate }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Past Redemption History (${sortedHistory.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary,
                                    )
                                }

                                if (sortedHistory.isEmpty()) {
                                    Text(
                                        text = "No redemptions logged yet for this benefit.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted,
                                    )
                                } else {
                                    sortedHistory.forEach { record ->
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
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = formatCurrency(
                                                            record.amountUsed,
                                                            showCents = record.amountUsed % 1.0 != 0.0,
                                                        ),
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = colors.emerald,
                                                    )
                                                    Text(
                                                        text = "${record.usedAtIsoDate} • ${record.periodKey}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.textSecondary,
                                                    )
                                                }
                                                if (record.note.isNotBlank()) {
                                                    Text(
                                                        text = record.note,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = colors.textPrimary,
                                                    )
                                                }
                                            }
                                            TextButton(
                                                onClick = { actions.deleteRedemptionRecord(record.id) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = "Delete redemption",
                                                    tint = colors.coral,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = "Delete",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.coral,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Manage Perk Footer
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Manage Benefit",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textSecondary,
                            )

                            OutlinedButton(
                                onClick = {
                                    actions.setBenefitHidden(userCardId, benefit.id, true)
                                    actions.closeBenefitDetail()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hide Benefit from Card")
                            }

                            if (isCustomBenefit) {
                                Button(
                                    onClick = { showDeleteCustomConfirm = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.coral,
                                        contentColor = Color.White,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete Custom Benefit")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showDeleteCustomConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteCustomConfirm = false },
            title = { Text("Delete Custom Benefit?") },
            text = { Text("Permanently remove \"${benefit.title}\" and its history from this card?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteCustomConfirm = false
                        actions.deleteCustomBenefit(userCardId, benefit.id)
                        actions.closeBenefitDetail()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteCustomConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ValuationPresetChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}
