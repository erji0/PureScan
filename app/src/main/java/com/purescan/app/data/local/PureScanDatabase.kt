package com.purescan.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.purescan.app.data.local.dao.IngredientDao
import com.purescan.app.data.local.dao.ProductCacheDao
import com.purescan.app.data.local.dao.ScanRecordDao
import com.purescan.app.data.local.dao.UserAccountDao
import com.purescan.app.data.local.dao.UserProfileDao
import com.purescan.app.data.local.entity.IngredientEntity
import com.purescan.app.data.local.entity.ProductCacheEntity
import com.purescan.app.data.local.entity.ScanRecordEntity
import com.purescan.app.data.local.entity.UserAccountEntity
import com.purescan.app.data.local.entity.UserProfileEntity

@Database(
    entities = [
        IngredientEntity::class,
        ProductCacheEntity::class,
        ScanRecordEntity::class,
        UserProfileEntity::class,
        UserAccountEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class PureScanDatabase : RoomDatabase() {
    abstract fun ingredientDao(): IngredientDao
    abstract fun productCacheDao(): ProductCacheDao
    abstract fun scanRecordDao(): ScanRecordDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun userAccountDao(): UserAccountDao

    companion object {
        @Volatile
        private var INSTANCE: PureScanDatabase? = null

        fun getInstance(context: Context): PureScanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PureScanDatabase::class.java,
                    "purescan.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
