package com.xiaoya.growth.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.xiaoya.growth.core.database.DdlCallback
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.engine.packaging.ActivityBindingDto
import com.xiaoya.growth.engine.packaging.ActivityDto
import com.xiaoya.growth.engine.packaging.CapabilitiesDto
import com.xiaoya.growth.engine.packaging.CompletionRuleDto
import com.xiaoya.growth.engine.packaging.CurriculumDto
import com.xiaoya.growth.engine.packaging.CurriculumNodeDto
import com.xiaoya.growth.engine.packaging.ManifestDto
import com.xiaoya.growth.engine.packaging.ManifestFileDto
import com.xiaoya.growth.engine.packaging.TaskDto
import com.xiaoya.growth.engine.schedule.ScheduleConfig
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** 端到端：建孩子 → 导入资源包 → 建计划排课 → 生成今日任务实例（Robolectric 真实 SQLite）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LearningFlowTest {

    private val sha = "a".repeat(64)

    private fun openDb(): XiaoyaDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, XiaoyaDatabase::class.java)
            .addCallback(DdlCallback(context))
            .build()
    }

    @Test
    fun importPlanAndToday() = runBlocking {
        val db = openDb()
        val child = ChildRepository(db).createChild("家", "小宝")

        val files = listOf(
            ManifestFileDto("curriculum/curriculum.json", sha, 10),
            ManifestFileDto("activities/fruit-cards.json", sha, 10),
            ManifestFileDto("resources/images/apple.jpg", sha, 10),
            ManifestFileDto("resources/audio/apple.mp3", sha, 10),
        )
        val manifest = ManifestDto(
            "1.0", 1, "english-basic", "english", "英语启蒙基础包", "英语启蒙", "1.0.0",
            icon = "resources/images/apple.jpg",
            curricula = listOf("curriculum/curriculum.json"),
            activities = listOf("activities/fruit-cards.json"),
            files = files,
        )
        val activity = ActivityDto(
            1, "fruit-cards", "vocabulary_card", "1.0.0",
            capabilities = CapabilitiesDto(listOf("touch", "dpad"), pause = true, resume = true, checkpoint = true),
            completionRule = CompletionRuleDto("CARDS_ALL_SEEN", 1),
            config = buildJsonObject {
                put("items", buildJsonArray {
                    add(buildJsonObject {
                        put("item_id", "apple"); put("word", "Apple")
                        put("image", "resources/images/apple.jpg"); put("audio", "resources/audio/apple.mp3")
                    })
                })
            },
        )
        val curriculum = CurriculumDto(
            1, "english-basic", "水果单元", "1.0.0",
            nodes = listOf(CurriculumNodeDto("l1", "LESSON", null, "认单词", sortOrder = 1, cover = "resources/images/apple.jpg")),
            tasks = (1..3).map { i ->
                TaskDto(
                    "t$i", "l1", "任务$i", required = true, sortOrder = i,
                    completionRule = CompletionRuleDto("ALL_REQUIRED", 1),
                    activities = listOf(ActivityBindingDto("fruit-cards", true, 1)),
                )
            },
        )
        val paths = files.map { it.path }.toSet()
        val result = PackageImporter(db).import(
            manifest,
            mapOf("curriculum/curriculum.json" to curriculum),
            mapOf("activities/fruit-cards.json" to activity),
            paths, "b".repeat(64),
        )

        val planRepo = PlanRepository(db)
        planRepo.createPlan(
            child.profileId, result.productId, result.curriculumReleaseIds[0],
            "水果计划", ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), LocalDate.of(2026, 12, 2),
        )
        val today = planRepo.instancesForDate(child.profileId, LocalDate.of(2026, 12, 2))
        assertEquals(2, today.size)
        assertTrue(today.all { it.status == "AVAILABLE" })
        val tomorrow = planRepo.instancesForDate(child.profileId, LocalDate.of(2026, 12, 3))
        assertEquals(1, tomorrow.size)
        db.close()
    }
}