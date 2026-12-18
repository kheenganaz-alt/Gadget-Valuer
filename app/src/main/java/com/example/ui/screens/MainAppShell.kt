package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppRoutes
import com.example.ui.MainViewModel

private data class BottomTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomTabItem(
        route = AppRoutes.SCAN,
        label = "Scan",
        selectedIcon = Icons.Filled.DocumentScanner,
        unselectedIcon = Icons.Outlined.DocumentScanner,
        testTag = "nav_scan"
    ),
    BottomTabItem(
        route = AppRoutes.COMPARE,
        label = "Compare",
        selectedIcon = Icons.AutoMirrored.Filled.CompareArrows,
        unselectedIcon = Icons.AutoMirrored.Outlined.CompareArrows,
        testTag = "nav_compare"
    ),
    BottomTabItem(
        route = AppRoutes.SHOPS,
        label = "Shops",
        selectedIcon = Icons.Filled.Storefront,
        unselectedIcon = Icons.Outlined.Storefront,
        testTag = "nav_shops"
    ),
    BottomTabItem(
        route = AppRoutes.HISTORY,
        label = "History",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    BottomTabItem(
        route = AppRoutes.ACCOUNT,
        label = "Account",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_account"
    )
)

@Composable
fun MainAppShell(
    viewModel: MainViewModel,
    isDarkMode: Boolean,
    isAlertsEnabled: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onToggleAlerts: (Boolean) -> Unit
) {
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val pendingAdminCount by viewModel.pendingAdminCount.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val accountBadgeCount = (if (isAdmin) pendingAdminCount else 0) + unreadNotificationsCount
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isSecondaryRoute = currentRoute !in AppRoutes.TOP_LEVEL_TABS
    if (isSecondaryRoute) {
        BackHandler {
            viewModel.popBack()
        }
    }

    val showBottomBar = currentRoute in AppRoutes.TOP_LEVEL_TABS

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp
                ) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { viewModel.switchTab(tab.route) },
                            icon = {
                                val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                if (tab.route == AppRoutes.ACCOUNT && accountBadgeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ) {
                                                Text(accountBadgeCount.coerceAtMost(99).toString())
                                            }
                                        }
                                    ) {
                                        Icon(icon, contentDescription = tab.label)
                                    }
                                } else {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentRoute,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "route_transition"
            ) { route ->
                when (route) {
                    AppRoutes.SCAN -> HomeScanScreen(viewModel = viewModel)
                    AppRoutes.CAMERA -> CameraScanScreen(viewModel = viewModel)
                    AppRoutes.PREVIEW -> PhotoPreviewScreen(viewModel = viewModel)
                    AppRoutes.RESULT -> ValuationResultScreen(viewModel = viewModel)
                    AppRoutes.COMPARE -> CompareScreen(viewModel = viewModel)
                    AppRoutes.SHOPS -> ShopsScreen(viewModel = viewModel)
                    AppRoutes.SHOP_REGISTER -> ShopRegistrationScreen(viewModel = viewModel)
                    AppRoutes.HISTORY -> HistoryScreen(viewModel = viewModel)
                    AppRoutes.SCAN_DETAIL -> ScanDetailScreen(viewModel = viewModel)
                    AppRoutes.ACCOUNT -> AccountScreen(
                        viewModel = viewModel,
                        isDarkMode = isDarkMode,
                        isAlertsEnabled = isAlertsEnabled,
                        onToggleDarkMode = onToggleDarkMode,
                        onToggleAlerts = onToggleAlerts
                    )
                    AppRoutes.ADMIN_PORTAL -> AdminPortalScreen(viewModel = viewModel)
                    else -> HomeScanScreen(viewModel = viewModel)
                }
            }
        }
    }
}
