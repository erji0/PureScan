package com.purescan.app.domain.parser

import com.purescan.app.domain.model.ParsedToken

/**
 * 配料表智能清洗与括号展开解析器
 *
 * 1. 从 OCR/网络噪声文本中提取配料核心区间（截断致敏原提示、贮存条件、生产日期等尾部干扰项）
 * 2. 识别多包结构（如方便面“面饼：…；调料包：…”）
 * 3. 解析嵌套括号中的复合配料（如“植脂末（葡萄糖浆、氢化植物油、酪蛋白酸钠）”），保留 GB 7718 顺位索引
 */
object IngredientParser {

    private val startMarkerRegex = Regex("""(配料表?|主要原料|成分表?)\s*[:：;；]|(配料表?|主要原料)\s+""")

    private val endMarkerRegex = Regex(
        """(致敏原?信息|致敏原?提示|致敏物质|过敏原?信息|可能含有|生产日期|保质期|贮存条件|储存条件|保存方法|食用方法|营养成分表?|产品标准号?|执行标准|食品生产许可证|产地|净含量|委托方|制造商|经销商|每\s*100\s*[克gG])\s*[:：]?"""
    )

    private val sectionHeaderRegex = Regex(
        """(食品添加剂|面饼|调味粉包|调料包|调味酱包|粉包|酱包|蔬菜包|油包|夹心|饼皮|涂层|配料)\s*[:：]"""
    )

    // 保留化学名中本身带逗号的常见成分，避免误切
    private val protectedPatterns = listOf(
        "单，双甘油脂肪酸酯" to "单_双甘油脂肪酸酯",
        "单,双甘油脂肪酸酯" to "单_双甘油脂肪酸酯",
        "单、双甘油脂肪酸酯" to "单_双甘油脂肪酸酯",
        "双，单甘油脂肪酸酯" to "单_双甘油脂肪酸酯"
    )

