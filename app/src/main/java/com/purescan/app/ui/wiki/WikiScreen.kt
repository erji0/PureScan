package com.purescan.app.ui.wiki

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.purescan.app.data.local.entity.IngredientEntity
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.model.RiskLevel
import com.purescan.app.ui.components.riskLevelStyle
import com.purescan.app.ui.theme.PureScanThemeTokens

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WikiScreen(
    repository: PureScanRepository
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    var query by remember { mutableStateOf("") }
    var riskFilter by remember { mutableStateOf("ALL") }
    var selectedEntity by remember { mutableStateOf<IngredientEntity?>(null) }

    val items by remember(query, riskFilter) {
        repository.searchIngredients(query, riskFilter)
    }.collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("国标添加剂红黑榜百科", style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
            Text("依据 GB 2760 收录", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜添加剂名、别名（如 E950 / 奶精 / 阿斯巴甜）...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val chips = listOf(
                "ALL" to "全部成分",
                "RED" to "红灯高危",
                "YELLOW" to "黄灯注意",
                "GREEN" to "绿灯安心"
            )
            items(chips) { (key, label) ->
                FilterChip(
                    selected = riskFilter == key,
                    onClick = { riskFilter = key },
                    label = { Text(label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(items, key = { it.id }) { entity ->
                val level = runCatching { RiskLevel.valueOf(entity.riskLevel) }.getOrDefault(RiskLevel.UNKNOWN)
                val (fg, bg) = riskLevelStyle(level)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { selectedEntity = entity },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(entity.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                if (entity.gbCode.isNotBlank()) {
                                    Text(entity.gbCode, style = MaterialTheme.typography.labelMedium, color = ext.textMuted)
                                }
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                                Text(
                                    text = level.label,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }
                        Text(
                            text = "${entity.category} · ${entity.summary}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    selectedEntity?.let { entity ->
        val level = runCatching { RiskLevel.valueOf(entity.riskLevel) }.getOrDefault(RiskLevel.UNKNOWN)
        val (fg, bg) = riskLevelStyle(level)
        ModalBottomSheet(onDismissRequest = { selectedEntity = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                        Text(
                            text = level.label,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg
                        )
                    }
                    Text(entity.name, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                }

                Text(
                    text = "分类：${entity.category}   参考标准：${entity.gbCode.ifBlank { "通用原料" }}   基础扣分：-${entity.basePenalty}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                if (entity.aliasList().isNotEmpty()) {
                    Text(
                        text = "常见别名：${entity.aliasList().joinToString("、")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                Text("通俗风险解读", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(entity.summary, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)

                if (entity.cautionTagList().isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        entity.cautionTagList().forEach { tag ->
                            Surface(shape = RoundedCornerShape(999.dp), color = ext.riskYellowContainer) {
                                Text(
                                    text = tag,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.riskYellow
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
