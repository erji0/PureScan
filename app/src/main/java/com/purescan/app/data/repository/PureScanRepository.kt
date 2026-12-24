package com.purescan.app.data.repository

import com.purescan.app.data.auth.LoginRateLimiter
import com.purescan.app.data.auth.PasswordHasher
import com.purescan.app.data.auth.SecureKeyStorage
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface BarcodeLookupResult {
    data class Found(val product: ProductCacheEntity, val fromRemote: Boolean) : BarcodeLookupResult
    data class NotFound(val barcode: String, val reason: String) : BarcodeLookupResult
}

@OptIn(ExperimentalCoroutinesApi::class)
class PureScanRepository(
    private val database: PureScanDatabase,
    private val seedDataLoader: SeedDataLoader,
    private val sessionManager: SessionManager,
    private val secureKeyStorage: SecureKeyStorage,
    private val openFoodFactsApi: OpenFoodFactsApi,
    private val aiNutritionistClient: AiNutritionistClient,
    private val scoreEngine: HealthScoreEngine,
    private val json: Json,
    private val loginRateLimiter: LoginRateLimiter = LoginRateLimiter()
) {
    private val ingredientDao = database.ingredientDao()
    private val productCacheDao = database.productCacheDao()
    private val scanRecordDao = database.scanRecordDao()
    private val userProfileDao = database.userProfileDao()
    private val userAccountDao = database.userAccountDao()

    val sessionState: StateFlow<SessionState> = sessionManager.sessionState

    private fun currentOwnerId(): Long = when (val s = sessionState.value) {
        is SessionState.Authenticated -> s.userId
        else -> 0L
    }

    suspend fun ensureInitialized() {
        seedDataLoader.ensureSeeded()
    }

    /**
     * 按当前登录账号（或游客 ownerId=0）严格隔离扫描记录
     */
    fun observeAllRecords(): Flow<List<ScanRecordEntity>> =
        sessionState.flatMapLatest { state ->
            val ownerId = (state as? SessionState.Authenticated)?.userId ?: 0L
            scanRecordDao.observeAllByOwner(ownerId)
        }

    fun observeRecordById(id: Long): Flow<ScanRecordEntity?> = scanRecordDao.observeById(id)

    /**
     * 按当前登录账号（或游客 ownerId=0）严格隔离健康档案，并从 Android Keystore 解密 AI API Key
     */
    fun observeUserProfile(): Flow<UserProfileEntity> =
        sessionState.flatMapLatest { state ->
            val ownerId = (state as? SessionState.Authenticated)?.userId ?: 0L
            userProfileDao.observeProfile(ownerId).map { entity ->
                val base = entity ?: UserProfileEntity(ownerId = ownerId)
                base.copy(aiApiKey = secureKeyStorage.getApiKey(ownerId))
            }
        }

    fun searchIngredients(query: String, riskLevel: String): Flow<List<IngredientEntity>> =
        ingredientDao.search(query.trim(), riskLevel)

    fun observePresetProducts(): Flow<List<ProductCacheEntity>> = productCacheDao.observeAll()

    suspend fun getAllRecordsSnapshot(): List<ScanRecordEntity> = withContext(Dispatchers.IO) {
        scanRecordDao.getAllSnapshotByOwner(currentOwnerId())
    }

    suspend fun saveUserProfile(profile: UserProfileEntity) = withContext(Dispatchers.IO) {
        val ownerId = currentOwnerId()
        secureKeyStorage.saveApiKey(ownerId, profile.aiApiKey)
        // SQLite 中不存明文 API Key
        userProfileDao.upsert(
            profile.copy(
                ownerId = ownerId,
                aiApiKey = "",
                updatedAt = System.currentTimeMillis()
            )
        )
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

        val localHit = productCacheDao.getByBarcode(barcode)
        if (localHit != null && localHit.rawIngredients.isNotBlank()) {
            return@withContext BarcodeLookupResult.Found(localHit, fromRemote = false)
        }

        val remoteResult = runCatching {
            openFoodFactsApi.getProductByBarcode(barcode)
        }
        val remoteResponse = remoteResult.getOrNull()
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

        val error = remoteResult.exceptionOrNull()
        val reason = when {
            error is HttpException && error.code() == 404 ->
                "本地库与公开条码库均未收录该商品，请使用「拍配料表」拍照识别"
            error is HttpException ->
                "公开条码库服务暂不可用（HTTP ${error.code()}），请切换「拍配料表」离线识别"
            error is SocketTimeoutException ->
                "查询公开条码库超时，请直接切换「拍配料表」离线识别"
            error is UnknownHostException || error is IOException ->
                "无法连接公开条码库，请检查网络或切换「拍配料表」离线识别"
            error != null ->
                "公开条码库查询异常，请切换「拍配料表」离线识别"
            else ->
                "公开条码库暂未收录该商品的完整配料，请使用「拍配料表」拍照识别"
        }
        BarcodeLookupResult.NotFound(barcode, reason)
    }

    /**
     * 分析配料并入库（按当前账号隔离；同一条码 30 分钟内重复扫描原地刷新，避免产生重复垃圾记录）
     */
    suspend fun analyzeAndSave(
        productName: String,
        brand: String = "",
        barcode: String? = null,
        scanMode: String,
        rawIngredients: String,
        nutritionJson: String = "",
        photoPath: String = ""
    ): Long = withContext(Dispatchers.IO) {
        ensureInitialized()
        val ownerId = currentOwnerId()
        val knowledgeBase = ingredientDao.getAll()
        val profile = (userProfileDao.getProfile(ownerId) ?: UserProfileEntity(ownerId = ownerId))
            .copy(aiApiKey = secureKeyStorage.getApiKey(ownerId))
        val result = scoreEngine.analyze(rawIngredients, knowledgeBase, profile)

        val cleanBarcode = barcode?.trim()?.takeIf { it.isNotEmpty() }
        val resolvedNutrition = nutritionJson.ifBlank {
            cleanBarcode?.let { productCacheDao.getByBarcode(it)?.nutritionJson }.orEmpty()
        }

        val now = System.currentTimeMillis()
        val existingRecent = cleanBarcode?.let {
            scanRecordDao.findRecentByBarcode(ownerId, it, now - DEDUP_WINDOW_MS)
        }

        val record = ScanRecordEntity(
            id = existingRecent?.id ?: 0L,
            ownerId = ownerId,
            barcode = cleanBarcode,
            productName = productName.trim().ifEmpty { "配料拍照分析" },
            brand = brand.trim(),
            scanMode = scanMode,
            rawIngredients = rawIngredients.trim(),
            nutritionJson = resolvedNutrition,
            analysisJson = json.encodeToString(result),
            healthScore = result.healthScore,
            riskGrade = result.riskGrade.name,
            redCount = result.redCount,
            yellowCount = result.yellowCount,
            greenCount = result.greenCount,
            triggeredAlerts = result.triggeredAlerts.joinToString("|"),
            aiSummary = "", // Reanalysis invalidates the previous commentary.
            photoPath = photoPath.ifBlank { existingRecent?.photoPath.orEmpty() },
            isFavorite = existingRecent?.isFavorite ?: false,
            scannedAt = now
        )

        if (!cleanBarcode.isNullOrBlank() && scanMode == "OCR") {
            productCacheDao.upsert(
                ProductCacheEntity(
                    barcode = cleanBarcode,
                    name = record.productName,
                    brand = record.brand,
                    rawIngredients = record.rawIngredients,
                    nutritionJson = resolvedNutrition,
                    source = "USER_OCR",
                    updatedAt = now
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
        val ownerId = currentOwnerId()
        val profile = withContext(Dispatchers.IO) {
            (userProfileDao.getProfile(ownerId) ?: UserProfileEntity(ownerId = ownerId))
                .copy(aiApiKey = secureKeyStorage.getApiKey(ownerId))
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

        val lockSeconds = loginRateLimiter.remainingLockSeconds(username)
        if (lockSeconds > 0) {
            return@withContext Result.failure(IllegalStateException("连续输错次数过多，请 $lockSeconds 秒后再试"))
        }

        val account = userAccountDao.findByUsername(username)
        if (account == null || !PasswordHasher.verify(rawPassword, account.passwordSalt, account.passwordHash)) {
            val newlyLocked = loginRateLimiter.recordFailure(username)
            val msg = if (newlyLocked > 0) {
                "连续输错 5 次，账号已保护锁定 $newlyLocked 秒"
            } else {
                "用户名或密码不正确，请检查后重试"
            }
            return@withContext Result.failure(IllegalArgumentException(msg))
        }

        loginRateLimiter.recordSuccess(username)
        // 旧版单次 SHA-256 密码无感升级至 PBKDF2
        if (PasswordHasher.needsUpgrade(account.passwordHash)) {
            val newSalt = PasswordHasher.generateSalt()
            val newHash = PasswordHasher.hashPassword(rawPassword, newSalt)
            userAccountDao.updatePassword(account.id, newSalt, newHash)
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
        userProfileDao.upsert(UserProfileEntity(ownerId = newId))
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

    companion object {
        private const val DEDUP_WINDOW_MS = 30L * 60L * 1000L // 30 分钟内同条码扫码自动合并更新
    }
}
