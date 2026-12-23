package com.purescan.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.purescan.app.data.local.entity.UserAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserAccountDao {

    @Query("SELECT * FROM user_accounts WHERE username = :username LIMIT 1")
    suspend fun findByUsername(username: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<UserAccountEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: UserAccountEntity): Long

    @Query("UPDATE user_accounts SET last_login_at = :timestamp WHERE id = :id")
    suspend fun updateLastLogin(id: Long, timestamp: Long)

    @Query("UPDATE user_accounts SET password_salt = :salt, password_hash = :hash WHERE id = :id")
    suspend fun updatePassword(id: Long, salt: String, hash: String)

    @Query("UPDATE user_accounts SET username = :username, nickname = :nickname WHERE id = :id")
    suspend fun updateUsername(id: Long, username: String, nickname: String)

    @Query("SELECT COUNT(*) FROM user_accounts")
    suspend fun count(): Int
}
