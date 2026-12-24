package com.purescan.app.data.local

import android.content.Context
import com.purescan.app.data.auth.PasswordHasher
import com.purescan.app.data.local.entity.IngredientEntity
import com.purescan.app.data.local.entity.ProductCacheEntity
import com.purescan.app.data.local.entity.UserAccountEntity
import com.purescan.app.data.local.entity.UserProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class SeedDataLoader(
    private val context: Context,
    private val database: PureScanDatabase,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    @Serializable
    private data class IngredientSeedDto(
        val name: String,
        val aliases: String = "",
        val category: String,
        val riskLevel: String,
        val basePenalty: Int,
        val gbCode: String = "",
        val summary: String,
        val cautionTags: String = ""
    )

    @Serializable
    private data class ProductSeedDto(
        val barcode: String,
        val name: String,
        val brand: String = "",
        val category: String = "",
        val rawIngredients: String,
        val nutritionJson: String = ""
    )

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val ingredientDao = database.ingredientDao()
        if (ingredientDao.count() == 0) {
            val rawJson = context.assets.open("seed/ingredients_seed.json")
                .bufferedReader()
                .use { it.readText() }
            val dtos = json.decodeFromString<List<IngredientSeedDto>>(rawJson)
            val entities = dtos.map { dto ->
                IngredientEntity(
                    name = dto.name,
                    aliases = dto.aliases,
                    category = dto.category,
                    riskLevel = dto.riskLevel,
                    basePenalty = dto.basePenalty,
                    gbCode = dto.gbCode,
                    summary = dto.summary,
                    cautionTags = dto.cautionTags
                )
            }
            ingredientDao.insertAll(entities)
        }

        val productDao = database.productCacheDao()
        if (productDao.count() == 0) {
            val rawJson = context.assets.open("seed/products_seed.json")
                .bufferedReader()
                .use { it.readText() }
            val dtos = json.decodeFromString<List<ProductSeedDto>>(rawJson)
            val entities = dtos.map { dto ->
                ProductCacheEntity(
                    barcode = dto.barcode,
                    name = dto.name,
                    brand = dto.brand,
                    category = dto.category,
                    rawIngredients = dto.rawIngredients,
                    nutritionJson = dto.nutritionJson,
                    source = "PRESET"
                )
            }
            productDao.upsertAll(entities)
        }

        val profileDao = database.userProfileDao()
        if (profileDao.getProfile(0L) == null) {
            profileDao.upsert(UserProfileEntity(ownerId = 0L))
        }

        // 预置演示账号 demo / 123456（加盐 SHA-256 存储，方便首次体验与课程答辩）
        val accountDao = database.userAccountDao()
        if (accountDao.findByUsername("demo") == null) {
            val salt = PasswordHasher.generateSalt()
            accountDao.insert(
                UserAccountEntity(
                    username = "demo",
                    nickname = "体验用户",
                    passwordSalt = salt,
                    passwordHash = PasswordHasher.hashPassword("123456", salt)
                )
            )
        }
    }
}
