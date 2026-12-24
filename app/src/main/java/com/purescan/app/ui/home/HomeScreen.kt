package com.purescan.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purescan.app.data.local.entity.DietGoal
import com.purescan.app.data.local.entity.ProductCacheEntity
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.ui.components.WeeklyStatsChart
import com.purescan.app.ui.components.scoreTierColors
import com.purescan.app.ui.components.shortGradeLabel
import com.purescan.app.ui.theme.PureScanThemeTokens
import com.purescan.app.ui.viewmodel.HomeViewModel
import com.purescan.app.ui.viewmodel.PureScanViewModelFactory
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: PureScanRepository,
    onOpenBarcodeScanner: () -> Unit,
    onOpenOcrScanner: () -> Unit,
    onOpenManualInput: () -> Unit,
    onOpenRecord: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenComparePicker: () -> Unit,
    onOpenWiki: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val viewModel: HomeViewModel = viewModel(factory = PureScanViewModelFactory(repository))
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allRecords = uiState.records
    val profile = uiState.profile
    val presetProducts = uiState.presetProducts
    val displayScore = uiState.todayScore ?: uiState.fallbackAvgScore
    val isTodayScore = uiState.todayScore != null
    var showDietGoalSheet by remember { mutableStateOf(false) }

    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 顶部栏：PureScan + 一句话标语 + 明确可切换的「目标：均衡日常 ▾」胶囊
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "PureScan",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground
                    )
                    Text(
                        text = "看懂配料表，吃得更放心",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.primaryContainer,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showDietGoalSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "目标：${profile.dietGoalEnum().label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimaryContainer
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "切换饮食目标",
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 青绿渐变主卡片（今日健康分 + 本周统计 + 两张纯白扫描功能卡）
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF0A6C60), Color(0xFF0E8F7E), Color(0xFF14A38B))
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (isTodayScore || displayScore == null) "今日健康分" else "近期健康均分",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = displayScore?.toString() ?: "--",
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White
                                )
                                Text(
                                    text = "分",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.padding(bottom = 7.dp)
                                )
                            }

                            val statusBadge = when {
                                displayScore == null -> "待首次扫描 · 80 分以上为优选"
                                displayScore >= 85 -> "优秀 · 高于 80 分线"
                                displayScore >= 80 -> "优选 · 达到 80 分线"
                                displayScore >= 55 -> "适量 · 略低于 80 分线"
                                else -> "偏低 · 注意高风险成分"
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = statusBadge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HeroRightMetric(value = "${uiState.weeklyScanCount}", label = "本周已扫描")
                            HeroRightMetric(value = "${uiState.weeklyRedIngredients}", label = "高风险成分")
                        }
                    }

                    // 卡片内两张紧凑纯白扫描按钮（无副标题）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroWhiteActionCard(
                            icon = Icons.Rounded.QrCodeScanner,
                            title = "扫条形码",
                            onClick = onOpenBarcodeScanner,
                            modifier = Modifier.weight(1f)
                        )
                        HeroWhiteActionCard(
                            icon = Icons.Rounded.CameraAlt,
                            title = "拍配料表",
                            onClick = onOpenOcrScanner,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 双白卡片辅助入口：粘贴配料表 + 同类零食对比
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickSecondaryCard(
                    icon = Icons.Rounded.EditNote,
                    title = "粘贴配料表",
                    subtitle = "手动输入文字分析",
                    onClick = onOpenManualInput,
                    modifier = Modifier.weight(1f)
                )
                QuickSecondaryCard(
                    icon = Icons.AutoMirrored.Rounded.CompareArrows,
                    title = "同类零食对比",
                    subtitle = "并排比较两款产品",
                    onClick = onOpenComparePicker,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 近 7 日健康分趋势图（真实日期 + 80 分虚线 + 灰色占位 + 不足 3 天提示）
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "近 7 日健康分",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                    Text(
                        text = "查看详情",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenHistory)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.weeklyDateRange,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "虚线为 80 分优选线",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textMuted
                            )
                        }

                        WeeklyStatsChart(bars = uiState.weeklyBars)
                    }
                }
            }
        }

        // 热门体验
        if (presetProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "热门体验",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Text(
                            text = "更多",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenWiki)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(presetProducts, key = { it.barcode }) { product ->
                            PresetProductPill(
                                product = product,
                                onClick = {
                                    viewModel.analyzePresetProduct(product, onOpenRecord)
                                }
                            )
                        }
                    }
                }
            }
        }

        // 最近记录
        if (allRecords.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "最近记录",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                    Text(
                        text = "全部 ›",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenHistory)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            items(allRecords.take(5), key = { it.id }) { record ->
                RecentRecordCard(
                    record = record,
                    onClick = { onOpenRecord(record.id) }
                )
            }
        }
    }

    // 首页内直接切换饮食目标（不跳转「我的」页）
    if (showDietGoalSheet) {
        val currentGoal = profile.dietGoalEnum()
        ModalBottomSheet(onDismissRequest = { showDietGoalSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "切换饮食目标",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                DietGoal.entries.forEach { goal ->
                    val selected = goal == currentGoal
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) colors.primaryContainer else colors.surface,
                        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                viewModel.updateDietGoal(goal)
                                showDietGoalSheet = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) colors.onPrimaryContainer else ext.textMuted
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = goal.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurface
                                )
                                Text(
                                    text = goal.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.85f) else colors.onSurfaceVariant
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
private fun HeroRightMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.84f)
        )
    }
}

