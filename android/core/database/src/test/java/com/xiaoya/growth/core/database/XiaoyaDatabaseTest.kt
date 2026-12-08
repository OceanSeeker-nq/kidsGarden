package com.xiaoya.growth.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.xiaoya.growth.core.database.entity.Child
import com.xiaoya.growth.core.database.entity.Household
import com.xiaoya.growth.core.database.entity.LearningEvent
import com.xiaoya.growth.core.database.entity.LearningProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * P0-a 建库测试（CI 内运行，Robolectric 真实 SQLite，无需模拟器）：
 * 1) Room schema 校验通过（Entity 与原始 DDL 逐列对齐）；
 * 2) 26 表 + 8 触发器齐全；3) 初始化数据就位；4) 不可变守卫真实生效。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class XiaoyaDatabaseTest {

    private fun openDb(): XiaoyaDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, XiaoyaDatabase::class.java)
            .addCallback(DdlCallback(context))
            .build()
    }

    @Test
    fun schemaMatchesDdl() {
        val db = openDb()
        val sdb = db.openHelper.writableDatabase
        sdb.query(
            "SELECT COUNT(*) FROM sqlite_master WHERE type='table' " +
                "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('room_master_table','android_metadata')"
        ).use { c -> c.moveToFirst(); assertEquals(26, c.getInt(0)) }
        sdb.query("SELECT COUNT(*) FROM sqlite_master WHERE type='trigger'").use { c ->
            c.moveToFirst(); assertEquals(10, c.getInt(0))
        }
        db.close()
    }

    @Test
    fun settingsInitialized() = runBlocking {
        val db = openDb()
        assertEquals("true", db.householdDao().getSetting("offline_mode")?.settingValue)
        val migrations = db.systemDao().listMigrations()
        // v1（001）+ v2（003 补录）两条；001 的 checksum 在构建期换成真实 SHA-256
        assertEquals(2, migrations.size)
        assertEquals(1, migrations.first { it.version == 1 }.version)
        assertEquals(64, migrations.first { it.version == 1 }.checksum.length)
        assertEquals(2, migrations.first { it.version == 2 }.version)
        db.close()
    }

    /**
     * v2 口径：自由练习（FREEPLAY）不需要会话即可落库；计划任务（PLAN）没有「已完成会话」则被触发器拒绝。
     */
    @Test
    fun freePlayResultNeedsNoSession() = runBlocking {
        val db = openDb()
        val now = System.currentTimeMillis()
        val sdb = db.openHelper.writableDatabase
        sdb.execSQL(
            "INSERT INTO activity_results (result_id, session_id, task_instance_id, activity_definition_id, " +
                "profile_id, source, result_json, active_duration_ms, completed_at, created_at) " +
                "VALUES ('r-free', NULL, NULL, 'ad1', 'p1', 'FREEPLAY', '{}', 1000, $now, $now)"
        )
        sdb.query("SELECT source FROM activity_results WHERE result_id = 'r-free'").use { c ->
            c.moveToFirst()
            assertEquals("FREEPLAY", c.getString(0))
        }
        try {
            sdb.execSQL(
                "INSERT INTO activity_results (result_id, session_id, task_instance_id, activity_definition_id, " +
                    "profile_id, source, result_json, active_duration_ms, completed_at, created_at) " +
                    "VALUES ('r-plan', NULL, NULL, 'ad1', 'p1', 'PLAN', '{}', 1000, $now, $now)"
            )
            fail("PLAN 结果缺已完成会话，应被触发器拒绝")
        } catch (expected: android.database.SQLException) {
            assertTrue(expected.message?.contains("must be completed") == true)
        }
        db.close()
    }

    @Test
    fun insertFamilyChain() = runBlocking {
        val db = openDb()
        val now = System.currentTimeMillis()
        db.householdDao().insertHousehold(Household("h1", "测试家庭", createdAt = now, updatedAt = now))
        db.householdDao().insertChild(Child("c1", "h1", "小宝", null, null, createdAt = now, updatedAt = now))
        db.householdDao().insertProfile(LearningProfile("p1", "c1", createdAt = now, updatedAt = now))
        assertEquals("小宝", db.householdDao().getChild("c1")?.displayName)
        assertEquals("p1", db.householdDao().getActiveProfile("c1")?.profileId)
        db.close()
    }

    /**
     * 配额口径：默认把自由练习算进当日时长；`onlyPlan = true` 时自由练习不占额度。
     */
    @Test
    fun quotaCountsFreePlayButCanExcludeIt() = runBlocking {
        val db = openDb()
        val now = System.currentTimeMillis()
        val sdb = db.openHelper.writableDatabase
        listOf("r-f1" to 600_000L, "r-f2" to 300_000L).forEach { (id, ms) ->
            sdb.execSQL(
                "INSERT INTO activity_results (result_id, session_id, task_instance_id, activity_definition_id, " +
                    "profile_id, source, result_json, active_duration_ms, completed_at, created_at) " +
                    "VALUES ('$id', NULL, NULL, 'ad1', 'p1', 'FREEPLAY', '{}', $ms, $now, $now)"
            )
        }
        assertEquals(900_000L, db.learningDao().activeMsBetween("p1", now - 3_600_000L, now + 3_600_000L))
        assertEquals(
            0L,
            db.learningDao().activeMsBetween("p1", now - 3_600_000L, now + 3_600_000L, onlyPlan = true),
        )
        db.close()
    }

    @Test
    fun learningEventsAreImmutable() = runBlocking {
        val db = openDb()
        val now = System.currentTimeMillis()
        db.householdDao().insertHousehold(Household("h1", "家", createdAt = now, updatedAt = now))
        db.householdDao().insertChild(Child("c1", "h1", "娃", null, null, createdAt = now, updatedAt = now))
        db.householdDao().insertProfile(LearningProfile("p1", "c1", createdAt = now, updatedAt = now))
        db.eventDao().insert(LearningEvent("e1", "p1", "FREE_PLAY", "MEDIA", "m1", null, null, now, now))
        try {
            db.openHelper.writableDatabase.execSQL("UPDATE learning_events SET event_type = 'X' WHERE event_id = 'e1'")
            fail("UPDATE should be rejected by immutable trigger")
        } catch (expected: android.database.SQLException) {
            assertTrue(expected.message?.contains("immutable") == true)
        }
        db.close()
    }
}