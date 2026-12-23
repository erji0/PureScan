package com.purescan.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "products_cache")
data class ProductCacheEntity(
    @PrimaryKey
    val barcode: String,
    val name: String,
    val brand: String = "",
    val category: String = "",
    @ColumnInfo(name = "raw_ingredients")
    val rawIngredients: String,
    @ColumnInfo(name = "nutrition_json")
    val nutritionJson: String = "",
    @ColumnInfo(name = "image_url")
    val imageUrl: String = "",
    val source: String = "PRESET", // PRESET, REMOTE, USER_OCR
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)
