package com.purescan.app.domain.scoring

import com.purescan.app.data.local.entity.DietGoal
import com.purescan.app.data.local.entity.IngredientEntity
import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.domain.model.IngredientAnalysisResult
import com.purescan.app.domain.model.MatchedIngredient
import com.purescan.app.domain.model.ParsedToken
import com.purescan.app.domain.model.RiskGrade
import com.purescan.app.domain.model.RiskLevel
import com.purescan.app.domain.parser.IngredientParser
import kotlin.math.roundToInt

/**
 * 基于 GB 7718 顺位递减原则的食品配料动态评分引擎
 *
 * - 配料顺位权重：第 1~3 位主料 ×1.5，第 4~8 位辅料 ×1.0，第 9 位及以后 ×0.7
 * - 嵌套复合配料继承父级顺位并折算 ×0.85，精准捕获隐藏在植脂末/复合调味粉中的风险成分
 * - 叠加个人健康档案（饮食目标、过敏原、自定义黑名单）动态风险预警
 */
class HealthScoreEngine {

    private data class IndexedEntry(
        val key: String,
        val entity: IngredientEntity
    )

    fun analyze(
        rawIngredientsText: String,
        knowledgeBase: List<IngredientEntity>,
        profile: UserProfileEntity = UserProfileEntity()
    ): IngredientAnalysisResult {
        val tokens = IngredientParser.parse(rawIngredientsText)
        if (tokens.isEmpty()) {
            return unscoredResult(emptyList())
        }

        val exactMap = mutableMapOf<String, IngredientEntity>()
        val allKeys = mutableListOf<IndexedEntry>()

        for (entity in knowledgeBase) {
            val normName = IngredientParser.normalizeForMatch(entity.name)
            if (normName.isNotEmpty()) {
                exactMap[normName] = entity
                allKeys.add(IndexedEntry(normName, entity))
            }
            for (alias in entity.aliasList()) {
                val normAlias = IngredientParser.normalizeForMatch(alias)
                if (normAlias.isNotEmpty()) {
                    exactMap.putIfAbsent(normAlias, entity)
                    allKeys.add(IndexedEntry(normAlias, entity))
                }
            }
        }
        // 长词优先匹配，避免“无水奶油”误匹配为短词或“焦糖色(亚硫酸铵法)”被普通“焦糖色”截胡
        val sortedByLengthDesc = allKeys.sortedByDescending { it.key.length }

        val userAllergens = profile.allergenSet()
        val userBlocked = profile.blockedSet().map { IngredientParser.normalizeForMatch(it) }.toSet()
        val dietGoal = profile.dietGoalEnum()

        val matchedItems = mutableListOf<MatchedIngredient>()
        val alerts = linkedSetOf<String>()
        var totalPenalty = 0.0
        var hasAllergenHit = false

        for (token in tokens) {
            val entity = findBestMatch(token, exactMap, sortedByLengthDesc)
            val positionMultiplier = positionWeight(token.positionIndex, token.isNested)

            val baseRisk = entity?.let { runCatching { RiskLevel.valueOf(it.riskLevel) }.getOrDefault(RiskLevel.UNKNOWN) }
                ?: RiskLevel.UNKNOWN
            val basePenalty = entity?.basePenalty ?: 0
            val cautionTags = entity?.cautionTagList().orEmpty()
            var itemPenalty = (basePenalty * positionMultiplier).roundToInt()
            var effectiveRisk = baseRisk
            var triggeredByProfile = false

            // 1. 检查个人过敏原
            for (allergen in userAllergens) {
                val tagMatch = cautionTags.any { it.contains("过敏原:$allergen") || it.contains(allergen) }
                val textMatch = token.rawName.contains(allergen) || (entity?.name?.contains(allergen) == true)
                if (tagMatch || textMatch) {
                    hasAllergenHit = true
                    triggeredByProfile = true
                    effectiveRisk = RiskLevel.RED
                    itemPenalty += 25
                    alerts.add("高危过敏原预警：含【$allergen】相关成分（${token.rawName}）")
                }
            }

            // 2. 检查用户自定义黑名单
            val isCustomBlocked = userBlocked.any { blocked ->
                blocked.isNotEmpty() && (
                    token.normalizedName.contains(blocked) ||
                        (entity != null && IngredientParser.normalizeForMatch(entity.name).contains(blocked))
                    )
            }
            if (isCustomBlocked) {
                triggeredByProfile = true
                effectiveRisk = RiskLevel.RED
                itemPenalty += 15
                alerts.add("命中个人拉黑成分：${token.rawName}")
            }

            // 3. 结合饮食目标加权
            when (dietGoal) {
                DietGoal.LOW_SUGAR -> {
                    if (cautionTags.contains("控糖慎选") && token.positionIndex <= 5) {
                        triggeredByProfile = true
                        itemPenalty += 8
                        alerts.add("控糖减脂警示：前排含添加糖/高升糖成分（${token.rawName}）")
                    }
                }
                DietGoal.FITNESS -> {
                    if (cautionTags.any { it == "减脂慎选" || it == "反式脂肪风险" } && token.positionIndex <= 6) {
                        triggeredByProfile = true
                        itemPenalty += 6
                        alerts.add("健身减脂警示：注意油脂/高热量成分（${token.rawName}）")
                    }
                }
                DietGoal.KIDS -> {
                    if (cautionTags.contains("儿童慎选")) {
                        triggeredByProfile = true
                        if (effectiveRisk == RiskLevel.YELLOW) effectiveRisk = RiskLevel.RED
                        itemPenalty += 8
                        alerts.add("儿童友好警示：含儿童慎选成分（${token.rawName}）")
                    }
                }
                DietGoal.PREGNANT -> {
                    if (cautionTags.contains("孕期慎选")) {
                        triggeredByProfile = true
                        if (effectiveRisk == RiskLevel.YELLOW) effectiveRisk = RiskLevel.RED
                        itemPenalty += 10
                        alerts.add("孕期谨慎警示：含孕期建议回避成分（${token.rawName}）")
                    }
                }
                DietGoal.NORMAL -> Unit
            }

            totalPenalty += itemPenalty

            matchedItems.add(
                MatchedIngredient(
                    rawText = token.rawName,
                    matchedName = entity?.name ?: token.rawName,
                    category = entity?.category ?: "常规食品配料",
                    riskLevel = effectiveRisk,
                    positionIndex = token.positionIndex,
                    isNested = token.isNested,
                    effectivePenalty = itemPenalty,
                    gbCode = entity?.gbCode ?: "",
                    summary = entity?.summary ?: "暂未收录高风险警示，属于常规食品原料或地方特色配料。",
                    cautionTags = cautionTags,
                    triggeredByProfile = triggeredByProfile
                )
            )
        }

        // 配料总数过多（超加工食品惩罚）：超过 12 种每多 3 种额外扣 2 分
        if (matchedItems.size > 12) {
            totalPenalty += ((matchedItems.size - 12) / 3) * 2
        }

        // 极简配料奖励：无红灯且总配料 <= 4 种
        val redCount = matchedItems.count { it.riskLevel == RiskLevel.RED }
        val yellowCount = matchedItems.count { it.riskLevel == RiskLevel.YELLOW }
        val greenCount = matchedItems.count { it.riskLevel == RiskLevel.GREEN }
        val unknownCount = matchedItems.count { it.riskLevel == RiskLevel.UNKNOWN }

        // 若所有切分词均未命中任何已知成分/添加剂（如拍到非配料区域或乱码），不予打分
        if (redCount == 0 && yellowCount == 0 && greenCount == 0 && !hasAllergenHit) {
            return unscoredResult(matchedItems)
        }

        var finalScore = (100.0 - totalPenalty).roundToInt().coerceIn(0, 100)
        if (redCount == 0 && yellowCount == 0 && matchedItems.size <= 4) {
            finalScore = maxOf(finalScore, 96)
        }
        if (hasAllergenHit) {
            finalScore = minOf(finalScore, 45)
        }

        val grade = when {
            hasAllergenHit || finalScore < 55 -> RiskGrade.HIGH_RISK
            finalScore >= 80 && redCount == 0 -> RiskGrade.SAFE
            finalScore >= 80 && redCount > 0 -> RiskGrade.MODERATE
            else -> RiskGrade.MODERATE
        }

        val highlights = buildHighlights(matchedItems, redCount, yellowCount, greenCount, hasAllergenHit, dietGoal)

        // 排序展示：红灯优先，其次黄灯，再绿灯与常规，同灯色按配料顺位排
        val sortedItems = matchedItems.sortedWith(
            compareBy<MatchedIngredient> {
                when (it.riskLevel) {
                    RiskLevel.RED -> 0
                    RiskLevel.YELLOW -> 1
                    RiskLevel.GREEN -> 2
                    RiskLevel.UNKNOWN -> 3
                }
            }.thenBy { it.positionIndex }
        )

        return IngredientAnalysisResult(
            healthScore = finalScore,
            riskGrade = grade,
            redCount = redCount,
            yellowCount = yellowCount,
            greenCount = greenCount,
            unknownCount = unknownCount,
            items = sortedItems,
            triggeredAlerts = alerts.toList(),
            highlights = highlights
        )
    }

