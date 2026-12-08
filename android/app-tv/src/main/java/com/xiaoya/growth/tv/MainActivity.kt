package com.xiaoya.growth.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import com.xiaoya.growth.feature.tv.TvHome
import com.xiaoya.growth.feature.tv.TvParentGate
import com.xiaoya.growth.feature.tv.TvTask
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
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var seeder: DemoSeeder
    @Inject lateinit var db: XiaoyaDatabase
    @Inject lateinit var progressRecorder: com.xiaoya.growth.data.ProgressRecorder
    @Inject lateinit var installer: com.xiaoya.growth.data.PackageInstaller
    @Inject lateinit var activityRecorder: com.xiaoya.growth.data.ActivityRecorder
    @Inject lateinit var planRepo: com.xiaoya.growth.data.PlanRepository
    @Inject lateinit var backupManager: com.xiaoya.growth.backup.BackupManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var profileId by mutableStateOf<String?>(null)
    private var tasks by mutableStateOf<List<TvTask>>(emptyList())
    private var exploreTasks by mutableStateOf<List<TvTask>>(emptyList())
    private var packages by mutableStateOf<List<com.xiaoya.growth.feature.tv.TvPackageUi>>(emptyList())
    private var message by mutableStateOf<String?>(null)
    private var showGate by mutableStateOf(false)
    private var parentMode by mutableStateOf(false)
    private var running by mutableStateOf<RunningTvActivity?>(null)
    private var tomorrowCount by mutableStateOf(0)
    private var childName by mutableStateOf("小朋友")
    private var tvToday by mutableStateOf<com.xiaoya.growth.feature.tv.TvTodayUi?>(null)
    private var tvRecords by mutableStateOf<List<com.xiaoya.growth.feature.tv.TvRecordUi>>(emptyList())
    private var children by mutableStateOf<List<com.xiaoya.growth.feature.tv.TvChildUi>>(emptyList())
    // 跨包每日总配额（与平板同一套口径：AppSetting("daily_screen_minutes")）
    private var todayMinutes by mutableStateOf(0)
    private var dailyLimitMinutes by mutableStateOf(0)
    /** 家长开关：探索页自由练习是否也落库（与平板共用 AppSetting("freeplay_record")）。 */
    private var freePlayRecord by mutableStateOf(true)
    /** 家长开关：自由练习是否占用每日屏幕时间额度（与平板共用 AppSetting("quota_include_freeplay")）。 */
    private var quotaIncludeFreePlay by mutableStateOf(true)
    private var quotaGate by mutableStateOf(false)
    private var pendingTask by mutableStateOf<TvTask?>(null)
    /** 启动页是否已经退场（数据就绪 + 最短停留时间到） */
    private var booted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pickZip = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val tmp = java.io.File(cacheDir, "import-${System.currentTimeMillis()}.zip")
                    try {
                        kotlinx.coroutines.withContext(Dispatchers.IO) {
                            contentResolver.openInputStream(uri)?.use { input ->
                                tmp.outputStream().use { input.copyTo(it) }
                            } ?: throw IllegalStateException("无法读取所选文件")
                            installer.installFromZip(tmp, profileId = profileId)
                        }
                        message = "导入成功"
                        refreshPackages()
                        refreshToday()
                    } catch (e: Exception) {
                        message = "导入失败：${e.message ?: "未知错误"}"
                    } finally {
                        tmp.delete()
                    }
                }
            }
        }

        // 备份导出：走系统「另存为」，不申请任何存储权限（和平板同一套 BackupManager）
        val exportBackup = registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream"),
        ) { uri ->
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

        // 备份还原：选文件后落到 stage，重启 App 生效（与平板一致，避免运行中换库）
        val restoreBackup = registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        kotlinx.coroutines.withContext(Dispatchers.IO) {
                            contentResolver.openInputStream(uri)?.use { backupManager.stageRestore(it) }
                                ?: throw IllegalStateException("无法读取所选文件")
                        }
                        message = "备份已就绪，请重启 App 完成还原"
                    } catch (e: Exception) {
                        message = "还原失败：${e.message ?: "未知错误"}"
                    }
                }
            }
        }

        // 学习报告：CSV + UTF-8 BOM，Excel/WPS 双击不乱码
        val exportReport = registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val rows = tvReportRows()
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
            MaterialTheme(colorScheme = darkColorScheme()) {
                val r = running
                when {
                    // 启动页优先：电视开机慢，先给个动效，别让家长以为没反应
                    !booted -> com.xiaoya.growth.brand.BrandSplash(
                        background = com.xiaoya.growth.brand.BrandColors.Ink,
                    )
                    r != null -> {
                        BackHandler {
                            r.session?.let { s -> scope.launch { activityRecorder.abort(s) } }
                            running = null
                            scope.launch { refreshToday() }
                        }
                        when (r.activityType) {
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
                    }
                    parentMode -> {
                        BackHandler { parentMode = false }
                        // 家长模式 5 分钟自动退出（电视端无触摸，按硬时限处理）
                        LaunchedEffect(parentMode) {
                            kotlinx.coroutines.delay(5 * 60 * 1000L)
                            parentMode = false
                            showGate = false
                        }
                        com.xiaoya.growth.feature.tv.TvParentHome(
                            packages = packages,
                            message = message,
                            onImport = { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            onExit = { parentMode = false },
                            today = tvToday,
                            records = tvRecords,
                            onExportBackup = {
                                exportBackup.launch("kidsgarden-backup-${LocalDate.now()}.db")
                            },
                            onRestoreBackup = {
                                restoreBackup.launch(arrayOf("application/octet-stream", "*/*"))
                            },
                            onExportReport = {
                                exportReport.launch("学习报告-${LocalDate.now()}.csv")
                            },
                        )
                    }
                    else -> {
                        TvHome(
                            tasks = tasks,
                            onTaskClick = { openTask(it) },
                            onParentEntry = { showGate = true },
                            allDone = tasks.isNotEmpty() && tasks.all { it.status == "COMPLETED" },
                            tomorrowCount = tomorrowCount,
                            childName = childName,
                            exploreTasks = exploreTasks,
                            children = children,
                            childId = children.firstOrNull { it.profileId == profileId }?.profileId,
                            onSwitchChild = { pid -> scope.launch { selectProfile(pid) } },
                            screenMinutes = todayMinutes,
                            screenLimitMinutes = dailyLimitMinutes,
                        )
                    }
                }
                if (showGate) {
                    TvParentGate(onPass = { showGate = false; parentMode = true }, onCancel = { showGate = false })
                }
                if (quotaGate) {
                    TvParentGate(
                        onPass = {
                            quotaGate = false
                            val t = pendingTask
                            pendingTask = null
                            t?.let { startTask(it) }
                        },
                        onCancel = { quotaGate = false; pendingTask = null },
                        hint = "屏幕时间用完啦，确认后本次可以继续",
                    )
                }
            }
        }
        scope.launch {
            val startedAt = System.currentTimeMillis()
            profileId = seeder.seedIfNeeded()
            refreshToday()
            refreshPackages()
            // 启动页最短停留 1600ms：电视首帧慢，留够一整圈动画再切走
            val rest = 1600L - (System.currentTimeMillis() - startedAt)
            if (rest > 0) kotlinx.coroutines.delay(rest)
            booted = true
        }
    }

    private suspend fun refreshPackages() {
        packages = db.packageDao().listActiveInstallations().map {
            com.xiaoya.growth.feature.tv.TvPackageUi(it.packageName, it.packageCode, it.version)
        }
        refreshExplore()
    }

    /**
     * 探索页数据：已装包里**全部活动**（不只今天排到的），一包一模块、活动按 code 去重。
     * 试玩不写进度、不出现在 Today，所以状态统一标 FREE。
     */
    private suspend fun refreshExplore() {
        val list = mutableListOf<TvTask>()
        packages.forEach { p ->
            val seen = mutableSetOf<String>()
            db.curriculumDao().listActivitiesForPackage(p.packageCode).forEach { r ->
                if (!seen.add(r.activityCode)) return@forEach
                list += TvTask(
                    id = "free:${p.packageCode}:${r.activityCode}",
                    title = r.title,
                    status = "FREE",
                    activityType = r.activityType,
                    configJson = r.configJson,
                    coverPath = coverOf(r.configJson),
                    packageCode = p.packageCode,
                    packageName = p.packageName,
                    freePlay = true,
                    activityDefinitionId = r.activityDefinitionId,
                )
            }
        }
        exploreTasks = list
    }

    /** TV 也可以切孩子：档案/计划/进度全挂在 profile 上，切完刷新即可。 */
    private suspend fun refreshChildren() {
        val pid = profileId ?: return
        val householdId = db.householdDao().getChildByProfile(pid)?.householdId ?: return
        children = db.householdDao().listActiveChildren(householdId).mapNotNull { c ->
            db.householdDao().getActiveProfile(c.childId)?.let {
                com.xiaoya.growth.feature.tv.TvChildUi(c.childId, it.profileId, c.displayName)
            }
        }
    }

    private suspend fun selectProfile(pid: String) {
        profileId = pid
        db.householdDao().upsertSetting(AppSetting(KEY_SELECTED_PROFILE, pid, updatedAt = System.currentTimeMillis()))
        refreshToday()
    }

    private suspend fun refreshToday() {
        val pid = profileId ?: return
        planRepo.ensureInstancesForDate(pid, LocalDate.now())
        planRepo.carryOverUnfinished(pid, LocalDate.now())
        planRepo.syncLockStates(pid)
        val rows = db.learningDao().todayRows(pid, LocalDate.now().toString())
        tasks = rows.map {
            TvTask(
                it.taskInstanceId, it.title, it.status, it.activityType, it.configJson,
                it.progressValue, it.completedRequiredCount, it.totalRequiredCount,
                locked = it.status == "LOCKED",
                coverPath = coverOf(it.configJson),
                packageCode = it.packageCode,
                packageName = it.packageName,
            )
        }
        childName = db.householdDao().getChildByProfile(pid)?.displayName ?: "小朋友"
        // 配额：今天所有包的有效时长相加 / 家长设置的上限（0 = 不限）；口径按「自由练习是否占额度」可配
        val zone = java.time.ZoneId.systemDefault()
        val dayStart = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = LocalDate.now().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        quotaIncludeFreePlay = db.householdDao().getSetting(KEY_QUOTA_FREE_PLAY)?.settingValue?.toBooleanStrictOrNull() ?: true
        todayMinutes = (
            db.learningDao().activeMsBetween(pid, dayStart, dayEnd, onlyPlan = !quotaIncludeFreePlay) / 60_000L
        ).toInt()
        dailyLimitMinutes = db.householdDao().getSetting(KEY_DAILY_LIMIT)?.settingValue?.toIntOrNull() ?: 0
        freePlayRecord = db.householdDao().getSetting(KEY_FREEPLAY_RECORD)?.settingValue?.toBooleanStrictOrNull() ?: true
        refreshChildren()
        tomorrowCount = db.learningDao()
            .listInstancesForDate(pid, LocalDate.now().plusDays(1).toString()).size
        tvToday = com.xiaoya.growth.feature.tv.TvTodayUi(
            total = rows.size,
            completed = rows.count { it.status == "COMPLETED" },
            rate = progressRecorder.todayCompletionRate(pid, LocalDate.now().toString()),
        )
        tvRecords = db.learningDao()
            .recentResults(pid, 10)
            .map { r ->
                val done = r.correctCount ?: 0
                val all = r.totalCount ?: 0
                com.xiaoya.growth.feature.tv.TvRecordUi(
                    title = activityLabel(r.activityType) + if (r.source == "FREEPLAY") " · 自由练习" else "",
                    scoreLabel = if (all > 0) "$done/$all" else "已完成",
                    timeLabel = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                        .format(java.util.Date(r.completedAt)),
                )
            }
    }

    /** 卡面插画：从活动 config 里找第一张图（poster / cover / image，含 items[].image）。 */
    private fun coverOf(configJson: String?): String? {
        val root = runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(configJson ?: "{}")
        }.getOrNull() ?: return null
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

    private fun activityLabel(type: String?): String =
        com.xiaoya.growth.engine.report.ActivityTypeLabels.of(type)

    /** 学习报告行（与平板同口径；CSV 格式与转义统一由 engine:report 负责）。 */
    private suspend fun tvReportRows(): List<com.xiaoya.growth.engine.report.StudyReportRow> {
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

    private fun openTask(t: TvTask) {
        // 探索页试玩：不判配额、不写记录（和家长端“配额只拦学习任务”一致）
        if (!t.freePlay && dailyLimitMinutes > 0 && todayMinutes >= dailyLimitMinutes) {
            pendingTask = t
            quotaGate = true
            return
        }
        startTask(t)
    }

    private fun startTask(t: TvTask) {
        val cfg = runCatching { Json.parseToJsonElement(t.configJson ?: "{}").jsonObject }.getOrNull()
        val type = t.activityType ?: "vocabulary_card"
        if (type == "audio_recognition" || type == "image_choice") {
            val rounds = cfg?.get("rounds")?.jsonArray?.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["round_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val correct = o["correct_option_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val options = o["options"]?.jsonArray?.map { op ->
                    val ov = op.jsonObject
                    AudioOption(
                        optionId = ov["option_id"]?.jsonPrimitive?.content ?: "",
                        image = ov["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                        label = ov["label"]?.jsonPrimitive?.content,
                    )
                } ?: emptyList()
                AudioRound(
                    roundId = id,
                    audio = (o["audio"] ?: o["prompt_audio"])?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                    options = options,
                    correctOptionId = correct,
                    promptText = o["prompt_text"]?.jsonPrimitive?.content,
                )
            } ?: emptyList()
            running = RunningTvActivity(t.id, activityType = type, freePlay = t.freePlay, rounds = rounds)
        } else if (type == "quiz") {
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
            running = RunningTvActivity(t.id, activityType = type, freePlay = t.freePlay, questions = questions)
        } else if (type == "video_lesson") {
            val video = cfg?.get("video")?.jsonPrimitive?.content?.let { seeder.resolveResource(it) }
            val title = cfg?.get("title")?.jsonPrimitive?.content
            val subtitle = cfg?.get("subtitle")?.jsonPrimitive?.content?.let { seeder.resolveResource(it) }
            val subOffset = cfg?.get("subtitle_offset_ms")?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
            running = RunningTvActivity(t.id, activityType = type, freePlay = t.freePlay, video = video, videoTitle = title, subtitle = subtitle, subtitleOffsetMs = subOffset)
        } else {
            val items = cfg?.get("items")?.jsonArray?.map { el ->
                val o = el.jsonObject
                VocabItem(
                    itemId = o["item_id"]?.jsonPrimitive?.content ?: "",
                    word = o["word"]?.jsonPrimitive?.content ?: "",
                    image = o["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                    audio = o["audio"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                )
            } ?: emptyList()
            running = RunningTvActivity(t.id, activityType = type, freePlay = t.freePlay, items = items)
        }
        // 探索页试玩：不建会话；家长开了「自由练习记录」时以 FREEPLAY 落一条结果
        if (t.freePlay) {
            val pid = profileId
            val defId = t.activityDefinitionId
            if (freePlayRecord && pid != null && !defId.isNullOrEmpty()) {
                val session = activityRecorder.startFreePlay(pid, defId)
                running = running?.copy(session = session)
            }
            return
        }
        scope.launch {
            progressRecorder.recordStart(t.id)
            val session = activityRecorder.start(t.id)
            running = running?.copy(session = session)
        }
    }

    private fun exitRunning() {
        running?.session?.let { s -> scope.launch { activityRecorder.abort(s) } }
        running = null
        scope.launch { refreshToday() }
    }

    private fun finishRunning(accuracy: Double = 1.0, correct: Int = 0, total: Int = 0) {
        val r = running ?: return
        val totalCount = if (total > 0) total else r.items.size
        val correctCount = if (total > 0) correct else r.items.size
        if (r.freePlay) {
            // 试玩结束：有会话（家长开了记录）就落一条 FREEPLAY 结果，否则什么也不写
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

    private companion object {
        const val KEY_DAILY_LIMIT = "daily_screen_minutes"
        const val KEY_FREEPLAY_RECORD = "freeplay_record"
        const val KEY_QUOTA_FREE_PLAY = "quota_include_freeplay"
        const val KEY_SELECTED_PROFILE = "selected_profile_id"
    }
}

private data class RunningTvActivity(
    val taskInstanceId: String,
    val activityType: String = "vocabulary_card",
    val freePlay: Boolean = false,
    val items: List<VocabItem> = emptyList(),
    val rounds: List<AudioRound> = emptyList(),
    val questions: List<QuizQuestion> = emptyList(),
    val video: String? = null,
    val videoTitle: String? = null,
    val subtitle: String? = null,
    val subtitleOffsetMs: Long = 0L,
    val session: com.xiaoya.growth.data.ActiveSession? = null,
)