package com.xiaoya.growth.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.xiaoya.growth.core.database.entity.AppSetting
import com.xiaoya.growth.core.database.entity.Child
import com.xiaoya.growth.core.database.entity.Household
import com.xiaoya.growth.core.database.entity.LearningProfile

@Dao
interface HouseholdDao {
    @Insert suspend fun insertHousehold(household: Household)
    @Insert suspend fun insertChild(child: Child)
    @Insert suspend fun insertProfile(profile: LearningProfile)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertSetting(setting: AppSetting)
    @Update suspend fun updateChild(child: Child)
    @Update suspend fun updateProfile(profile: LearningProfile)

    @Query("SELECT * FROM app_settings WHERE setting_key = :key")
    suspend fun getSetting(key: String): AppSetting?

    @Query("DELETE FROM app_settings WHERE setting_key = :key")
    suspend fun deleteSetting(key: String)

    @Query("SELECT * FROM households WHERE household_id = :id")
    suspend fun getHousehold(id: String): Household?

    @Query("SELECT * FROM children WHERE household_id = :householdId AND status = 'ACTIVE' ORDER BY created_at")
    suspend fun listActiveChildren(householdId: String): List<Child>

    @Query("SELECT * FROM children WHERE child_id = :id")
    suspend fun getChild(id: String): Child?

    @Query("SELECT * FROM learning_profiles WHERE child_id = :childId AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveProfile(childId: String): LearningProfile?

    @Query("SELECT * FROM learning_profiles WHERE profile_id = :id")
    suspend fun getProfile(id: String): LearningProfile?

    @Query("SELECT c.* FROM children c JOIN learning_profiles p ON p.child_id = c.child_id WHERE p.profile_id = :profileId LIMIT 1")
    suspend fun getChildByProfile(profileId: String): Child?
}