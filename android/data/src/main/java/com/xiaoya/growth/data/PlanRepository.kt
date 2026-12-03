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

    /**
     * 跨天续排：若某天没有任务实例，就按计划从该天起继续排 [horizonDays] 天，
     * 课程任务全部一轮后从头循环复习，保证每天都有事可做。幂等：当天已有实例直接返回 0。
     */
    suspend fun ensureInstancesForDate(
        profileId: String,
        date: LocalDate,
        config: ScheduleConfig = ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7),
        horizonDays: Int = 7,
        now: Long = System.currentTimeMillis(),
    ): Int {
        val plans = db.learningDao().listActivePlans(profileId)
        if (plans.isEmpty()) return 0
        val todayInstances = db.learningDao().listInstancesForDate(profileId, date.toString())
        var created = 0
        // 平台化：一个孩子可同时持有多门课程（多个 ACTIVE 计划），逐个计划续排，互不干扰。
        plans.forEach { plan ->
            if (todayInstances.any { it.learningPlanId == plan.learningPlanId }) return@forEach
            val taskDefs = db.curriculumDao().listTaskDefinitions(plan.curriculumReleaseId)
            if (taskDefs.isEmpty()) return@forEach
            val schedulable = taskDefs.map {
                SchedulableTask(it.taskCode, it.sortOrder, it.required, it.estimatedDurationSeconds)
            }
            val dayPlans = generator.generate(schedulable, config, date).take(horizonDays)
            val taskDefByCode = taskDefs.associateBy { it.taskCode }
            dayPlans.forEachIndexed { index, day ->
                val dayInstances = if (day.date == date) {
                    todayInstances
                } else {
                    db.learningDao().listInstancesForDate(profileId, day.date.toString())
                }
                if (dayInstances.any { it.learningPlanId == plan.learningPlanId }) {
                    return@forEachIndexed
                }
                val scheduleId = UUID.randomUUID().toString()
                db.learningDao().insertSchedules(
                    listOf(Schedule(scheduleId, plan.learningPlanId, day.date.toString(), null, "ACTIVE", index, now))
                )
                val instances = day.taskCodes.mapNotNull { code ->
                    val td = taskDefByCode[code] ?: return@mapNotNull null
                    TaskInstance(
                        UUID.randomUUID().toString(), profileId, plan.learningPlanId, plan.curriculumReleaseId,
                        td.taskDefinitionId, scheduleId, null, day.date.toString(), "AVAILABLE", null, null, now, now,
                    )
                }
                db.learningDao().insertTaskInstances(instances)
                created += instances.size
            }
        }
        return created
    }

    /**
     * carry_over：把过去未完成的任务顺延到今天。
     * 正常每天 2 条新任务，[maxTasksPerDay] 取 3 意味着最多再顺延 1 条欠账，避免负担过重；
     * 同一 task_definition 当天已在列的不重复带，避免同一天出现两条相同任务。
     */
    suspend fun carryOverUnfinished(
        profileId: String,
        date: LocalDate,
        maxTasksPerDay: Int = 3,
        now: Long = System.currentTimeMillis(),
    ): Int {
        val today = date.toString()
        val todays = db.learningDao().listInstancesForDate(profileId, today)
        var room = maxTasksPerDay - todays.size
        if (room <= 0) return 0
        val todayDefs = todays.map { it.taskDefinitionId }.toMutableSet()
        var carried = 0
        db.learningDao().listUnfinishedBefore(profileId, today).forEach { inst ->
            if (room <= 0) return@forEach
            if (!todayDefs.add(inst.taskDefinitionId)) return@forEach
            db.learningDao().updateTaskInstance(inst.copy(scheduledDate = today, updatedAt = now))
            carried += 1
            room -= 1
        }
        return carried
    }

    /**
     * 内置示例包升级时使用：把当前所有 ACTIVE 计划归档，并作废它们今天及以后未完成的实例，
     * 让随后创建的新计划独占 Today，不会出现两套并行任务。
     */
    suspend fun archiveActivePlans(
        profileId: String,
        fromDate: LocalDate,
        now: Long = System.currentTimeMillis(),
        productId: String? = null,
    ): Int {
        var archived = 0
        db.learningDao().listActivePlans(profileId)
            .filter { productId == null || it.productId == productId }
            .forEach { plan ->
                db.learningDao().cancelUpcomingInstances(plan.learningPlanId, fromDate.toString(), now)
                db.learningDao().updatePlan(plan.copy(status = "CANCELLED", updatedAt = now))
                archived += 1
            }
        return archived
    }

    /**
     * retry_of：为一次已完成的实例生成「重学」实例，新实例通过 retry_of_task_instance_id 指回原实例，
     * 便于家谱式追溯；原实例与历史结果均不改动（学习事实不可变）。
     */
    suspend fun createRetryInstance(
        originalTaskInstanceId: String,
        date: LocalDate,
        now: Long = System.currentTimeMillis(),
    ): String? {
        val origin = db.learningDao().getTaskInstance(originalTaskInstanceId) ?: return null
        val newId = UUID.randomUUID().toString()
        db.learningDao().insertTaskInstances(
            listOf(
                origin.copy(
                    taskInstanceId = newId,
                    scheduleId = null,
                    retryOfTaskInstanceId = origin.taskInstanceId,
                    scheduledDate = date.toString(),
                    status = "AVAILABLE",
                    startedAt = null,
                    completedAt = null,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        )
        return newId
    }
}
