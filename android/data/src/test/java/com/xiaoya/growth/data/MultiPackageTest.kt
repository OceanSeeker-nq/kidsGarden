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

/**
 * 平台化：一个孩子同时装两门学科（英语 + 数学），各自一份计划，今日任务混合出现；
 * 续排按计划逐个进行，不会因为其中一门已有任务就跳过另一门。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiPackageTest {

    private val sha = "a".repeat(64)

    private fun openDb(): XiaoyaDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Room.inMemoryDatabaseBuilder(context, XiaoyaDatabase::class.java)
            .addCallback(DdlCallback(context))
            .build()
    }

    private class Fixture(val manifest: ManifestDto, val curriculum: CurriculumDto, val activity: ActivityDto, val files: List<ManifestFileDto>)

    private fun fixture(code: String, product: String, taskCount: Int): Fixture {
        val files = listOf(ManifestFileDto("curriculum/c.json", sha, 10), ManifestFileDto("activities/a.json", sha, 10))
        val manifest = ManifestDto(
            "1.0", 1, code, product, "$code 包", "$product 学科", "1.0.0",
            curricula = listOf("curriculum/c.json"),
            activities = listOf("activities/a.json"),
            files = files,
        )
        val activity = ActivityDto(
            1, "a", "vocabulary_card", "1.0.0",
            capabilities = CapabilitiesDto(listOf("touch"), pause = true, resume = true, checkpoint = true),
            completionRule = CompletionRuleDto("CARDS_ALL_SEEN", 1),
            config = buildJsonObject {
                put("items", buildJsonArray {
                    add(buildJsonObject { put("item_id", "x"); put("word", "X") })
                })
            },
        )
        val curriculum = CurriculumDto(
            1, code, "$code 课程", "1.0.0",
            nodes = listOf(CurriculumNodeDto("n1", "LESSON", null, "单元", sortOrder = 1)),
            tasks = (1..taskCount).map { i ->
                TaskDto("t$i", "n1", "任务$i", required = true, sortOrder = i,
                    completionRule = CompletionRuleDto("ALL_REQUIRED", 1),
                    activities = listOf(ActivityBindingDto("a", true, 1)))
            },
        )
        return Fixture(manifest, curriculum, activity, files)
    }

    private suspend fun install(db: XiaoyaDatabase, f: Fixture): ImportResult =
        PackageImporter(db).import(
            f.manifest,
            mapOf("curriculum/c.json" to f.curriculum),
            mapOf("activities/a.json" to f.activity),
            f.files.map { it.path }.toSet(),
            "b".repeat(64),
        )

    @Test
    fun sequentialUnlockAndEvents() = runBlocking {
        val db = openDb()
        val child = ChildRepository(db).createChild("家", "小宝")
        val english = install(db, fixture("english-basic", "english", 4))
        val repo = PlanRepository(db)
        val start = LocalDate.of(2026, 12, 3)
        repo.createPlan(child.profileId, english.productId, english.curriculumReleaseIds[0], "英语",
            ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), start)

        val day0 = repo.instancesForDate(child.profileId, start)
        val day1 = repo.instancesForDate(child.profileId, start.plusDays(1))
        assertTrue(day0.isNotEmpty() && day0.all { it.status == "AVAILABLE" })
        assertTrue(day1.isNotEmpty() && day1.all { it.status == "LOCKED" })

        // 第二天没完成前，第三天的也必须是锁着的
        assertEquals(0, repo.syncLockStates(child.profileId))

        // 完成第一天的全部任务后解锁第二天
        day0.forEach { db.learningDao().updateTaskInstance(it.copy(status = "COMPLETED")) }
        assertTrue(repo.syncLockStates(child.profileId) > 0)
        assertTrue(repo.instancesForDate(child.profileId, start.plusDays(1)).all { it.status == "AVAILABLE" })
        assertEquals(0, repo.instancesForDate(child.profileId, start.plusDays(2)).count { it.status == "AVAILABLE" })

        // 事件流：建孩子、报名、建计划、建任务都要有记录
        val types = db.eventDao().listForProfile(child.profileId).map { it.eventType }.toSet()
        assertTrue(types.containsAll(listOf("CHILD_CREATED", "PRODUCT_ENROLLED", "PLAN_CREATED", "TASK_CREATED")))
        db.close()
    }

    @Test
    fun twoSubjectsCoexist() = runBlocking {
        val db = openDb()
        val child = ChildRepository(db).createChild("家", "小宝")
        val english = install(db, fixture("english-basic", "english", 4))
        val math = install(db, fixture("math-counting", "math", 4))

        val repo = PlanRepository(db)
        val start = LocalDate.of(2026, 12, 3)
        val cfg = ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7)
        repo.createPlan(child.profileId, english.productId, english.curriculumReleaseIds[0], "英语", cfg, start)
        repo.createPlan(child.profileId, math.productId, math.curriculumReleaseIds[0], "数学", cfg, start)

        val today = repo.instancesForDate(child.profileId, start)
        assertEquals(4, today.size)
        assertEquals(2, today.map { it.learningPlanId }.distinct().size)

        // 已排过的日期，续排不应重复插入
        assertEquals(0, repo.ensureInstancesForDate(child.profileId, start))

        // 更远的日期：两门课都要续排
        val later = start.plusDays(10)
        assertTrue(repo.ensureInstancesForDate(child.profileId, later) > 0)
        val laterRows = repo.instancesForDate(child.profileId, later)
        assertEquals(4, laterRows.size)
        assertEquals(2, laterRows.map { it.learningPlanId }.distinct().size)
        db.close()
    }

    @Test
    fun disableAndReEnableSubject() = runBlocking {
        val db = openDb()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val child = ChildRepository(db).createChild("家", "小宝")
        val english = install(db, fixture("english-basic", "english", 4))
        val math = install(db, fixture("math-counting", "math", 4))
        val repo = PlanRepository(db)
        val start = LocalDate.of(2026, 12, 3)
        val cfg = ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7)
        repo.createPlan(child.profileId, english.productId, english.curriculumReleaseIds[0], "英语", cfg, start)
        repo.createPlan(child.profileId, math.productId, math.curriculumReleaseIds[0], "数学", cfg, start)

        val subjects = SubjectRepository(db, context)
        val list = subjects.list(child.profileId)
        assertEquals(2, list.size)
        assertTrue(list.all { it.enabled && it.installed })

        // 停用英语：只归档英语计划，数学计划照常
        subjects.disable(child.profileId, english.productId, start)
        val active = db.learningDao().listActivePlans(child.profileId)
        assertEquals(1, active.size)
        assertEquals(math.productId, active.first().productId)
        assertEquals("PAUSED", db.packageDao().getEnrollment(child.profileId, english.productId)?.status)
        assertEquals(0, repo.instancesForDate(child.profileId, start).count { it.learningPlanId != active.first().learningPlanId && it.status == "AVAILABLE" })
        assertTrue(!subjects.list(child.profileId).first { it.productId == english.productId }.enabled)

        // 重新启用：报名复用（不重建 enrollment），并新建计划
        assertTrue(subjects.enable(child.profileId, english.productId, start))
        assertEquals(2, db.learningDao().listActivePlans(child.profileId).size)
        assertEquals("ACTIVE", db.packageDao().getEnrollment(child.profileId, english.productId)?.status)

        // 启用不重复排课：已有 ACTIVE 计划时再启用不应多出一份
        assertTrue(subjects.enable(child.profileId, english.productId, start))
        assertEquals(2, db.learningDao().listActivePlans(child.profileId).size)
        db.close()
    }

    @Test
    fun upgradeOnlyArchivesSameProduct() = runBlocking {
        val db = openDb()
        val child = ChildRepository(db).createChild("家", "小宝")
        val english = install(db, fixture("english-basic", "english", 4))
        val math = install(db, fixture("math-counting", "math", 4))
        val repo = PlanRepository(db)
        val start = LocalDate.of(2026, 12, 3)
        val cfg = ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7)
        repo.createPlan(child.profileId, english.productId, english.curriculumReleaseIds[0], "英语", cfg, start)
        repo.createPlan(child.profileId, math.productId, math.curriculumReleaseIds[0], "数学", cfg, start)

        // 只归档英语（模拟英语包升级），数学计划必须保持 ACTIVE
        assertEquals(1, repo.archiveActivePlans(child.profileId, start, productId = english.productId))
        val active = db.learningDao().listActivePlans(child.profileId)
        assertEquals(1, active.size)
        assertEquals(math.productId, active.first().productId)
        db.close()
    }
}
