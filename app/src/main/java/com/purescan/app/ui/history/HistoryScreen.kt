package com.purescan.app.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.model.RiskGrade
import com.purescan.app.domain.model.RiskLevel
import com.purescan.app.ui.components.riskGradeColors
import com.purescan.app.ui.components.riskGradeLabel
import com.purescan.app.ui.home.RecentRecordCard
import com.purescan.app.ui.theme.PureScanThemeTokens
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(
    repository: PureScanRepository,
    snackbarHostState: SnackbarHostState,
    preselectedCompareId: Long? = null,
    startInCompareMode: Boolean = false,
    onOpenRecord: (Long) -> Unit,
    onOpenCompare: (Long, Long) -> Unit
) {
    val allRecords by repository.observeAllRecords().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var compareMode by remember(preselectedCompareId, startInCompareMode) {
        mutableStateOf(startInCompareMode || preselectedCompareId != null)
    }
    var selectedForCompare by remember(preselectedCompareId) {
        mutableStateOf(if (preselectedCompareId != null) listOf(preselectedCompareId) else emptyList())
    }

    val filtered = remember(allRecords, query, filter) {
        allRecords.filter { r ->
            val matchQuery = query.isBlank() ||
                r.productName.contains(query, ignoreCase = true) ||
                r.brand.contains(query, ignoreCase = true) ||
                r.rawIngredients.contains(query, ignoreCase = true)
            val matchFilter = when (filter) {
                "FAV" -> r.isFavorite
                "ALL" -> true
                else -> r.riskGrade == filter
            }
            matchQuery && matchFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("扫描记录与 PK", style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
                Text("共 ${allRecords.size} 条本地记录", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            FilterChip(
                selected = compareMode,
                onClick = {
                    compareMode = !compareMode
                    if (!compareMode) selectedForCompare = emptyList()
                },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text(if (compareMode) "退出 PK" else "PK 对比") }
            )
        }

        if (compareMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "选择 2 条记录进行对比（已选 ${selectedForCompare.size}/2）",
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("开始 PK")
                    }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜索商品名、品牌或配料关键词...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val filters = listOf(
                "ALL" to "全部",
                RiskGrade.SAFE.name to "放心优选",
                RiskGrade.MODERATE.name to "适量食用",
                RiskGrade.HIGH_RISK.name to "建议避坑",
                "FAV" to "我的收藏"
            )
            items(filters) { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (allRecords.isEmpty()) "暂无扫描记录，回首页点「扫配料」开始体检" else "没有符合当前筛选条件的记录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filtered, key = { it.id }) { record ->
                    val isSelected = record.id in selectedForCompare
                    RecentRecordCard(
                        record = record,
                        onClick = {
                            if (compareMode) {
                                selectedForCompare = when {
                                    isSelected -> selectedForCompare - record.id
                                    selectedForCompare.size < 2 -> selectedForCompare + record.id
                                    else -> listOf(selectedForCompare[1], record.id)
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
                                    tint = if (isSelected) colors.primary else ext.textMuted
                                )
                            } else {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            repository.deleteRecord(record.id)
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = "已删除「${record.productName}」",
                                                actionLabel = "撤销",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                repository.restoreRecord(record)
                                            }
                                        }
                                    },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "删除记录",
                                        tint = ext.textMuted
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(
    leftId: Long,
    rightId: Long,
    repository: PureScanRepository,
    onBack: () -> Unit
) {
    val left by repository.observeRecordById(leftId).collectAsState(initial = null)
    val right by repository.observeRecordById(rightId).collectAsState(initial = null)
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val leftAnalysis = remember(left) { left?.let { repository.decodeAnalysis(it) } }
    val rightAnalysis = remember(right) { right?.let { repository.decodeAnalysis(it) } }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("食品配料健康 PK") },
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
                    shape = RoundedCornerShape(14.dp),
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
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("核心指标对比", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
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
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("高危红灯成分对比", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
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
    val (fg, bg) = riskGradeColors(grade)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(if (isWinner) 2.dp else 1.dp, if (isWinner) ext.riskGreen else colors.outline)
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = ext.riskGreen
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
            }

            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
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
