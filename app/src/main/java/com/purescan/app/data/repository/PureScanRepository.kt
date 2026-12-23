package com.purescan.app.data.repository

import com.purescan.app.data.auth.PasswordHasher
import com.purescan.app.data.auth.SessionManager
import com.purescan.app.data.auth.SessionState
import com.purescan.app.data.local.PureScanDatabase
import com.purescan.app.data.local.SeedDataLoader
import com.purescan.app.data.local.entity.IngredientEntity
import com.purescan.app.data.local.entity.ProductCacheEntity
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.local.entity.UserAccountEntity
import com.purescan.app.data.local.entity.UserProfileEntity
import com.purescan.app.data.remote.AiNutritionistClient
import com.purescan.app.data.remote.OpenFoodFactsApi
import com.purescan.app.domain.model.IngredientAnalysisResult
import com.purescan.app.domain.scoring.HealthScoreEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface BarcodeLookupResult {
    data class Found(val product: ProductCacheEntity, val fromRemote: Boolean) : BarcodeLookupResult
    data class NotFound(val barcode: String, val reason: String) : BarcodeLookupResult
}

class PureScanRepository(
    private val database: PureScanDatabase,
    private val seedDataLoader: SeedDataLoader,
    private val sessionManager: SessionManager,
    private val openFoodFactsApi: OpenFoodFactsApi,
    private val aiNutritionistClient: AiNutritionistClient,
    private val scoreEngine: HealthScoreEngine,
    private val json: Json
) {
    private val ingredientDao = database.ingredientDao()
    private val productCacheDao = database.productCacheDao()
    private val scanRecordDao = database.scanRecordDao()
    private val userProfileDao = database.userProfileDao()
    private val userAccountDao = database.userAccountDao()

    val sessionState: StateFlow<SessionState> = sessionManager.sessionState

    suspend fun ensureInitialized() {
        seedDataLoader.ensureSeeded()
    }

    fun observeAllRecords(): Flow<List<ScanRecordEntity>> = scanRecordDao.observeAll()

    fun observeRecentRecords(limit: Int = 8): Flow<List<ScanRecordEntity>> = scanRecordDao.observeRecent(limit)

    fun observeRecordsSince(sinceMillis: Long): Flow<List<ScanRecordEntity>> = scanRecordDao.observeSince(sinceMillis)

    fun observeRecordById(id: Long): Flow<ScanRecordEntity?> = scanRecordDao.observeById(id)

    fun observeUserProfile(): Flow<UserProfileEntity> =
        userProfileDao.observeProfile().map { it ?: UserProfileEntity() }

    fun searchIngredients(query: String, riskLevel: String): Flow<List<IngredientEntity>> =
        ingredientDao.search(query.trim(), riskLevel)

    fun observePresetProducts(): Flow<List<ProductCacheEntity>> = productCacheDao.observeAll()

    suspend fun searchProducts(query: String): List<ProductCacheEntity> =
        withContext(Dispatchers.IO) { productCacheDao.search(query.trim()) }

    suspend fun getAllRecordsSnapshot(): List<ScanRecordEntity> =
        withContext(Dispatchers.IO) { scanRecordDao.getAllSnapshot() }

    suspend fun saveUserProfile(profile: UserProfileEntity) = withContext(Dispatchers.IO) {
        userProfileDao.upsert(profile.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleFavorite(recordId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        scanRecordDao.updateFavorite(recordId, isFavorite)
    }

    suspend fun deleteRecord(recordId: Long) = withContext(Dispatchers.IO) {
        scanRecordDao.deleteById(recordId)
    }

    suspend fun restoreRecord(record: ScanRecordEntity) = withContext(Dispatchers.IO) {
        scanRecordDao.insert(record)
    }

    /**
     * 三级缓存降级查询链路：
     * 1. 优先查询本地 Room 预置国产库 / 历史缓存 (<10ms)
     * 2. 未命中时请求全球开源 OpenFoodFacts REST API，并将结果回写本地缓存
     * 3. 仍未收录或断网时返回 NotFound，由 UI 一键引导至离线 OCR 拍配料表
     */
    suspend fun lookupBarcode(rawBarcode: String): BarcodeLookupResult = withContext(Dispatchers.IO) {
        val barcode = rawBarcode.trim()
        if (barcode.isEmpty()) {
            return@withContext BarcodeLookupResult.NotFound(barcode, "条形码为空")
        }

        // Level 1: 本地 Room 缓存 / 预置库
        val localHit = productCacheDao.getByBarcode(barcode)
        if (localHit != null && localHit.rawIngredients.isNotBlank()) {
            return@withContext BarcodeLookupResult.Found(localHit, fromRemote = false)
        }

        // Level 2: OpenFoodFacts 远端查询
        val remoteResponse = runCatching {
            openFoodFactsApi.getProductByBarcode(barcode)
        }.getOrNull()

        val remoteProduct = remoteResponse?.product
        val remoteIngredients = remoteProduct?.bestIngredients().orEmpty()

        if (remoteResponse?.status == 1 && remoteProduct != null && remoteIngredients.isNotBlank()) {
            val cached = ProductCacheEntity(
                barcode = barcode,
                name = remoteProduct.bestName(),
                brand = remoteProduct.brands.orEmpty().trim(),
                category = remoteProduct.categories.orEmpty().substringBefore(",").trim(),
                rawIngredients = remoteIngredients,
                imageUrl = remoteProduct.imageFrontSmallUrl.orEmpty(),
                source = "REMOTE",
                updatedAt = System.currentTimeMillis()
            )
            productCacheDao.upsert(cached)
            return@withContext BarcodeLookupResult.Found(cached, fromRemote = true)
        }

        // Level 3: 引导切换 OCR 拍配料表
        val reason = if (remoteResponse == null) {
            "本地库未收录且当前网络不可达，请直接切换「拍配料表」离线识别"
        } else {
            "未在公开条码库找到该商品的完整配料，请使用「拍配料表」拍照秒识别"
        }
        BarcodeLookupResult.NotFound(barcode, reason)
    }

    suspend fun analyzeAndSave(
        productName: String,
        brand: String = "",
        barcode: String? = null,
        scanMode: String,
        rawIngredients: String,
        photoPath: String = ""
    ): Long = withContext(Dispatchers.IO) {
        ensureInitialized()
        val knowledgeBase = ingredientDao.getAll()
        val profile = userProfileDao.getProfile() ?: UserProfileEntity()
        val result = scoreEngine.analyze(rawIngredients, knowledgeBase, profile)

        val record = ScanRecordEntity(
            barcode = barcode?.takeIf { it.isNotBlank() },
            productName = productName.trim().ifEmpty { "配料拍照分析" },
            brand = brand.trim(),
            scanMode = scanMode,
            rawIngredients = rawIngredients.trim(),
            analysisJson = json.encodeToString(result),
            healthScore = result.healthScore,
            riskGrade = result.riskGrade.name,
            redCount = result.redCount,
            yellowCount = result.yellowCount,
            greenCount = result.greenCount,
            triggeredAlerts = result.triggeredAlerts.joinToString("|"),
            aiSummary = "",
            photoPath = photoPath,
            scannedAt = System.currentTimeMillis()
        )

        // 若是用户通过 OCR 补录了某条码商品，同步写回本地条码库，下次扫同一个码即可秒出
        if (!barcode.isNullOrBlank() && scanMode == "OCR") {
            productCacheDao.upsert(
                ProductCacheEntity(
                    barcode = barcode.trim(),
                    name = record.productName,
                    brand = record.brand,
                    rawIngredients = record.rawIngredients,
                    source = "USER_OCR",
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        scanRecordDao.insert(record)
    }

    fun decodeAnalysis(record: ScanRecordEntity): IngredientAnalysisResult? {
        return runCatching {
            json.decodeFromString<IngredientAnalysisResult>(record.analysisJson)
        }.getOrNull()
    }

    suspend fun streamAiCommentary(record: ScanRecordEntity): Flow<String> {
        val profile = withContext(Dispatchers.IO) {
            userProfileDao.getProfile() ?: UserProfileEntity()
        }
        val analysis = decodeAnalysis(record) ?: withContext(Dispatchers.IO) {
            scoreEngine.analyze(record.rawIngredients, ingredientDao.getAll(), profile)
        }
        return aiNutritionistClient.streamCommentary(
            productName = record.productName,
            rawIngredients = record.rawIngredients,
            analysis = analysis,
            profile = profile
        )
    }

    suspend fun saveAiSummary(recordId: Long, summary: String) = withContext(Dispatchers.IO) {
        scanRecordDao.updateAiSummary(recordId, summary)
    }

    suspend fun fetchAvailableAiModels(baseUrl: String, apiKey: String): Result<List<String>> {
        return aiNutritionistClient.fetchModels(baseUrl = baseUrl, apiKey = apiKey)
    }

    suspend fun login(rawUsername: String, rawPassword: String): Result<UserAccountEntity> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val username = rawUsername.trim()
        if (username.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("请输入用户名"))
        }
        if (rawPassword.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("请输入密码"))
        }

        val account = userAccountDao.findByUsername(username)
            ?: return@withContext Result.failure(IllegalArgumentException("该账号不存在，请先注册或检查用户名"))

        if (!PasswordHasher.verify(rawPassword, account.passwordSalt, account.passwordHash)) {
            return@withContext Result.failure(IllegalArgumentException("密码错误，请重新输入"))
        }

        val now = System.currentTimeMillis()
        userAccountDao.updateLastLogin(account.id, now)
        sessionManager.saveUserSession(account.id, account.username, account.nickname)
        Result.success(account.copy(lastLoginAt = now))
    }

    suspend fun register(
        rawUsername: String,
        rawNickname: String,
        rawPassword: String,
        confirmPassword: String
    ): Result<UserAccountEntity> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val username = rawUsername.trim()
        val nickname = rawNickname.trim().ifEmpty { username }

        if (username.length !in 3..20) {
            return@withContext Result.failure(IllegalArgumentException("用户名长度需为 3~20 个字符"))
        }
        if (rawPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("密码长度不能少于 6 位"))
        }
        if (rawPassword != confirmPassword) {
            return@withContext Result.failure(IllegalArgumentException("两次输入的密码不一致"))
        }
        if (userAccountDao.findByUsername(username) != null) {
            return@withContext Result.failure(IllegalArgumentException("用户名「$username」已被注册，请换一个"))
        }

        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashPassword(rawPassword, salt)
        val now = System.currentTimeMillis()
        val newAccount = UserAccountEntity(
            username = username,
            nickname = nickname,
            passwordSalt = salt,
            passwordHash = hash,
            createdAt = now,
            lastLoginAt = now
        )
        val newId = userAccountDao.insert(newAccount)
        sessionManager.saveUserSession(newId, username, nickname)
        Result.success(newAccount.copy(id = newId))
    }

    suspend fun changePassword(
        userId: Long,
        oldPassword: String,
        newPassword: String,
        confirmNewPassword: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("新密码长度不能少于 6 位"))
        }
        if (newPassword != confirmNewPassword) {
            return@withContext Result.failure(IllegalArgumentException("两次输入的新密码不一致"))
        }
        val account = userAccountDao.findById(userId)
            ?: return@withContext Result.failure(IllegalStateException("当前账号不存在"))
        if (!PasswordHasher.verify(oldPassword, account.passwordSalt, account.passwordHash)) {
            return@withContext Result.failure(IllegalArgumentException("原密码不正确"))
        }
        val newSalt = PasswordHasher.generateSalt()
        val newHash = PasswordHasher.hashPassword(newPassword, newSalt)
        userAccountDao.updatePassword(userId, newSalt, newHash)
        Result.success(Unit)
    }

    suspend fun updateAccountUsername(
        userId: Long,
        rawNewUsername: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val newUsername = rawNewUsername.trim()
        if (newUsername.length !in 3..20) {
            return@withContext Result.failure(IllegalArgumentException("用户名长度需为 3~20 个字符"))
        }
        val existing = userAccountDao.findByUsername(newUsername)
        if (existing != null && existing.id != userId) {
            return@withContext Result.failure(IllegalArgumentException("用户名「$newUsername」已被使用"))
        }
        userAccountDao.updateUsername(userId, newUsername, newUsername)
        sessionManager.saveUserSession(userId, newUsername, newUsername)
        Result.success(newUsername)
    }

    fun enterGuestMode() {
        sessionManager.enterGuestMode()
    }

    fun logout() {
        sessionManager.logout()
    }
}
