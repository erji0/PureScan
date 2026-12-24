package com.purescan.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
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

        /**
         * v1 -> v2: 新增本地用户账号表 user_accounts，无损保留原有记录
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_accounts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `username` TEXT NOT NULL,
                        `nickname` TEXT NOT NULL,
                        `password_salt` TEXT NOT NULL,
                        `password_hash` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `last_login_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_user_accounts_username` ON `user_accounts` (`username`)")
            }
        }

        /**
         * v2 -> v3:
         * - scan_records 新增 owner_id（多账号数据隔离）与 nutrition_json（营养成分展示）
         * - user_profile 主键从 id 迁移为 owner_id（并清空历史明文 ai_api_key 字段）
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `scan_records` ADD COLUMN `owner_id` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `scan_records` ADD COLUMN `nutrition_json` TEXT NOT NULL DEFAULT ''")
                db.execSQL("DROP INDEX IF EXISTS `index_scan_records_scanned_at`")
                db.execSQL("DROP INDEX IF EXISTS `index_scan_records_barcode`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scan_records_owner_id_scanned_at` ON `scan_records` (`owner_id`, `scanned_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_scan_records_owner_id_barcode` ON `scan_records` (`owner_id`, `barcode`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profile_new` (
                        `owner_id` INTEGER NOT NULL,
                        `diet_goal` TEXT NOT NULL,
                        `allergens` TEXT NOT NULL,
                        `blocked_ingredients` TEXT NOT NULL,
                        `ai_base_url` TEXT NOT NULL,
                        `ai_api_key` TEXT NOT NULL,
                        `ai_model` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`owner_id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR REPLACE INTO `user_profile_new`
                        (`owner_id`, `diet_goal`, `allergens`, `blocked_ingredients`, `ai_base_url`, `ai_api_key`, `ai_model`, `updated_at`)
                    SELECT 0, `diet_goal`, `allergens`, `blocked_ingredients`, `ai_base_url`, '', `ai_model`, `updated_at`
                    FROM `user_profile`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `user_profile`")
                db.execSQL("ALTER TABLE `user_profile_new` RENAME TO `user_profile`")
            }
        }

        fun getInstance(context: Context): PureScanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PureScanDatabase::class.java,
                    "purescan.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
