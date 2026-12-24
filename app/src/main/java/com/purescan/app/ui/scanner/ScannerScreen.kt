package com.purescan.app.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.concurrent.futures.await
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.purescan.app.data.repository.BarcodeLookupResult
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.domain.parser.IngredientParser
import com.purescan.app.ui.components.rememberReduceMotion
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

enum class ScanModeTab(val label: String, val hint: String) {
    BARCODE("条码快扫", "将食品条形码对准取景框，自动查询成分库"),
    OCR("拍配料表", "将包装背面“配料表”对准框内后点击拍照")
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    repository: PureScanRepository,
    initialMode: ScanModeTab = ScanModeTab.BARCODE,
    openManualOnStart: Boolean = false,
    onClose: () -> Unit,
    onAnalysisReady: (Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = rememberReduceMotion()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var mode by remember { mutableStateOf(initialMode) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var restoreDraftAfterError by remember { mutableStateOf(false) }

    var pendingUnmatchedBarcode by remember { mutableStateOf<String?>(null) }
    var showBarcodeNotFoundDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    var showManualSheet by remember { mutableStateOf(openManualOnStart) }
    var draftName by remember { mutableStateOf("") }
    var draftBarcode by remember { mutableStateOf("") }
    var draftIngredients by remember { mutableStateOf("") }
    var draftScanMode by remember { mutableStateOf("MANUAL") }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { MlKitRecognitionHelper.createBarcodeScanner() }

    DisposableEffect(Unit) {
        onDispose {
            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    fun launchScanWork(restoreDraft: Boolean = false, work: suspend () -> Unit) {
        scope.launch {
            try {
                work()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                restoreDraftAfterError = restoreDraft
                scanError = "处理失败，请检查输入后重试。"
            } finally {
                isProcessing = false
                statusMessage = null
            }
        }
    }

    fun handleBarcodeValue(code: String) {
        if (isProcessing) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        isProcessing = true
        statusMessage = "正在查询条码 $code ..."
        launchScanWork {
            when (val res = repository.lookupBarcode(code)) {
                is BarcodeLookupResult.Found -> {
                    val id = repository.analyzeAndSave(
                        productName = res.product.name,
                        brand = res.product.brand,
                        barcode = res.product.barcode,
                        scanMode = "BARCODE",
                        rawIngredients = res.product.rawIngredients,
                        nutritionJson = res.product.nutritionJson
                    )
                    isProcessing = false
                    statusMessage = null
                    onAnalysisReady(id)
                }
                is BarcodeLookupResult.NotFound -> {
                    isProcessing = false
                    statusMessage = null
                    showBarcodeNotFoundDialog = res.barcode to res.reason
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isProcessing = true
        statusMessage = if (mode == ScanModeTab.BARCODE) "正在识别图片条码..." else "正在离线 OCR 识别配料表..."
        scope.launch {
            if (mode == ScanModeTab.BARCODE) {
                val code = MlKitRecognitionHelper.recognizeBarcodeFromUri(context, uri).getOrNull()
                isProcessing = false
                statusMessage = null
                if (!code.isNullOrBlank()) {
                    handleBarcodeValue(code)
                } else {
                    isProcessing = true
                    statusMessage = "未检测到条码，正在尝试文字识别..."
                    val ocrText = MlKitRecognitionHelper.recognizeTextFromUri(context, uri).getOrDefault("")
                    isProcessing = false
                    statusMessage = null
                    draftName = "相册配料识别"
                    draftBarcode = pendingUnmatchedBarcode.orEmpty()
                    draftIngredients = IngredientParser.extractIngredientSection(ocrText).ifBlank { ocrText }
                    draftScanMode = "OCR"
                    showManualSheet = true
                }
            } else {
                val ocrText = MlKitRecognitionHelper.recognizeTextFromUri(context, uri).getOrDefault("")
                isProcessing = false
                statusMessage = null
                draftName = "相册配料识别"
                draftBarcode = pendingUnmatchedBarcode.orEmpty()
                draftIngredients = IngredientParser.extractIngredientSection(ocrText).ifBlank { ocrText }
                draftScanMode = "OCR"
                showManualSheet = true
            }
        }
    }

    fun captureOcrFrame() {
        if (isProcessing) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        isProcessing = true
        statusMessage = "正在拍摄并识别配料表文字..."
        imageCapture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotation = image.imageInfo.rotationDegrees
                    val bitmap = runCatching { image.toBitmap() }.getOrNull()
                    image.close()
                    if (bitmap == null) {
                        scope.launch {
                            isProcessing = false
                            statusMessage = "图像获取失败，请重试"
                        }
                        return
                    }
                    scope.launch {
                        val recognized = MlKitRecognitionHelper.recognizeTextFromBitmap(bitmap, rotation)
                        bitmap.recycle()
                        isProcessing = false
                        statusMessage = null
                        val raw = recognized.getOrDefault("")
                        draftName = if (pendingUnmatchedBarcode != null) "条码补录食品" else "实拍配料分析"
                        draftBarcode = pendingUnmatchedBarcode.orEmpty()
                        draftIngredients = IngredientParser.extractIngredientSection(raw).ifBlank { raw }
                        draftScanMode = "OCR"
                        showManualSheet = true
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e("PureScanCamera", "Capture failed", exception)
                    scope.launch {
                        isProcessing = false
                        statusMessage = "拍照失败，请重试"
                    }
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1012))
    ) {
        if (hasCameraPermission) {
            CameraPreviewView(
                lifecycleOwner = lifecycleOwner,
                mode = mode,
                imageCapture = imageCapture,
                cameraExecutor = cameraExecutor,
                onCameraReady = { cam -> cameraRef = cam },
                onBarcodeFrame = { imageProxy ->
                    analyzeBarcodeFrame(
                        imageProxy = imageProxy,
                        isBarcodeMode = (mode == ScanModeTab.BARCODE && !isProcessing && !showManualSheet && showBarcodeNotFoundDialog == null && scanError == null),
                        scanner = barcodeScanner,
                        onDetected = { code -> handleBarcodeValue(code) }
                    )
                }
            )
            ScannerReticleOverlay(isOcrMode = mode == ScanModeTab.OCR, reduceMotion = reduceMotion)
        } else {
            // 权限说明在上下文中展示，拒绝后仍可用相册或手动输入
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "开启相机以扫描条码和配料表",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "仅用于端侧实时识别包装文字与条形码，不会上传您的照片。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("允许使用相机")
                }
                OutlinedButton(onClick = { showManualSheet = true }) {
                    Text("改为手动粘贴配料", color = Color.White)
                }
            }
        }

        // 顶部安全区控制条：返回键 + 模式切换 + 闪光灯（48dp 最小触控区）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "关闭扫描",
                        tint = Color.White
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.58f)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        ScanModeTab.entries.forEach { tab ->
                            val selected = mode == tab
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) Color(0xFF0F766E) else Color.Transparent,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { mode = tab }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = {
                        torchEnabled = !torchEnabled
                        cameraRef?.cameraControl?.enableTorch(torchEnabled)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = if (torchEnabled) "关闭闪光灯" else "开启闪光灯",
                        tint = if (torchEnabled) Color(0xFFFCD34D) else Color.White
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = pendingUnmatchedBarcode?.let {
                        "正在为未收录条码 $it 拍照补录配料表"
                    } ?: mode.hint,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.94f)
                )
            }
        }

        // 底部安全区控制条（避让手势条/三键导航）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScannerCircleTool(
                icon = Icons.Rounded.PhotoLibrary,
                label = "相册选图",
                onClick = { galleryLauncher.launch("image/*") }
            )

