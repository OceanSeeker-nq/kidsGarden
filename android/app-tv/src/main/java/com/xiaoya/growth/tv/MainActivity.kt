package com.xiaoya.growth.tv

import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xiaoya.growth.activitycomponents.VocabItem
import com.xiaoya.growth.activitycomponents.VocabularyCardActivity
import com.xiaoya.growth.core.database.XiaoyaDatabase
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var profileId by mutableStateOf<String?>(null)
    private var tasks by mutableStateOf<List<TvTask>>(emptyList())
    private var packages by mutableStateOf<List<com.xiaoya.growth.feature.tv.TvPackageUi>>(emptyList())
    private var message by mutableStateOf<String?>(null)
    private var showGate by mutableStateOf(false)
    private var parentMode by mutableStateOf(false)
    private var running by mutableStateOf<RunningTvActivity?>(null)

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
                            installer.installFromZip(tmp)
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

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val r = running
                when {
                    r != null -> {
                        BackHandler { running = null }
                        VocabularyCardActivity(items = r.items, onPlayAudio = { play(it) }, onComplete = { finishRunning() })
                    }
                    parentMode -> {
                        BackHandler { parentMode = false }
                        com.xiaoya.growth.feature.tv.TvParentHome(
                            packages = packages,
                            message = message,
                            onImport = { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            onExit = { parentMode = false },
                        )
                    }
                    else -> {
                        TvHome(
                            tasks = tasks,
                            onTaskClick = { openTask(it) },
                            onParentEntry = { showGate = true },
                        )
                    }
                }
                if (showGate) {
                    TvParentGate(onPass = { showGate = false; parentMode = true }, onCancel = { showGate = false })
                }
            }
        }
        scope.launch {
            profileId = seeder.seedIfNeeded()
            refreshToday()
            refreshPackages()
        }
    }

    private suspend fun refreshPackages() {
        packages = db.packageDao().listActiveInstallations().map {
            com.xiaoya.growth.feature.tv.TvPackageUi(it.packageName, it.packageCode, it.version)
        }
    }

    private suspend fun refreshToday() {
        val pid = profileId ?: return
        val rows = db.learningDao().todayRows(pid, LocalDate.now().toString())
        tasks = rows.map {
            TvTask(
                it.taskInstanceId, it.title, it.status, it.activityType, it.configJson,
                it.progressValue, it.completedRequiredCount, it.totalRequiredCount,
            )
        }
    }

    private fun openTask(t: TvTask) {
        val cfg = runCatching { Json.parseToJsonElement(t.configJson ?: "{}").jsonObject }.getOrNull()
        val items = cfg?.get("items")?.jsonArray?.map { el ->
            val o = el.jsonObject
            VocabItem(
                itemId = o["item_id"]?.jsonPrimitive?.content ?: "",
                word = o["word"]?.jsonPrimitive?.content ?: "",
                image = o["image"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
                audio = o["audio"]?.jsonPrimitive?.content?.let { seeder.resolveResource(it) },
            )
        } ?: emptyList()
        running = RunningTvActivity(t.id, items)
        scope.launch {
            val session = activityRecorder.start(t.id)
            running = running?.copy(session = session)
        }
    }

    private fun finishRunning() {
        val r = running ?: return
        scope.launch {
            r.session?.let { activityRecorder.complete(it, r.items.size, r.items.size, 1.0) }
            progressRecorder.recordCompletion(r.taskInstanceId)
            running = null
            refreshToday()
        }
    }

    private fun play(path: String) {
        runCatching {
            MediaPlayer().apply {
                setDataSource(path)
                prepare()
                start()
                setOnCompletionListener { it.release() }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

private data class RunningTvActivity(
    val taskInstanceId: String,
    val items: List<VocabItem>,
    val session: com.xiaoya.growth.data.ActiveSession? = null,
)