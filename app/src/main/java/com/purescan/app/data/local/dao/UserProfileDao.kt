package com.purescan.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.purescan.app.data.local.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {

    @Query("SELECT * FROM user_profile WHERE owner_id = :ownerId LIMIT 1")
    fun observeProfile(ownerId: Long): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE owner_id = :ownerId LIMIT 1")
    suspend fun getProfile(ownerId: Long): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)
}
