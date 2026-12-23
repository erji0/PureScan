package com.purescan.app

import com.purescan.app.domain.parser.IngredientParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientParserTest {

    @Test
    fun `extractIngredientSection trims header and trailing OCR noise`() {
        val ocrRaw = """
            产品名称：冰红茶饮料
            配料表：水、白砂糖、果葡糖浆、红茶、柠檬酸、维生素C。
            致敏物质提示：本生产线还加工含乳制品
            生产日期：2026年12月01日 保质期：12个月
        """.trimIndent()

        val extracted = IngredientParser.extractIngredientSection(ocrRaw)
        assertEquals("水、白砂糖、果葡糖浆、红茶、柠檬酸、维生素C", extracted)
    }

    @Test
    fun `parse expands nested compound ingredients while keeping parent order`() {
        val raw = "水、白砂糖、植脂末（葡萄糖浆、氢化植物油、酪蛋白酸钠）、全脂乳粉"
        val tokens = IngredientParser.parse(raw)

        val names = tokens.map { it.rawName }
        assertTrue(names.contains("植脂末"))
        assertTrue(names.contains("葡萄糖浆"))
        assertTrue(names.contains("氢化植物油"))
        assertTrue(names.contains("酪蛋白酸钠"))

        val creamer = tokens.first { it.rawName == "植脂末" }
        val transOil = tokens.first { it.rawName == "氢化植物油" }
        assertEquals(3, creamer.positionIndex)
        assertFalse(creamer.isNested)
        assertEquals(3, transOil.positionIndex)
        assertTrue(transOil.isNested)
    }

    @Test
    fun `parse preserves protected comma inside mono and diglycerides`() {
        val raw = "小麦粉、白砂糖、单，双甘油脂肪酸酯、食用盐"
        val tokens = IngredientParser.parse(raw)
        val names = tokens.map { it.rawName }

        assertTrue(names.contains("单，双甘油脂肪酸酯"))
        assertEquals(4, tokens.size)
    }

    @Test
    fun `parse handles multi-section instant noodle labels and keeps process note`() {
        val raw = "面饼：小麦粉、精炼棕榈油、食用盐；调料包：谷氨酸钠、焦糖色(亚硫酸铵法)、特丁基对苯二酚"
        val tokens = IngredientParser.parse(raw)
        val names = tokens.map { it.rawName }

        assertTrue(names.contains("小麦粉"))
        assertTrue(names.contains("精炼棕榈油"))
        assertTrue(names.contains("谷氨酸钠"))
        assertTrue(names.contains("焦糖色(亚硫酸铵法)"))
        assertTrue(names.contains("特丁基对苯二酚"))
    }
}
