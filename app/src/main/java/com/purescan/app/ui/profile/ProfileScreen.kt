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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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
    val profile by repository.observeUserProfile().collectAsState(initial = UserProfileEntity())
    val sessionState by repository.sessionState.collectAsState()

    var showLogoutDialog by remember { mutableStateOf(false) }
    var showEditAccountSheet by remember { mutableStateOf(false) }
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

    // 各功能卡片折叠状态（默认全部收起，点击展开）
    var expandDietGoal by remember { mutableStateOf(false) }
    var expandAllergens by remember { mutableStateOf(false) }
    var expandBlacklist by remember { mutableStateOf(false) }
    var expandAiAdvanced by remember { mutableStateOf(false) }
    var expandDataExport by remember { mutableStateOf(false) }

    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var isFetchingModels by remember { mutableStateOf(false) }
    var modelFetchError by remember { mutableStateOf<String?>(null) }
    var showModelPickerSheet by remember { mutableStateOf(false) }
    var modelSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(profile) {
        selectedGoal = profile.dietGoalEnum()
        selectedAllergens = profile.allergenSet()
        blockedText = profile.blockedIngredients.replace("|", "、")
        aiBaseUrl = profile.aiBaseUrl
        aiModel = profile.aiModel
        aiApiKey = profile.aiApiKey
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
                    id = 1,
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "我的健康档案",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground
            )
        }

        // 账号身份卡片：仅显示用户名 + 右侧「编辑档案」入口
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                when (val s = sessionState) {
                    is SessionState.Authenticated -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = s.username.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onPrimaryContainer
                                )
                            }
                            Text(
                                text = s.username,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    draftUsername = s.username
                                    oldPwd = ""
                                    newPwd = ""
                                    confirmNewPwd = ""
                                    accountEditError = null
                                    showEditAccountSheet = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.outline),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("编辑档案", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("游客模式", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                Text("登录后可编辑档案与管理密码", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                            }
                            Button(
                                onClick = { repository.logout() },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("登录 / 注册")
                            }
                        }
                    }
                }
            }
        }

        // 1. 饮食目标模式（可折叠）
        item {
            CollapsibleSectionCard(
                title = "饮食目标模式",
                subtitle = "当前：${selectedGoal.label}",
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
        }

        // 2. 个人过敏原高危预警（可折叠 + 去掉海鲜 + 支持自定义添加）
        item {
            val allergenSummary = if (selectedAllergens.isEmpty()) {
                "未开启"
            } else {
                "已开启：${selectedAllergens.joinToString("、")}"
            }
            CollapsibleSectionCard(
                title = "个人过敏原高危预警",
                subtitle = allergenSummary,
                subtitleColor = if (selectedAllergens.isNotEmpty()) ext.riskRed else colors.onSurfaceVariant,
                expanded = expandAllergens,
                onToggle = { expandAllergens = !expandAllergens }
            ) {
                Text(
                    text = "开启后，扫描到含对应过敏原的食品将直接触发红色高危拦截。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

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

                // 自定义过敏原输入与添加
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
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("添加")
                    }
                }
            }
        }

        // 3. 自定义黑名单成分（可折叠）
        item {
            CollapsibleSectionCard(
                title = "自定义黑名单成分",
                subtitle = if (blockedCount > 0) "已拉黑 $blockedCount 项成分" else "未设置",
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
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("保存黑名单")
                }
            }
        }

        // 4. 高级设置：AI 营养师云端引擎（可折叠）
        item {
            CollapsibleSectionCard(
                title = "高级设置 · AI 营养师云端引擎",
                subtitle = if (aiApiKey.isNotBlank()) "已配置云端模型：$aiModel" else "未配置（默认使用离线本地摘要）",
                subtitleColor = if (aiApiKey.isNotBlank()) ext.riskGreen else colors.onSurfaceVariant,
                expanded = expandAiAdvanced,
                onToggle = { expandAiAdvanced = !expandAiAdvanced }
            ) {
                Text(
                    text = "支持 DeepSeek、通义千问等 OpenAI 兼容协议接口，密钥仅保存在本机数据库。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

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
                    onValueChange = {
                        aiBaseUrl = it
                        modelFetchError = null
                    },
                    label = { Text("接口地址 (Base URL)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aiApiKey,
                    onValueChange = {
                        aiApiKey = it
                        modelFetchError = null
                    },
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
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
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        if (isFetchingModels) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = if (isFetchingModels) "获取中..." else "获取模型列表",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (fetchedModels.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                modelSearchQuery = ""
                                showModelPickerSheet = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
                            TextButton(
                                onClick = { triggerFetchModels() },
                                enabled = !isFetchingModels
                            ) {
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
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("保存 AI 配置")
                }
            }
        }

        // 5. 数据管理与导出（可折叠）
        item {
            CollapsibleSectionCard(
                title = "数据管理与导出",
                subtitle = "导出全部历史扫描记录 (.csv)",
                expanded = expandDataExport,
                onToggle = { expandDataExport = !expandDataExport }
            ) {
                Text(
                    text = "将全部历史扫描记录与健康评分导出为 UTF-8 CSV 表格，可用 Excel 直接打开。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date())
                        exportCsvLauncher.launch("PureScan_饮食扫描报告_$stamp.csv")
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("导出扫描记录 (.csv)", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 6. 页面最底部：退出登录（仅已登录态显示）
        if (sessionState is SessionState.Authenticated) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { showLogoutDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ext.riskRed.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = ext.riskRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("退出登录", color = ext.riskRed, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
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
private fun CollapsibleSectionCard(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = PureScanThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 58.dp)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(subtitle, style = MaterialTheme.typography.labelMedium, color = subtitleColor)
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起$title" else "展开$title",
                    tint = ext.textMuted
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = ext.labelRuleLight)
                    content()
                }
            }
        }
    }
}
