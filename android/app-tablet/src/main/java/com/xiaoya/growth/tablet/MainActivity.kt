package com.xiaoya.growth.tablet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import com.xiaoya.growth.activitycomponents.AudioOption
import com.xiaoya.growth.activitycomponents.AudioRecognitionActivity
import com.xiaoya.growth.activitycomponents.AudioRound
import com.xiaoya.growth.activitycomponents.QuizActivity
import com.xiaoya.growth.activitycomponents.QuizOption
import com.xiaoya.growth.activitycomponents.QuizQuestion
import com.xiaoya.growth.activitycomponents.VocabItem
import com.xiaoya.growth.activitycomponents.VocabularyCardActivity
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.core.database.entity.AppSetting
import com.xiaoya.growth.data.DemoSeeder
import com.xiaoya.growth.data.PackageInstaller
import com.xiaoya.growth.engine.schedule.ScheduleConfig
import com.xiaoya.growth.feature.parent.ParentChildUi
import com.xiaoya.growth.feature.parent.ParentHome
import com.xiaoya.growth.feature.parent.ParentPackageUi
import com.xiaoya.growth.feature.parent.ParentRecordUi
import com.xiaoya.growth.feature.parent.ParentTaskUi
import com.xiaoya.growth.feature.parent.ParentPackUi
import com.xiaoya.growth.feature.parent.ParentGate
import com.xiaoya.growth.feature.tablet.ChildHome
import com.xiaoya.growth.feature.tablet.TodayTask
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var seeder: DemoSeeder
    @Inject lateinit var db: XiaoyaDatabase
    @Inject lateinit var installer: PackageInstaller
    @Inject lateinit var progressRecorder: com.xiaoya.growth.data.ProgressRecorder
    @Inject lateinit var childRepo: com.xiaoya.growth.data.ChildRepository
    @Inject lateinit var planRepo: com.xiaoya.growth.data.PlanRepository
    @Inject lateinit var backupManager: com.xiaoya.growth.backup.BackupManager
    @Inject lateinit var activityRecorder: com.xiaoya.growth.data.ActivityRecorder

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var profileId by mutableStateOf<String?>(null)
    private var tasks by mutableStateOf<List<TodayTask>>(emptyList())
    private var packages by mutableStateOf<List<ParentPackageUi>>(emptyList())
    private var children by mutableStateOf<List<ParentChildUi>>(emptyList())
    private var today by mutableStateOf<com.xiaoya.growth.feature.parent.ParentTodayUi?>(null)
    private var records by mutableStateOf<List<ParentRecordUi>>(emptyList())
    private var streakDays by mutableStateOf(0)
    private var studyMinutes by mutableStateOf(0)
    private var packageProgress by mutableStateOf<List<ParentPackUi>>(emptyList())
    private var tomorrowCount by mutableStateOf(0)
    private var childName by mutableStateOf("小朋友")
    private var avatarKey by mutableStateOf<String?>(null)
    private var stageLabel by mutableStateOf("")
    private var discoverPacks by mutableStateOf<List<com.xiaoya.growth.feature.tablet.DiscoverPack>>(emptyList())
    private var parentTasks by mutableStateOf<List<ParentTaskUi>>(emptyList())
    private var parentPlans by mutableStateOf<List<com.xiaoya.growth.feature.parent.ParentPlanUi>>(emptyList())
    private var showGate by mutableStateOf(false)
    private var parentMode by mutableStateOf(false)
    private var importing by mutableStateOf(false)
    /** 启动页是否已经退场（数据就绪 + 最短停留时间到） */
    private var booted by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)
    private var todayMinutes by mutableStateOf(0)
    private var dailyLimitMinutes by mutableStateOf(0)
    private var quotaGate by mutableStateOf(false)
    private var pendingTask by mutableStateOf<TodayTask?>(null)
    private var running by mutableStateOf<RunningActivity?>(null)
    /** 家长开关：自由练习是否也落库（默认开，关掉就回到纯试玩）。 */
    private var freePlayRecord by mutableStateOf(true)
    /** 家长开关：自由练习是否占用每日屏幕时间额度（默认占，关掉后屏幕时间只算计划任务）。 */
    private var quotaIncludeFreePlay by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importZip(uri)
        }

        val exportBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val size = kotlinx.coroutines.withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri)?.use { backupManager.exportTo(it) }
                                ?: throw IllegalStateException("无法写入所选位置")
                        }
                        message = "备份已导出（${size / 1024} KB）"
                    } catch (e: Exception) {
                        message = "导出失败：${e.message ?: "未知错误"}"
                    }
                }
            }
        }

        val restoreBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        kotlinx.coroutines.withContext(Dispatchers.IO) {
                            contentResolver.openInputStream(uri)?.use { backupManager.stageRestore(it) }
                                ?: throw IllegalStateException("无法读取所选文件")
                        }
                        message = "备份已就绪，请关闭并重新打开 App 完成还原"
                    } catch (e: Exception) {
                        message = "还原失败：${e.message ?: "未知错误"}"
                    }
                }
            }
        }

        // 学习报告：CSV + UTF-8 BOM（Excel/WPS 直接双击不乱码），走系统「另存为」不用任何权限
        val exportReport = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val rows = reportRows()
                        val csv = com.xiaoya.growth.engine.report.StudyReportCsv.render(rows)
                        kotlinx.coroutines.withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(csv.toByteArray(Charsets.UTF_8))
                            } ?: throw IllegalStateException("无法写入所选位置")
                        }
                        message = "学习报告已导出（${rows.size} 条）"
                    } catch (e: Exception) {
                        message = "导出失败：${e.message ?: "未知错误"}"
                    }
                }
            }
        }

        setContent {
            // 刘海/挖孔已经在外层 safeDrawingPadding 里避让过一次了。
            // 这里把这段宽度量出来交给儿童首页：首页那套设计留白要减掉它，
            // 否则「刘海 + 设计留白」会叠成两段间隙，左侧看着特别宽。
            val safeLeftDp = WindowInsets.safeDrawing
                .asPaddingValues()
                .calculateLeftPadding(LocalLayoutDirection.current)
                .value
            // 方向由 manifest 锁 sensorLandscape，运行期不改方向：
            // 改 requestedOrientation 会触发 Activity 重建，把 showGate/parentMode 这些界面状态
            // 全部清掉——表现就是「点了齿轮闪一下竖屏、验证弹窗也没了」。
            // 系统栏：儿童模式和家长模式统一沉浸（始终隐藏），不再随 parentMode 来回切换，
            // 家长模式从顶栏拿到的可视高度就是整屏，避免切线时整页重排。
            LaunchedEffect(Unit) {
                // 始终让窗口铺满（不 fitsSystemWindows），安全区统一由 Compose 的
                // safeDrawingPadding 处理，避免「系统栏又参一脚」造成双重留白。
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
                val controller = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
                controller.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }

            // 背景通铺到刘海/系统栏区域，只有内容避让安全区。
            Box(
                Modifier.fillMaxSize().background(
                    if (parentMode) androidx.compose.ui.graphics.Color(0xFFFAFAFA)
                    else androidx.compose.ui.graphics.Color(0xFFFFF9EC)
                )
            ) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            BackHandler(enabled = running != null || parentMode || showGate) {
                when {
                    running != null -> exitRunning()
                    showGate -> showGate = false
                    parentMode -> parentMode = false
                }
            }

            val r = running
            when {
                // 启动页优先：数据在后台就绪后自动切走（最短停留 0.9s，避免闪一下）
                !booted -> com.xiaoya.growth.brand.BrandSplash()
                r != null -> when (r.activityType) {
                    "audio_recognition" -> AudioRecognitionActivity(
                        rounds = r.rounds,
                        onPlayAudio = { play(it) },
                        onFinished = { correct, total, accuracy, _ -> finishRunning(accuracy, correct, total) },
                        onExit = { exitRunning() },
                    )
                    "image_choice" -> com.xiaoya.growth.activitycomponents.ImageChoiceActivity(
                        rounds = r.rounds,
                        onPlayAudio = { play(it) },
                        onFinished = { correct, total, accuracy, _ -> finishRunning(accuracy, correct, total) },
                        onExit = { exitRunning() },
                    )
                    "quiz" -> QuizActivity(
                        questions = r.questions,
                        onPlayAudio = { play(it) },
                        onFinished = { correct, total, accuracy -> finishRunning(accuracy, correct, total) },
                        onExit = { exitRunning() },
                    )
                    "video_lesson" -> com.xiaoya.growth.activitycomponents.VideoLessonActivity(
                        videoPath = r.video.orEmpty(),
                        subtitlePath = r.subtitle,
                        title = r.videoTitle,
                        subtitleOffsetMs = r.subtitleOffsetMs,
                        onFinished = { ratio -> finishRunning(ratio, 1, 1) },
                        onExit = { exitRunning() },
                    )
                    else -> VocabularyCardActivity(
                        items = r.items,
                        onPlayAudio = { play(it) },
                        onComplete = { finishRunning() },
                        onExit = { exitRunning() },
                    )
                }
                parentMode -> {
                    // 家长模式无操作 5 分钟自动返回儿童模式（规格 2.5 §4）
                    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(parentMode) {
                        while (parentMode) {
                            kotlinx.coroutines.delay(15_000)
                            if (System.currentTimeMillis() - lastTouch > 5 * 60 * 1000L) parentMode = false
                        }
                    }
                    Box(
                        Modifier.fillMaxSize().pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent()
                                    lastTouch = System.currentTimeMillis()
                                }
                            }
                        }
                    ) {
                        ParentHome(
                            packages = packages,
                            children = children,
                            activeProfileId = profileId,
                            importing = importing,
                            message = message,
                            today = today,
                            records = records,
                            streakDays = streakDays,
                            studyMinutes = studyMinutes,
                            packageProgress = packageProgress,
                            todayTasks = parentTasks,
                            onSkipTask = { id ->
                                scope.launch {
                                    planRepo.skipTask(id)
                                    message = "已跳过该任务"
                                    refreshToday()
                                }
                            },
                            plans = parentPlans,
                            onTogglePlan = { planId, pause ->
                                scope.launch {
                                    val ok = if (pause) planRepo.pausePlan(planId) else planRepo.resumePlan(planId)
                                    message = when {
                                        !ok -> "该计划状态已变化，请重试"
                                        pause -> "已暂停该学习计划，今日任务已清空"
                                        else -> "已恢复，将从今天重新安排"
                                    }
                                    refreshToday()
                                    refreshPackages()
                                }
                            },
                            onImportClick = { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            onCreateChild = { name, avatar -> createChild(name, avatar) },
                            onSelectChild = { pid -> scope.launch { selectProfile(pid) } },
                            onExportBackup = { exportBackup.launch("kidsgarden-backup-${LocalDate.now()}.db") },
                            onRestoreBackup = { restoreBackup.launch(arrayOf("application/octet-stream", "*/*")) },
                            onExportReport = { exportReport.launch("学习报告-${LocalDate.now()}.csv") },
                            todayMinutes = todayMinutes,
                            dailyLimitMinutes = dailyLimitMinutes,
                            onSetDailyLimit = { m ->
                                scope.launch {
                                    db.householdDao().upsertSetting(
                                        AppSetting(KEY_DAILY_LIMIT, m.toString(), updatedAt = System.currentTimeMillis())
                                    )
                                    dailyLimitMinutes = m
                                    message = if (m <= 0) "已取消每日时长上限" else "每日上限设为 $m 分钟"
                                }
                            },
                            freePlayRecord = freePlayRecord,
                            onSetFreePlayRecord = { on ->
                                scope.launch {
                                    db.householdDao().upsertSetting(
                                        AppSetting(KEY_FREEPLAY_RECORD, on.toString(), updatedAt = System.currentTimeMillis())
                                    )
                                    freePlayRecord = on
                                    message = if (on) "自由练习也会记入学习记录" else "自由练习不再记录"
                                    refreshRecords()
                                }
                            },
                            quotaIncludeFreePlay = quotaIncludeFreePlay,
                            onSetQuotaIncludeFreePlay = { on ->
                                scope.launch {
                                    db.householdDao().upsertSetting(
                                        AppSetting(KEY_QUOTA_FREE_PLAY, on.toString(), updatedAt = System.currentTimeMillis())
                                    )
                                    quotaIncludeFreePlay = on
                                    message = if (on) "自由练习占用屏幕时间额度" else "屏幕时间只算今日计划任务"
                                    refreshToday()
                                }
                            },
                            onExit = { parentMode = false },
                        )
                    }
                }
                else -> ChildHome(
                    tasks = tasks,
                    onTaskClick = { openTask(it) },
                    onParentEntry = { showGate = true },
                    onRetry = { t ->
                        scope.launch {
                            planRepo.createRetryInstance(t.id, LocalDate.now())
                            refreshToday()
                        }
                    },
                    allDone = tasks.isNotEmpty() && tasks.all { it.status == "COMPLETED" },
                    tomorrowCount = tomorrowCount,
                    childName = childName,
                    avatarKey = avatarKey,
                    stageLabel = stageLabel,
                    packs = discoverPacks,
                    onFreePlay = { openFreePlay(it) },
                    children = children.map { com.xiaoya.growth.feature.tablet.ChildOption(it.profileId, it.name) },
                    currentProfileId = profileId,
                    onSwitchChild = { pid -> scope.launch { selectProfile(pid) } },
                    screenMinutes = todayMinutes,
                    screenLimitMinutes = dailyLimitMinutes,
                    leftInsetDp = safeLeftDp,
                )
            }

            if (showGate) {
                ParentGate(onPass = { showGate = false; parentMode = true }, onCancel = { showGate = false })
            }
            if (quotaGate) {
                ParentGate(
                    onPass = {
                        quotaGate = false
                        pendingTask?.let { startTask(it) }
                        pendingTask = null
                    },
                    onCancel = { quotaGate = false; pendingTask = null },
                )
            }
            }
            }
        }

        scope.launch {
            val startedAt = System.currentTimeMillis()
            val saved = db.householdDao().getSetting(KEY_SELECTED_PROFILE)?.settingValue
            profileId = if (saved != null && db.householdDao().getProfile(saved) != null) saved else seeder.seedIfNeeded()
            refreshToday()
            refreshPackages()
            refreshChildren()
            // 启动页最短停留 1300ms：动画一圈 0.84s，留够一整圈再走，太快像闪屏
            val rest = 1300L - (System.currentTimeMillis() - startedAt)
            if (rest > 0) kotlinx.coroutines.delay(rest)
            booted = true
        }
    }

    private suspend fun refreshToday() {
        val pid = profileId ?: return
        planRepo.ensureInstancesForDate(pid, LocalDate.now())
        planRepo.carryOverUnfinished(pid, LocalDate.now())
        planRepo.syncLockStates(pid)
        val rows = db.learningDao().todayRows(pid, LocalDate.now().toString())
        val date = LocalDate.now().toString()
        val scores = db.learningDao().taskMinScores(pid, date).associate { it.taskInstanceId to it.minScore }
        tasks = rows.map {
            TodayTask(
                it.taskInstanceId, it.title, it.status, it.activityType, it.configJson,
                it.progressValue, it.completedRequiredCount, it.totalRequiredCount,
                retryable = it.status == "COMPLETED" && (scores[it.taskInstanceId] ?: 1.0) < 0.999,
                locked = it.status == "LOCKED",
                coverPath = coverOf(it.configJson),
                packageCode = it.packageCode,
                packageName = it.packageName,
            )
        }
        parentTasks = tasks.map {
            ParentTaskUi(
                id = it.id,
                title = it.title,
                typeLabel = com.xiaoya.growth.feature.tablet.ActivityStyles.labelOf(it.activityType),
                status = it.status,
                locked = it.locked,
            )
        }
        parentPlans = db.learningDao().listRunningPlans(pid).map {
            com.xiaoya.growth.feature.parent.ParentPlanUi(
                planId = it.learningPlanId,
                name = it.planName,
                paused = it.status == "PAUSED",
            )
        }
        childName = db.householdDao().getChildByProfile(pid)?.displayName ?: "小朋友"
        avatarKey = db.householdDao().getChildByProfile(pid)?.avatarPath
        stageLabel = buildString {
            val names = db.packageDao().listActiveInstallations().map { it.packageName }.distinct()
            if (names.isNotEmpty()) append(names.joinToString(" + "))
            if (rows.isNotEmpty()) append(" · 共 ${rows.size} 个任务")
        }.trim(' ', '·')
        today = com.xiaoya.growth.feature.parent.ParentTodayUi(
            total = rows.size,
            completed = rows.count { it.status == "COMPLETED" },
            rate = progressRecorder.todayCompletionRate(pid, date),
        )

        // 每日总配额：今天的活动有效时长（跨包合并）+ 家长设置的上限；口径按「自由练习是否占额度」可配
        val zone = java.time.ZoneId.systemDefault()
        val dayStart = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        quotaIncludeFreePlay = db.householdDao().getSetting(KEY_QUOTA_FREE_PLAY)?.settingValue?.toBooleanStrictOrNull() ?: true
        todayMinutes = (
            db.learningDao().activeMsBetween(pid, dayStart, dayEnd, onlyPlan = !quotaIncludeFreePlay) / 60_000L
        ).toInt()
        dailyLimitMinutes = db.householdDao().getSetting(KEY_DAILY_LIMIT)?.settingValue?.toIntOrNull() ?: 0
        freePlayRecord = db.householdDao().getSetting(KEY_FREEPLAY_RECORD)?.settingValue?.toBooleanStrictOrNull() ?: true
        refreshRecords()
        streakDays = progressRecorder.streakDays(pid, date)
        studyMinutes = (db.learningDao().totalActiveMs(pid) / 60_000L).toInt()
        packageProgress = db.learningDao().packageProgress(pid).map {
            ParentPackUi(it.name, it.total, it.completed)
        }
        tomorrowCount = db.learningDao()
            .listInstancesForDate(pid, LocalDate.now().plusDays(1).toString()).size
    }

    private suspend fun refreshRecords() {
        val pid = profileId ?: return
        val fmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        records = db.learningDao().recentResults(pid, 20).map { r ->
            val done = r.correctCount ?: 0
            val all = r.totalCount ?: 0
            ParentRecordUi(
                title = activityLabel(r.activityType) + (r.activityCode?.let { " · $it" } ?: ""),
                scoreLabel = if (all > 0) "$done/$all" else "已完成",
                timeLabel = fmt.format(Date(r.completedAt)),
                freePlay = r.source == "FREEPLAY",
            )
        }
    }

    /** 学习报告：取全部完成记录（最多 2000 条），格式与转义交给 engine:report。 */
    private suspend fun reportRows(): List<com.xiaoya.growth.engine.report.StudyReportRow> {
        val pid = profileId ?: return emptyList()
        val name = childName
        return db.learningDao().recentResults(pid, 2000).map { r ->
            com.xiaoya.growth.engine.report.StudyReportRow(
                child = name,
                completedAt = r.completedAt,
                task = activityLabel(r.activityType) + (r.activityCode?.let { " · $it" } ?: "") +
                    if (r.source == "FREEPLAY") "（自由练习）" else "",
                type = r.activityType ?: "",
                score = com.xiaoya.growth.engine.report.StudyReportCsv.score(r.correctCount, r.totalCount),
            )
        }
    }

    /** 活动类型中文名，口径统一在 engine:report（TV 端同一份）。 */
    private fun activityLabel(type: String?): String =
        com.xiaoya.growth.engine.report.ActivityTypeLabels.of(type)

    private suspend fun refreshPackages() {
        packages = db.packageDao().listActiveInstallations().map {
            ParentPackageUi(it.packageCode, it.packageName, it.version, it.installedAt)
        }
        discoverPacks = packages.map { p ->
            val acts = db.curriculumDao().listActivitiesForPackage(p.packageCode)
                .distinctBy { it.activityCode }
                .map {
                    com.xiaoya.growth.feature.tablet.DiscoverActivity(
                        code = it.activityCode,
                        activityType = it.activityType,
                        title = it.title,
                        configJson = it.configJson,
                        coverPath = coverOf(it.configJson),
                        activityDefinitionId = it.activityDefinitionId,
                    )
                }
            com.xiaoya.growth.feature.tablet.DiscoverPack(
                packageName = p.packageName,
                packageCode = p.packageCode,
                version = p.version,
                coverPath = runCatching { seeder.resolveResource("resources/images/cover.jpg") }.getOrNull(),
                taskCount = acts.size,
                activities = acts,
            )
        }
    }

    /** 卡位插画：从活动 config 里找第一张图（poster / cover / image，含 items[].image、questions[].image）。 */
    private fun coverOf(configJson: String?): String? {
        val root = runCatching { Json.parseToJsonElement(configJson ?: "{}") }.getOrNull() ?: return null
        return findCover(root)
    }

    private fun findCover(el: kotlinx.serialization.json.JsonElement): String? = when (el) {
        is kotlinx.serialization.json.JsonObject -> {
            listOf("poster", "cover", "image").firstNotNullOfOrNull { key ->
                (el[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
            }?.let { seeder.resolveResource(it) }
                ?: el.values.firstNotNullOfOrNull { findCover(it) }
        }
        is kotlinx.serialization.json.JsonArray -> el.firstNotNullOfOrNull { findCover(it) }
        else -> null
    }

    private suspend fun refreshChildren() {
        val pid = profileId ?: return
        val householdId = db.householdDao().getChildByProfile(pid)?.householdId ?: return
        children = db.householdDao().listActiveChildren(householdId).mapNotNull { c ->
            db.householdDao().getActiveProfile(c.childId)?.let { ParentChildUi(c.childId, it.profileId, c.displayName, c.avatarPath) }
        }
    }

    private suspend fun selectProfile(pid: String) {
        profileId = pid
        db.householdDao().upsertSetting(AppSetting(KEY_SELECTED_PROFILE, pid, updatedAt = System.currentTimeMillis()))
        refreshToday()
        refreshChildren()
    }

    private fun createChild(name: String, avatarKey: String? = null) {
        scope.launch {
            val pid = profileId ?: return@launch
            val householdId = db.householdDao().getChildByProfile(pid)?.householdId ?: return@launch
            // 规格 2.5 §4：每家庭最多 8 个孩子
            if (db.householdDao().listActiveChildren(householdId).size >= 8) {
                message = "每个家庭最多 8 个孩子，先删除不用的档案再加吧"
                return@launch
            }
            val ref = childRepo.createChildIn(householdId, name, avatarKey)
            db.curriculumDao().latestActiveRelease()?.let { rel ->
                planRepo.createPlan(
                    ref.profileId, rel.productId, rel.curriculumReleaseId,
                    "$name 的学习计划", ScheduleConfig(tasksPerDay = 2, daysPerWeek = 7), LocalDate.now(),
                )
            }
            selectProfile(ref.profileId)
            message = "已添加孩子：$name"
        }
    }

    private fun importZip(uri: android.net.Uri) {
        if (importing) return
        importing = true
        message = null
        scope.launch {
            val tmp = File(cacheDir, "import-${System.currentTimeMillis()}.zip")
            try {
                contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { input.copyTo(it) }
                } ?: throw IllegalStateException("无法读取所选文件")
                val outcome = installer.installFromZip(tmp, profileId = profileId)
                message = "导入成功：${outcome.packageName} v${outcome.version}"
                refreshPackages()
                refreshToday()
            } catch (e: Exception) {
                message = "导入失败：${e.message ?: "未知错误"}"
            } finally {
                tmp.delete()
                importing = false
            }
        }
    }

    private fun openTask(t: TodayTask) {
        // 每日总配额（跨包累计）：到点后先过家长确认，确认通过本次继续
        if (dailyLimitMinutes > 0 && todayMinutes >= dailyLimitMinutes) {
            pendingTask = t
            quotaGate = true
            return
        }
        startTask(t)
    }

    private fun startTask(t: TodayTask) {
        val type = t.activityType ?: "vocabulary_card"
        running = buildRunning(t.id, type, t.configJson)
        scope.launch {
            progressRecorder.recordStart(t.id)
            val session = activityRecorder.start(t.id)
            running = running?.copy(session = session)
        }
    }

    /**
     * 发现页试玩：不建任务实例、不影响解锁；家长开了「自由练习也记录」时，
     * 完成会以 FREEPLAY 落一条结果 + 一条完成事件（计入今日时长，不计入完成率）。
     */
    private fun openFreePlay(a: com.xiaoya.growth.feature.tablet.DiscoverActivity) {
        running = buildRunning("", a.activityType, a.configJson, freePlay = true)
        val pid = profileId
        if (freePlayRecord && pid != null && a.activityDefinitionId.isNotEmpty()) {
            val session = activityRecorder.startFreePlay(pid, a.activityDefinitionId)
            running = running?.copy(session = session)
        }
    }

    /** 把活动 config 解析成可渲染的活动状态；排课任务与发现页试玩共用这一套。 */
    private fun buildRunning(
        instanceId: String,
        type: String,
        configJson: String?,
        freePlay: Boolean = false,
    ): RunningActivity {
        val cfg = runCatching { Json.parseToJsonElement(configJson ?: "{}").jsonObject }.getOrNull()
        if (type == "audio_recognition" || type == "image_choice") {
            val rounds = cfg?.get("rounds")?.jsonArray?.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["round_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val options = o["options"]?.jsonArray?.map { op ->
                    val ov = op.jsonObject
                    AudioOption(
                        optionId = ov["option_id"]?.jsonPrimitive?.content ?: "",
                        image = ov["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                        label = ov["label"]?.jsonPrimitive?.content,
                    )
                } ?: emptyList()
                val correct = o["correct_option_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                AudioRound(
                    roundId = id,
                    audio = (o["audio"] ?: o["prompt_audio"])?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                    options = options,
                    correctOptionId = correct,
                    promptText = o["prompt_text"]?.jsonPrimitive?.content,
                )
            } ?: emptyList()
            return RunningActivity(instanceId, activityType = type, rounds = rounds, freePlay = freePlay)
        }
        if (type == "quiz") {
            val questions = cfg?.get("questions")?.jsonArray?.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["question_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val correct = o["correct_option_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val options = o["options"]?.jsonArray?.map { op ->
                    val ov = op.jsonObject
                    QuizOption(
                        optionId = ov["option_id"]?.jsonPrimitive?.content ?: "",
                        text = ov["text"]?.jsonPrimitive?.content ?: "",
                        image = ov["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                    )
                } ?: emptyList()
                QuizQuestion(
                    questionId = id,
                    text = o["text"]?.jsonPrimitive?.content ?: "",
                    image = o["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                    audio = o["audio"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                    options = options,
                    correctOptionId = correct,
                )
            } ?: emptyList()
            return RunningActivity(instanceId, activityType = type, questions = questions, freePlay = freePlay)
        }
        if (type == "video_lesson") {
            val video = cfg?.get("video")?.jsonPrimitive?.content?.let { seeder.resolveResource(it) }
            val title = cfg?.get("title")?.jsonPrimitive?.content
            val subtitle = cfg?.get("subtitle")?.jsonPrimitive?.content?.let { seeder.resolveResource(it) }
            val subOffset = cfg?.get("subtitle_offset_ms")?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
            return RunningActivity(
                instanceId, activityType = type, video = video, videoTitle = title,
                subtitle = subtitle, subtitleOffsetMs = subOffset, freePlay = freePlay,
            )
        }
        val items = cfg?.get("items")?.jsonArray?.map { el ->
            val o = el.jsonObject
            VocabItem(
                itemId = o["item_id"]?.jsonPrimitive?.content ?: "",
                word = o["word"]?.jsonPrimitive?.content ?: "",
                image = o["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                audio = o["audio"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
            )
        } ?: emptyList()
        return RunningActivity(instanceId, activityType = type, items = items, freePlay = freePlay)
    }

    private fun exitRunning() {
        val r = running
        if (r != null && !r.freePlay) {
            r.session?.let { s -> scope.launch { activityRecorder.abort(s) } }
        }
        running = null
        if (r == null || !r.freePlay) scope.launch { refreshToday() }
    }

    private fun finishRunning(accuracy: Double = 1.0, correct: Int = 0, total: Int = 0) {
        val r = running ?: return
        val totalCount = if (total > 0) total else r.items.size
        val correctCount = if (total > 0) correct else r.items.size
        if (r.freePlay) {
            // 试玩回首页；有会话（家长开了记录）就落一条 FREEPLAY 结果，否则什么也不写。
            val session = r.session
            running = null
            if (session != null) {
                scope.launch {
                    activityRecorder.complete(session, correctCount, totalCount, accuracy)
                    refreshToday()
                }
            }
            return
        }
        scope.launch {
            r.session?.let { activityRecorder.complete(it, correctCount, totalCount, accuracy) }
            progressRecorder.recordCompletion(r.taskInstanceId)
            running = null
            refreshToday()
        }
    }

    private val audioPlayer = com.xiaoya.growth.media.AudioPlayer()

    private fun play(path: String) {
        audioPlayer.play(path)
    }

    override fun onDestroy() {
        audioPlayer.release()
        scope.cancel()
        super.onDestroy()
    }
}

private data class RunningActivity(
    val taskInstanceId: String,
    val activityType: String = "vocabulary_card",
    val items: List<VocabItem> = emptyList(),
    val rounds: List<AudioRound> = emptyList(),
    val questions: List<QuizQuestion> = emptyList(),
    val video: String? = null,
    val videoTitle: String? = null,
    val subtitle: String? = null,
    /** 字幕整体平移毫秒（内容包 `subtitle_offset_ms`）。 */
    val subtitleOffsetMs: Long = 0L,
    val session: com.xiaoya.growth.data.ActiveSession? = null,
    /** 发现页试玩：不落库、不记成绩。 */
    val freePlay: Boolean = false,
)

private const val KEY_SELECTED_PROFILE = "selected_profile_id"
private const val KEY_DAILY_LIMIT = "daily_screen_minutes"
/** 家长设置：发现页 / 探索页的自由练习是否也写入学习记录（默认开）。 */
private const val KEY_FREEPLAY_RECORD = "freeplay_record"
/** 家长设置：自由练习是否占用每日屏幕时间额度（默认占，关掉后只算计划任务）。 */
private const val KEY_QUOTA_FREE_PLAY = "quota_include_freeplay"