    private fun positionWeight(positionIndex: Int, isNested: Boolean): Double {
        val base = when {
            positionIndex <= 3 -> 1.5
            positionIndex <= 8 -> 1.0
            else -> 0.7
        }
        return if (isNested) base * 0.85 else base
    }

    private fun findBestMatch(
        token: ParsedToken,
        exactMap: Map<String, IngredientEntity>,
        sortedByLengthDesc: List<IndexedEntry>
    ): IngredientEntity? {
        exactMap[token.normalizedName]?.let { return it }

        // 优先匹配：输入文本包含词库关键词（如 “精炼氢化棕榈油” 命中 “氢化棕榈油”）
        for (entry in sortedByLengthDesc) {
            if (entry.key.length >= 2 && token.normalizedName.contains(entry.key)) {
                return entry.entity
            }
        }
        // 次优匹配：词库关键词包含较长输入词（如 “鲜橙汁” 命中 “鲜橙汁” 或 “浓缩橙汁”）
        if (token.normalizedName.length >= 3) {
            for (entry in sortedByLengthDesc) {
                if (entry.key.contains(token.normalizedName)) {
                    return entry.entity
                }
            }
        }
        return null
    }

    private fun buildHighlights(
        items: List<MatchedIngredient>,
        redCount: Int,
        yellowCount: Int,
        greenCount: Int,
        hasAllergenHit: Boolean,
        dietGoal: DietGoal
    ): List<String> {
        val list = mutableListOf<String>()
        if (hasAllergenHit) {
            list.add("检测到与您档案冲突的过敏原，请勿食用！")
        }
        if (redCount == 0 && yellowCount == 0 && items.size <= 5) {
            list.add("清洁标签优选：仅含 ${items.size} 种基础配料，无高风险添加剂")
        } else {
            if (redCount > 0) {
                val redNames = items.filter { it.riskLevel == RiskLevel.RED }.take(3).joinToString("、") { it.matchedName }
                list.add("检出 $redCount 项红灯成分：$redNames")
            }
            if (yellowCount > 0) {
                list.add("含 $yellowCount 项黄灯注意成分（如添加糖、常规食品添加剂或精炼油脂）")
            }
            if (greenCount > 0) {
                list.add("包含 $greenCount 项天然/安全基础原料")
            }
        }
        if (items.size >= 14) {
            list.add("配料共 ${items.size} 种，属于典型超加工食品，建议减少高频摄入")
        }
        if (dietGoal != DietGoal.NORMAL) {
            list.add("已按「${dietGoal.label}」模式动态调整风险权重")
        }
        return list
    }

    private fun unscoredResult(items: List<MatchedIngredient>): IngredientAnalysisResult {
        return IngredientAnalysisResult(
            healthScore = -1,
            riskGrade = RiskGrade.UNSCORED,
            redCount = 0,
            yellowCount = 0,
            greenCount = 0,
            unknownCount = items.size,
            items = items,
            triggeredAlerts = emptyList(),
            highlights = listOf(
                "未识别到有效食品配料，本次不计入健康评分与周趋势",
                "请将镜头对准包装背面的“配料表”区域重新拍摄，或手动粘贴配料文本"
            )
        )
    }
}
