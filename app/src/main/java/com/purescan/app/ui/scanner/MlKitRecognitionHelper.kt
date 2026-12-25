package com.purescan.app.ui.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 端侧离线 ML Kit 识别工具封装：
 * - 商品条形码（EAN-13 / EAN-8 / UPC-A / UPC-E / CODE-128）
 * - 中文包装配料表 OCR（内置 Bitmap 采样降维以防 OOM）
 */
object MlKitRecognitionHelper {

    fun createBarcodeScanner() = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128
            )
            .build()
    )

    private fun createChineseOcrClient() =
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())

    suspend fun recognizeTextFromUri(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = createChineseOcrClient()
                try {
                    // 优先使用 fromFilePath：自动读取手机照片 EXIF 旋转方向且保留原始高清分辨率，避免小字被压糊
                    val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
                    if (image != null) {
                        client.process(image).await().text.trim()
                    } else {
                        val bitmap = decodeSampledBitmap(context, uri, maxDimension = 2800)
                            ?: error("无法读取所选图片")
                        try {
                            client.process(InputImage.fromBitmap(bitmap, 0)).await().text.trim()
                        } finally {
                            bitmap.recycle()
                        }
                    }
                } finally {
                    client.close()
                }
            }
        }

    suspend fun recognizeTextFromBitmap(bitmap: Bitmap, rotationDegrees: Int = 0): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val image = InputImage.fromBitmap(bitmap, rotationDegrees)
                val client = createChineseOcrClient()
                try {
                    val visionText = client.process(image).await()
                    visionText.text.trim()
                } finally {
                    client.close()
                }
            }
        }

    suspend fun recognizeBarcodeFromUri(context: Context, uri: Uri): Result<String?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val scanner = createBarcodeScanner()
                try {
                    val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
                    if (image != null) {
                        scanner.process(image).await()
                            .firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue?.trim()
                    } else {
                        val bitmap = decodeSampledBitmap(context, uri, maxDimension = 2400)
                            ?: error("无法读取所选图片")
                        try {
                            scanner.process(InputImage.fromBitmap(bitmap, 0)).await()
                                .firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue?.trim()
                        } finally {
                            bitmap.recycle()
                        }
                    }
                } finally {
                    scanner.close()
                }
            }
        }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOptions)
        }
        val width = boundsOptions.outWidth
        val height = boundsOptions.outHeight
        if (width <= 0 || height <= 0) return null

        var inSampleSize = 1
        while (width / inSampleSize > maxDimension || height / inSampleSize > maxDimension) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOptions)
        }
    }
}
