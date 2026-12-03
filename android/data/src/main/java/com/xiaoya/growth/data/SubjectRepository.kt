package com.xiaoya.growth.data

import android.content.Context
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.engine.schedule.ScheduleConfig
import java.io.File
import java.time.LocalDate

/** 家长端「学科管理」一行。 */
data class SubjectState(
    val productId: String,
    val name: String,
    val version: String?,
    /** 是否正在排课：product 未被卸载且孩子对该科目报名为 ACTIVE。 */
    val enabled: Boolean,
    /** 资源是否在本机（卸载后为 false，需要重新导入或恢复内置课程）。 */
    val installed: Boolean,
)

/**
 * 学科（product）生命周期管理：启用 / 停用 / 卸载。
 *
 * 约定：**停用不影响任何历史数据**——只归档该科目的 ACTIVE 计划、作废今起未完成任务，
 * 并把孩子的报名置 PAUSED，于是 Today 不再排这门课；孩子已完成的记录、事件流全部保留。
 * 重新启用时从今天起按最新课程版本重建计划，历史进度仍在「学习记录」里可查。
 */
class SubjectRepository(
    private val db: XiaoyaDatabase,
    private val context: Context,
    private val plans: PlanRepository = PlanRepository(db),
) {
    private val events = EventRecorder(db)

    suspend fun list(profileId: String): List<SubjectState> =
        db.packageDao().listSubjects(profileId).map { row ->
            SubjectState(
                productId = row.productId,
                name = row.productName,
                version = row.installedVersion,
                enabled = row.productStatus == "ACTIVE" &&
                    (row.enrollmentStatus == null || row.enrollmentStatus == "ACTIVE"),
                installed = row.installedVersion != null,
            )
        }

    /** 启用：恢复报名并从今天起重建计划（已有 ACTIVE 计划则只恢复状态，不重复排课）。 */
    suspend fun enable(
        profileId: String,
        productId: String,
        today: LocalDate = LocalDate.now(),
        now: Long = System.currentTimeMillis(),
    ): Boolean {
        db.packageDao().setProductStatus(productId, "ACTIVE", now)
        val existing = db.packageDao().getEnrollment(profileId, productId)
        if (existing != null) db.packageDao().setEnrollmentStatus(existing.enrollmentId, "ACTIVE", now)

        if (db.learningDao().countActivePlans(profileId, productId) == 0) {
            val release = db.curriculumDao().latestReleaseForProduct(productId) ?: return false
            val name = db.packageDao().getProduct(productId)?.productName ?: "课程"
            plans.createPlan(
                profileId, productId, release.curriculumReleaseId, name,
                ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), today, now,
            )
        }
        events.record(
            profileId = profileId,
            eventType = EventRecorder.SUBJECT_ENABLED,
            aggregateType = "product",
            aggregateId = productId,
            payloadJson = "{\"product_id\":\"$productId\"}",
            now = now,
        )
        return true
    }

    /** 停用：归档该科目计划 + 报名置 PAUSED；历史记录不动。 */
    suspend fun disable(
        profileId: String,
        productId: String,
        today: LocalDate = LocalDate.now(),
        now: Long = System.currentTimeMillis(),
    ) {
        plans.archiveActivePlans(profileId, today, now, productId = productId)
        db.packageDao().getEnrollment(profileId, productId)?.let {
            db.packageDao().setEnrollmentStatus(it.enrollmentId, "PAUSED", now)
        }
        events.record(
            profileId = profileId,
            eventType = EventRecorder.SUBJECT_DISABLED,
            aggregateType = "product",
            aggregateId = productId,
            payloadJson = "{\"product_id\":\"$productId\"}",
            now = now,
        )
    }

    /**
     * 卸载：先停用，再作废安装记录并删除本机资源目录。
     * 内置包会清掉 `builtin_version_*` 记账，下次启动重新落资源（但保持停用，不自动排课）。
     */
    suspend fun uninstall(
        profileId: String,
        productId: String,
        today: LocalDate = LocalDate.now(),
        now: Long = System.currentTimeMillis(),
    ) {
        disable(profileId, productId, today, now)
        val packageIds = db.packageDao().listPackageIds(productId)
        packageIds.forEach { db.packageDao().deactivateInstallations(it) }
        db.packageDao().setProductStatus(productId, "DISABLED", now)

        val installPaths = db.packageDao().listSubjects(profileId)
            .filter { it.productId == productId }
            .mapNotNull { it.installPath }
        installPaths.forEach { path -> runCatching { File(path).deleteRecursively() } }
        val packageCode = db.packageDao().listSubjects(profileId)
            .firstOrNull { it.productId == productId }?.packageCode
        if (packageCode != null) {
            db.householdDao().deleteSetting(DemoSeeder.KEY_VERSION_PREFIX + packageCode)
        }
        events.record(
            profileId = profileId,
            eventType = EventRecorder.PACKAGE_UNINSTALLED,
            aggregateType = "product",
            aggregateId = productId,
            payloadJson = "{\"product_id\":\"$productId\"}",
            now = now,
        )
    }
}
