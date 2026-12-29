package com.recoup.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.state.CustomCardDraft
import com.recoup.app.state.OnboardingCardDraft
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.components.CompactCardChip
import com.recoup.app.ui.components.MiniMetallicCardSwatch
import com.recoup.app.ui.components.formatAnniversaryDate
import com.recoup.app.ui.components.formatCurrency
import com.recoup.app.ui.theme.RecoupTheme

private val ONBOARDING_MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

private val CUSTOM_CARD_PRESETS = listOf(
    Triple(CardFinish.OBSIDIAN, "#1E293B", "#0F172A"),
    Triple(CardFinish.GOLD, "#C9A23F", "#7A5D16"),
    Triple(CardFinish.PLATINUM, "#CBD5E1", "#64748B"),
    Triple(CardFinish.SAPPHIRE, "#1D4ED8", "#0F295C"),
    Triple(CardFinish.EMERALD, "#059669", "#064E3B"),
    Triple(CardFinish.CRIMSON, "#BE123C", "#4C0519"),
    Triple(CardFinish.ROSE_GOLD, "#D98A82", "#7C3F3B"),
)

/**
 * Zero-assumption 2-step onboarding wizard:
 * - Step 1: Search & pick cards from the verified 2026 catalog (with multi-copy Player 2 support
 *   and "+ Add Custom Card" dialog), or skip for now.
 * - Step 2: Optionally customize cardholder profile, renewal anniversary date, AU fee, and
 *   retention credit per card before launching into the dashboard.
 */