            if (mode == ScanModeTab.OCR) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.25f))
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0F766E))
                        .semantics {
                            role = Role.Button
                            contentDescription = "拍摄配料表"
                        }
                        .clickable(enabled = !isProcessing && hasCameraPermission) { captureOcrFrame() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2DD4BF))
                        )
                        Text(
                            text = "自动识码中",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            ScannerCircleTool(
                icon = Icons.Rounded.EditNote,
                label = "手动输入",
                onClick = {
                    draftScanMode = "MANUAL"
                    showManualSheet = true
                }
            )
        }

        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = colors.surface) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = colors.primary)
                        Text(
                            text = statusMessage ?: "正在解析...",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                    }
                }
            }
        }
    }

    if (scanError != null) {
        AlertDialog(
            onDismissRequest = { scanError = null },
            title = { Text("处理失败") },
            text = { Text(scanError.orEmpty()) },
            confirmButton = {
                Button(onClick = {
                    scanError = null
                    if (restoreDraftAfterError) showManualSheet = true
                    restoreDraftAfterError = false
                }) { Text(if (restoreDraftAfterError) "返回编辑" else "重新扫描") }
            }
        )
    }

    showBarcodeNotFoundDialog?.let { (code, reason) ->
        AlertDialog(
            onDismissRequest = { showBarcodeNotFoundDialog = null },
            title = { Text("条码 $code 未收录") },
            text = { Text(reason) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUnmatchedBarcode = code
                        showBarcodeNotFoundDialog = null
                        mode = ScanModeTab.OCR
                    }
                ) {
                    Text("拍配料表识别")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        draftBarcode = code
                        draftName = "商品 $code"
                        draftScanMode = "MANUAL"
                        showBarcodeNotFoundDialog = null
                        showManualSheet = true
                    }
                ) {
                    Text("手动粘贴")
                }
            }
        )
    }

    if (showManualSheet) {
        ModalBottomSheet(onDismissRequest = { showManualSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (draftScanMode == "OCR") "确认识别出的配料表" else "手动输入条码或配料表",
                    style = MaterialTheme.typography.titleLarge
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            draftName = "某品牌珍珠奶茶(示例)"
                            draftIngredients = "配料：水、白砂糖、果葡糖浆、植脂末（葡萄糖浆、氢化植物油、酪蛋白酸钠）、全脂乳粉、红茶、卡拉胶、苯甲酸钠、日落黄、食用香精"
                        },
                        label = { Text("填入高危奶茶样例") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            draftName = "无糖原叶乌龙茶(示例)"
                            draftIngredients = "配料：水、乌龙茶、维生素C、碳酸氢钠"
                        },
                        label = { Text("填入清洁茶饮样例") }
                    )
                }

                OutlinedTextField(
                    value = draftBarcode,
                    onValueChange = { draftBarcode = it },
                    label = { Text("条形码（选填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text("食品名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = draftIngredients,
                    onValueChange = { draftIngredients = it },
                    label = { Text("配料表文本（支持带括号复合配料）") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (draftBarcode.isNotBlank() && draftIngredients.isBlank()) {
                        Button(
                            onClick = {
                                val code = draftBarcode.trim()
                                showManualSheet = false
                                handleBarcodeValue(code)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("按条码查询")
                        }
                    }
                    Button(
                        onClick = {
                            if (draftIngredients.isBlank()) return@Button
                            showManualSheet = false
                            isProcessing = true
                            statusMessage = "正在评估配料风险..."
                            launchScanWork(restoreDraft = true) {
                                val id = repository.analyzeAndSave(
                                    productName = draftName.ifBlank { "自定义配料分析" },
                                    barcode = draftBarcode.takeIf { it.isNotBlank() },
                                    scanMode = draftScanMode,
                                    rawIngredients = draftIngredients
                                )
                                pendingUnmatchedBarcode = null
                                isProcessing = false
                                statusMessage = null
                                onAnalysisReady(id)
                            }
                        },
                        enabled = draftIngredients.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("开始分析配料")
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun ScannerCircleTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.58f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = Color.White)
        }
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun CameraPreviewView(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    mode: ScanModeTab,
    imageCapture: ImageCapture,
    cameraExecutor: java.util.concurrent.ExecutorService,
    onCameraReady: (Camera) -> Unit,
    onBarcodeFrame: (ImageProxy) -> Unit
) {
    val context = LocalContext.current
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(mode) {
        val provider = runCatching {
            ProcessCameraProvider.getInstance(context).await()
        }.getOrNull() ?: return@LaunchedEffect
        val preview = Preview.Builder().build().also {
            it.surfaceProvider = previewView.surfaceProvider
        }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also {
                it.setAnalyzer(cameraExecutor) { proxy ->
                    onBarcodeFrame(proxy)
                }
            }

        runCatching {
            provider.unbindAll()
            val camera = provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                imageCapture,
                analysis
            )
            onCameraReady(camera)
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@OptIn(ExperimentalGetImage::class)
private fun analyzeBarcodeFrame(
    imageProxy: ImageProxy,
    isBarcodeMode: Boolean,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    onDetected: (String) -> Unit
) {
    if (!isBarcodeMode) {
        imageProxy.close()
        return
    }
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue?.trim()
            if (!value.isNullOrBlank()) {
                onDetected(value)
            }
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}

@Composable
private fun ScannerReticleOverlay(isOcrMode: Boolean, reduceMotion: Boolean) {
    val laserProgress = if (reduceMotion) {
        0.5f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "laser")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "laserProgress"
        )
        anim
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val boxW = size.width * 0.78f
        val boxH = if (isOcrMode) size.height * 0.34f else size.width * 0.48f
        val left = (size.width - boxW) / 2f
        val top = (size.height - boxH) / 2f - 20.dp.toPx()

        drawRoundRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
            style = Stroke(width = 2.5.dp.toPx())
        )

        val laserY = top + 12.dp.toPx() + (boxH - 24.dp.toPx()) * laserProgress
        drawLine(
            color = Color(0xFF2DD4BF),
            start = Offset(left + 12.dp.toPx(), laserY),
            end = Offset(left + boxW - 12.dp.toPx(), laserY),
            strokeWidth = 2.5.dp.toPx()
        )
    }
}
