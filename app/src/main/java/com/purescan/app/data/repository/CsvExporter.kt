package com.purescan.app.data.repository

import com.purescan.app.data.local.entity.ScanRecordEntity
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 扫描历史 CSV 导出器（写入 UTF-8 BOM 头，确保 Windows Excel 直接打开中文不乱码）
 */
object CsvExporter {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)

    fun exportToStream(records: List<ScanRecordEntity>, outputStream: OutputStream) {
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM
            writer.write("\uFEFF")
            writer.appendLine("记录ID,扫描时间,商品名称,品牌,条形码,识别方式,健康评分,风险等级,红灯数,黄灯数,绿灯数,个人禁忌预警,原始配料表")
            for (r in records) {
                val row = listOf(
                    r.id.toString(),
                    dateFormat.format(Date(r.scannedAt)),
                    r.productName,
                    r.brand,
                    r.barcode.orEmpty(),
                    r.scanMode,
                    r.healthScore.toString(),
                    r.riskGrade,
                    r.redCount.toString(),
                    r.yellowCount.toString(),
                    r.greenCount.toString(),
                    r.triggeredAlerts.replace("|", "；"),
                    r.rawIngredients
                ).joinToString(",") { escapeCsv(it) }
                writer.appendLine(row)
            }
        }
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
