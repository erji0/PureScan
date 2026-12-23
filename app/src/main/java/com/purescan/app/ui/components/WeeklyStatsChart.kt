package com.purescan.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.purescan.app.ui.theme.PureScanThemeTokens

data class DailyScoreBar(
    val dayLabel: String,
    val avgScore: Int?,
    val count: Int
)

/**
 * 亮/暗双主题自适应的近 7 日饮食健康分趋势柱状图
 */
@Composable
fun WeeklyStatsChart(
    bars: List<DailyScoreBar>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val trackColor = colors.surfaceVariant
    val ruleColor = ext.labelRuleLight

    val summarySpeech = bars.joinToString("，") { bar ->
        "${bar.dayLabel}${bar.avgScore?.let { "${it}分" } ?: "无记录"}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "近7日健康分趋势：$summarySpeech" }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .padding(horizontal = 4.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val slotWidth = size.width / bars.size
            val barWidth = (slotWidth * 0.42f).coerceAtMost(22.dp.toPx())
            val maxBarHeight = size.height - 10.dp.toPx()

            val refY = size.height - maxBarHeight * 0.8f
            drawLine(
                color = ruleColor,
                start = Offset(0f, refY),
                end = Offset(size.width, refY),
                strokeWidth = 1.dp.toPx()
            )

            bars.forEachIndexed { index, bar ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, size.height - maxBarHeight),
                    size = Size(barWidth, maxBarHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )

                val score = bar.avgScore
                if (score != null && score > 0) {
                    val h = (maxBarHeight * (score.coerceIn(0, 100) / 100f)).coerceAtLeast(8.dp.toPx())
                    val color = when {
                        score >= 80 -> ext.riskGreen
                        score >= 55 -> ext.riskYellow
                        else -> ext.riskRed
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { bar ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = bar.avgScore?.toString() ?: "-",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (bar.avgScore != null) colors.onSurfaceVariant else ext.textMuted
                    )
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textMuted
                    )
                }
            }
        }
    }
}
