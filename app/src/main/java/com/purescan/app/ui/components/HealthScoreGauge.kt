package com.purescan.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purescan.app.domain.model.RiskGrade
import com.purescan.app.ui.theme.PureScanThemeTokens
import kotlin.math.roundToInt

/**
 * 自适应亮/暗主题与系统“移除动画”的健康评分圆环仪表盘
 */
@Composable
fun HealthScoreGauge(
    score: Int,
    grade: RiskGrade,
    modifier: Modifier = Modifier,
    size: Dp = 152.dp
) {
    val isCompact = size <= 130.dp
    val reduceMotion = rememberReduceMotion()
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val isUnscored = score < 0 || grade == RiskGrade.UNSCORED
    val targetFraction = if (isUnscored) 0f else (score.coerceIn(0, 100)) / 100f
    var animTarget by remember { mutableFloatStateOf(if (reduceMotion) targetFraction else 0f) }

    LaunchedEffect(score, reduceMotion) {
        animTarget = targetFraction
    }

    val animatedFraction by animateFloatAsState(
        targetValue = animTarget,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = 650, easing = FastOutSlowInEasing)
        },
        label = "healthScoreArc"
    )

    val (accentColor, badgeBg) = when (grade) {
        RiskGrade.SAFE -> ext.riskGreen to ext.riskGreenContainer
        RiskGrade.MODERATE -> ext.riskYellow to ext.riskYellowContainer
        RiskGrade.HIGH_RISK -> ext.riskRed to ext.riskRedContainer
        RiskGrade.UNSCORED -> ext.riskUnknown to ext.riskUnknownContainer
    }
    val trackColor = colors.surfaceVariant

    Box(
        modifier = modifier
            .size(size)
            .clearAndSetSemantics {
                contentDescription = if (isUnscored) "未识别到有效配料，未评分" else "健康评分 $score 分，评级 ${grade.label}"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = if (isCompact) 10.dp.toPx() else 13.dp.toPx()
            val inset = strokeWidth / 2f + 3.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            val sweep = 240f * animatedFraction
            if (sweep > 0.5f) {
                drawArc(
                    color = accentColor,
                    startAngle = 150f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 3.dp)
        ) {
            Text(
                text = if (isUnscored) "--" else "${(animatedFraction * 100f).roundToInt()}",
                fontSize = if (isCompact) 32.sp else 42.sp,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                color = accentColor
            )
            if (!isCompact) {
                Text(
                    text = if (isUnscored) "暂不计分" else "健康指数 / 100",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .padding(top = if (isCompact) 2.dp else 4.dp)
                    .background(badgeBg, RoundedCornerShape(999.dp))
                    .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = 3.dp)
            ) {
                Text(
                    text = grade.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
fun riskGradeColors(gradeName: String): Pair<Color, Color> {
    val ext = PureScanThemeTokens.colors
    return when (gradeName) {
        RiskGrade.SAFE.name -> ext.riskGreen to ext.riskGreenContainer
        RiskGrade.MODERATE.name -> ext.riskYellow to ext.riskYellowContainer
        else -> ext.riskRed to ext.riskRedContainer
    }
}

/**
 * 与趋势图完全统一的分数色系（>=80 绿、55..79 黄、<55 红）
 */
@Composable
fun scoreTierColors(score: Int): Pair<Color, Color> {
    val ext = PureScanThemeTokens.colors
    return when {
        score < 0 -> ext.riskUnknown to ext.riskUnknownContainer
        score >= 80 -> ext.riskGreen to ext.riskGreenContainer
        score >= 55 -> ext.riskYellow to ext.riskYellowContainer
        else -> ext.riskRed to ext.riskRedContainer
    }
}

fun shortGradeLabel(gradeName: String, score: Int): String = when {
    gradeName == RiskGrade.UNSCORED.name || score < 0 -> "未识别"
    gradeName == RiskGrade.HIGH_RISK.name || score < 55 -> "避坑"
    score >= 80 && gradeName == RiskGrade.SAFE.name -> "优秀"
    score >= 80 -> "优选"
    else -> "适量"
}

fun riskGradeLabel(gradeName: String): String =
    runCatching { RiskGrade.valueOf(gradeName).label }.getOrDefault("待评估")
