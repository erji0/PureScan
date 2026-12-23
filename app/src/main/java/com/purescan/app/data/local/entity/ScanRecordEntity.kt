package com.purescan.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "scan_records",
    indices = [
        Index(value = ["scanned_at"]),
        Index(value = ["barcode"]),
        Index(value = ["risk_grade"])
    ]
)
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val barcode: String? = null,
    @ColumnInfo(name = "product_name")
    val productName: String,
    val brand: String = "",
    @ColumnInfo(name = "scan_mode")
    val scanMode: String, // BARCODE, OCR, MANUAL
    @ColumnInfo(name = "raw_ingredients")
    val rawIngredients: String,
    @ColumnInfo(name = "analysis_json")
    val analysisJson: String,
    @ColumnInfo(name = "health_score")
    val healthScore: Int,
    @ColumnInfo(name = "risk_grade")
    val riskGrade: String, // SAFE, MODERATE, HIGH_RISK
    @ColumnInfo(name = "red_count")
    val redCount: Int = 0,
    @ColumnInfo(name = "yellow_count")
    val yellowCount: Int = 0,
    @ColumnInfo(name = "green_count")
    val greenCount: Int = 0,
    @ColumnInfo(name = "triggered_alerts")
    val triggeredAlerts: String = "",
    @ColumnInfo(name = "ai_summary")
    val aiSummary: String = "",
    @ColumnInfo(name = "photo_path")
    val photoPath: String = "",
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "scanned_at")
    val scannedAt: Long = System.currentTimeMillis()
) {
    fun alertList(): List<String> = triggeredAlerts
        .split("|")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}
