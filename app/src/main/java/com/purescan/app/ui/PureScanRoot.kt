package com.purescan.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.purescan.app.data.auth.SessionState
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.ui.auth.AuthScreen
import com.purescan.app.ui.history.CompareScreen
import com.purescan.app.ui.history.HistoryScreen
import com.purescan.app.ui.home.HomeScreen
import com.purescan.app.ui.profile.ProfileScreen
import com.purescan.app.ui.result.ScanResultScreen
import com.purescan.app.ui.scanner.ScanModeTab
import com.purescan.app.ui.scanner.ScannerScreen
import com.purescan.app.ui.theme.PureScanThemeTokens
import com.purescan.app.ui.wiki.WikiScreen

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab("home", "首页", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavTab("history?compareId=-1&compareMode=false", "记录", Icons.Rounded.History, Icons.Outlined.History),
    BottomNavTab("wiki", "百科", Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    BottomNavTab("profile", "我的", Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun PureScanRoot(repository: PureScanRepository) {
    val sessionState by repository.sessionState.collectAsState()
    if (sessionState is SessionState.Unauthenticated) {
        AuthScreen(repository = repository)
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route.orEmpty()
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val isTopLevelTab = currentRoute == "home" ||
        currentRoute.startsWith("history") ||
        currentRoute == "wiki" ||
        currentRoute == "profile"

    val showScanFab = currentRoute == "home"

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = if (isTopLevelTab) WindowInsets(0, 0, 0, 0) else WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (showScanFab) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate("scanner/BARCODE/false") },
                    icon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null) },
                    text = { Text("扫配料") },
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                )
            }
        },
        bottomBar = {
            if (isTopLevelTab) {
                NavigationBar(containerColor = colors.surface) {
                    bottomTabs.forEach { tab ->
                        val selected = when {
                            tab.route == "home" -> currentRoute == "home"
                            tab.route.startsWith("history") -> currentRoute.startsWith("history")
                            else -> currentRoute == tab.route
                        }
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.onPrimaryContainer,
                                selectedTextColor = colors.onPrimaryContainer,
                                indicatorColor = colors.primaryContainer,
                                unselectedIconColor = ext.textMuted,
                                unselectedTextColor = ext.textMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = if (isTopLevelTab) Modifier.padding(innerPadding) else Modifier
        ) {
            composable("home") {
                HomeScreen(
                    repository = repository,
                    onOpenManualInput = { navController.navigate("scanner/OCR/true") },
                    onOpenRecord = { id -> navController.navigate("result/$id") },
                    onOpenHistory = { navController.navigate("history?compareId=-1&compareMode=false") },
                    onOpenComparePicker = { navController.navigate("history?compareId=-1&compareMode=true") },
                    onOpenProfile = { navController.navigate("profile") }
                )
            }

            composable(
                route = "scanner/{mode}/{manual}",
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType; defaultValue = "BARCODE" },
                    navArgument("manual") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                val modeStr = entry.arguments?.getString("mode") ?: "BARCODE"
                val openManual = entry.arguments?.getBoolean("manual") ?: false
                val modeTab = runCatching { ScanModeTab.valueOf(modeStr) }.getOrDefault(ScanModeTab.BARCODE)
                ScannerScreen(
                    repository = repository,
                    initialMode = modeTab,
                    openManualOnStart = openManual,
                    onClose = { navController.popBackStack() },
                    onAnalysisReady = { recordId ->
                        navController.navigate("result/$recordId") {
                            popUpTo("scanner/{mode}/{manual}") { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = "result/{recordId}",
                arguments = listOf(navArgument("recordId") { type = NavType.LongType })
            ) { entry ->
                val recordId = entry.arguments?.getLong("recordId") ?: -1L
                ScanResultScreen(
                    recordId = recordId,
                    repository = repository,
                    onBack = { navController.popBackStack() },
                    onStartCompare = { id ->
                        navController.navigate("history?compareId=$id&compareMode=true")
                    }
                )
            }

            composable(
                route = "history?compareId={compareId}&compareMode={compareMode}",
                arguments = listOf(
                    navArgument("compareId") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("compareMode") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                val compareId = entry.arguments?.getLong("compareId") ?: -1L
                val compareMode = entry.arguments?.getBoolean("compareMode") ?: false
                HistoryScreen(
                    repository = repository,
                    snackbarHostState = snackbarHostState,
                    preselectedCompareId = compareId.takeIf { it > 0L },
                    startInCompareMode = compareMode,
                    onOpenRecord = { id -> navController.navigate("result/$id") },
                    onOpenCompare = { leftId, rightId ->
                        navController.navigate("compare/$leftId/$rightId")
                    }
                )
            }

            composable(
                route = "compare/{leftId}/{rightId}",
                arguments = listOf(
                    navArgument("leftId") { type = NavType.LongType },
                    navArgument("rightId") { type = NavType.LongType }
                )
            ) { entry ->
                val leftId = entry.arguments?.getLong("leftId") ?: -1L
                val rightId = entry.arguments?.getLong("rightId") ?: -1L
                CompareScreen(
                    leftId = leftId,
                    rightId = rightId,
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("wiki") {
                WikiScreen(repository = repository)
            }

            composable("profile") {
                ProfileScreen(
                    repository = repository,
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }
}
