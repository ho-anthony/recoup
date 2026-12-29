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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recoup.app.domain.model.AuthState
import com.recoup.app.domain.model.CardholderProfile
import com.recoup.app.domain.model.RecoupmentWindowMode
import com.recoup.app.domain.model.ThemeMode
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.ui.theme.RecoupTheme

@Composable
fun SettingsScreen(
    state: RecoupUiState,
    actions: RecoupActions,
    modifier: Modifier = Modifier,
) {
    val colors = RecoupTheme.colors

    var newPersonName by remember { mutableStateOf("") }
    var renamingProfile by remember { mutableStateOf<CardholderProfile?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var removingProfile by remember { mutableStateOf<CardholderProfile?>(null) }
    var showUpgradeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.authState) {
        if (state.authState is AuthState.Authenticated && showUpgradeDialog) {
            showUpgradeDialog = false
        }
    }

    val totalCatalogCards = state.catalog.size
    val totalCatalogPerks = remember(state.catalog) { state.catalog.sumOf { it.benefits.size } }
    val catalogVersion = remember(state.catalog) { state.catalog.maxOfOrNull { it.catalogVersion } ?: 202612 }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        item(key = "settings_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = "Account, household cardholders, recoupment math & preferences",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }

        // 1. Account & Cloud Sync Card
        item(key = "settings_account") {
            val authState = state.authState
            val isGuest = authState is AuthState.Guest
            val isAuthenticated = authState is AuthState.Authenticated
            val user = authState.currentUser

            val displayTitle = when (authState) {
                is AuthState.Authenticated -> user?.displayName?.takeIf { it.isNotBlank() }
                    ?: user?.email
                    ?: "Signed-In Account"
                is AuthState.Guest -> user?.displayName?.takeIf { it.isNotBlank() } ?: "Guest Profile"
                else -> "Local Session"
            }
            val displaySubtitle = when (authState) {
                is AuthState.Authenticated -> user?.email ?: "Synced Member"
                is AuthState.Guest -> "Guest Mode • Data stored locally on this device"
                else -> "Not signed in"
            }

            val syncIcon = when {
                state.isSyncing -> Icons.Rounded.Sync
                state.isFirebaseConfigured && isAuthenticated -> Icons.Rounded.CloudDone
                else -> Icons.Rounded.CloudOff
            }
            val syncText = when {
                state.isSyncing -> "Syncing with Cloud..."
                state.isFirebaseConfigured && isAuthenticated -> "Cloud Synced"
                state.isFirebaseConfigured && isGuest -> "Local Mode — upgrade to enable Cloud Sync"
                else -> "Local Mode — ready for Firebase config"
            }
            val syncColor = when {
                state.isFirebaseConfigured && isAuthenticated -> colors.emerald
                state.isSyncing -> colors.sapphire
                else -> colors.textSecondary
            }

            SettingsSectionCard(title = "Account & Cloud Sync") {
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
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = displaySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val badgeBg = if (isAuthenticated) colors.emeraldContainer else colors.amberContainer
                    val badgeFg = if (isAuthenticated) colors.emerald else colors.amber
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeBg)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = if (isAuthenticated) "Cloud Account" else "Guest Mode",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeFg,
                        )
                    }
                }

                // Sync Status Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = null,
                        tint = syncColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = syncText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = syncColor,
                    )
                }

                if (isGuest) {
                    Button(
                        onClick = {
                            actions.clearAuthError()
                            showUpgradeDialog = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (colors.isDark) colors.gold else colors.sapphire,
                            contentColor = if (colors.isDark) Color(0xFF14110A) else Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Upgrade Guest to Cloud Account",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                OutlinedButton(
                    onClick = actions::signOut,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = colors.coral,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Sign Out",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.coral,
                    )
                }
            }
        }

        // 2. Cardholder Profiles (Player 2) Manager
        item(key = "settings_cardholders") {
            SettingsSectionCard(
                title = "Cardholder Profiles (Player 2)",
                subtitle = "Organize cards across household members and filter dashboards by person.",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.cardholderProfiles.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.subtleSurface)
                                .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = colors.gold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (profile.isDefault) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(colors.goldContainer)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = "Default",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.gold,
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                TextButton(
                                    onClick = {
                                        renamingProfile = profile
                                        renameInput = profile.name
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Rename ${profile.name}",
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Rename", style = MaterialTheme.typography.labelSmall)
                                }

                                if (!profile.isDefault) {
                                    TextButton(
                                        onClick = { removingProfile = profile },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Remove ${profile.name}",
                                            tint = colors.coral,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Remove",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.coral,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline "+ Add Person" input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newPersonName,
                        onValueChange = { newPersonName = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("e.g. Partner (P2)") },
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            val trimmed = newPersonName.trim()
                            if (trimmed.isNotEmpty()) {
                                actions.addCardholderProfile(trimmed)
                                newPersonName = ""
                            }
                        },
                        enabled = newPersonName.trim().isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add Person",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // 3. Recoupment Math Defaults
        item(key = "settings_math") {
            SettingsSectionCard(
                title = "Recoupment Math Defaults",
                subtitle = "Control how Recoup calculates annual fee recoupment across your cards.",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Default Time Window",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.subtleSurface)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        SettingsSegmentChip(
                            label = "Anniversary Year",
                            selected = state.settings.windowMode == RecoupmentWindowMode.ANNIVERSARY_YEAR,
                            onClick = { actions.setWindowMode(RecoupmentWindowMode.ANNIVERSARY_YEAR) },
                            modifier = Modifier.weight(1f),
                        )
                        SettingsSegmentChip(
                            label = "Calendar Year",
                            selected = state.settings.windowMode == RecoupmentWindowMode.CALENDAR_YEAR,
                            onClick = { actions.setWindowMode(RecoupmentWindowMode.CALENDAR_YEAR) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = if (state.settings.windowMode == RecoupmentWindowMode.ANNIVERSARY_YEAR) {
                            "Cardmember Anniversary Year aligns recoupment with each card's renewal cycle."
                        } else {
                            "Calendar Year aggregates credits from Jan 1 through Dec 31."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                    )
                }

                HorizontalDivider(color = colors.divider)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Multi-Year Credits (Global Entry / TSA PreCheck)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = if (state.settings.amortizeMultiYearCredits) {
                                "Amortize across cycle (e.g. $30/yr for a $120 / 4-yr credit)"
                            } else {
                                "Count full amount in year used"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Switch(
                        checked = state.settings.amortizeMultiYearCredits,
                        onCheckedChange = actions::setAmortizeMultiYear,
                    )
                }
            }
        }

        // 4. Appearance
        item(key = "settings_appearance") {
            SettingsSectionCard(
                title = "Appearance",
                subtitle = "Choose Recoup's visual theme.",
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.subtleSurface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SettingsSegmentChip(
                        label = "Paper",
                        selected = state.settings.themeMode == ThemeMode.LIGHT,
                        onClick = { actions.setThemeMode(ThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                    SettingsSegmentChip(
                        label = "Night Desk",
                        selected = state.settings.themeMode == ThemeMode.DARK,
                        onClick = { actions.setThemeMode(ThemeMode.DARK) },
                        modifier = Modifier.weight(1f),
                    )
                    SettingsSegmentChip(
                        label = "System",
                        selected = state.settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { actions.setThemeMode(ThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 5. Card Catalog & Calendar Export
        item(key = "settings_catalog") {
            SettingsSectionCard(
                title = "Card Catalog & Calendar Export",
                subtitle = "Curated credit card benefits database and reminder tools.",
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.subtleSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "$totalCatalogCards cards / $totalCatalogPerks perks",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "Catalog version v$catalogVersion",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.goldContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "2026 Verified",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.gold,
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = actions::refreshCatalogFromCloud,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Check for Catalog Updates")
                }

                Button(
                    onClick = actions::exportExpiringIcs,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Expiring Credits (.ics)")
                }
            }
        }

        item(key = "settings_bottom_spacer") {
            Spacer(modifier = Modifier.height(72.dp))
        }
    }

    // Upgrade Guest to Cloud Account Dialog
    if (showUpgradeDialog) {
        UpgradeGuestAccountDialog(
            authError = state.authError,
            onClearAuthError = actions::clearAuthError,
            onUpgrade = { email, password, displayName ->
                actions.upgradeGuestToAccount(email, password, displayName)
            },
            onDismiss = {
                actions.clearAuthError()
                showUpgradeDialog = false
            },
        )
    }

    // Rename Cardholder Dialog
    val targetRename = renamingProfile
    if (targetRename != null) {
        AlertDialog(
            onDismissRequest = { renamingProfile = null },
            title = { Text("Rename Cardholder") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            actions.renameCardholderProfile(targetRename.id, trimmed)
                        }
                        renamingProfile = null
                    },
                    enabled = renameInput.trim().isNotEmpty(),
                ) {
                    Text("Save Name")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingProfile = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    // Remove Cardholder Confirmation Dialog
    val targetRemove = removingProfile
    if (targetRemove != null) {
        AlertDialog(
            onDismissRequest = { removingProfile = null },
            title = { Text("Remove ${targetRemove.name}?") },
            text = {
                Text("Any cards assigned to ${targetRemove.name} will be reassigned to your default cardholder profile.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        actions.removeCardholderProfile(targetRemove.id)
                        removingProfile = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral,
                        contentColor = Color.White,
                    ),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { removingProfile = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit,
) {
    val colors = RecoupTheme.colors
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun SettingsSegmentChip(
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
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun UpgradeGuestAccountDialog(
    authError: String?,
    onClearAuthError: () -> Unit,
    onUpgrade: (email: String, password: String, displayName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RecoupTheme.colors
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upgrade to Cloud Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Create a cloud account to sync across Android, iOS, and Web. All your existing cards, redemptions, and settings will be preserved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        localError = null
                        if (authError != null) onClearAuthError()
                    },
                    singleLine = true,
                    label = { Text("Display Name") },
                    placeholder = { Text("Alex") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        localError = null
                        if (authError != null) onClearAuthError()
                    },
                    singleLine = true,
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        localError = null
                        if (authError != null) onClearAuthError()
                    },
                    singleLine = true,
                    label = { Text("Password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                val shownError = localError ?: authError
                if (!shownError.isNullOrBlank()) {
                    Text(
                        text = shownError,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.coral,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedEmail = email.trim()
                    val trimmedName = displayName.trim().ifEmpty { trimmedEmail.substringBefore("@") }
                    when {
                        !trimmedEmail.contains("@") || !trimmedEmail.contains(".") -> {
                            localError = "Please enter a valid email address."
                        }
                        password.length < 6 -> {
                            localError = "Password must be at least 6 characters."
                        }
                        else -> onUpgrade(trimmedEmail, password, trimmedName)
                    }
                },
            ) {
                Text("Upgrade Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
