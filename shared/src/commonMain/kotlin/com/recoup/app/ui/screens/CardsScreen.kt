package com.recoup.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.recoup.app.domain.model.CardFinish
import com.recoup.app.domain.model.CardTemplate
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.state.CustomCardDraft
import com.recoup.app.state.OnboardingCardDraft
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.components.CardholderFilterRow
import com.recoup.app.ui.components.CompactCardChip
import com.recoup.app.ui.components.MetallicCardView
import com.recoup.app.ui.components.MiniMetallicCardSwatch
import com.recoup.app.ui.components.formatAnniversaryDate
import com.recoup.app.ui.components.formatCurrency
import com.recoup.app.ui.theme.RecoupTheme
import kotlin.math.abs
import kotlin.math.roundToLong

private val MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
)

private data class CardStylePreset(
    val label: String,
    val finish: CardFinish,
    val primaryHex: String,
    val secondaryHex: String,
)

private val CARD_STYLE_PRESETS = listOf(
    CardStylePreset("Obsidian", CardFinish.OBSIDIAN, "#141824", "#2B3447"),
    CardStylePreset("Platinum", CardFinish.PLATINUM, "#CBD5E1", "#64748B"),
    CardStylePreset("Gold", CardFinish.GOLD, "#C9A227", "#7A5B10"),
    CardStylePreset("Rose Gold", CardFinish.ROSE_GOLD, "#D4968A", "#7A4842"),
    CardStylePreset("Sapphire", CardFinish.SAPPHIRE, "#0B1F4B", "#1D4ED8"),
    CardStylePreset("Emerald", CardFinish.EMERALD, "#064E3B", "#10B981"),
    CardStylePreset("Crimson", CardFinish.CRIMSON, "#7F1D1D", "#DC2626"),
    CardStylePreset("Titanium", CardFinish.TITANIUM, "#334155", "#94A3B8"),
    CardStylePreset("Cobalt", CardFinish.COBALT, "#1E3A8A", "#3B82F6"),
    CardStylePreset("Pearl", CardFinish.PEARL, "#E2E8F0", "#94A3B8"),
)

private enum class AddCardTab {
    FROM_CATALOG,
    CUSTOM_CARD,
}

@Composable
fun CardsScreen(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors
    var showTrueValue by remember { mutableStateOf(false) }
    var showAddCardDialog by remember { mutableStateOf(false) }

    val scorecards = state.portfolio.cardScorecards

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header row: "Your Cards" + "+ Add Card" CTA
            item(key = "cards_header") {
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
                            text = "Your Cards",
                            style = MaterialTheme.typography.headlineLarge,
                            color = colors.textPrimary,
                        )
                        val countLabel = if (scorecards.size == 1) "1 card" else "${scorecards.size} cards"
                        val totalFees = formatCurrency(state.portfolio.totalEffectiveAnnualFees)
                        Text(
                            text = "$countLabel • $totalFees effective annual fees",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = { showAddCardDialog = true },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
                        Text(
                            text = "Add Card",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // Cardholder filter row + Face Value / True Value toggle
            item(key = "cards_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.cardholderProfiles.isNotEmpty()) {
                        CardholderFilterRow(
                            profiles = state.cardholderProfiles,
                            selectedId = state.selectedCardholderFilterId,
                            onSelect = actions::selectCardholderFilter,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Card Valuation Display",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                        )

                        ValuationModeToggle(
                            showTrueValue = showTrueValue,
                            onSelectTrueValue = { showTrueValue = it },
                        )
                    }
                }
            }

            // Empty state or MetallicCardView wallet stack
            if (scorecards.isEmpty()) {
                item(key = "cards_empty") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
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
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.goldContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreditCard,
                                    contentDescription = null,
                                    tint = colors.gold,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = if (state.selectedCardholderFilterId != null) {
                                    "No cards for this cardholder"
                                } else {
                                    "Your wallet is empty"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "Add cards from the curated 2026 catalog or create a custom card to track credits and annual fee recoupment.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { showAddCardDialog = true },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(text = "+ Add Your First Card")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = scorecards,
                    key = { it.userCard.id },
                ) { scorecard ->
                    MetallicCardView(
                        scorecard = scorecard,
                        cardholderName = state.cardholderNamesById[scorecard.userCard.cardholderId],
                        showTrueValue = showTrueValue,
                        onClick = { actions.openCardDetail(scorecard.userCard.id) },
                    )
                }
            }

            item(key = "cards_bottom_spacer") {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }

    if (showAddCardDialog) {
        AddCardModalDialog(
            state = state,
            onAddFromTemplate = { draft ->
                actions.addCardFromTemplate(draft)
                showAddCardDialog = false
            },
            onAddCustomCard = { draft ->
                actions.addCustomCard(draft)
                showAddCardDialog = false
            },
            onDismiss = { showAddCardDialog = false },
        )
    }
}

@Composable
private fun ValuationModeToggle(
    showTrueValue: Boolean,
    onSelectTrueValue: (Boolean) -> Unit,
) {
    val colors = RecoupTheme.colors
    val containerShape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .clip(containerShape)
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, containerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ToggleSegmentChip(
            label = "Face Value",
            selected = !showTrueValue,
            onClick = { onSelectTrueValue(false) },
        )
        ToggleSegmentChip(
            label = "True Value",
            selected = showTrueValue,
            onClick = { onSelectTrueValue(true) },
        )
    }
}

