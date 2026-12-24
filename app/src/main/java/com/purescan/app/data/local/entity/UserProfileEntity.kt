package com.purescan.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "owner_id")
    val ownerId: Long = 0L, // 0 = 游客, >0 = 登录用户 ID
    @ColumnInfo(name = "diet_goal")
    val dietGoal: String = DietGoal.NORMAL.name,
    val allergens: String = "",
    @ColumnInfo(name = "blocked_ingredients")
    val blockedIngredients: String = "",
    @ColumnInfo(name = "ai_base_url")
    val aiBaseUrl: String = "https://api.deepseek.com/v1",
    @ColumnInfo(name = "ai_api_key")
    val aiApiKey: String = "", // 仅内存传递，实际由 Keystore 加密存储，不再明文落库
    @ColumnInfo(name = "ai_model")
    val aiModel: String = "deepseek-chat",
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun allergenSet(): Set<String> = allergens
        .split("|")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun blockedSet(): Set<String> = blockedIngredients
        .split("|", ",", "，")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun dietGoalEnum(): DietGoal = runCatching { DietGoal.valueOf(dietGoal) }.getOrDefault(DietGoal.NORMAL)
}

enum class DietGoal(val label: String, val subtitle: String) {
    NORMAL("均衡日常", "按国标均衡评估添加剂与糖油风险"),
    LOW_SUGAR("控糖减脂", "对白砂糖、果葡糖浆、植脂末加严扣分"),
    FITNESS("健身高蛋白", "关注反式脂肪、高糖与高钠风险"),
    KIDS("儿童友好", "对人工色素、甜味剂、咖啡因重点预警"),
    PREGNANT("孕期谨慎", "对防腐剂、咖啡因、酒精、争议代糖重点预警")
}
