package com.xiaoya.growth.tablet

import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xiaoya.growth.activitycomponents.VocabItem
import com.xiaoya.growth.activitycomponents.VocabularyCardActivity
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.data.DemoSeeder
import com.xiaoya.growth.data.PackageInstaller
import com.xiaoya.growth.feature.parent.ParentHome
import com.xiaoya.growth.feature.parent.ParentPackageUi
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
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var seeder: DemoSeeder
    @Inject lateinit var db: XiaoyaDatabase
    @Inject lateinit var installer: PackageInstaller

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var profileId by mutableStateOf<String?>(null)
    private var tasks by mutableStateOf<List<TodayTask>>(emptyList())
    private var packages by mutableStateOf<List<ParentPackageUi>>(emptyList())
    private var showGate by mutableStateOf(false)
    private var parentMode by mutableStateOf(false)
    private var importing by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)
    private var running by mutableStateOf<RunningActivity?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importZip(uri)
        }

        setContent {
            BackHandler(enabled = running != null || parentMode || showGate) {
                when {
                    running != null -> running = null
                    showGate -> showGate = false
                    parentMode -> parentMode = false
                }
            }

            val r = running
            when {
                r != null -> VocabularyCardActivity(items = r.items, onPlayAudio = { play(it) }, onComplete = { finishRunning() })
                parentMode -> ParentHome(
                    packages = packages,
                    importing = importing,
                    message = message,
                    onImportClick = { pickZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                    onExit = { parentMode = false },
                )
                else -> ChildHome(
                    tasks = tasks,
                    onTaskClick = { openTask(it) },
                    onParentEntry = { showGate = true },
                )
            }

            if (showGate) {
                ParentGate(onPass = { showGate = false; parentMode = true }, onCancel = { showGate = false })
            }
        }

        scope.launch {
            profileId = seeder.seedIfNeeded()
            refreshToday()
            refreshPackages()
        }
    }

    private suspend fun refreshToday() {
        val pid = profileId ?: return
        val rows = db.learningDao().todayRows(pid, LocalDate.now().toString())
        tasks = rows.map { TodayTask(it.taskInstanceId, it.title, it.status, it.activityType, it.configJson) }
    }

    private suspend fun refreshPackages() {
        packages = db.packageDao().listActiveInstallations().map {
            ParentPackageUi(it.packageCode, it.packageName, it.version, it.installedAt)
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
                val outcome = installer.installFromZip(tmp)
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
        running = RunningActivity(t.id, items)
    }

    private fun finishRunning() {
        val r = running ?: return
        scope.launch {
            val inst = db.learningDao().getTaskInstance(r.taskInstanceId)
            if (inst != null) {
                val now = System.currentTimeMillis()
                db.learningDao().updateTaskInstance(inst.copy(status = "COMPLETED", completedAt = now, updatedAt = now))
            }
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

private data class RunningActivity(val taskInstanceId: String, val items: List<VocabItem>)