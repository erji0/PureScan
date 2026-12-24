package com.purescan.app

import com.purescan.app.data.local.entity.DietGoal
import com.purescan.app.data.local.entity.IngredientEntity
import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.domain.model.RiskGrade
import com.purescan.app.domain.scoring.HealthScoreEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthScoreEngineTest {

    private val engine = HealthScoreEngine()

    private val sampleKb = listOf(
        IngredientEntity(1, "水", "饮用水|纯净水", "基础原料", "GREEN", 0, "GB 5749", "清洁水源", ""),
        IngredientEntity(2, "茶叶", "茉莉花茶|乌龙茶|红茶", "天然茶饮", "GREEN", 0, "GB/T 21733", "天然茶叶", ""),
        IngredientEntity(3, "维生素C", "抗坏血酸", "抗氧化", "GREEN", 0, "GB 14880", "安全维生素", ""),
        IngredientEntity(4, "碳酸氢钠", "小苏打", "酸度调节", "YELLOW", 3, "CNS 06.001", "安全助剂", ""),
        IngredientEntity(5, "生牛乳", "纯牛奶|牛乳", "乳制品", "GREEN", 0, "GB 19301", "优质蛋白", "过敏原:牛奶"),
        IngredientEntity(6, "白砂糖", "蔗糖", "添加糖", "YELLOW", 9, "GB/T 317", "精制糖", "控糖慎选|减脂慎选"),
        IngredientEntity(7, "果葡糖浆", "高果糖浆", "添加糖", "RED", 16, "GB/T 20882", "液态高果糖", "控糖慎选|减脂慎选"),
        IngredientEntity(8, "氢化植物油", "人造奶油|起酥油", "高危油脂", "RED", 22, "GB 28050", "反式脂肪风险", "减脂慎选|反式脂肪风险"),
        IngredientEntity(9, "植脂末", "奶精", "高危油脂", "RED", 18, "QB/T 4791", "含氢化油风险", "减脂慎选|控糖慎选"),
        IngredientEntity(10, "苯甲酸钠", "E211", "防腐剂", "RED", 15, "CNS 17.002", "化学防腐剂", "儿童慎选|孕期慎选"),
        IngredientEntity(11, "阿斯巴甜", "E951", "人工甜味剂", "RED", 12, "CNS 19.004", "2B类争议代糖", "儿童慎选|孕期慎选")
    )

    @Test
    fun `clean tea drink scores very high and SAFE`() {
        val result = engine.analyze("水、茉莉花茶、维生素C", sampleKb)
        assertTrue("Expected score >= 95 but got ${result.healthScore}", result.healthScore >= 95)
        assertEquals(RiskGrade.SAFE, result.riskGrade)
        assertEquals(0, result.redCount)
    }

    @Test
    fun `ultra processed milk tea scores low and HIGH_RISK`() {
        val raw = "水、白砂糖、果葡糖浆、植脂末（氢化植物油）、苯甲酸钠"
        val result = engine.analyze(raw, sampleKb)
        assertTrue("Expected score < 55 but got ${result.healthScore}", result.healthScore < 55)
        assertEquals(RiskGrade.HIGH_RISK, result.riskGrade)
        assertTrue(result.redCount >= 3)
    }

    @Test
    fun `GB 7718 position weight penalizes front-loaded red additive more than tail-loaded`() {
        val frontLoaded = engine.analyze("果葡糖浆、水、茉莉花茶、维生素C", sampleKb)
        val tailLoaded = engine.analyze(
            "水、茉莉花茶、维生素C、大麦、燕麦、黑米、红豆、绿豆、玉米、果葡糖浆",
            sampleKb
        )
        assertTrue(
            "Front-loaded (${frontLoaded.healthScore}) should be lower than tail-loaded (${tailLoaded.healthScore})",
            frontLoaded.healthScore < tailLoaded.healthScore
        )
    }

    @Test
    fun `milk allergen forces HIGH_RISK alert even on pure milk`() {
        val allergicProfile = UserProfileEntity(allergens = "牛奶")
        val result = engine.analyze("生牛乳", sampleKb, allergicProfile)

        assertEquals(RiskGrade.HIGH_RISK, result.riskGrade)
        assertTrue(result.healthScore <= 45)
        assertTrue(result.triggeredAlerts.any { it.contains("牛奶") })
    }

    @Test
    fun `low sugar diet goal adds extra penalty to sugary drink`() {
        val normalResult = engine.analyze("水、白砂糖、红茶", sampleKb, UserProfileEntity(dietGoal = DietGoal.NORMAL.name))
        val lowSugarResult = engine.analyze("水、白砂糖、红茶", sampleKb, UserProfileEntity(dietGoal = DietGoal.LOW_SUGAR.name))

        assertTrue(lowSugarResult.healthScore < normalResult.healthScore)
        assertTrue(lowSugarResult.triggeredAlerts.any { it.contains("控糖") })
    }

    @Test
    fun `custom blocked ingredient triggers alert and penalty`() {
        val profile = UserProfileEntity(blockedIngredients = "阿斯巴甜")
        val result = engine.analyze("水、阿斯巴甜", sampleKb, profile)

        assertTrue(result.triggeredAlerts.any { it.contains("阿斯巴甜") })
        assertTrue(result.items.any { it.matchedName == "阿斯巴甜" && it.triggeredByProfile })
    }

    @Test
    fun `empty or unrecognized OCR text returns UNSCORED without fake score`() {
        val emptyRes = engine.analyze("", sampleKb)
        val gibberishRes = engine.analyze("包装印刷批号 ABC123456 净含量", sampleKb)

        assertEquals(-1, emptyRes.healthScore)
        assertEquals(RiskGrade.UNSCORED, emptyRes.riskGrade)
        assertEquals(-1, gibberishRes.healthScore)
        assertEquals(RiskGrade.UNSCORED, gibberishRes.riskGrade)
    }

    @Test
    fun `normal food with some unlisted ordinary ingredients still scores normally`() {
        val result = engine.analyze("水、生牛乳、蔓越莓干、红提干", sampleKb)

        assertTrue("应正常打分而非未评分，实际为 ${result.healthScore}", result.healthScore >= 80)
        assertEquals(RiskGrade.SAFE, result.riskGrade)
        assertEquals(2, result.unknownCount)
    }
}