@Composable
fun OnboardingScreen(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    var currentStep by remember { mutableStateOf(0) }
    var selectedDrafts by remember { mutableStateOf<List<OnboardingCardDraft>>(emptyList()) }
    var customDrafts by remember { mutableStateOf<List<CustomCardDraft>>(emptyList()) }
    var showCustomCardDialog by remember { mutableStateOf(false) }
    var showAddPersonDialog by remember { mutableStateOf(false) }

    val profiles = remember(state.cardholderProfiles) {
        if (state.cardholderProfiles.isNotEmpty()) {
            state.cardholderProfiles
        } else {
            listOf(CardholderProfile(id = state.defaultCardholderId, name = "Me", isDefault = true))
        }
    }

    val filteredCatalog = remember(state.catalog, state.catalogSearchQuery) {
        val q = state.catalogSearchQuery.trim()
        if (q.isEmpty()) {
            state.catalog
        } else {
            state.catalog.filter { card ->
                card.name.contains(q, ignoreCase = true) ||
                    card.issuer.contains(q, ignoreCase = true) ||
                    card.benefits.any { it.title.contains(q, ignoreCase = true) }
            }
        }
    }

    val totalSelectedCount = selectedDrafts.size + customDrafts.size

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
        ) {
            // Top Wizard Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentStep == 1) {
                        TextButton(
                            onClick = { currentStep = 0 },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.testTag("onboarding_back_button"),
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
                    } else {
                        Text(
                            text = "STEP 1 OF 2",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.gold,
                        )
                    }

                    TextButton(
                        onClick = {
                            actions.completeOnboarding(
                                selectedCards = emptyList(),
                                customCards = emptyList(),
                                skipForNow = true,
                            )
                        },
                        modifier = Modifier.testTag("onboarding_skip_button"),
                    ) {
                        Text(
                            text = "Skip for now",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary,
                        )
                    }
                }

                // 2-segment progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.gold),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (currentStep >= 1) colors.gold else colors.cardBorder),
                    )
                }

                Text(
                    text = if (currentStep == 0) "Pick Your Cards" else "Customize Renewal & Cardholder",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = if (currentStep == 0) {
                        "Choose the cards in your wallet. You can add multiple copies for Player 2 or create a custom card."
                    } else {
                        "Set renewal dates and cardholders so statement credits reset on the right schedule."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }

            // Wizard Step Body
            if (currentStep == 0) {
                StepOnePickCards(
                    searchQuery = state.catalogSearchQuery,
                    onSearchChange = actions::updateCatalogSearch,
                    catalog = filteredCatalog,
                    selectedDrafts = selectedDrafts,
                    customDrafts = customDrafts,
                    onToggleTemplate = { template ->
                        val existingCount = selectedDrafts.count { it.template.id == template.id }
                        selectedDrafts = if (existingCount > 0) {
                            selectedDrafts.filterNot { it.template.id == template.id }
                        } else {
                            selectedDrafts + OnboardingCardDraft(
                                template = template,
                                cardholderId = state.defaultCardholderId,
                                anniversaryMonth = state.referenceDate.monthNumber,
                                anniversaryDay = state.referenceDate.dayOfMonth,
                            )
                        }
                    },
                    onAddAnotherCopy = { template ->
                        val copyNum = selectedDrafts.count { it.template.id == template.id } + 1
                        val p2Id = profiles.firstOrNull { !it.isDefault }?.id ?: state.defaultCardholderId
                        selectedDrafts = selectedDrafts + OnboardingCardDraft(
                            template = template,
                            cardholderId = p2Id,
                            anniversaryMonth = state.referenceDate.monthNumber,
                            anniversaryDay = state.referenceDate.dayOfMonth,
                            customName = "${template.name} (#$copyNum)",
                        )
                    },
                    onOpenCustomCard = { showCustomCardDialog = true },
                    onRemoveCustomDraft = { index ->
                        customDrafts = customDrafts.filterIndexed { i, _ -> i != index }
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                StepTwoCustomizeCards(
                    selectedDrafts = selectedDrafts,
                    customDrafts = customDrafts,
                    profiles = profiles,
                    onUpdateDraft = { index, updated ->
                        selectedDrafts = selectedDrafts.mapIndexed { i, item ->
                            if (i == index) updated else item
                        }
                    },
                    onRemoveDraft = { index ->
                        selectedDrafts = selectedDrafts.filterIndexed { i, _ -> i != index }
                    },
                    onUpdateCustomDraft = { index, updated ->
                        customDrafts = customDrafts.mapIndexed { i, item ->
                            if (i == index) updated else item
                        }
                    },
                    onRemoveCustomDraft = { index ->
                        customDrafts = customDrafts.filterIndexed { i, _ -> i != index }
                    },
                    onAddNewPerson = { showAddPersonDialog = true },
                    modifier = Modifier.weight(1f),
                )
            }

            // Sticky Bottom CTA Footer
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (totalSelectedCount == 0) {
                                "No cards selected"
                            } else {
                                "$totalSelectedCount ${if (totalSelectedCount == 1) "card" else "cards"} selected"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary,
                        )
                        val totalFees = selectedDrafts.sumOf {
                            (it.template.annualFee + it.authorizedUserFee - it.retentionOfferCredit).coerceAtLeast(0.0)
                        } + customDrafts.sumOf {
                            (it.annualFee + it.authorizedUserFee - it.retentionOfferCredit).coerceAtLeast(0.0)
                        }
                        if (totalSelectedCount > 0) {
                            Text(
                                text = "${formatCurrency(totalFees)}/yr total fees",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }

                    if (currentStep == 0) {
                        Button(
                            onClick = { currentStep = 1 },
                            enabled = totalSelectedCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (colors.isDark) colors.gold else colors.sapphire,
                                contentColor = if (colors.isDark) Color(0xFF14110A) else Color.White,
                            ),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("onboarding_continue_button"),
                        ) {
                            Text(
                                text = "Continue",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                actions.completeOnboarding(
                                    selectedCards = selectedDrafts,
                                    customCards = customDrafts,
                                    skipForNow = false,
                                )
                            },
                            enabled = totalSelectedCount > 0,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = Color(0xFF041C0E),
                            ),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("onboarding_start_tracking_button"),
                        ) {
                            Text(
                                text = "Start Tracking",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomCardDialog) {
        OnboardingCustomCardDialog(
            defaultCardholderId = state.defaultCardholderId,
            defaultMonth = state.referenceDate.monthNumber,
            defaultDay = state.referenceDate.dayOfMonth,
            onDismiss = { showCustomCardDialog = false },
            onSave = { draft ->
                customDrafts = customDrafts + draft
                showCustomCardDialog = false
            },
        )
    }

    if (showAddPersonDialog) {
        AddCardholderDialog(
            onDismiss = { showAddPersonDialog = false },
            onAdd = { name ->
                actions.addCardholderProfile(name)
                showAddPersonDialog = false
            },
        )
    }
}

@Composable
private fun StepOnePickCards(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    catalog: List<CardTemplate>,
    selectedDrafts: List<OnboardingCardDraft>,
    customDrafts: List<CustomCardDraft>,
    onToggleTemplate: (CardTemplate) -> Unit,
    onAddAnotherCopy: (CardTemplate) -> Unit,
    onOpenCustomCard: () -> Unit,
    onRemoveCustomDraft: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "search_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search cards, issuers, or credits...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textMuted,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.textMuted,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (colors.isDark) colors.gold else colors.sapphire,
                        unfocusedBorderColor = colors.cardBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_search"),
                )

                OutlinedButton(
                    onClick = onOpenCustomCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (colors.isDark) colors.goldSoft else colors.sapphire,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_add_custom_card"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Custom Card",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        if (customDrafts.isNotEmpty()) {
            item(key = "custom_header") {
                Text(
                    text = "CUSTOM CARDS ADDED",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textMuted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            itemsIndexed(customDrafts, key = { idx, item -> "custom_${idx}_${item.name}" }) { index, custom ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.goldContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, colors.gold),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MiniMetallicCardSwatch(
                            accentColorHex = custom.accentColorHex,
                            secondaryColorHex = custom.secondaryColorHex,
                            finish = custom.finish,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = custom.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "${custom.issuer} • ${formatCurrency(custom.annualFee)}/yr",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { onRemoveCustomDraft(index) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove custom card",
                                tint = colors.coral,
                            )
                        }
                    }
                }
            }
        }

        item(key = "catalog_header") {
            Text(
                text = "2026 VERIFIED CATALOG (${catalog.size})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        items(catalog, key = { it.id }) { template ->
            val copyCount = selectedDrafts.count { it.template.id == template.id }
            val isSelected = copyCount > 0

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactCardChip(
                    template = template,
                    isSelected = isSelected,
                    onClick = { onToggleTemplate(template) },
                    modifier = Modifier.testTag("onboarding_card_${template.id}"),
                )

                if (isSelected) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (copyCount > 1) "$copyCount copies selected (e.g. Me + Player 2)" else "Selected for your wallet",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.gold,
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.cardBorder, RoundedCornerShape(50))
                                .clickable { onAddAnotherCopy(template) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Add another copy",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "+ Add 2nd copy (P2)",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun StepTwoCustomizeCards(
    selectedDrafts: List<OnboardingCardDraft>,
    customDrafts: List<CustomCardDraft>,
    profiles: List<CardholderProfile>,
    onUpdateDraft: (Int, OnboardingCardDraft) -> Unit,
    onRemoveDraft: (Int) -> Unit,
    onUpdateCustomDraft: (Int, CustomCardDraft) -> Unit,
    onRemoveCustomDraft: (Int) -> Unit,
    onAddNewPerson: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(selectedDrafts, key = { idx, draft -> "draft_${idx}_${draft.template.id}" }) { index, draft ->
            CustomizeCardDraftItem(
                title = draft.customName,
                issuer = draft.template.issuer,
                accentColorHex = draft.template.accentColorHex,
                secondaryColorHex = draft.template.secondaryColorHex,
                finish = draft.template.cardFinish,
                baseAnnualFee = draft.template.annualFee,
                authorizedUserFee = draft.authorizedUserFee,
                retentionOfferCredit = draft.retentionOfferCredit,
                cardholderId = draft.cardholderId,
                anniversaryMonth = draft.anniversaryMonth,
                anniversaryDay = draft.anniversaryDay,
                profiles = profiles,
                onNameChange = { onUpdateDraft(index, draft.copy(customName = it)) },
                onCardholderChange = { onUpdateDraft(index, draft.copy(cardholderId = it)) },
                onAnniversaryChange = { m, d ->
                    onUpdateDraft(index, draft.copy(anniversaryMonth = m, anniversaryDay = d))
                },
                onAuFeeChange = { onUpdateDraft(index, draft.copy(authorizedUserFee = it)) },
                onRetentionChange = { onUpdateDraft(index, draft.copy(retentionOfferCredit = it)) },
                onAddNewPerson = onAddNewPerson,
                onRemove = { onRemoveDraft(index) },
            )
        }

        itemsIndexed(customDrafts, key = { idx, draft -> "custom_step2_${idx}_${draft.name}" }) { index, draft ->
            CustomizeCardDraftItem(
                title = draft.name,
                issuer = draft.issuer,
                accentColorHex = draft.accentColorHex,
                secondaryColorHex = draft.secondaryColorHex,
                finish = draft.finish,
                baseAnnualFee = draft.annualFee,
                authorizedUserFee = draft.authorizedUserFee,
                retentionOfferCredit = draft.retentionOfferCredit,
                cardholderId = draft.cardholderId,
                anniversaryMonth = draft.anniversaryMonth,
                anniversaryDay = draft.anniversaryDay,
                profiles = profiles,
                onNameChange = { onUpdateCustomDraft(index, draft.copy(name = it)) },
                onCardholderChange = { onUpdateCustomDraft(index, draft.copy(cardholderId = it)) },
                onAnniversaryChange = { m, d ->
                    onUpdateCustomDraft(index, draft.copy(anniversaryMonth = m, anniversaryDay = d))
                },
                onAuFeeChange = { onUpdateCustomDraft(index, draft.copy(authorizedUserFee = it)) },
                onRetentionChange = { onUpdateCustomDraft(index, draft.copy(retentionOfferCredit = it)) },
                onAddNewPerson = onAddNewPerson,
                onRemove = { onRemoveCustomDraft(index) },
            )
        }

        item(key = "step2_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun CustomizeCardDraftItem(
    title: String,
    issuer: String,
    accentColorHex: String,
    secondaryColorHex: String,
    finish: CardFinish,
    baseAnnualFee: Double,
    authorizedUserFee: Double,
    retentionOfferCredit: Double,
    cardholderId: String,
    anniversaryMonth: Int,
    anniversaryDay: Int,
    profiles: List<CardholderProfile>,
    onNameChange: (String) -> Unit,
    onCardholderChange: (String) -> Unit,
    onAnniversaryChange: (Int, Int) -> Unit,
    onAuFeeChange: (Double) -> Unit,
    onRetentionChange: (Double) -> Unit,
    onAddNewPerson: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = RecoupTheme.colors
    var showAdvancedFees by remember { mutableStateOf(authorizedUserFee > 0.0 || retentionOfferCredit > 0.0) }
    var auText by remember(authorizedUserFee) {
        mutableStateOf(if (authorizedUserFee > 0.0) authorizedUserFee.toInt().toString() else "")
    }
    var retentionText by remember(retentionOfferCredit) {
        mutableStateOf(if (retentionOfferCredit > 0.0) retentionOfferCredit.toInt().toString() else "")
    }
    val effectiveFee = (baseAnnualFee + authorizedUserFee - retentionOfferCredit).coerceAtLeast(0.0)

    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiniMetallicCardSwatch(
                    accentColorHex = accentColorHex,
                    secondaryColorHex = secondaryColorHex,
                    finish = finish,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$issuer • Effective ${formatCurrency(effectiveFee)}/yr",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.gold,
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove card",
                        tint = colors.textMuted,
                    )
                }
            }

            // Cardholder selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Cardholder",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    profiles.forEach { profile ->
                        val selected = cardholderId == profile.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) {
                                        if (colors.isDark) colors.gold else colors.sapphire
                                    } else {
                                        colors.subtleSurface
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (selected) Color.Transparent else colors.cardBorder,
                                    RoundedCornerShape(50),
                                )
                                .clickable { onCardholderChange(profile.id) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) {
                                    if (colors.isDark) Color(0xFF14110A) else Color.White
                                } else {
                                    colors.textSecondary
                                },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.subtleSurface)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(50))
                            .clickable(onClick = onAddNewPerson)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "Add new person",
                            tint = colors.gold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "New Person",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                        )
                    }
                }
            }

            // Anniversary Month & Day stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Renewal Anniversary",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = formatAnniversaryDate(anniversaryMonth, anniversaryDay),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactStepper(
                        label = ONBOARDING_MONTH_NAMES[(anniversaryMonth - 1).coerceIn(0, 11)],
                        onDecrement = {
                            val nextM = if (anniversaryMonth <= 1) 12 else anniversaryMonth - 1
                            val maxD = maxDaysForMonth(nextM)
                            onAnniversaryChange(nextM, anniversaryDay.coerceAtMost(maxD))
                        },
                        onIncrement = {
                            val nextM = if (anniversaryMonth >= 12) 1 else anniversaryMonth + 1
                            val maxD = maxDaysForMonth(nextM)
                            onAnniversaryChange(nextM, anniversaryDay.coerceAtMost(maxD))
                        },
                    )
                    CompactStepper(
                        label = "$anniversaryDay",
                        onDecrement = {
                            val maxD = maxDaysForMonth(anniversaryMonth)
                            val nextD = if (anniversaryDay <= 1) maxD else anniversaryDay - 1
                            onAnniversaryChange(anniversaryMonth, nextD)
                        },
                        onIncrement = {
                            val maxD = maxDaysForMonth(anniversaryMonth)
                            val nextD = if (anniversaryDay >= maxD) 1 else anniversaryDay + 1
                            onAnniversaryChange(anniversaryMonth, nextD)
                        },
                    )
                }
            }

            // Expandable Nickname, AU Fee, and Retention Offer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showAdvancedFees = !showAdvancedFees }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nickname, AU Fee & Retention Credit (Optional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Icon(
                    imageVector = if (showAdvancedFees) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle fee options",
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (showAdvancedFees) {
                OutlinedTextField(
                    value = title,
                    onValueChange = onNameChange,
                    label = { Text("Card Nickname") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = auText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            auText = clean
                            onAuFeeChange(clean.toDoubleOrNull() ?: 0.0)
                        },
                        label = { Text("AU Fee ($)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = retentionText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() || it == '.' }
                            retentionText = clean
                            onRetentionChange(clean.toDoubleOrNull() ?: 0.0)
                        },
                        label = { Text("Retention ($)") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactStepper(
    label: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val colors = RecoupTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.subtleSurface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onDecrement,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "Previous",
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        IconButton(
            onClick = onIncrement,
            modifier = Modifier.size(30.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Next",
                tint = colors.textSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun OnboardingCustomCardDialog(
    defaultCardholderId: String,
    defaultMonth: Int,
    defaultDay: Int,
    onDismiss: () -> Unit,
    onSave: (CustomCardDraft) -> Unit,
) {
    val colors = RecoupTheme.colors
    var name by remember { mutableStateOf("") }
    var issuer by remember { mutableStateOf("") }
    var annualFeeText by remember { mutableStateOf("95") }
    var selectedPresetIdx by remember { mutableStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Add Custom Card",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.coral,
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text("Card Name") },
                    placeholder = { Text("e.g. Ritz-Carlton Visa Infinite") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = issuer,
                    onValueChange = {
                        issuer = it
                        errorText = null
                    },
                    label = { Text("Issuer") },
                    placeholder = { Text("e.g. Chase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = annualFeeText,
                    onValueChange = { raw ->
                        annualFeeText = raw.filter { it.isDigit() || it == '.' }
                    },
                    label = { Text("Annual Fee ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = "Metallic Finish",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CUSTOM_CARD_PRESETS.forEachIndexed { idx, (finish, primaryHex, secondaryHex) ->
                        val isSelected = idx == selectedPresetIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) colors.gold else colors.cardBorder,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { selectedPresetIdx = idx }
                                .padding(3.dp),
                        ) {
                            MiniMetallicCardSwatch(
                                accentColorHex = primaryHex,
                                secondaryColorHex = secondaryHex,
                                finish = finish,
                                width = 44.dp,
                                height = 28.dp,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val trimmedIssuer = issuer.trim().ifEmpty { "Custom Issuer" }
                    val fee = annualFeeText.toDoubleOrNull() ?: 0.0
                    if (trimmedName.isEmpty()) {
                        errorText = "Please enter a card name."
                    } else {
                        val (finish, primaryHex, secondaryHex) = CUSTOM_CARD_PRESETS[selectedPresetIdx]
                        onSave(
                            CustomCardDraft(
                                name = trimmedName,
                                issuer = trimmedIssuer,
                                annualFee = fee.coerceAtLeast(0.0),
                                cardholderId = defaultCardholderId,
                                anniversaryMonth = defaultMonth,
                                anniversaryDay = defaultDay,
                                accentColorHex = primaryHex,
                                secondaryColorHex = secondaryHex,
                                finish = finish,
                            ),
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (colors.isDark) colors.gold else colors.sapphire,
                    contentColor = if (colors.isDark) Color(0xFF14110A) else Color.White,
                ),
            ) {
                Text("Add Card")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun AddCardholderDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
) {
    val colors = RecoupTheme.colors
    var personName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = "Add Household Member",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
            )
        },
        text = {
            OutlinedTextField(
                value = personName,
                onValueChange = { personName = it },
                label = { Text("Name") },
                placeholder = { Text("e.g. Player 2, Partner") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = personName.trim()
                    if (trimmed.isNotEmpty()) onAdd(trimmed)
                },
                enabled = personName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (colors.isDark) colors.gold else colors.sapphire,
                    contentColor = if (colors.isDark) Color(0xFF14110A) else Color.White,
                ),
            ) {
                Text("Add Person")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        },
    )
}

private fun maxDaysForMonth(month: Int): Int = when (month) {
    2 -> 28
    4, 6, 9, 11 -> 30
    else -> 31
}
