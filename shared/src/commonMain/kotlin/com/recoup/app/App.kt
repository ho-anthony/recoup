package com.recoup.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.recoup.app.data.firebase.FirebaseConfig
import com.recoup.app.state.AppRoute
import com.recoup.app.state.MainTab
import com.recoup.app.state.RecoupActions
import com.recoup.app.state.RecoupUiState
import com.recoup.app.state.RecoupViewModel
import com.recoup.app.ui.components.DotGridPaperBackground
import com.recoup.app.ui.screens.AuthScreen
import com.recoup.app.ui.screens.BenefitDetailSheet
import com.recoup.app.ui.screens.CardDetailScreen
import com.recoup.app.ui.screens.CardsScreen
import com.recoup.app.ui.screens.ExpiringSoonScreen
import com.recoup.app.ui.screens.OnboardingScreen
import com.recoup.app.ui.screens.OverviewScreen
import com.recoup.app.ui.screens.SettingsScreen
import com.recoup.app.ui.theme.RecoupTheme

/**
 * Root Compose Multiplatform entrypoint for Recoup (Android, iOS, and Web/JS).
 */
@Composable
fun App(
    firebaseConfig: FirebaseConfig = FirebaseConfig.Unconfigured,
    onDarkThemeChanged: ((Boolean) -> Unit)? = null,
    registerBackHandler: ((() -> Boolean) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val viewModel = remember(firebaseConfig) {
        RecoupViewModel.create(
            scope = scope,
            firebaseConfig = firebaseConfig,
        )
    }
    val state by viewModel.uiState.collectAsState()

    val latestState by rememberUpdatedState(state)
    DisposableEffect(registerBackHandler, viewModel) {
        registerBackHandler?.invoke {
            val current = latestState
            when {
                current.selectedBenefitStatus != null -> {
                    viewModel.closeBenefitDetail()
                    true
                }

                current.selectedCardId != null -> {
                    viewModel.closeCardDetail()
                    true
                }

                current.route == AppRoute.MAIN && current.activeTab != MainTab.OVERVIEW -> {
                    viewModel.selectTab(MainTab.OVERVIEW)
                    true
                }

                else -> false
            }
        }
        onDispose {
            registerBackHandler?.invoke { false }
        }
    }

    RecoupTheme(themeMode = state.settings.themeMode) {
        val colors = RecoupTheme.colors
        LaunchedEffect(colors.isDark) {
            onDarkThemeChanged?.invoke(colors.isDark)
        }

        val snackbarHostState = remember { SnackbarHostState() }
        LaunchedEffect(state.statusBanner) {
            val banner = state.statusBanner
            if (!banner.isNullOrBlank()) {
                snackbarHostState.showSnackbar(
                    message = banner,
                    duration = SnackbarDuration.Short,
                )
                viewModel.dismissBanner()
            }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
            contentColor = colors.textPrimary,
        ) {
            DotGridPaperBackground(modifier = Modifier.fillMaxSize()) {
                RecoupRootScaffold(
                    state = state,
                    actions = viewModel,
                    snackbarHostState = snackbarHostState,
                )

                // Global modal overlay for "Click to Learn More" benefit detail sheet
                if (state.selectedBenefitStatus != null) {
                    BenefitDetailSheet(
                        state = state,
                        actions = viewModel,
                    )
                }
            }
        }
    }
}

private data class TabNavItem(
    val tab: MainTab,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
)

private val MAIN_TABS = listOf(
    TabNavItem(MainTab.OVERVIEW, "Tracker", Icons.Rounded.Dashboard, "nav_tab_overview"),
    TabNavItem(MainTab.EXPIRING_SOON, "Expiring", Icons.Rounded.Schedule, "nav_tab_expiring"),
    TabNavItem(MainTab.CARDS, "Cards", Icons.Rounded.CreditCard, "nav_tab_cards"),
    TabNavItem(MainTab.SETTINGS, "Settings", Icons.Rounded.Settings, "nav_tab_settings"),
)

@Composable
private fun RecoupRootScaffold(
    state: RecoupUiState,
    actions: RecoupActions,
    snackbarHostState: SnackbarHostState,
) {
    val colors = RecoupTheme.colors
    val urgentExpiringCount = remember(state.portfolio.cardScorecards) {
        state.portfolio.cardScorecards.sumOf { scorecard ->
            scorecard.creditStatuses.count { it.isExpiringSoon }
        }
    }

    val showMainChrome = state.route == AppRoute.MAIN && state.selectedCardId == null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(14.dp),
                        containerColor = if (colors.isDark) colors.surfaceVariant else colors.sapphire,
                        contentColor = Color.White,
                        actionContentColor = colors.goldSoft,
                    ) {
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            },
            bottomBar = {
                if (showMainChrome && !useNavigationRail) {
                    RecoupBottomBar(
                        activeTab = state.activeTab,
                        urgentExpiringCount = urgentExpiringCount,
                        onSelectTab = actions::selectTab,
                    )
                }
            },
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)

            if (showMainChrome && useNavigationRail) {
                Row(modifier = contentModifier) {
                    RecoupNavigationRail(
                        activeTab = state.activeTab,
                        urgentExpiringCount = urgentExpiringCount,
                        onSelectTab = actions::selectTab,
                    )
                    VerticalDivider(thickness = 1.dp, color = colors.cardBorder)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        MainTabContent(
                            activeTab = state.activeTab,
                            state = state,
                            actions = actions,
                        )
                    }
                }
            } else {
                Box(modifier = contentModifier) {
                    when (state.route) {
                        AppRoute.AUTH -> AuthScreen(state = state, actions = actions)
                        AppRoute.ONBOARDING -> OnboardingScreen(state = state, actions = actions)
                        AppRoute.MAIN -> {
                            if (state.selectedCardId != null) {
                                CardDetailScreen(state = state, actions = actions)
                            } else {
                                MainTabContent(
                                    activeTab = state.activeTab,
                                    state = state,
                                    actions = actions,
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
private fun MainTabContent(
    activeTab: MainTab,
    state: RecoupUiState,
    actions: RecoupActions,
) {
    when (activeTab) {
        MainTab.OVERVIEW -> OverviewScreen(state = state, actions = actions)
        MainTab.EXPIRING_SOON -> ExpiringSoonScreen(state = state, actions = actions)
        MainTab.CARDS -> CardsScreen(state = state, actions = actions)
        MainTab.SETTINGS -> SettingsScreen(state = state, actions = actions)
    }
}

@Composable
private fun RecoupBottomBar(
    activeTab: MainTab,
    urgentExpiringCount: Int,
    onSelectTab: (MainTab) -> Unit,
) {
    val colors = RecoupTheme.colors
    val tabBarBg = if (colors.isDark) Color(0xFF1F242B) else Color(0xFFEEECE5)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(tabBarBg),
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.cardBorder)
        NavigationBar(
            containerColor = Color.Transparent,
            contentColor = colors.textPrimary,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets,
        ) {
            MAIN_TABS.forEach { item ->
                val selected = item.tab == activeTab
                val activeFg = if (colors.isDark) colors.gold else colors.sapphire
                val inactiveFg = colors.textSecondary
                val tabShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp)

                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(item.tab) },
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .background(
                            color = if (selected) colors.surface else Color.Transparent,
                            shape = tabShape,
                        )
                        .testTag(item.testTag),
                    icon = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 22.dp, height = 3.dp)
                                        .background(activeFg, RoundedCornerShape(50)),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(3.dp))
                            }
                            NavTabIcon(
                                icon = item.icon,
                                label = item.label,
                                badgeCount = if (item.tab == MainTab.EXPIRING_SOON) urgentExpiringCount else 0,
                            )
                        }
                    },
                    label = {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = activeFg,
                        selectedTextColor = activeFg,
                        unselectedIconColor = inactiveFg,
                        unselectedTextColor = inactiveFg,
                        indicatorColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecoupNavigationRail(
    activeTab: MainTab,
    urgentExpiringCount: Int,
    onSelectTab: (MainTab) -> Unit,
) {
    val colors = RecoupTheme.colors
    NavigationRail(
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        header = {
            Surface(
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = colors.goldContainer,
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.4f)),
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "R",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.gold,
                    )
                }
            }
        },
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        MAIN_TABS.forEach { item ->
            val selected = item.tab == activeTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(item.tab) },
                modifier = Modifier.testTag(item.testTag),
                icon = {
                    NavTabIcon(
                        icon = item.icon,
                        label = item.label,
                        badgeCount = if (item.tab == MainTab.EXPIRING_SOON) urgentExpiringCount else 0,
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.gold,
                    selectedTextColor = colors.gold,
                    unselectedIconColor = colors.textSecondary,
                    unselectedTextColor = colors.textSecondary,
                    indicatorColor = colors.goldContainer,
                ),
            )
        }
    }
}

@Composable
private fun NavTabIcon(
    icon: ImageVector,
    label: String,
    badgeCount: Int,
) {
    val colors = RecoupTheme.colors
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = colors.coral,
                    contentColor = Color.White,
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
