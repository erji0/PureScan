package com.purescan.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purescan.app.domain.model.MatchedIngredient
import com.purescan.app.domain.model.RiskLevel
import com.purescan.app.ui.theme.PureScanThemeTokens

@Composable
fun riskLevelStyle(level: RiskLevel): Pair<Color, Color> {
    val ext = PureScanThemeTokens.colors
    return when (level) {
        RiskLevel.RED -> ext.riskRed to ext.riskRedContainer
        RiskLevel.YELLOW -> ext.riskYellow to ext.riskYellowContainer
        RiskLevel.GREEN -> ext.riskGreen to ext.riskGreenContainer
        RiskLevel.UNKNOWN -> ext.riskUnknown to ext.riskUnknownContainer
    }
}

@Composable
fun CompactTrafficSummaryRow(
    redCount: Int,
    yellowCount: Int,
    greenCount: Int,
    modifier: Modifier = Modifier
) {
    val ext = PureScanThemeTokens.colors
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompactTrafficBadge("红灯", redCount, ext.riskRed, ext.riskRedContainer)
        CompactTrafficBadge("黄灯", yellowCount, ext.riskYellow, ext.riskYellowContainer)
        CompactTrafficBadge("绿灯", greenCount, ext.riskGreen, ext.riskGreenContainer)
    }
}

@Composable
private fun CompactTrafficBadge(
    label: String,
    count: Int,
    accent: Color,
    container: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = "$label $count",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

/**
 * 食品营养标签风格：按 GB 7718 含量递减顺位展示的竖向配料清单（全面适配亮/暗主题与 48dp 触控规范）
 */
@Composable
fun NutritionLabelIngredientList(
    items: List<MatchedIngredient>,
    onlyShowRisky: Boolean,
    onToggleFilter: (Boolean) -> Unit,
    onSelect: (MatchedIngredient) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val orderedItems = items.sortedWith(
        compareBy<MatchedIngredient> { it.positionIndex }
            .thenBy { if (it.isNested) 1 else 0 }
    )
    val displayItems = if (onlyShowRisky) {
        orderedItems.filter { it.riskLevel == RiskLevel.RED || it.riskLevel == RiskLevel.YELLOW || it.triggeredByProfile }
    } else {
        orderedItems
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, ext.labelRuleHeavy.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(ext.labelRuleHeavy)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "配料顺位透视表",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ext.labelInk
                    )
                    Text(
                        text = "按包装原始顺序（越靠前含量越高，权重越大）",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (onlyShowRisky) ext.riskRedContainer else colors.surfaceVariant,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleFilter(!onlyShowRisky) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (onlyShowRisky) "仅看风险 · 开" else "仅看风险",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (onlyShowRisky) ext.riskRed else colors.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.5.dp, color = ext.labelRuleHeavy)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "顺位",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted,
                    modifier = Modifier.width(34.dp)
                )
                Text(
                    text = "成分名称 / 含量权重",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "风险评估",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted
                )
            }

            HorizontalDivider(thickness = 1.dp, color = ext.labelRuleLight)

            if (displayItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 22.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (onlyShowRisky) "未检出红/黄灯风险成分，配料非常干净" else "暂无可展示配料条目",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.riskGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                displayItems.forEachIndexed { idx, item ->
                    IngredientOrderRow(
                        item = item,
                        onClick = { onSelect(item) }
                    )
                    if (idx < displayItems.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.75.dp,
                            color = ext.labelRuleLight
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = ext.labelRuleLight)
            Text(
                text = "点击任意一行可查看国标说明与风险原因",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textMuted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun IngredientOrderRow(
    item: MatchedIngredient,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val (fg, bg) = riskLevelStyle(item.riskLevel)
    val isTopTier = item.positionIndex <= 3 && !item.isNested
    val tierFraction = when {
        item.positionIndex <= 3 -> 1.0f
        item.positionIndex <= 8 -> 0.62f
        else -> 0.34f
    }
    val tierLabel = when {
        item.isNested -> "复合子料"
        item.positionIndex <= 3 -> "主要成分"
        item.positionIndex <= 8 -> "次要成分"
        else -> "少量添加"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 54.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (isTopTier) 12.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(34.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (item.isNested) {
                Icon(
                    imageVector = Icons.Rounded.SubdirectoryArrowRight,
                    contentDescription = "复合子料",
                    tint = ext.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = item.positionIndex.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = if (isTopTier) 13.sp else 12.sp
                    ),
                    fontWeight = if (isTopTier) FontWeight.ExtraBold else FontWeight.Medium,
                    color = if (isTopTier) ext.labelInk else ext.textMuted
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.rawText,
                    style = if (isTopTier) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isTopTier || item.riskLevel == RiskLevel.RED) FontWeight.Bold else FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.triggeredByProfile) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "命中个人禁忌",
                        tint = ext.riskRed,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(tierFraction)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(fg.copy(alpha = 0.8f))
                    )
                }
                Text(
                    text = "$tierLabel · ${item.category}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = bg
            ) {
                Text(
                    text = when (item.riskLevel) {
                        RiskLevel.RED -> "红灯"
                        RiskLevel.YELLOW -> "黄灯"
                        RiskLevel.GREEN -> "绿灯"
                        RiskLevel.UNKNOWN -> "常规"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = fg
                )
            }
            if (item.effectivePenalty > 0) {
                Text(
                    text = "-${item.effectivePenalty} 分",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IngredientDetailBottomSheet(
    item: MatchedIngredient,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val (fg, bg) = riskLevelStyle(item.riskLevel)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                    Text(
                        text = item.riskLevel.label,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg
                    )
                }
                Text(
                    text = item.matchedName,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
            }

            if (item.rawText != item.matchedName) {
                Text(
                    text = "包装标注原词：${item.rawText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoBadge(label = "分类", value = item.category)
                InfoBadge(label = "配料顺位", value = "第 ${item.positionIndex} 位${if (item.isNested) "(子料)" else ""}")
                if (item.gbCode.isNotBlank()) {
                    InfoBadge(label = "参考标准", value = item.gbCode)
                }
            }

            if (item.effectivePenalty > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.riskRedContainer
                ) {
                    Text(
                        text = "本次顺位加权扣分：-${item.effectivePenalty} 分${if (item.triggeredByProfile) "（含个人健康档案加严）" else ""}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.riskRed,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "成分通俗解读",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant
            )

            if (item.cautionTags.isNotEmpty()) {
                Text(
                    text = "适用警示标签",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item.cautionTags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.riskYellowContainer
                        ) {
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

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun InfoBadge(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
        }
    }
}
