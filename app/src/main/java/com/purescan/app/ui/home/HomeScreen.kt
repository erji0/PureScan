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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purescan.app.data.local.entity.ProductCacheEntity
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.ui.components.DailyScoreBar
import com.purescan.app.ui.components.WeeklyStatsChart
import com.purescan.app.ui.components.riskGradeColors
import com.purescan.app.ui.components.riskGradeLabel
import com.purescan.app.ui.theme.PureScanThemeTokens
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    repository: PureScanRepository,
    onOpenManualInput: () -> Unit,
    onOpenRecord: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenComparePicker: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val allRecords by repository.observeAllRecords().collectAsState(initial = emptyList())
    val profile by repository.observeUserProfile().collectAsState(initial = UserProfileEntity())
    val presetProducts by repository.observePresetProducts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val avgScore = remember(allRecords) {
        if (allRecords.isEmpty()) 0 else allRecords.map { it.healthScore }.average().toInt()
    }
    val redAlertAvoided = remember(allRecords) {
        allRecords.count { it.redCount > 0 || it.triggeredAlerts.isNotBlank() }
    }
    val weeklyBars = remember(allRecords) { buildLast7DaysBars(allRecords) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 顶部栏：产品名 + 明确可点击的饮食目标切换胶囊（48dp 最小触控高度）
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PureScan 配料照妖镜",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground
                    )
                    Text(
                        text = "点右下角「扫配料」3 秒识破添加剂与隐形糖",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenProfile)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = profile.dietGoalEnum().label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "切换饮食目标",
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 核心食品标签风摘要单（无通用渐变大盒子，直接融入产品独有的 GB 7718 标签视觉）
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, ext.labelRuleHeavy.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(ext.labelRuleHeavy)
                    )

                    if (allRecords.isEmpty()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "配料表速读原则（GB 7718）",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ext.labelInk
                            )
                            Text(
                                text = "预包装食品配料按加入量递减排列。前 3 位主料权重最高，点击右下角「扫配料」扫描条码或拍摄配料表，即刻生成红/黄/绿顺位透视报告。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Text(
                                        text = "近期饮食健康均分",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "$avgScore",
                                            fontSize = 36.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                                            color = when {
                                                avgScore >= 80 -> ext.riskGreen
                                                avgScore >= 55 -> ext.riskYellow
                                                else -> ext.riskRed
                                            }
                                        )
                                        Text(
                                            text = "/ 100",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                            color = ext.textMuted,
                                            modifier = Modifier.padding(bottom = 5.dp)
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    LabelStatColumn("累计扫描", "${allRecords.size} 次")
                                    LabelStatColumn("识别风险", "$redAlertAvoided 次")
                                }
                            }

                            HorizontalDivider(thickness = 1.dp, color = ext.labelRuleLight)
                            WeeklyStatsChart(bars = weeklyBars)
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = ext.labelRuleLight)

                    // 两个低干扰辅助操作（主操作由右下角 Extended FAB 承担）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenManualInput,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("粘贴配料文本", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = onOpenComparePicker,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("食品 PK 对比", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // 常见零食饮料一键体检
        if (presetProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "常见零食饮料一键体检",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground
                        )
                        Text(
                            text = "点选即出报告",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textMuted
                        )
                    }

                    val showcase = remember(presetProducts) { presetProducts.take(10) }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(showcase, key = { it.barcode }) { product ->
                            PresetProductPill(
                                product = product,
                                onClick = {
                                    scope.launch {
                                        val id = repository.analyzeAndSave(
                                            productName = product.name,
                                            brand = product.brand,
                                            barcode = product.barcode,
                                            scanMode = "BARCODE",
                                            rawIngredients = product.rawIngredients
                                        )
                                        onOpenRecord(id)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // 最近扫描记录
        if (allRecords.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "最近扫描",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground
                    )
                    Text(
                        text = "查看全部",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenHistory)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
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
}

@Composable
private fun LabelStatColumn(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = colors.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant
        )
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
            .width(160.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = product.category.ifBlank { product.brand },
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary
            )
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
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

@Composable
fun RecentRecordCard(
    record: ScanRecordEntity,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val (fg, bg) = riskGradeColors(record.riskGrade)
    val dateStr = remember(record.scannedAt) {
        SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(record.scannedAt))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${record.healthScore}",
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    color = fg
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = record.productName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = riskGradeLabel(record.riskGrade),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                    Text(
                        text = "红${record.redCount} 黄${record.yellowCount} 绿${record.greenCount}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = ext.textMuted
                    )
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

            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = ext.textMuted
                )
            }
        }
    }
}

private fun buildLast7DaysBars(records: List<ScanRecordEntity>): List<DailyScoreBar> {
    val labelFmt = SimpleDateFormat("E", Locale.CHINA)
    val dayKeyFmt = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
    val grouped = records.groupBy { dayKeyFmt.format(Date(it.scannedAt)) }

    val result = mutableListOf<DailyScoreBar>()
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -6)
    repeat(7) { idx ->
        val date = cal.time
        val key = dayKeyFmt.format(date)
        val dayRecords = grouped[key].orEmpty()
        val label = if (idx == 6) "今天" else labelFmt.format(date).replace("星期", "周")
        result.add(
            DailyScoreBar(
                dayLabel = label,
                avgScore = if (dayRecords.isEmpty()) null else dayRecords.map { it.healthScore }.average().toInt(),
                count = dayRecords.size
            )
        )
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return result
}
