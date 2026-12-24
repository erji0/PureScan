package com.purescan.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

private val leftTabs = listOf(
    BottomNavTab("home", "首页", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavTab("history?compareId=-1&compareMode=false", "记录", Icons.Rounded.History, Icons.Outlined.History)
)

private val rightTabs = listOf(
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

    val isTopLevelTab = currentRoute == "home" ||
        currentRoute.startsWith("history") ||
        currentRoute == "wiki" ||
        currentRoute == "profile"

    fun navigateToTopTab(route: String) {
        if (route == "home") {
            val popped = navController.popBackStack("home", inclusive = false)
            if (!popped) {
                navController.navigate("home") {
                    popUpTo(navController.graph.findStartDestination().id) {
                        inclusive = true
                    }
                    launchSingleTop = true
                }
            }
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (isTopLevelTab) {
                PureScanBottomBarWithCenterScan(
                    currentRoute = currentRoute,
                    onSelectTab = { route -> navigateToTopTab(route) },
                    onOpenScan = { navController.navigate("scanner/BARCODE/false") }
                )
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
                    onOpenBarcodeScanner = { navController.navigate("scanner/BARCODE/false") },
                    onOpenOcrScanner = { navController.navigate("scanner/OCR/false") },
                    onOpenManualInput = { navController.navigate("scanner/OCR/true") },
                    onOpenRecord = { id -> navController.navigate("result/$id") },
                    onOpenHistory = { navigateToTopTab("history?compareId=-1&compareMode=false") },
                    onOpenComparePicker = { navController.navigate("history?compareId=-1&compareMode=true") },
                    onOpenWiki = { navigateToTopTab("wiki") },
                    onOpenProfile = { navigateToTopTab("profile") }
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

/**
 * 底部 5 栏导航栏：首页、记录、[中间凸起扫描主按钮]、百科、我的
 */
@Composable
private fun PureScanBottomBarWithCenterScan(
    currentRoute: String,
    onSelectTab: (String) -> Unit,
    onOpenScan: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = colors.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(thickness = 0.75.dp, color = ext.labelRuleLight)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    leftTabs.forEach { tab ->
                        val selected = when {
                            tab.route == "home" -> currentRoute == "home"
                            tab.route.startsWith("history") -> currentRoute.startsWith("history")
                            else -> currentRoute == tab.route
                        }
                        BottomNavItemCell(
                            tab = tab,
                            selected = selected,
                            onClick = { if (!selected) onSelectTab(tab.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 中间给凸起扫描按钮预留文字占位
                    Box(
                        modifier = Modifier
                            .weight(1.1f)
                            .height(64.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            text = "扫描",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary,
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                    }

                    rightTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        BottomNavItemCell(
                            tab = tab,
                            selected = selected,
                            onClick = { if (!selected) onSelectTab(tab.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 中间凸起圆角方「扫描」主按钮
        Surface(
            modifier = Modifier
                .navigationBarsPadding()
                .align(Alignment.BottomCenter)
                .offset(y = (-24).dp)
                .size(58.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = colors.primary.copy(alpha = 0.35f),
                    spotColor = colors.primary.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenScan),
            shape = RoundedCornerShape(18.dp),
            color = colors.primary,
            border = BorderStroke(3.dp, colors.surface)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = "扫描配料",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItemCell(
    tab: BottomNavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val tint = if (selected) colors.primary else ext.textMuted

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier.size(23.dp)
        )
        Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = tint
        )
    }
}
