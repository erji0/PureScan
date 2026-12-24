package com.purescan.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purescan.app.ui.theme.PureScanThemeTokens

data class DailyScoreBar(
    val dayLabel: String,   // 如 "周五" / "今天"
    val dateLabel: String,  // 如 "12/18" / "12/24"
    val avgScore: Int?,
    val count: Int,
    val isToday: Boolean = false
)

/**
 * 近 7 日健康分趋势图：
 * - 真实星期 + 日期双行横轴（如 周五 / 12/18）
 * - 80 分水平虚线优选线
 * - 柱顶直接标注分值；无记录日使用柔和灰色占位短条
 */
@Composable
fun WeeklyStatsChart(
    bars: List<DailyScoreBar>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    val emptyPlaceholderColor = colors.outline.copy(alpha = 0.45f)
    val refLineColor = colors.outline.copy(alpha = 0.7f)

    val summarySpeech = bars.joinToString("，") { bar ->
        "${bar.dayLabel}${bar.dateLabel}${bar.avgScore?.let { "${it}分" } ?: "无记录"}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "近7日健康分趋势：$summarySpeech" }
    ) {
        // 柱顶分值行（与下方 7 根柱子严格对齐）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { bar ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = bar.avgScore?.toString() ?: "",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 12.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val slotWidth = size.width / bars.size
            val barWidth = (slotWidth * 0.48f).coerceAtMost(24.dp.toPx())
            val maxBarHeight = size.height - 4.dp.toPx()

            // 80 分优选虚线
            val refY = size.height - maxBarHeight * 0.8f
            drawLine(
                color = refLineColor,
                start = Offset(0f, refY),
                end = Offset(size.width, refY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            bars.forEachIndexed { index, bar ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f
                val score = bar.avgScore

                if (score != null && score > 0) {
                    val h = (maxBarHeight * (score.coerceIn(0, 100) / 100f)).coerceAtLeast(14.dp.toPx())
                    val brush = when {
                        score >= 80 -> Brush.verticalGradient(listOf(Color(0xFF14B8A6), ext.riskGreen))
                        score >= 55 -> Brush.verticalGradient(listOf(Color(0xFFF59E0B), ext.riskYellow))
                        else -> Brush.verticalGradient(listOf(Color(0xFFEF4444), ext.riskRed))
                    }
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth * 0.42f, barWidth * 0.42f)
                    )
                } else {
                    // 无记录日柔和灰色占位短条
                    val placeholderH = 6.dp.toPx()
                    drawRoundRect(
                        color = emptyPlaceholderColor,
                        topLeft = Offset(left, size.height - placeholderH),
                        size = Size(barWidth, placeholderH),
                        cornerRadius = CornerRadius(placeholderH / 2f, placeholderH / 2f)
                    )
                }
            }
        }

        // 横轴双行：星期 + 真实日期
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { bar ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = bar.dayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (bar.isToday) colors.primary else ext.textMuted
                    )
                    Text(
                        text = bar.dateLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontSize = 11.sp
                        ),
                        fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (bar.isToday) colors.primary else ext.textMuted
                    )
                }
            }
        }
    }
}
