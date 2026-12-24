package com.purescan.app.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.purescan.app.BuildConfig
import com.purescan.app.data.auth.SessionState
import com.purescan.app.data.local.entity.DietGoal
import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.data.repository.CsvExporter
import com.purescan.app.data.repository.PureScanRepository
import com.purescan.app.ui.theme.PureScanThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val COMMON_ALLERGENS = listOf("牛奶", "花生", "麸质", "大豆", "鸡蛋", "坚果", "芝麻")

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repository: PureScanRepository,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    val profileFlow = remember(repository) { repository.observeUserProfile() }
    val profile by profileFlow.collectAsState(initial = null)
    val sessionState by repository.sessionState.collectAsState()

    var showCompletenessCard by remember { mutableStateOf(true) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showEditAccountSheet by remember { mutableStateOf(false) }
    var infoDialogContent by remember { mutableStateOf<Pair<String, String>?>(null) }

    var draftUsername by remember { mutableStateOf("") }
    var oldPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var confirmNewPwd by remember { mutableStateOf("") }
    var accountEditError by remember { mutableStateOf<String?>(null) }

    var selectedGoal by remember { mutableStateOf(DietGoal.NORMAL) }
    var selectedAllergens by remember { mutableStateOf(emptySet<String>()) }
    var customAllergenInput by remember { mutableStateOf("") }
    var blockedText by remember { mutableStateOf("") }
    var aiBaseUrl by remember { mutableStateOf("https://api.deepseek.com/v1") }
    var aiModel by remember { mutableStateOf("deepseek-chat") }
    var aiApiKey by remember { mutableStateOf("") }
    var aiKeyVisible by remember { mutableStateOf(false) }

    var syncedOwnerId by remember { mutableStateOf<Long?>(null) }
    var syncedUpdatedAt by remember { mutableStateOf<Long?>(null) }

    // 折叠展开状态（默认全部收起，点击行展开）
    var expandDietGoal by remember { mutableStateOf(false) }
    var expandAllergens by remember { mutableStateOf(false) }
    var expandBlacklist by remember { mutableStateOf(false) }
    var expandAiAdvanced by remember { mutableStateOf(false) }

    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var isFetchingModels by remember { mutableStateOf(false) }
    var modelFetchError by remember { mutableStateOf<String?>(null) }
    var showModelPickerSheet by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(profile?.ownerId, profile?.updatedAt) {
        val loaded = profile ?: return@LaunchedEffect
        if (syncedOwnerId != loaded.ownerId || syncedUpdatedAt != loaded.updatedAt) {
            selectedGoal = loaded.dietGoalEnum()
            selectedAllergens = loaded.allergenSet()
            blockedText = loaded.blockedIngredients.replace("|", "、")
            aiBaseUrl = loaded.aiBaseUrl
            aiModel = loaded.aiModel
            aiApiKey = loaded.aiApiKey
            syncedOwnerId = loaded.ownerId
            syncedUpdatedAt = loaded.updatedAt
        }
    }

    fun showFeedback(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                val records = repository.getAllRecordsSnapshot()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        CsvExporter.exportToStream(records, out)
                    } ?: error("无法打开目标文件")
                }
                records.size
            }
            result.onSuccess { count ->
                showFeedback("已导出 $count 条扫描记录（UTF-8 CSV）")
            }.onFailure { err ->
                showFeedback("导出失败：${err.localizedMessage}")
            }
        }
    }

    fun saveAll(feedbackMsg: String = "健康档案已更新") {
        scope.launch {
            val normalizedBlocked = blockedText
                .split("、", ",", "，", "|", " ")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString("|")
            repository.saveUserProfile(
                UserProfileEntity(
                    ownerId = (sessionState as? SessionState.Authenticated)?.userId ?: 0L,
                    dietGoal = selectedGoal.name,
                    allergens = selectedAllergens.joinToString("|"),
                    blockedIngredients = normalizedBlocked,
                    aiBaseUrl = aiBaseUrl.trim().ifEmpty { "https://api.deepseek.com/v1" },
                    aiModel = aiModel.trim().ifEmpty { "deepseek-chat" },
                    aiApiKey = aiApiKey.trim()
                )
            )
            showFeedback(feedbackMsg)
        }
    }

    fun triggerFetchModels() {
        if (isFetchingModels) return
        isFetchingModels = true
        modelFetchError = null
        scope.launch {
            val result = repository.fetchAvailableAiModels(aiBaseUrl, aiApiKey)
            isFetchingModels = false
            result.onSuccess { list ->
                fetchedModels = list
                modelSearchQuery = ""
                showModelPickerSheet = true
                showFeedback("已获取 ${list.size} 个可用模型")
            }.onFailure { err ->
                modelFetchError = err.message ?: "获取模型列表失败，请检查网络后重试"
            }
        }
    }

    val allAllergenChips = remember(selectedAllergens) {
        val customOnes = selectedAllergens.filter { it !in COMMON_ALLERGENS }
        COMMON_ALLERGENS + customOnes
    }
    val blockedCount = remember(blockedText) {
        blockedText.split("、", ",", "，", "|", " ").count { it.isNotBlank() }
    }

    // 真实动态计算档案完整度
    val (completenessPercent, missingHint) = remember(sessionState, selectedGoal, selectedAllergens, blockedCount, aiApiKey) {
        var score = 20 // 基础饮食目标已就绪
        val missing = mutableListOf<String>()
        if (sessionState is SessionState.Authenticated) score += 20 else missing.add("登录账号")
        if (selectedAllergens.isNotEmpty()) score += 20 else missing.add("过敏原")
        if (blockedCount > 0) score += 20 else missing.add("黑名单成分")
        if (aiApiKey.isNotBlank()) score += 20 else missing.add("AI 营养师")
        val hint = if (missing.isEmpty()) {
            "档案已全部完善，评分与预警已达到最精准状态"
        } else {
            "还差${missing.take(2).joinToString("、")}，完善后评分更精准"
        }
        score to hint
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 顶部标题与副标题
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "我的健康档案",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onBackground
                )
                Text(
                    text = "管理饮食目标、过敏原与你的扫描数据",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        // 用户身份大卡片 + 可关闭的「档案完整度」条
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (val s = sessionState) {
                        is SessionState.Authenticated -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = s.username.take(1).uppercase(),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onPrimary
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = s.username,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text = "已登录 · 数据独立隔离",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = {
                                        draftUsername = s.username
                                        oldPwd = ""
                                        newPwd = ""
                                        confirmNewPwd = ""
                                        accountEditError = null
                                        showEditAccountSheet = true
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("编辑档案", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(colors.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "游",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onPrimaryContainer
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("游客模式", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onSurface)
                                    Text("登录后可保存多账号档案", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                }
                                Button(
                                    onClick = { repository.logout() },
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("登录 / 注册", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }

                    // 可关闭的「档案完整度」内嵌卡
                    AnimatedVisibility(visible = showCompletenessCard) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "档案完整度",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "$completenessPercent%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.primary
                                    )
                                    IconButton(
                                        onClick = { showCompletenessCard = false },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "关闭档案完整度提示",
                                            tint = ext.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                // 进度条
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 6.dp)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.outline.copy(alpha = 0.35f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(completenessPercent / 100f)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(colors.primary)
                                    )
                                }

                                Text(
                                    text = missingHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 分组 1：健康档案
        item {
            GroupedSectionBlock(title = "健康档案") {
                ExpandableGroupRow(
                    icon = Icons.Rounded.TrackChanges,
                    iconBg = colors.surfaceVariant,
                    iconTint = colors.onSurfaceVariant,
                    title = "饮食目标模式",
                    subtitle = "减脂 / 增肌 / 日常等不同评分标准",
                    badgeText = selectedGoal.label,
                    badgeHighlighted = true,
                    expanded = expandDietGoal,
                    onToggle = { expandDietGoal = !expandDietGoal }
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DietGoal.entries.forEach { goal ->
                            FilterChip(
                                selected = selectedGoal == goal,
                                onClick = {
                                    selectedGoal = goal
                                    saveAll("已切换至「${goal.label}」模式")
                                },
                                label = { Text(goal.label) }
                            )
                        }
                    }
                    Text(
                        text = selectedGoal.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.labelRuleLight)

                ExpandableGroupRow(
                    icon = Icons.Rounded.WarningAmber,
                    iconBg = ext.riskYellowContainer,
                    iconTint = ext.riskYellow,
                    title = "个人过敏原高危预警",
                    subtitle = "开启后，扫描时自动提醒花生、牛奶等致敏成分",
                    badgeText = if (selectedAllergens.isNotEmpty()) "已开启" else "未开启",
                    badgeHighlighted = selectedAllergens.isNotEmpty(),
                    expanded = expandAllergens,
                    onToggle = { expandAllergens = !expandAllergens }
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        allAllergenChips.forEach { allergen ->
                            val active = allergen in selectedAllergens
                            FilterChip(
                                selected = active,
                                onClick = {
                                    selectedAllergens = if (active) {
                                        selectedAllergens - allergen
                                    } else {
                                        selectedAllergens + allergen
                                    }
                                    saveAll("已更新过敏原档案")
                                },
                                label = { Text(allergen) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customAllergenInput,
                            onValueChange = { customAllergenInput = it },
                            label = { Text("自定义过敏原（如：芒果、荞麦）") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val newItems = customAllergenInput
                                    .split("、", ",", "，", "|", " ")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                if (newItems.isNotEmpty()) {
                                    selectedAllergens = selectedAllergens + newItems
                                    customAllergenInput = ""
                                    saveAll("已添加自定义过敏原：${newItems.joinToString("、")}")
                                }
                            },
                            enabled = customAllergenInput.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("添加")
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.labelRuleLight)

                ExpandableGroupRow(
                    icon = Icons.Rounded.Block,
                    iconBg = ext.riskRedContainer,
                    iconTint = ext.riskRed,
                    title = "自定义黑名单成分",
                    subtitle = "避开你不想吃的成分，如防腐剂、香精",
                    badgeText = if (blockedCount > 0) "已设 $blockedCount 项" else "未设置",
                    badgeHighlighted = blockedCount > 0,
                    expanded = expandBlacklist,
                    onToggle = { expandBlacklist = !expandBlacklist }
                ) {
                    OutlinedTextField(
                        value = blockedText,
                        onValueChange = { blockedText = it },
                        label = { Text("用顿号或逗号分隔，如：阿斯巴甜、棕榈油") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { saveAll("已保存自定义黑名单") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp)
                    ) {
                        Text("保存黑名单")
                    }
                }
            }
        }

        // 分组 2：智能与数据
        item {
            GroupedSectionBlock(title = "智能与数据") {
                ExpandableGroupRow(
                    icon = Icons.Rounded.AutoAwesome,
                    iconBg = ext.riskYellowContainer,
                    iconTint = ext.riskYellow,
                    title = "AI 营养师（云端引擎）",
                    subtitle = "开启后生成更详细的个性化建议，未开启则使用离线摘要",
                    badgeText = if (aiApiKey.isNotBlank()) "已配置" else "未配置",
                    badgeHighlighted = aiApiKey.isNotBlank(),
                    expanded = expandAiAdvanced,
                    onToggle = { expandAiAdvanced = !expandAiAdvanced }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = aiBaseUrl.contains("deepseek"),
                            onClick = {
                                aiBaseUrl = "https://api.deepseek.com/v1"
                                aiModel = "deepseek-chat"
                            },
                            label = { Text("DeepSeek 预设") }
                        )
                        FilterChip(
                            selected = aiBaseUrl.contains("dashscope"),
                            onClick = {
                                aiBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1"
                                aiModel = "qwen-plus"
                            },
                            label = { Text("通义千问预设") }
                        )
                    }

                    OutlinedTextField(
                        value = aiBaseUrl,
                        onValueChange = { aiBaseUrl = it; modelFetchError = null },
                        label = { Text("接口地址 (Base URL)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = aiApiKey,
                        onValueChange = { aiApiKey = it; modelFetchError = null },
                        label = { Text("API Key") },
                        singleLine = true,
                        visualTransformation = if (aiKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { aiKeyVisible = !aiKeyVisible }) {
                                Icon(
                                    imageVector = if (aiKeyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (aiKeyVisible) "隐藏 API Key" else "显示 API Key"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = aiModel,
                        onValueChange = { aiModel = it },
                        label = { Text("模型名称 (Model)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { triggerFetchModels() },
                            enabled = !isFetchingModels,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.primary),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 46.dp)
                        ) {
                            if (isFetchingModels) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                            } else {
                                Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isFetchingModels) "获取中..." else "获取模型列表", fontWeight = FontWeight.SemiBold)
                        }

                        if (fetchedModels.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    modelSearchQuery = ""
                                    showModelPickerSheet = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.outline),
                                modifier = Modifier.defaultMinSize(minHeight = 46.dp)
                            ) {
                                Text("选择 (${fetchedModels.size})")
                            }
                        }
                    }

                    if (modelFetchError != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ext.riskRedContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = modelFetchError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.riskRed,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { triggerFetchModels() }, enabled = !isFetchingModels) {
                                    Text("重试", color = ext.riskRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else if (fetchedModels.isNotEmpty()) {
                        Text(
                            text = "已拉取 ${fetchedModels.size} 个云端模型，可随时点击「选择」切换。",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.riskGreen
                        )
                    }

                    Button(
                        onClick = { saveAll("AI 引擎配置已保存") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp)
                    ) {
                        Text("保存 AI 配置")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.labelRuleLight)

                SimpleGroupRow(
                    icon = Icons.Rounded.Download,
                    iconBg = colors.surfaceVariant,
                    iconTint = colors.onSurface,
                    title = "数据管理与导出",
                    subtitle = "导出全部历史扫描记录 (.csv)",
                    badgeText = "导出 CSV",
                    badgeHighlighted = true,
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date())
                        exportCsvLauncher.launch("PureScan_饮食扫描报告_$stamp.csv")
                    }
                )
            }
        }

        // 分组 3：其他
        item {
            GroupedSectionBlock(title = "其他") {
                SimpleGroupRow(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    iconBg = colors.surfaceVariant,
                    iconTint = colors.onSurface,
                    title = "帮助与反馈",
                    subtitle = null,
                    badgeText = null,
                    badgeHighlighted = false,
                    onClick = {
                        infoDialogContent = "帮助与使用指南" to
                            "1. 扫条形码：对准商品条码自动查询本地预置库与 OpenFoodFacts 开放食品库。\n\n" +
                            "2. 拍配料表：遇到未收录商品时，直接拍摄包装背面“配料表”即可离线中文 OCR 识别。\n\n" +
                            "3. 评分规则：依据国标 GB 7718 顺位递减原则（前 3 位主料 1.5 倍权重）及 GB 2760 添加剂标准动态计算。"
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.labelRuleLight)

                SimpleGroupRow(
                    icon = Icons.Rounded.Lock,
                    iconBg = ext.riskYellowContainer,
                    iconTint = ext.riskYellow,
                    title = "隐私与权限",
                    subtitle = null,
                    badgeText = null,
                    badgeHighlighted = false,
                    onClick = {
                        infoDialogContent = "隐私与安全保护" to
                            "• 相机权限仅用于端侧实时扫码与离线 OCR 文字识别，绝不上传您的照片。\n\n" +
                            "• 账号密码采用 16 字节随机盐 + PBKDF2WithHmacSHA256（12 万次迭代）存储于本地 SQLite。\n\n" +
                            "• 云端 AI API Key 通过 Android Keystore (AES-256-GCM) 硬件级加密存储，不落明文。"
                    }
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = ext.labelRuleLight)

                SimpleGroupRow(
                    icon = Icons.Rounded.Info,
                    iconBg = colors.surfaceVariant,
                    iconTint = colors.onSurface,
                    title = "关于 PureScan",
                    subtitle = null,
                    badgeText = "v${BuildConfig.VERSION_NAME}",
                    badgeHighlighted = false,
                    onClick = {
                        infoDialogContent = "关于 PureScan 配料照妖镜" to
                            "版本：v${BuildConfig.VERSION_NAME}\n\n" +
                            "PureScan 是一款面向日常消费场景的端侧食品配料分析应用，结合 CameraX、ML Kit 离线识别、Room 本地数据库与 GB 7718 / GB 2760 评分引擎，帮助你 3 秒看懂食品配料表。"
                    }
                )
            }
        }

        // 底部退出登录 + 标语
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (sessionState is SessionState.Authenticated) {
                    TextButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = ext.riskRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "退出登录",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ext.riskRed
                        )
                    }
                }
                Text(
                    text = "PureScan v${BuildConfig.VERSION_NAME} · 看懂配料表，吃得更放心",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // 帮助 / 隐私 / 关于 弹窗
    infoDialogContent?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { infoDialogContent = null },
            title = { Text(title) },
            text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { infoDialogContent = null }) {
                    Text("知道了")
                }
            }
        )
    }

    // 编辑档案 BottomSheet（修改用户名 + 修改密码）
    if (showEditAccountSheet) {
        val currentUser = sessionState as? SessionState.Authenticated
        ModalBottomSheet(onDismissRequest = { showEditAccountSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("编辑档案", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)

                OutlinedTextField(
                    value = draftUsername,
                    onValueChange = { draftUsername = it; accountEditError = null },
                    label = { Text("用户名（3~20位）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = ext.labelRuleLight)
                Text("修改密码（不修改请留空）", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)

                OutlinedTextField(
                    value = oldPwd,
                    onValueChange = { oldPwd = it; accountEditError = null },
                    label = { Text("原密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it; accountEditError = null },
                    label = { Text("新密码（至少 6 位）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmNewPwd,
                    onValueChange = { confirmNewPwd = it; accountEditError = null },
                    label = { Text("确认新密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (accountEditError != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.riskRedContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = accountEditError.orEmpty(),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.riskRed
                        )
                    }
                }

                Button(
                    onClick = {
                        val user = currentUser ?: return@Button
                        scope.launch {
                            var changedSomething = false
                            val trimmedName = draftUsername.trim()
                            if (trimmedName != user.username) {
                                val nameRes = repository.updateAccountUsername(user.userId, trimmedName)
                                if (nameRes.isFailure) {
                                    accountEditError = nameRes.exceptionOrNull()?.message ?: "用户名更新失败"
                                    return@launch
                                }
                                changedSomething = true
                            }
                            if (oldPwd.isNotEmpty() || newPwd.isNotEmpty() || confirmNewPwd.isNotEmpty()) {
                                val pwdRes = repository.changePassword(user.userId, oldPwd, newPwd, confirmNewPwd)
                                if (pwdRes.isFailure) {
                                    accountEditError = pwdRes.exceptionOrNull()?.message ?: "密码修改失败"
                                    return@launch
                                }
                                changedSomething = true
                            }
                            showEditAccountSheet = false
                            if (changedSomething) {
                                showFeedback("账号档案已更新")
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("保存修改")
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出当前账号？") },
            text = { Text("退出后将返回登录页，本地扫描记录和健康档案会安全保留，下次登录即可继续查看。") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        repository.logout()
                    }
                ) {
                    Text("退出登录")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    if (showModelPickerSheet) {
        val filteredModels = remember(fetchedModels, modelSearchQuery) {
            if (modelSearchQuery.isBlank()) {
                fetchedModels
            } else {
                fetchedModels.filter { it.contains(modelSearchQuery.trim(), ignoreCase = true) }
            }
        }
        ModalBottomSheet(onDismissRequest = { showModelPickerSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "选择云端 AI 模型（共 ${fetchedModels.size} 个）",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
                OutlinedTextField(
                    value = modelSearchQuery,
                    onValueChange = { modelSearchQuery = it },
                    placeholder = { Text("搜索模型名，如 deepseek / qwen / gpt...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (filteredModels.isEmpty()) {
                    Text(
                        text = "未找到匹配「$modelSearchQuery」的模型",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        items(filteredModels, key = { it }) { modelId ->
                            val selected = modelId == aiModel.trim()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable {
                                        aiModel = modelId
                                        showModelPickerSheet = false
                                        saveAll("已切换并保存模型：$modelId")
                                    }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = modelId,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) colors.primary else colors.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) colors.primary else colors.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = ext.labelRuleLight)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupedSectionBlock(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun ExpandableGroupRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String,
    badgeHighlighted: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    expandedContent: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 68.dp)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (badgeHighlighted) colors.primaryContainer else colors.surfaceVariant
            ) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (badgeHighlighted) colors.onPrimaryContainer else colors.onSurfaceVariant
                )
            }

            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ChevronRight,
                contentDescription = if (expanded) "收起$title" else "展开$title",
                tint = ext.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = expandedContent
            )
        }
    }
}

@Composable
private fun SimpleGroupRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String?,
    badgeText: String?,
    badgeHighlighted: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (subtitle != null) 66.dp else 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface)
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }

        if (badgeText != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (badgeHighlighted) colors.primaryContainer else colors.surfaceVariant
            ) {
                Text(
                    text = badgeText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (badgeHighlighted) colors.onPrimaryContainer else colors.onSurfaceVariant
                )
            }
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = ext.textMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
