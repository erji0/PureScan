package com.purescan.app.ui.result

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.model.MatchedIngredient
import com.purescan.app.domain.model.RiskGrade
import com.purescan.app.ui.components.CompactTrafficSummaryRow
import com.purescan.app.ui.components.HealthScoreGauge
import com.purescan.app.ui.components.IngredientDetailBottomSheet
import com.purescan.app.ui.components.NutritionLabelIngredientList
import com.purescan.app.ui.theme.PureScanThemeTokens
import com.purescan.app.ui.viewmodel.NutritionFacts
import com.purescan.app.ui.viewmodel.PureScanViewModelFactory
import com.purescan.app.ui.viewmodel.ScanResultViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanResultScreen(
    recordId: Long,
    repository: PureScanRepository,
    onBack: () -> Unit,
    onStartCompare: (Long) -> Unit
) {
    val viewModel: ScanResultViewModel = viewModel(
        key = "result_$recordId",
        factory = PureScanViewModelFactory(repository = repository, recordId = recordId)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    var selectedIngredient by remember { mutableStateOf<MatchedIngredient?>(null) }
    var onlyShowRisky by remember { mutableStateOf(false) }
    var showRawDetails by remember { mutableStateOf(false) }

    val record = uiState.record
    val analysis = uiState.analysis
    val nutrition = uiState.nutrition
    val displayAiText = uiState.aiText
    val isStreamingAi = uiState.isStreamingAi

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("成分体检报告") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    record?.let { r ->
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleFavorite()
                            }
                        ) {
                            Icon(
                                imageVector = if (r.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (r.isFavorite) "取消收藏" else "收藏报告",
                                tint = if (r.isFavorite) ext.riskRed else colors.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        val current = record
        if (current == null || analysis == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = colors.primary)
                Spacer(modifier = Modifier.height(10.dp))
                Text("正在加载分析报告...", color = colors.onSurfaceVariant)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 第一屏核心区：3 秒出结论（左圆环分数 + 右品名/结论/三色计数）
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HealthScoreGauge(
                            score = analysis.healthScore,
                            grade = analysis.riskGrade,
                            size = 118.dp
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = current.productName,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            val meta = buildList {
                                if (current.brand.isNotBlank()) add(current.brand)
                                add(
                                    when (current.scanMode) {
                                        "BARCODE" -> "条码查询"
                                        "OCR" -> "拍照识别"
                                        else -> "文本分析"
                                    }
                                )
                            }.joinToString(" · ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.textMuted
                            )

                            Text(
                                text = analysis.riskGrade.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )

                            if (analysis.riskGrade != RiskGrade.UNSCORED) {
                                CompactTrafficSummaryRow(
                                    redCount = analysis.redCount,
                                    yellowCount = analysis.yellowCount,
                                    greenCount = analysis.greenCount
                                )
                            }
                        }
                    }
                }
            }

            // 个人过敏原 / 健康档案高危预警横幅
            if (analysis.triggeredAlerts.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.riskRedContainer,
                        border = BorderStroke(1.dp, ext.riskRed.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = ext.riskRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "触发个人健康预警（${analysis.triggeredAlerts.size}项）",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.riskRed
                                )
                            }
                            analysis.triggeredAlerts.forEach { alert ->
                                Text(
                                    text = "• $alert",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.riskRed
                                )
                            }
                        }
                    }
                }
            }

            // 未识别到有效配料：展示清晰的引导卡，不展示无意义的配料打分表与 PK 对比
            if (analysis.riskGrade == RiskGrade.UNSCORED) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.riskUnknownContainer,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (analysis.items.isEmpty()) "未能识别到有效食品配料" else "配料信息不足，暂不评分",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (analysis.items.isEmpty()) "请对准配料表重新拍摄，或手动输入配料。" else "部分配料尚未收录，本次不计入健康评分与 7 日趋势。请核对配料文本，已识别的成分仍可在下方查看。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                            Button(
                                onClick = onBack,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .defaultMinSize(minHeight = 46.dp)
                            ) {
                                Text("返回重新识别")
                            }
                        }
                    }
                }
            }
            if (analysis.items.isNotEmpty()) {
                // 核心产品辨识度：按 GB 7718 原始顺位展示的食品标签竖向配料表
                item {
                    NutritionLabelIngredientList(
                        items = analysis.items,
                        onlyShowRisky = onlyShowRisky,
                        onToggleFilter = { onlyShowRisky = it },
                        onSelect = { selectedIngredient = it }
                    )
                }

                // 国标 GB 28050 营养成分表（有营养数据时展示）
                if (nutrition != null) {
                    item {
                        NutritionFactsTableCard(nutrition = nutrition)
                    }
                }

                // AI 营养师流式点评
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("AI 营养师点评", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                                }
                                if (isStreamingAi) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.primary
                                    )
                                }
                            }

                            if (displayAiText.isNotBlank()) {
                                Text(
                                    text = displayAiText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurface
                                )
                            } else {
                                Text(
                                    text = "结合你的饮食目标、过敏原和配料顺位，给出一句人话版购买建议。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }

                            Button(
                                onClick = { viewModel.requestAiCommentary() },
                                enabled = !isStreamingAi,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (displayAiText.isBlank()) "让 AI 点评一下" else "重新点评")
                            }
                        }
                    }
                }

                // 找一款零食 PK 对比
                item {
                    OutlinedButton(
                        onClick = { onStartCompare(current.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.primary)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("和其他食品 PK 对比", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 折叠区：体检要点 + 原始配料文本
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { showRawDetails = !showRawDetails }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "查看评估摘要与原始配料原文",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurfaceVariant
                            )
                            Icon(
                                imageVector = if (showRawDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showRawDetails) "收起" else "展开",
                                tint = ext.textMuted
                            )
                        }

                        AnimatedVisibility(visible = showRawDetails) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider(color = ext.labelRuleLight)
                                if (analysis.highlights.isNotEmpty()) {
                                    Text("评估摘要", style = MaterialTheme.typography.labelMedium, color = ext.textMuted)
                                    analysis.highlights.forEach { line ->
                                        Text("• $line", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                    }
                                }
                                Text("原始配料表", style = MaterialTheme.typography.labelMedium, color = ext.textMuted)
                                Text(
                                    text = current.rawIngredients,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    selectedIngredient?.let { item ->
        IngredientDetailBottomSheet(
            item = item,
            onDismiss = { selectedIngredient = null }
        )
    }
}

@Composable
private fun NutritionFactsTableCard(nutrition: NutritionFacts) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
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
                    .height(3.dp)
                    .background(ext.labelRuleHeavy)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "营养成分表",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ext.labelInk
                )
                Text(
                    text = "每 100g / 100ml",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted
                )
            }
            HorizontalDivider(thickness = 1.dp, color = ext.labelRuleHeavy)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                nutrition.energyKj?.let { NutritionCell("能量", "${formatMetric(it)} kJ", false, Modifier.weight(1f)) }
                nutrition.sugarG?.let { NutritionCell("糖", "${formatMetric(it)} g", it >= 10.0, Modifier.weight(1f)) }
                nutrition.fatG?.let { NutritionCell("脂肪", "${formatMetric(it)} g", it >= 17.5, Modifier.weight(1f)) }
                nutrition.sodiumMg?.let { NutritionCell("钠", "${formatMetric(it)} mg", it >= 600.0, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun NutritionCell(
    label: String,
    value: String,
    isHigh: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = ext.textMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (isHigh) ext.riskRed else colors.onSurface
        )
    }
}

private fun formatMetric(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(java.util.Locale.CHINA, "%.1f", value)
}