    fun extractIngredientSection(rawText: String): String {
        if (rawText.isBlank()) return ""
        var text = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("""\n+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

        val startMatch = startMarkerRegex.find(text)
        if (startMatch != null) {
            text = text.substring(startMatch.range.last + 1).trim()
            val endMatch = endMarkerRegex.find(text)
            if (endMatch != null && endMatch.range.first > 2) {
                text = text.substring(0, endMatch.range.first).trim()
            }
        } else {
            // 未找到“配料:”标记时，仅当结尾噪声出现在中后段且前面已像配料列表（含顿号/逗号）才截断，
            // 避免把印在配料表上方的“贮存条件/食品生产许可证”误当结尾，直接砍掉下方真正的配料表
            val endMatch = endMarkerRegex.find(text)
            if (endMatch != null && endMatch.range.first > 2) {
                val prefix = text.substring(0, endMatch.range.first)
                if (prefix.contains('、') || prefix.count { it == '，' || it == ',' } >= 2) {
                    val rest = text.substring(endMatch.range.last + 1)
                    if (!rest.contains("配料") && !rest.contains("、")) {
                        text = prefix.trim()
                    }
                }
            }
        }

        return text.trimEnd('。', '.', '；', ';', '，', ',', '、')
    }

    fun parse(rawText: String): List<ParsedToken> {
        val cleanedSection = extractIngredientSection(rawText)
        if (cleanedSection.isBlank()) return emptyList()

        var protectedText = cleanedSection
        for ((origin, token) in protectedPatterns) {
            protectedText = protectedText.replace(origin, token)
        }

        // 将分节标签替换为分隔符，以便连续解析
        protectedText = sectionHeaderRegex.replace(protectedText, "、")

        val rawTopLevelSegments = splitTopLevel(protectedText)
        val result = mutableListOf<ParsedToken>()
        val seenNormalized = mutableSetOf<String>()
        var topLevelPosition = 0

        for (segment in rawTopLevelSegments) {
            val restored = segment.replace("单_双甘油脂肪酸酯", "单，双甘油脂肪酸酯").trim()
            if (restored.isBlank()) continue

            val (outerName, innerContent) = splitOuterAndParenthesis(restored)
            val cleanedOuter = cleanTokenName(outerName)
            val hasOuter = cleanedOuter.isNotBlank() && !isNoiseToken(cleanedOuter)

            if (hasOuter) {
                topLevelPosition += 1
                val normalized = normalizeForMatch(cleanedOuter)
                if (normalized.isNotEmpty() && seenNormalized.add(normalized)) {
                    result.add(
                        ParsedToken(
                            rawName = cleanedOuter,
                            normalizedName = normalized,
                            positionIndex = topLevelPosition,
                            isNested = false,
                            parentName = null
                        )
                    )
                }
            }

            if (!innerContent.isNullOrBlank()) {
                val parentOrder = if (topLevelPosition > 0) topLevelPosition else 1
                val subSegments = splitTopLevel(innerContent)
                for (sub in subSegments) {
                    val restoredSub = sub.replace("单_双甘油脂肪酸酯", "单，双甘油脂肪酸酯")
                    val cleanedSub = cleanTokenName(stripInnerParenthesis(restoredSub))
                    if (cleanedSub.isBlank() || isNoiseToken(cleanedSub)) continue
                    val normSub = normalizeForMatch(cleanedSub)
                    if (normSub.isNotEmpty() && seenNormalized.add(normSub)) {
                        result.add(
                            ParsedToken(
                                rawName = cleanedSub,
                                normalizedName = normSub,
                                positionIndex = parentOrder,
                                isNested = true,
                                parentName = cleanedOuter.ifBlank { null }
                            )
                        )
                    }
                }
            }
        }

        return result
    }

    fun normalizeForMatch(text: String): String {
        return text
            .lowercase()
            .replace("（", "(")
            .replace("）", ")")
            .replace("，", ",")
            .replace(" ", "")
            .replace("·", "")
            .replace("　", "")
            .trim()
    }

    private fun splitTopLevel(text: String): List<String> {
        val items = mutableListOf<String>()
        val current = StringBuilder()
        var depth = 0

        for (ch in text) {
            when (ch) {
                '(', '（', '[', '【' -> {
                    depth++
                    current.append(ch)
                }
                ')', '）', ']', '】' -> {
                    if (depth > 0) depth--
                    current.append(ch)
                }
                '、', ',', '，', ';', '；', '。' -> {
                    if (depth == 0) {
                        items.add(current.toString())
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            items.add(current.toString())
        }
        return items
    }

    private fun splitOuterAndParenthesis(segment: String): Pair<String, String?> {
        val openIdx = segment.indexOfFirst { it == '(' || it == '（' }
        val closeIdx = segment.indexOfLast { it == ')' || it == '）' }
        if (openIdx > 0 && closeIdx > openIdx) {
            val outer = segment.substring(0, openIdx).trim()
            val inner = segment.substring(openIdx + 1, closeIdx).trim()
            // 保留像 “焦糖色(亚硫酸铵法)” 这类工艺说明括号在外部名称中
            if (inner.length <= 6 && !inner.contains('、') && !inner.contains('，') && !inner.contains(',')) {
                return segment to null
            }
            return outer to inner
        }
        return segment to null
    }

    private fun stripInnerParenthesis(text: String): String {
        return text.replace(Regex("""[（(].*?[）)]"""), "").trim()
    }

    private fun cleanTokenName(name: String): String {
        var cleaned = name
            .replace(Regex("""[≥≤><]?\s*\d+(\.\d+)?\s*%"""), "") // 去掉百分比含量标注如 ≥80%
            .replace(Regex("""^(含|添加|以及|和|及)\s*"""), "")
            .replace(Regex("""^[·•\-*0-9.]+\s*"""), "")
            .trim(' ', '、', '，', ',', '。', '.', '；', ';', '：', ':')

        // 仅清理不成对的孤立首尾括号，保留如 “焦糖色(亚硫酸铵法)” 这类成对工艺标注
        if ((cleaned.startsWith("(") && !cleaned.contains(")")) ||
            (cleaned.startsWith("（") && !cleaned.contains("）"))
        ) {
            cleaned = cleaned.drop(1).trim()
        }
        if ((cleaned.endsWith(")") && !cleaned.contains("(")) ||
            (cleaned.endsWith("）") && !cleaned.contains("（"))
        ) {
            cleaned = cleaned.dropLast(1).trim()
        }
        return cleaned
    }

    private fun isNoiseToken(token: String): Boolean {
        if (token.length > 32) return true
        val noiseKeywords = setOf(
            "食品添加剂", "添加剂", "配料", "配料表", "其中", "包含",
            "非浓缩还原", "以干基计", "按国标添加", "适量"
        )
        return token in noiseKeywords
    }
}
