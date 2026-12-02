package com.xiaoya.growth.data

import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.LearningPlan
import com.xiaoya.growth.core.database.entity.ProductEnrollment
import com.xiaoya.growth.core.database.entity.Schedule
import com.xiaoya.growth.core.database.entity.TaskInstance
import com.xiaoya.growth.engine.schedule.SchedulableTask
import com.xiaoya.growth.engine.schedule.ScheduleConfig
import com.xiaoya.growth.engine.schedule.ScheduleGenerator
import java.time.LocalDate
import java.util.UUID

/** 学习计划：报名 → 建计划 → 排课 → 生成任务实例。 */
class PlanRepository(
    private val db: XiaoyaDatabase,
    private val generator: ScheduleGenerator = ScheduleGenerator(),
) {
    suspend fun createPlan(
        profileId: String,
        productId: String,
        curriculumReleaseId: String,
        planName: String,
        config: ScheduleConfig,
        startDate: LocalDate,
        now: Long = System.currentTimeMillis(),
    ): String {
        val enrollmentId = db.packageDao().listActiveEnrollments(profileId)
            .firstOrNull { it.productId == productId }?.enrollmentId
            ?: UUID.randomUUID().toString().also {
                db.packageDao().insertEnrollment(ProductEnrollment(it, profileId, productId, enrolledAt = now, updatedAt = now))
            }
        val planId = UUID.randomUUID().toString()
        db.learningDao().insertPlan(
            LearningPlan(planId, profileId, enrollmentId, productId, curriculumReleaseId, planName, startDate.toString(), null, "ACTIVE", "{}", now, now)
        )
        val taskDefs = db.curriculumDao().listTaskDefinitions(curriculumReleaseId)
        val schedulable = taskDefs.map { SchedulableTask(it.taskCode, it.sortOrder, it.required, it.estimatedDurationSeconds) }
        val dayPlans = generator.generate(schedulable, config, startDate)
        val taskDefByCode = taskDefs.associateBy { it.taskCode }
        dayPlans.forEachIndexed { index, day ->
            val scheduleId = UUID.randomUUID().toString()
            db.learningDao().insertSchedules(listOf(Schedule(scheduleId, planId, day.date.toString(), null, "ACTIVE", index, now)))
            db.learningDao().insertTaskInstances(
                day.taskCodes.map { code ->
                    val td = taskDefByCode.getValue(code)
                    TaskInstance(
                        UUID.randomUUID().toString(), profileId, planId, curriculumReleaseId,
                        td.taskDefinitionId, scheduleId, null, day.date.toString(), "AVAILABLE", null, null, now, now,
                    )
                }
            )
        }
        return planId
    }

    suspend fun instancesForDate(profileId: String, date: LocalDate): List<TaskInstance> =
        db.learningDao().listInstancesForDate(profileId, date.toString())
}