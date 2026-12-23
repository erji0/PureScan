package com.purescan.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.purescan.app.data.local.entity.ProductCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductCacheDao {

    @Query("SELECT * FROM products_cache WHERE barcode = :barcode LIMIT 1")
    suspend fun getByBarcode(barcode: String): ProductCacheEntity?

    @Query("SELECT * FROM products_cache ORDER BY name ASC")
    fun observeAll(): Flow<List<ProductCacheEntity>>

    @Query("SELECT * FROM products_cache WHERE name LIKE '%' || :query || '%' OR brand LIKE '%' || :query || '%' OR barcode LIKE '%' || :query || '%' ORDER BY name ASC LIMIT 20")
    suspend fun search(query: String): List<ProductCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ProductCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ProductCacheEntity>)

    @Query("SELECT COUNT(*) FROM products_cache")
    suspend fun count(): Int
}
