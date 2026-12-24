package com.purescan.app.ui.history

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.model.RiskGrade
import com.purescan.app.domain.model.RiskLevel
import com.purescan.app.ui.components.riskGradeLabel
import com.purescan.app.ui.components.scoreTierColors
import com.purescan.app.ui.home.RecentRecordCard
import com.purescan.app.ui.theme.PureScanThemeTokens
import com.purescan.app.ui.viewmodel.HistoryViewModel
import com.purescan.app.ui.viewmodel.PureScanViewModelFactory
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    repository: PureScanRepository,
    snackbarHostState: SnackbarHostState,
    preselectedCompareId: Long? = null,
    startInCompareMode: Boolean = false,
    onOpenRecord: (Long) -> Unit,
    onOpenCompare: (Long, Long) -> Unit
) {
    val viewModel: HistoryViewModel = viewModel(
        key = "history_${preselectedCompareId}_${startInCompareMode}",
        factory = PureScanViewModelFactory(
            repository = repository,
            preselectedCompareId = preselectedCompareId,
            startInCompareMode = startInCompareMode
        )
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val totalCount = uiState.totalCount
    val filtered = uiState.filteredRecords
    val query = uiState.query
    val filter = uiState.filter
    val compareMode = uiState.compareMode
    val selectedForCompare = uiState.selectedForCompare

    val groupedByDay = remember(filtered) { groupRecordsByDateBucket(filtered) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 顶部标题栏 + PK 对比切换胶囊
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "扫描记录",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onBackground
                )
                Text(
                    text = "共 $totalCount 条记录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (compareMode) colors.primary else colors.primaryContainer,
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { viewModel.toggleCompareMode() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                        contentDescription = null,
                        tint = if (compareMode) colors.onPrimary else colors.onPrimaryContainer,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = if (compareMode) "退出 PK" else "PK 对比",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (compareMode) colors.onPrimary else colors.onPrimaryContainer
                    )
                }
            }
        }

        // PK 对比模式提示条
        AnimatedVisibility(visible = compareMode) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "选择 2 款食品并排对比（已选 ${selectedForCompare.size}/2）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (selectedForCompare.size == 2) {
                                onOpenCompare(selectedForCompare[0], selectedForCompare[1])
                            }
                        },
                        enabled = selectedForCompare.size == 2,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("开始 PK", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // 全圆角胶囊搜索框（与百科页风格一致）
        OutlinedTextField(
            value = query,
            onValueChange = { viewModel.setQuery(it) },
            placeholder = {
                Text(
                    text = "搜索商品名、品牌或配料关键词",
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = ext.textMuted)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setQuery("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空搜索", tint = ext.textMuted)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = colors.outline.copy(alpha = 0.6f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        // 一体式圆角分段筛选条（全部 / 优选 / 适量 / 避坑 / 收藏）
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colors.surfaceVariant.copy(alpha = 0.85f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(
                    Triple("ALL", "全部", null),
                    Triple(RiskGrade.SAFE.name, "优选", ext.riskGreen),
                    Triple(RiskGrade.MODERATE.name, "适量", ext.riskYellow),
                    Triple(RiskGrade.HIGH_RISK.name, "避坑", ext.riskRed),
                    Triple("FAV", "收藏", null)
                )
                tabs.forEach { (key, label, dotColor) ->
                    val selected = filter == key
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) colors.surface else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { viewModel.setFilter(key) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (key == "FAV") {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = if (selected) ext.riskYellow else ext.textMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            } else if (dotColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 记录列表或空状态
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (totalCount == 0) "还没有扫描记录" else "没有找到匹配的记录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (totalCount == 0) {
                                "点击底部中间「扫描」按钮，扫条形码或拍配料表即可生成健康报告"
                            } else {
                                "可以尝试更换关键词或清空当前风险筛选"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (totalCount > 0 && (query.isNotBlank() || filter != "ALL")) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.setQuery("")
                                    viewModel.setFilter("ALL")
                                },
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text("清空筛选")
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                groupedByDay.forEach { (bucketTitle, records) ->
                    item(key = "header_$bucketTitle") {
                        Text(
                            text = bucketTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(records, key = { it.id }) { record ->
                        val isSelected = record.id in selectedForCompare
                        RecentRecordCard(
                            record = record,
                            onClick = {
                                if (compareMode) {
                                    if (record.healthScore < 0 || record.riskGrade == RiskGrade.UNSCORED.name) {
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar("未识别到配料的记录无法参与 PK 对比")
                                        }
                                    } else {
                                        viewModel.toggleSelectForCompare(record.id)
                                    }
                                } else {
                                    onOpenRecord(record.id)
                                }
                            },
                            trailing = {
                                if (compareMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isSelected) "已选中对比" else "选择对比",
                                        tint = if (isSelected) colors.primary else ext.textMuted,
                                        modifier = Modifier.size(24.dp)
                                    )
                                } else {
                                    IconButton(
                                        onClick = {
                                            viewModel.deleteRecord(record)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "已删除「${record.productName}」",
                                                    actionLabel = "撤销",
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    viewModel.restoreRecord(record)
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "删除记录",
                                            tint = ext.textMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun groupRecordsByDateBucket(records: List<ScanRecordEntity>): List<Pair<String, List<ScanRecordEntity>>> {
    val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
    val todayKey = dayFmt.format(Date())
    val yesterdayKey = dayFmt.format(
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }.time
    )

    val buckets = linkedMapOf<String, MutableList<ScanRecordEntity>>()
    for (record in records) {
        val key = dayFmt.format(Date(record.scannedAt))
        val label = when (key) {
            todayKey -> "今天"
            yesterdayKey -> "昨天"
            else -> "更早记录"
        }
        buckets.getOrPut(label) { mutableListOf() }.add(record)
    }
    return buckets.entries.map { it.key to it.value }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(
    leftId: Long,
    rightId: Long,
    repository: PureScanRepository,
    onBack: () -> Unit
) {
    val leftFlow = remember(repository, leftId) { repository.observeRecordById(leftId) }
    val rightFlow = remember(repository, rightId) { repository.observeRecordById(rightId) }
    val left by leftFlow.collectAsState(initial = null)
    val right by rightFlow.collectAsState(initial = null)
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val leftAnalysis = remember(left) { left?.let { repository.decodeAnalysis(it) } }
    val rightAnalysis = remember(right) { right?.let { repository.decodeAnalysis(it) } }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("同类零食健康对比") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        val l = left
        val r = right
        if (l == null || r == null || leftAnalysis == null || rightAnalysis == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("正在载入对比数据...", color = colors.onSurfaceVariant)
            }
            return@Scaffold
        }

        val winner = when {
            l.healthScore > r.healthScore -> 1
            r.healthScore > l.healthScore -> 2
            else -> 0
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompareHeaderCard(
                        name = l.productName,
                        score = l.healthScore,
                        grade = l.riskGrade,
                        isWinner = winner == 1,
                        modifier = Modifier.weight(1f)
                    )
                    CompareHeaderCard(
                        name = r.productName,
                        score = r.healthScore,
                        grade = r.riskGrade,
                        isWinner = winner == 2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.riskGreenContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = ext.riskGreen)
                        val verdict = when (winner) {
                            1 -> "更推荐「${l.productName}」，健康分高出 ${l.healthScore - r.healthScore} 分"
                            2 -> "更推荐「${r.productName}」，健康分高出 ${r.healthScore - l.healthScore} 分"
                            else -> "两款产品健康分打成平手，可结合个人红灯成分与偏好选择"
                        }
                        Text(verdict, style = MaterialTheme.typography.titleMedium, color = ext.riskGreen)
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("核心指标对比", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        CompareMetricRow("综合健康分", "${l.healthScore} 分", "${r.healthScore} 分", l.healthScore >= r.healthScore, r.healthScore >= l.healthScore)
                        HorizontalDivider(color = ext.labelRuleLight)
                        CompareMetricRow("红灯高危项", "${l.redCount} 项", "${r.redCount} 项", l.redCount <= r.redCount, r.redCount <= l.redCount)
                        HorizontalDivider(color = ext.labelRuleLight)
                        CompareMetricRow("黄灯注意项", "${l.yellowCount} 项", "${r.yellowCount} 项", l.yellowCount <= r.yellowCount, r.yellowCount <= l.yellowCount)
                        HorizontalDivider(color = ext.labelRuleLight)
                        CompareMetricRow("绿灯安全项", "${l.greenCount} 项", "${r.greenCount} 项", l.greenCount >= r.greenCount, r.greenCount >= l.greenCount)
                        HorizontalDivider(color = ext.labelRuleLight)
                        CompareMetricRow("配料总项数", "${leftAnalysis.items.size} 种", "${rightAnalysis.items.size} 种", leftAnalysis.items.size <= rightAnalysis.items.size, rightAnalysis.items.size <= leftAnalysis.items.size)
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("高危红灯成分对比", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
                        val leftReds = leftAnalysis.items.filter { it.riskLevel == RiskLevel.RED }.map { it.matchedName }
                        val rightReds = rightAnalysis.items.filter { it.riskLevel == RiskLevel.RED }.map { it.matchedName }

                        Text(
                            text = "${l.productName}：${if (leftReds.isEmpty()) "无红灯高危成分" else leftReds.joinToString("、")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (leftReds.isEmpty()) ext.riskGreen else ext.riskRed
                        )
                        Text(
                            text = "${r.productName}：${if (rightReds.isEmpty()) "无红灯高危成分" else rightReds.joinToString("、")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (rightReds.isEmpty()) ext.riskGreen else ext.riskRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareHeaderCard(
    name: String,
    score: Int,
    grade: String,
    isWinner: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val (fg, bg) = scoreTierColors(score)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(if (isWinner) 2.dp else 1.dp, if (isWinner) ext.riskGreen else colors.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isWinner) {
                Surface(shape = RoundedCornerShape(999.dp), color = ext.riskGreenContainer) {
                    Text(
                        text = "本轮胜出",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = ext.riskGreen
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(22.dp))
            }

            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "$score",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                    color = fg
                )
            }
            Text(text = riskGradeLabel(grade), style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

@Composable
private fun CompareMetricRow(
    label: String,
    leftVal: String,
    rightVal: String,
    leftBetter: Boolean,
    rightBetter: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = leftVal,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Start,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (leftBetter) FontWeight.Bold else FontWeight.Normal,
            color = if (leftBetter) ext.riskGreen else colors.onSurface
        )
        Text(
            text = label,
            modifier = Modifier.weight(1.4f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant
        )
        Text(
            text = rightVal,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (rightBetter) FontWeight.Bold else FontWeight.Normal,
            color = if (rightBetter) ext.riskGreen else colors.onSurface
        )
    }
}