@Composable
private fun ToggleSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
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
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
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
private fun AddCardModalDialog(
    state: RecoupUiState,
    onAddFromTemplate: (OnboardingCardDraft) -> Unit,
    onAddCustomCard: (CustomCardDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RecoupTheme.colors
    var activeTab by remember { mutableStateOf(AddCardTab.FROM_CATALOG) }

    val initialCardholderId = state.selectedCardholderFilterId ?: state.defaultCardholderId
    val defaultMonth = state.referenceDate.monthNumber
    val defaultDay = state.referenceDate.dayOfMonth

    // Catalog tab state
    var searchQuery by remember { mutableStateOf("") }
    var selectedTemplate by remember { mutableStateOf<CardTemplate?>(null) }
    var catalogNickname by remember { mutableStateOf("") }
    var catalogCardholderId by remember { mutableStateOf(initialCardholderId) }
    var catalogMonth by remember { mutableStateOf(defaultMonth) }
    var catalogDayInput by remember { mutableStateOf(defaultDay.toString()) }
    var catalogAuFeeInput by remember { mutableStateOf("0") }
    var catalogRetentionInput by remember { mutableStateOf("0") }

    // Custom card tab state
    var customName by remember { mutableStateOf("") }
    var customIssuer by remember { mutableStateOf("") }
    var customAnnualFeeInput by remember { mutableStateOf("") }
    var customAuFeeInput by remember { mutableStateOf("0") }
    var customRetentionInput by remember { mutableStateOf("0") }
    var customCardholderId by remember { mutableStateOf(initialCardholderId) }
    var customMonth by remember { mutableStateOf(defaultMonth) }
    var customDayInput by remember { mutableStateOf(defaultDay.toString()) }
    var selectedPreset by remember { mutableStateOf(CARD_STYLE_PRESETS.first()) }
    var customValidationError by remember { mutableStateOf<String?>(null) }

    val existingCountsByTemplate = remember(state.portfolio.cardScorecards) {
        state.portfolio.cardScorecards
            .mapNotNull { it.userCard.templateId }
            .groupingBy { it }
            .eachCount()
    }

    val filteredCatalog = remember(state.catalog, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            state.catalog
        } else {
            state.catalog.filter { tpl ->
                tpl.name.lowercase().contains(q) || tpl.issuer.lowercase().contains(q)
            }
        }
    }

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
                // Modal Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Add Card",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                    )
                    TextButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Close",
                            color = colors.textSecondary,
                        )
                    }
                }

                // Tab switcher: From Catalog vs Custom Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ModalTabButton(
                        label = "From Catalog",
                        selected = activeTab == AddCardTab.FROM_CATALOG,
                        onClick = { activeTab = AddCardTab.FROM_CATALOG },
                        modifier = Modifier.weight(1f),
                    )
                    ModalTabButton(
                        label = "Custom Card",
                        selected = activeTab == AddCardTab.CUSTOM_CARD,
                        onClick = { activeTab = AddCardTab.CUSTOM_CARD },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = colors.divider)

                when (activeTab) {
                    AddCardTab.FROM_CATALOG -> {
                        val picked = selectedTemplate
                        if (picked == null) {
                            // Step 1: Search & pick a catalog card
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = { Text("Search catalog cards or issuers...") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = colors.textMuted,
                                        )
                                    },
                                    trailingIcon = if (searchQuery.isNotEmpty()) {
                                        {
                                            TextButton(onClick = { searchQuery = "" }) {
                                                Text("Clear", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                )

                                Text(
                                    text = "Tip: You can add multiple copies of the same card (e.g. for Player 2).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted,
                                )

                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp),
                                ) {
                                    items(
                                        items = filteredCatalog,
                                        key = { it.id },
                                    ) { template ->
                                        val countInWallet = existingCountsByTemplate[template.id] ?: 0
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            CompactCardChip(
                                                template = template,
                                                isSelected = false,
                                                onClick = {
                                                    selectedTemplate = template
                                                    catalogNickname = if (countInWallet > 0) {
                                                        "${template.name} (P${countInWallet + 1})"
                                                    } else {
                                                        template.name
                                                    }
                                                    catalogAuFeeInput = "0"
                                                    catalogRetentionInput = "0"
                                                },
                                            )
                                            if (countInWallet > 0) {
                                                Text(
                                                    text = "Already in wallet (×$countInWallet) — tap to add another copy",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.gold,
                                                    modifier = Modifier.padding(start = 8.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (filteredCatalog.isEmpty()) {
                                        item {
                                            Text(
                                                text = "No catalog cards match \"$searchQuery\". Try the Custom Card tab.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.textSecondary,
                                                modifier = Modifier.padding(vertical = 16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Step 2: Configure picked catalog card
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = { selectedTemplate = null },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Change Card")
                                    }
                                    Text(
                                        text = "${formatCurrency(picked.annualFee)}/yr base fee",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.gold,
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        MiniMetallicCardSwatch(
                                            accentColorHex = picked.accentColorHex,
                                            secondaryColorHex = picked.secondaryColorHex,
                                            finish = picked.cardFinish,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = picked.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.textPrimary,
                                            )
                                            Text(
                                                text = "${picked.issuer} • ${picked.benefits.size} tracked benefits",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary,
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = catalogNickname,
                                    onValueChange = { catalogNickname = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    label = { Text("Card Nickname (optional)") },
                                    placeholder = { Text(picked.name) },
                                    shape = RoundedCornerShape(12.dp),
                                )

                                CardholderSelectorSection(
                                    profiles = state.cardholderProfiles,
                                    selectedId = catalogCardholderId,
                                    onSelect = { catalogCardholderId = it },
                                )

                                AnniversaryDateSection(
                                    selectedMonth = catalogMonth,
                                    dayInput = catalogDayInput,
                                    onSelectMonth = { catalogMonth = it },
                                    onDayInputChange = { catalogDayInput = it },
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedTextField(
                                        value = catalogAuFeeInput,
                                        onValueChange = { catalogAuFeeInput = sanitizeDecimalInput(it) },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        label = { Text("AU Fee ($)") },
                                        supportingText = if (picked.defaultAuFee > 0.0) {
                                            { Text("Typical AU: ${formatCurrency(picked.defaultAuFee)}") }
                                        } else {
                                            null
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                    )

                                    OutlinedTextField(
                                        value = catalogRetentionInput,
                                        onValueChange = { catalogRetentionInput = sanitizeDecimalInput(it) },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        label = { Text("Retention Credit ($)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                }

                                val auFee = catalogAuFeeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                val retention = catalogRetentionInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                val effectiveFee = (picked.annualFee + auFee - retention).coerceAtLeast(0.0)
                                val safeDay = (catalogDayInput.toIntOrNull() ?: defaultDay).coerceIn(1, 31)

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
                                            text = "Effective Fee • Renews ${formatAnniversaryDate(catalogMonth, safeDay)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                        )
                                        Text(
                                            text = "${formatCurrency(effectiveFee)}/yr",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.gold,
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        val finalName = catalogNickname.trim().ifEmpty { picked.name }
                                        onAddFromTemplate(
                                            OnboardingCardDraft(
                                                template = picked,
                                                cardholderId = catalogCardholderId,
                                                anniversaryMonth = catalogMonth,
                                                anniversaryDay = safeDay,
                                                customName = finalName,
                                                authorizedUserFee = auFee,
                                                retentionOfferCredit = retention,
                                            ),
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(
                                        text = "Add Card to Wallet",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }
                    }

                    AddCardTab.CUSTOM_CARD -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Live finish preview
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.cardBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MiniMetallicCardSwatch(
                                        accentColorHex = selectedPreset.primaryHex,
                                        secondaryColorHex = selectedPreset.secondaryHex,
                                        finish = selectedPreset.finish,
                                        width = 58.dp,
                                        height = 38.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = customName.trim().ifEmpty { "Your Custom Card" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val feePreview = customAnnualFeeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                        Text(
                                            text = "${customIssuer.trim().ifEmpty { "Issuer" }} • ${formatCurrency(feePreview)}/yr • ${selectedPreset.label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = customName,
                                onValueChange = {
                                    customName = it
                                    customValidationError = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Card Name *") },
                                placeholder = { Text("e.g. Ritz-Carlton Visa Infinite") },
                                shape = RoundedCornerShape(12.dp),
                            )

                            OutlinedTextField(
                                value = customIssuer,
                                onValueChange = {
                                    customIssuer = it
                                    customValidationError = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Issuer *") },
                                placeholder = { Text("e.g. Chase, Amex, Citi") },
                                shape = RoundedCornerShape(12.dp),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = customAnnualFeeInput,
                                    onValueChange = { customAnnualFeeInput = sanitizeDecimalInput(it) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("Annual Fee ($)") },
                                    placeholder = { Text("450") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                OutlinedTextField(
                                    value = customAuFeeInput,
                                    onValueChange = { customAuFeeInput = sanitizeDecimalInput(it) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("AU Fee ($)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                OutlinedTextField(
                                    value = customRetentionInput,
                                    onValueChange = { customRetentionInput = sanitizeDecimalInput(it) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("Retention ($)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }

                            CardholderSelectorSection(
                                profiles = state.cardholderProfiles,
                                selectedId = customCardholderId,
                                onSelect = { customCardholderId = it },
                            )

                            AnniversaryDateSection(
                                selectedMonth = customMonth,
                                dayInput = customDayInput,
                                onSelectMonth = { customMonth = it },
                                onDayInputChange = { customDayInput = it },
                            )

                            // Metallic finish & color preset picker
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Metallic Finish & Color",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CARD_STYLE_PRESETS.forEach { preset ->
                                        val isPicked = selectedPreset.finish == preset.finish
                                        val borderColor = if (isPicked) colors.gold else colors.cardBorder
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isPicked) colors.goldContainer else colors.surface)
                                                .border(
                                                    width = if (isPicked) 1.5.dp else 1.dp,
                                                    color = borderColor,
                                                    shape = RoundedCornerShape(12.dp),
                                                )
                                                .clickable { selectedPreset = preset }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            MiniMetallicCardSwatch(
                                                accentColorHex = preset.primaryHex,
                                                secondaryColorHex = preset.secondaryHex,
                                                finish = preset.finish,
                                                width = 28.dp,
                                                height = 18.dp,
                                            )
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.textPrimary,
                                            )
                                        }
                                    }
                                }
                            }

                            if (customValidationError != null) {
                                Text(
                                    text = customValidationError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.coral,
                                )
                            }

                            Button(
                                onClick = {
                                    val trimmedName = customName.trim()
                                    val trimmedIssuer = customIssuer.trim()
                                    if (trimmedName.isEmpty()) {
                                        customValidationError = "Please enter a card name."
                                        return@Button
                                    }
                                    if (trimmedIssuer.isEmpty()) {
                                        customValidationError = "Please enter the card issuer."
                                        return@Button
                                    }
                                    val fee = customAnnualFeeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val auFee = customAuFeeInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val retention = customRetentionInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val safeDay = (customDayInput.toIntOrNull() ?: defaultDay).coerceIn(1, 31)

                                    onAddCustomCard(
                                        CustomCardDraft(
                                            name = trimmedName,
                                            issuer = trimmedIssuer,
                                            annualFee = fee,
                                            authorizedUserFee = auFee,
                                            retentionOfferCredit = retention,
                                            cardholderId = customCardholderId,
                                            anniversaryMonth = customMonth,
                                            anniversaryDay = safeDay,
                                            accentColorHex = selectedPreset.primaryHex,
                                            secondaryColorHex = selectedPreset.secondaryHex,
                                            finish = selectedPreset.finish,
                                        ),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = "Add Custom Card",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalTabButton(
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

@Composable
internal fun CardholderSelectorSection(
    profiles: List<CardholderProfile>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val colors = RecoupTheme.colors
    if (profiles.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Cardholder",
            style = MaterialTheme.typography.labelLarge,
            color = colors.textPrimary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            profiles.forEach { profile ->
                val selected = profile.id == selectedId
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
                        .clickable { onSelect(profile.id) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = fg,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AnniversaryDateSection(
    selectedMonth: Int,
    dayInput: String,
    onSelectMonth: (Int) -> Unit,
    onDayInputChange: (String) -> Unit,
) {
    val colors = RecoupTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Anniversary / Renewal Date",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            val safeDay = (dayInput.toIntOrNull() ?: 1).coerceIn(1, 31)
            Text(
                text = formatAnniversaryDate(selectedMonth, safeDay),
                style = MaterialTheme.typography.labelMedium,
                color = colors.gold,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MONTH_NAMES.forEachIndexed { index, monthLabel ->
                val monthNum = index + 1
                val selected = monthNum == selectedMonth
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
                        .clickable { onSelectMonth(monthNum) }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                    )
                }
            }
        }

        OutlinedTextField(
            value = dayInput,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(2)
                onDayInputChange(digits)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Renewal Day of Month (1–31)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
        )
    }
}

internal fun sanitizeDecimalInput(input: String): String {
    var seenDot = false
    val sb = StringBuilder(input.length)
    for (ch in input) {
        when {
            ch.isDigit() -> sb.append(ch)
            ch == '.' && !seenDot -> {
                seenDot = true
                sb.append(ch)
            }
        }
    }
    return sb.toString()
}

internal fun formatPlainNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return ""
    val totalCents = (abs(value) * 100.0).roundToLong()
    val dollars = totalCents / 100L
    val cents = (totalCents % 100L).toInt()
    val sign = if (value < 0.0 && totalCents > 0L) "-" else ""
    return when {
        cents == 0 -> "$sign$dollars"
        cents % 10 == 0 -> "$sign$dollars.${cents / 10}"
        cents < 10 -> "$sign$dollars.0$cents"
        else -> "$sign$dollars.$cents"
    }
}