@Composable
private fun HeroWhiteActionCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 54.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickSecondaryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PresetProductPill(
    product: ProductCacheEntity,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    Surface(
        modifier = Modifier
            .width(166.dp)
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = product.category.ifBlank { product.brand },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = product.rawIngredients,
                style = MaterialTheme.typography.labelMedium,
                color = ext.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 全局统一的扫描记录卡片（首页与记录页共用）：
 * - 左侧缩略图 / 品类语义图标块
 * - 中间：品名 + 时间 · 扫描方式 + 彩色圆点红/黄/绿计数
 * - 右侧：与趋势图完全统一色系的分数徽章（分数 + 简短评级）
 */
@Composable
fun RecentRecordCard(
    record: ScanRecordEntity,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val isUnscored = record.healthScore < 0 || record.riskGrade == "UNSCORED"
    val (scoreFg, scoreBg) = scoreTierColors(if (isUnscored) -1 else record.healthScore)
    val shortGrade = shortGradeLabel(record.riskGrade, record.healthScore)
    val dateStr = remember(record.scannedAt) {
        SimpleDateFormat("MM/dd HH:mm", Locale.CHINA).format(Date(record.scannedAt))
    }
    val modeLabel = when (record.scanMode) {
        "BARCODE" -> "条形码"
        "OCR" -> "拍照识别"
        else -> "文本分析"
    }
    val hasPhoto = remember(record.photoPath) {
        record.photoPath.isNotBlank() && File(record.photoPath).exists()
    }
    val fallbackIcon = remember(record.productName, record.scanMode) {
        when {
            record.productName.contains("茶") || record.productName.contains("奶") ||
                record.productName.contains("可乐") || record.productName.contains("水") ||
                record.productName.contains("咖啡") -> Icons.Rounded.LocalCafe
            record.productName.contains("坚果") || record.productName.contains("薯片") ||
                record.productName.contains("饼干") || record.productName.contains("辣条") ||
                record.productName.contains("面包") -> Icons.Rounded.Fastfood
            else -> Icons.Rounded.ShoppingCart
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 76.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 左侧缩略图 / 图标占位
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (hasPhoto) {
                    AsyncImage(
                        model = File(record.photoPath),
                        contentDescription = record.productName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // 中间三行信息
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = record.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateStr · $modeLabel",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = ext.textMuted
                )
                if (isUnscored) {
                    Text(
                        text = "未识别到有效配料，不计入评分",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ColorDotCount(ext.riskRed, "红 ${record.redCount}")
                        ColorDotCount(ext.riskYellow, "黄 ${record.yellowCount}")
                        ColorDotCount(ext.riskGreen, "绿 ${record.greenCount}")
                    }
                    if (record.triggeredAlerts.isNotBlank()) {
                        Text(
                            text = record.alertList().first(),
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.riskRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 右侧统一色系分数徽章 + 可选尾随操作
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 54.dp, minHeight = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(scoreBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (isUnscored) "--" else "${record.healthScore}",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.ExtraBold,
                        color = scoreFg
                    )
                    Text(
                        text = shortGrade,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scoreFg
                    )
                }
            }

            if (trailing != null) {
                trailing()
            }
        }
    }
}

@Composable
private fun ColorDotCount(dotColor: Color, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = colors.onSurfaceVariant
        )
    }
}
