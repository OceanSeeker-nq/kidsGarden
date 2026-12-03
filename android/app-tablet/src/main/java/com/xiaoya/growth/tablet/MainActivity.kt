package com.xiaoya.growth.tablet

import android.media.MediaPlayer
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xiaoya.growth.activitycomponents.VocabItem
import com.xiaoya.growth.activitycomponents.VocabularyCardActivity
import com.xiaoya.growth.core.database.XiaoyaDatabase
import com.xiaoya.growth.data.DemoSeeder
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
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var seeder: DemoSeeder
    @Inject lateinit var db: XiaoyaDatabase

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var profileId by mutableStateOf<String?>(null)
    private var tasks by mutableStateOf<List<TodayTask>>(emptyList())
    private var running by mutableStateOf<RunningActivity?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val r = running
            if (r != null) {
                VocabularyCardActivity(items = r.items, onPlayAudio = { play(it) }, onComplete = { finishRunning() })
            } else {
                ChildHome(tasks = tasks, onTaskClick = { openTask(it) })
            }
        }
        scope.launch {
            profileId = seeder.seedIfNeeded()
            refreshToday()
        }
    }

    private suspend fun refreshToday() {
        val pid = profileId ?: return
        val rows = db.learningDao().todayRows(pid, LocalDate.now().toString())
        tasks = rows.map { TodayTask(it.taskInstanceId, it.title, it.status, it.activityType, it.configJson) }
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