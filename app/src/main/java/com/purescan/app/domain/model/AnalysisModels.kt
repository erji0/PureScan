package com.purescan.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class RiskLevel(val label: String) {
    RED("红灯高危"),
    YELLOW("黄灯注意"),
    GREEN("绿灯安全"),
    UNKNOWN("常规未分级")
}

@Serializable
enum class RiskGrade(val label: String, val subtitle: String) {
    SAFE("放心优选", "配料干净度较高，可作为日常安心之选"),
    MODERATE("适量食用", "含部分糖油或常规添加剂，建议控制食用频次"),
    HIGH_RISK("建议避坑", "检出高风险成分或触发个人禁忌预警，请谨慎选择"),
    UNSCORED("未评分", "未识别到有效配料成分，建议重新拍摄清晰配料表或手动输入")
}

data class ParsedToken(
    val rawName: String,
    val normalizedName: String,
    val positionIndex: Int, // 1-based top-level order per GB 7718
    val isNested: Boolean = false,
    val parentName: String? = null
)

@Serializable
data class MatchedIngredient(
    val rawText: String,
    val matchedName: String,
    val category: String,
    val riskLevel: RiskLevel,
    val positionIndex: Int,
    val isNested: Boolean = false,
    val effectivePenalty: Int = 0,
    val gbCode: String = "",
    val summary: String = "",
    val cautionTags: List<String> = emptyList(),
    val triggeredByProfile: Boolean = false
)

@Serializable
data class IngredientAnalysisResult(
    val healthScore: Int,
    val riskGrade: RiskGrade,
    val redCount: Int,
    val yellowCount: Int,
    val greenCount: Int,
    val unknownCount: Int,
    val items: List<MatchedIngredient>,
    val triggeredAlerts: List<String>,
    val highlights: List<String>
)
