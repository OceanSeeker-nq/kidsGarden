package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.Child
import com.xiaoya.growth.core.database.entity.Household
import com.xiaoya.growth.core.database.entity.LearningProfile
import java.util.UUID

data class ChildRef(val householdId: String, val childId: String, val profileId: String)

/** 孩子/档案维护（家长模式轻量功能）。每孩子默认 1 个 ACTIVE 档案。 */
class ChildRepository(private val db: XiaoyaDatabase) {

    suspend fun createChild(
        householdName: String,
        displayName: String,
        avatarKey: String? = null,
        now: Long = System.currentTimeMillis(),
    ): ChildRef {
        val householdId = UUID.randomUUID().toString()
        db.householdDao().insertHousehold(Household(householdId, householdName, createdAt = now, updatedAt = now))
        val childId = UUID.randomUUID().toString()
        db.householdDao().insertChild(Child(childId, householdId, displayName, null, avatarKey, createdAt = now, updatedAt = now))
        val profileId = UUID.randomUUID().toString()
        db.householdDao().insertProfile(LearningProfile(profileId, childId, createdAt = now, updatedAt = now))
        EventRecorder(db).record(
            profileId = profileId,
            eventType = EventRecorder.CHILD_CREATED,
            aggregateType = "child",
            aggregateId = childId,
            payloadJson = "{\"display_name\":\"$displayName\"}",
            now = now,
        )
        return ChildRef(householdId, childId, profileId)
    }

    suspend fun listChildren(householdId: String): List<Child> =
        db.householdDao().listActiveChildren(householdId)

    /** 在已有家庭内新建孩子（含 1 个 ACTIVE 档案）。 */
    suspend fun createChildIn(
        householdId: String,
        displayName: String,
        avatarKey: String? = null,
        now: Long = System.currentTimeMillis(),
    ): ChildRef {
        val childId = UUID.randomUUID().toString()
        db.householdDao().insertChild(Child(childId, householdId, displayName, null, avatarKey, createdAt = now, updatedAt = now))
        val profileId = UUID.randomUUID().toString()
        db.householdDao().insertProfile(LearningProfile(profileId, childId, createdAt = now, updatedAt = now))
        EventRecorder(db).record(
            profileId = profileId,
            eventType = EventRecorder.CHILD_CREATED,
            aggregateType = "child",
            aggregateId = childId,
            payloadJson = "{\"display_name\":\"$displayName\"}",
            now = now,
        )
        return ChildRef(householdId, childId, profileId)
    }
}