package com.purescan.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "ingredients",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["risk_level"]),
        Index(value = ["category"])
    ]
)
data class IngredientEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val aliases: String = "",
    val category: String,
    @ColumnInfo(name = "risk_level")
    val riskLevel: String, // GREEN, YELLOW, RED
    @ColumnInfo(name = "base_penalty")
    val basePenalty: Int,
    @ColumnInfo(name = "gb_code")
    val gbCode: String = "",
    val summary: String,
    @ColumnInfo(name = "caution_tags")
    val cautionTags: String = ""
) {
    fun aliasList(): List<String> = aliases
        .split("|", ",", "，")
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    fun cautionTagList(): List<String> = cautionTags
        .split("|", ",", "，")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}
