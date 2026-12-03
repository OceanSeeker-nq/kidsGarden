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

/** 学习计划：报名 → 建计划 → 排课 → 生成任务实例。任务按学习日顺序解锁（首日 AVAILABLE，其余 LOCKED）。 */
class PlanRepository(
    private val db: XiaoyaDatabase,
    private val generator: ScheduleGenerator = ScheduleGenerator(),
) {
    private val events = EventRecorder(db)

    suspend fun createPlan(
        profileId: String,
        productId: String,
        curriculumReleaseId: String,
        planName: String,
        config: ScheduleConfig,
        startDate: LocalDate,
        now: Long = System.currentTimeMillis(),
    ): String {
        val existingEnrollment = db.packageDao().listActiveEnrollments(profileId).firstOrNull { it.productId == productId }
        val enrollmentId = existingEnrollment?.enrollmentId
            ?: UUID.randomUUID().toString().also {
                db.packageDao().insertEnrollment(ProductEnrollment(it, profileId, productId, enrolledAt = now, updatedAt = now))
                events.record(
                    profileId = profileId,
                    eventType = EventRecorder.PRODUCT_ENROLLED,
                    aggregateType = "enrollment",
                    aggregateId = it,
                    payloadJson = "{\"product_id\":\"$productId\"}",
                    now = now,
                )
            }
        val planId = UUID.randomUUID().toString()
        db.learningDao().insertPlan(
            LearningPlan(planId, profileId, enrollmentId, productId, curriculumReleaseId, planName, startDate.toString(), null, "ACTIVE", "{}", now, now)
        )
        events.record(
            profileId = profileId,
            eventType = EventRecorder.PLAN_CREATED,
            aggregateType = "plan",
            aggregateId = planId,
            payloadJson = "{\"curriculum_release_id\":\"$curriculumReleaseId\",\"plan_config\":{\"config_version\":1," +
                "\"study_days_per_week\":${config.daysPerWeek},\"tasks_per_study_day\":${config.tasksPerDay}," +
                "\"order\":\"SEQUENTIAL\",\"carry_over\":true}}",
            now = now,
        )
        val taskDefs = db.curriculumDao().listTaskDefinitions(curriculumReleaseId)
        val schedulable = taskDefs.map { SchedulableTask(it.taskCode, it.sortOrder, it.required, it.estimatedDurationSeconds) }
        val dayPlans = generator.generate(schedulable, config, startDate)
        val taskDefByCode = taskDefs.associateBy { it.taskCode }
        // 顺序推进：第一学习日 AVAILABLE，其余 LOCKED，前一学习日完成后再解锁。
        dayPlans.forEachIndexed { index, day ->
            val scheduleId = UUID.randomUUID().toString()
            val status = if (index == 0) "AVAILABLE" else "LOCKED"
            db.learningDao().insertSchedules(listOf(Schedule(scheduleId, planId, day.date.toString(), null, "ACTIVE", index, now)))
            val instances = day.taskCodes.map { code ->
                val td = taskDefByCode.getValue(code)
                TaskInstance(
                    UUID.randomUUID().toString(), profileId, planId, curriculumReleaseId,
                    td.taskDefinitionId, scheduleId, null, day.date.toString(), status, null, null, now, now,
                )
            }
            db.learningDao().insertTaskInstances(instances)
            instances.forEach { inst ->
                events.record(
                    profileId = profileId,
                    eventType = EventRecorder.TASK_CREATED,
                    aggregateType = "task_instance",
                    aggregateId = inst.taskInstanceId,
                    taskInstanceId = inst.taskInstanceId,
                    payloadJson = "{\"task_definition_id\":\"${inst.taskDefinitionId}\",\"scheduled_date\":\"${inst.scheduledDate}\",\"retry_of\":null}",
                    now = now,
                )
            }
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
            // 已作废（CANCELLED）的实例不算数：计划暂停后恢复时要能重新排。
            if (todayInstances.any { it.learningPlanId == plan.learningPlanId && it.status != "CANCELLED" }) return@forEach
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
                if (dayInstances.any { it.learningPlanId == plan.learningPlanId && it.status != "CANCELLED" }) {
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
                        td.taskDefinitionId, scheduleId, null, day.date.toString(), "LOCKED", null, null, now, now,
                    )
                }
                db.learningDao().insertTaskInstances(instances)
                created += instances.size
            }
        }
        if (created > 0) syncLockStates(profileId, now)
        return created
    }

    /**
     * 顺序解锁：每个 ACTIVE 计划按日期从早到晚找第一个未全部完成的学习日作为「前沿」，
     * 该日未完成任务置 AVAILABLE，之后所有 LOCKED；已完成的日期不动。
     * 幂等、可反复调用（每次刷新 Today 与任务完成时调用）。
     */
    suspend fun syncLockStates(profileId: String, now: Long = System.currentTimeMillis()): Int {
        val doneStatuses = setOf("COMPLETED", "SKIPPED")
        var changed = 0
        db.learningDao().listActivePlans(profileId).forEach { plan ->
            val byDate = db.learningDao().listInstancesForPlan(plan.learningPlanId)
                .filter { it.status != "CANCELLED" }
                .groupBy { it.scheduledDate }
                .toSortedMap()
            var frontierReached = false
            byDate.forEach { (_, instances) ->
                val incomplete = instances.filter { it.status !in doneStatuses }
                val isFrontier = !frontierReached && incomplete.isNotEmpty()
                if (isFrontier) frontierReached = true
                val target = if (isFrontier) "AVAILABLE" else "LOCKED"
                incomplete.forEach { inst ->
                    if (inst.status != target && (inst.status == "AVAILABLE" || inst.status == "LOCKED")) {
                        db.learningDao().updateTaskInstance(inst.copy(status = target, updatedAt = now))
                        changed++
                    }
                }
            }
        }
        return changed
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
        // 已暂停（PAUSED）计划的欠账不再结转，否则暂停后 Today 又会冒出任务。
        val activePlanIds = db.learningDao().listActivePlans(profileId).map { it.learningPlanId }.toSet()
        db.learningDao().listUnfinishedBefore(profileId, today).forEach { inst ->
            if (inst.learningPlanId !in activePlanIds) return@forEach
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
     * 暂停计划（出门/生病）：状态置 PAUSED，并作废今天及以后未完成的实例（含锁着的），
     * 于是 Today 清空、不再续排；恢复时从今天重新排，历史记录全部保留。
     */
    suspend fun pausePlan(
        planId: String,
        fromDate: LocalDate = LocalDate.now(),
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        val plan = db.learningDao().getPlan(planId) ?: return false
        if (plan.status != "ACTIVE") return false
        db.learningDao().cancelUpcomingInstances(planId, fromDate.toString(), now)
        db.learningDao().updatePlan(plan.copy(status = "PAUSED", updatedAt = now))
        events.record(
            profileId = plan.profileId,
            eventType = EventRecorder.PLAN_PAUSED,
            aggregateType = "plan",
            aggregateId = planId,
            payloadJson = "{\"from_date\":\"$fromDate\"}",
            now = now,
        )
        return true
    }

    /** 恢复计划：状态置回 ACTIVE，下次刷新 Today 时 `ensureInstancesForDate` 会从今天重新排。 */
    suspend fun resumePlan(planId: String, now: Long = System.currentTimeMillis()): Boolean {
        val plan = db.learningDao().getPlan(planId) ?: return false
        if (plan.status != "PAUSED") return false
        db.learningDao().updatePlan(plan.copy(status = "ACTIVE", updatedAt = now))
        events.record(
            profileId = plan.profileId,
            eventType = EventRecorder.PLAN_RESUMED,
            aggregateType = "plan",
            aggregateId = planId,
            payloadJson = "{\"resumed_at\":$now}",
            now = now,
        )
        return true
    }

    /**
     * 跳过任务（家长发起）：状态置 SKIPPED 并记事件。
     * SKIPPED 与 COMPLETED 一样算「已处理」，因此不会堵住后面的顺序解锁，也不影响已产生的学习结果。
     */
    suspend fun skipTask(taskInstanceId: String, now: Long = System.currentTimeMillis()): Boolean {
        val inst = db.learningDao().getTaskInstance(taskInstanceId) ?: return false
        if (inst.status == "SKIPPED" || inst.status == "COMPLETED") return false
        db.learningDao().updateTaskInstance(inst.copy(status = "SKIPPED", updatedAt = now))
        events.record(
            profileId = inst.profileId,
            eventType = EventRecorder.TASK_SKIPPED,
            aggregateType = "task_instance",
            aggregateId = taskInstanceId,
            taskInstanceId = taskInstanceId,
            payloadJson = "{\"initiated_by\":\"parent\"}",
            now = now,
        )
        syncLockStates(inst.profileId, now)
        return true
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
        events.record(
            profileId = origin.profileId,
            eventType = EventRecorder.TASK_RELEARN_CREATED,
            aggregateType = "task_instance",
            aggregateId = newId,
            taskInstanceId = newId,
            payloadJson = "{\"retry_of_task_instance_id\":\"${origin.taskInstanceId}\",\"initiated_by\":\"parent\"}",
            now = now,
        )
        return newId
    }
}
