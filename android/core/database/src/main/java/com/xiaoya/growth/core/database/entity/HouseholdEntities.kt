package com.xiaoya.growth.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 1. Application and Household（4 表）。UNIQUE 约束以唯一索引表达（Room 建库）。 */

@Entity(tableName = "app_settings")
data class AppSetting(
    @PrimaryKey @ColumnInfo(name = "setting_key") val settingKey: String,
    @ColumnInfo(name = "setting_value") val settingValue: String?,
    @ColumnInfo(name = "value_type", defaultValue = "STRING") val valueType: String = "STRING",
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "households")
data class Household(
    @PrimaryKey @ColumnInfo(name = "household_id") val householdId: String,
    @ColumnInfo(name = "household_name") val householdName: String,
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "children",
    foreignKeys = [
        ForeignKey(
            entity = Household::class,
            parentColumns = ["household_id"],
            childColumns = ["household_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(name = "uq_children_child_household", value = ["child_id", "household_id"], unique = true),
        Index(name = "idx_children_household_status", value = ["household_id", "status"]),
    ],
)
data class Child(
    @PrimaryKey @ColumnInfo(name = "child_id") val childId: String,
    @ColumnInfo(name = "household_id") val householdId: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "birthday") val birthday: String?,
    @ColumnInfo(name = "avatar_path") val avatarPath: String?,
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "learning_profiles",
    foreignKeys = [
        ForeignKey(
            entity = Child::class,
            parentColumns = ["child_id"],
            childColumns = ["child_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(name = "uq_profiles_profile_child", value = ["profile_id", "child_id"], unique = true),
        Index(name = "idx_profiles_child_status", value = ["child_id", "status"]),
    ],
)
data class LearningProfile(
    @PrimaryKey @ColumnInfo(name = "profile_id") val profileId: String,
    @ColumnInfo(name = "child_id") val childId: String,
    @ColumnInfo(name = "profile_name", defaultValue = "Default") val profileName: String = "Default",
    @ColumnInfo(name = "preferences_json", defaultValue = "{}") val preferencesJson: String = "{}",
    @ColumnInfo(name = "accessibility_json", defaultValue = "{}") val accessibilityJson: String = "{}",
    @ColumnInfo(name = "status", defaultValue = "ACTIVE") val status: String = "ACTIVE",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)