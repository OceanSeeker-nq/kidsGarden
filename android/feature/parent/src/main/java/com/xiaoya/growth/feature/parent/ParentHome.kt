package com.xiaoya.growth.feature.parent

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DeepGreen = Color(0xFF33691E)
private val Sprout = Color(0xFF7CB342)

data class ParentPackageUi(
    val packageCode: String,
    val packageName: String,
    val version: String,
    val installedAt: Long?,
)

data class ParentChildUi(
    val childId: String,
    val profileId: String,
    val name: String,
    val avatarKey: String? = null,
)

/** 预设头像（来自 OpenMoji 动物系列，见 docs/素材来源与许可.md）。 */
val AVATAR_KEYS = listOf("dog", "cat", "rabbit", "bear", "panda", "lion", "tiger", "frog")

fun avatarRes(key: String?): Int? = when (key) {
    "dog" -> R.drawable.avatar_dog
    "cat" -> R.drawable.avatar_cat
    "rabbit" -> R.drawable.avatar_rabbit
    "bear" -> R.drawable.avatar_bear
    "panda" -> R.drawable.avatar_panda
    "lion" -> R.drawable.avatar_lion
    "tiger" -> R.drawable.avatar_tiger
    "frog" -> R.drawable.avatar_frog
    else -> null
}

/** 家长端只读今日概览。 */
data class ParentTodayUi(
    val total: Int,
    val completed: Int,
    val rate: Double,
)

/** 家长端学习记录条目。 */
data class ParentRecordUi(
    val title: String,
    val scoreLabel: String,
    val timeLabel: String,
)

/** 家长端计划行（可暂停/恢复）。 */
data class ParentPlanUi(
    val planId: String,
    val name: String,
    val paused: Boolean,
)

/** 家长端今日任务行（可跳过卡住的任务）。 */
data class ParentTaskUi(
    val id: String,
    val title: String,
    val typeLabel: String,
    val status: String,
    val locked: Boolean,
)

/** 家长端资源包进度（平台只有"包"这一个概念）。 */
data class ParentPackUi(
    val name: String,
    val total: Int,
    val completed: Int,
)

@Composable
private fun StatCard(label: String, value: String) {    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.width(160.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, fontSize = 12.sp, color = Color(0xFF9E9E9E))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
        }
    }
}

/**
 * 家长模式（轻量）：资源管理 / 孩子管理 / 数据备份 / 关于。
 * 宽屏左侧导航，窄屏顶部标签。
 */
@Composable
fun ParentHome(
    packages: List<ParentPackageUi>,
    children: List<ParentChildUi>,
    activeProfileId: String?,
    importing: Boolean,
    message: String?,
    today: ParentTodayUi? = null,
    records: List<ParentRecordUi> = emptyList(),
    streakDays: Int = 0,
    studyMinutes: Int = 0,
    packageProgress: List<ParentPackUi> = emptyList(),
    todayTasks: List<ParentTaskUi> = emptyList(),
    onSkipTask: (String) -> Unit = {},
    plans: List<ParentPlanUi> = emptyList(),
    onTogglePlan: (String, Boolean) -> Unit = { _, _ -> },
    onImportClick: () -> Unit,
    onCreateChild: (String, String?) -> Unit,
    onSelectChild: (String) -> Unit,
    onExportBackup: () -> Unit = {},
    onRestoreBackup: () -> Unit = {},
    onExit: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("资源管理", "学习记录", "孩子管理", "数据备份", "关于")

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFFFAFAFA))) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                SideNav(tabs, tab, { tab = it }, onExit)
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    TabContent(tab, packages, children, activeProfileId, importing, message, today, records, streakDays, studyMinutes, packageProgress, todayTasks, onSkipTask, plans, onTogglePlan, onImportClick, onCreateChild, onSelectChild, onExportBackup, onRestoreBackup)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { i, label ->
                        TextButton(onClick = { tab = i }) {
                            Text(
                                label, fontSize = 13.sp,
                                color = if (tab == i) DeepGreen else Color(0xFF8D8D8D),
                                fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    TabContent(tab, packages, children, activeProfileId, importing, message, today, records, streakDays, studyMinutes, packageProgress, todayTasks, onSkipTask, plans, onTogglePlan, onImportClick, onCreateChild, onSelectChild, onExportBackup, onRestoreBackup)
                }
            }
        }
    }
}

@Composable
private fun SideNav(tabs: List<String>, current: Int, onSelect: (Int) -> Unit, onExit: () -> Unit) {
    Surface(color = Color.White, modifier = Modifier.width(200.dp).fillMaxHeight(), shadowElevation = 2.dp) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("家长模式", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("小芽成长", fontSize = 12.sp, color = Color(0xFF9E9E9E))
            Box(Modifier.padding(vertical = 8.dp))
            tabs.forEachIndexed { i, label ->
                Surface(
                    onClick = { onSelect(i) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (current == i) Color(0xFFF1F8E9) else Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        label, fontSize = 15.sp,
                        color = if (current == i) DeepGreen else Color(0xFF6D6D6D),
                        fontWeight = if (current == i) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                }
            }
            Box(Modifier.weight(1f))
            TextButton(onClick = onExit) { Text("退出家长模式", color = Color(0xFF8D8D8D)) }
        }
    }
}

@Composable
private fun TabContent(
    tab: Int,
    packages: List<ParentPackageUi>,
    children: List<ParentChildUi>,
    activeProfileId: String?,
    importing: Boolean,
    message: String?,
    today: ParentTodayUi?,
    records: List<ParentRecordUi>,
    streakDays: Int = 0,
    studyMinutes: Int = 0,
    packageProgress: List<ParentPackUi> = emptyList(),
    todayTasks: List<ParentTaskUi> = emptyList(),
    onSkipTask: (String) -> Unit = {},
    plans: List<ParentPlanUi> = emptyList(),
    onTogglePlan: (String, Boolean) -> Unit = { _, _ -> },
    onImportClick: () -> Unit,
    onCreateChild: (String, String?) -> Unit,
    onSelectChild: (String) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (today != null) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF1F8E9), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("今日概览", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Text("任务 ${today.completed}/${today.total}", fontSize = 14.sp, color = Color(0xFF6D6D6D))
                    Text("完成率 ${(today.rate * 100).toInt()}%", fontSize = 14.sp, color = Color(0xFF6D6D6D))
                }
            }
        }
        when (tab) {
            0 -> ResourceTab(packages, importing, message, onImportClick)
            1 -> RecordsTab(records, streakDays, studyMinutes, packageProgress, todayTasks, onSkipTask, plans, onTogglePlan)
            2 -> ChildrenTab(children, activeProfileId, onCreateChild, onSelectChild)
            3 -> BackupTab(message, onExportBackup, onRestoreBackup)
            else -> AboutTab(packages)
        }
    }
}

@Composable
private fun RecordsTab(
    records: List<ParentRecordUi>,
    streakDays: Int = 0,
    studyMinutes: Int = 0,
    packageProgress: List<ParentPackUi> = emptyList(),
    todayTasks: List<ParentTaskUi> = emptyList(),
    onSkipTask: (String) -> Unit = {},
    plans: List<ParentPlanUi> = emptyList(),
    onTogglePlan: (String, Boolean) -> Unit = { _, _ -> },
) {
    Text("学习记录", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    Text("最近完成的活动与得分（只读）", fontSize = 13.sp, color = Color(0xFF8D8D8D))

    if (plans.isNotEmpty()) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("学习计划", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                plans.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontSize = 14.sp, color = Color(0xFF4E342E))
                            Text(
                                if (p.paused) "已暂停 · 不会安排新任务" else "进行中",
                                fontSize = 12.sp,
                                color = if (p.paused) Color(0xFFE08A3C) else Color(0xFF8D8D8D),
                            )
                        }
                        TextButton(onClick = { onTogglePlan(p.planId, !p.paused) }) {
                            Text(
                                if (p.paused) "恢复" else "暂停",
                                color = if (p.paused) Sprout else Color(0xFFE08A3C),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Text(
                    "出门、生病时可以暂停；恢复后从当天重新安排，之前的记录都保留。",
                    fontSize = 12.sp,
                    color = Color(0xFF9E9E9E),
                )
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StatCard("连续学习", if (streakDays > 0) "$streakDays 天" else "今天还没开始")
        StatCard("累计时长", if (studyMinutes >= 60) "${studyMinutes / 60} 时 ${studyMinutes % 60} 分" else "$studyMinutes 分钟")
    }

    if (todayTasks.isNotEmpty()) {
        Text("今日任务", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
        Text("卡住的任务可以跳过，跳过后不影响后面的解锁。", fontSize = 12.sp, color = Color(0xFF9E9E9E))
        todayTasks.forEach { t ->
            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4E342E), maxLines = 1)
                        Text(
                            "${t.typeLabel} · ${statusText(t.status)}" + if (t.locked) " · 未解锁" else "",
                            fontSize = 12.sp, color = Color(0xFF9E9E9E),
                        )
                    }
                    if (t.status == "AVAILABLE" || t.status == "IN_PROGRESS") {
                        TextButton(onClick = { onSkipTask(t.id) }) {
                            Text("跳过", fontSize = 14.sp, color = Color(0xFF8D6E63))
                        }
                    }
                }
            }
        }
    }

    if (packageProgress.isNotEmpty()) {
        Text("资源包进度", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
        packageProgress.forEach { p ->
            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4E342E))
                        Text(
                            if (p.total > 0) "${p.completed}/${p.total}" else "—",
                            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepGreen,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { if (p.total > 0) (p.completed.toFloat() / p.total).coerceIn(0f, 1f) else 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = Sprout,
                        trackColor = Color(0xFFE8F5E9),
                    )
                }
            }
        }
    }

    if (records.isEmpty()) {
        Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFFF8E1), modifier = Modifier.fillMaxWidth()) {
            Text(
                "还没有完成记录，完成一次活动后就会出现在这里。",
                fontSize = 13.sp, color = Color(0xFF8D6E63), modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    records.forEach { r ->
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(r.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4E342E))
                    Text(r.timeLabel, fontSize = 12.sp, color = Color(0xFF9E9E9E))
                }
                Text(r.scoreLabel, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            }
        }
    }
}

@Composable
private fun BackupTab(message: String?, onExport: () -> Unit, onRestore: () -> Unit) {
    Text("数据备份", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    Text("把孩子档案、学习计划与进度完整备份为文件，换机或重装后可还原。", fontSize = 13.sp, color = Color(0xFF8D8D8D))

    if (message != null) {
        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF1F8E9)) {
            Text(message, fontSize = 13.sp, color = DeepGreen, modifier = Modifier.padding(12.dp))
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onExport, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Sprout)) {
            Text("导出备份")
        }
        Button(onClick = onRestore, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF558B2F))) {
            Text("导入备份")
        }
    }
    Text("导入后需重新打开 App 生效，当前数据将被备份内容覆盖。", fontSize = 12.sp, color = Color(0xFF9E9E9E))
}

@Composable
private fun AboutTab(packages: List<ParentPackageUi>) {
    Text("关于", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    Text("小芽成长 · 儿童教育平台（本地化，无后端）", fontSize = 14.sp, color = Color(0xFF6D6D6D))
    Text("资源与软件分离：教学内容来自可导入的资源包，全部离线运行。", fontSize = 13.sp, color = Color(0xFF8D8D8D))
    Text("已安装资源包 ${packages.size} 个", fontSize = 13.sp, color = Color(0xFF8D8D8D))
}

@Composable
private fun ResourceTab(
    packages: List<ParentPackageUi>,
    importing: Boolean,
    message: String?,
    onImportClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text("资源管理", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("导入教学资源包（.zip），离线可用", fontSize = 13.sp, color = Color(0xFF8D8D8D))
        }
        Button(
            onClick = onImportClick,
            enabled = !importing,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sprout),
        ) {
            if (importing) CircularProgressIndicator(Modifier.width(18.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("导入资源包")
        }
    }

    if (message != null) {
        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF1F8E9)) {
            Text(message, fontSize = 13.sp, color = DeepGreen, modifier = Modifier.padding(12.dp))
        }
    }

    if (packages.isEmpty()) {
        Text("还没有安装任何资源包。", fontSize = 14.sp, color = Color(0xFF9E9E9E))
    } else {
        packages.forEach { p ->
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.packageName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                        Text("${p.packageCode} · v${p.version}", fontSize = 12.sp, color = Color(0xFF9E9E9E))
                    }
                    Text(p.installedAt?.let { formatDate(it) } ?: "", fontSize = 12.sp, color = Color(0xFF9E9E9E))
                }
            }
        }
    }
}

@Composable
private fun ChildrenTab(
    children: List<ParentChildUi>,
    activeProfileId: String?,
    onCreateChild: (String, String?) -> Unit,
    onSelectChild: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf<String?>(AVATAR_KEYS.first()) }

    Text("孩子管理", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    Text("为每个孩子建立独立的学习档案", fontSize = 13.sp, color = Color(0xFF8D8D8D))

    Text("选个头像", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    AVATAR_KEYS.chunked(4).forEach { line ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            line.forEach { key ->
                val selected = key == avatar
                Surface(
                    onClick = { avatar = if (selected) null else key },
                    shape = CircleShape,
                    color = if (selected) Color(0xFFFFF6DA) else Color.White,
                    border = if (selected) BorderStroke(2.dp, Sprout) else BorderStroke(1.dp, Color(0xFFEDEDED)),
                    modifier = Modifier.size(52.dp),
                ) {
                    avatarRes(key)?.let {
                        Image(
                            painter = painterResource(it),
                            contentDescription = key,
                            modifier = Modifier.padding(5.dp),
                        )
                    }
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 12) name = it },
            label = { Text("孩子昵称") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = {
                val n = name.trim()
                if (n.isNotEmpty()) {
                    onCreateChild(n, avatar)
                    name = ""
                }
            },
            enabled = name.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Sprout),
        ) { Text("添加") }
    }

    children.forEach { c ->
        val active = c.profileId == activeProfileId
        Surface(
            onClick = { onSelectChild(c.profileId) },
            shape = RoundedCornerShape(16.dp),
            color = if (active) Color(0xFFF1F8E9) else Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val res = avatarRes(c.avatarKey)
                    if (res != null) {
                        Image(
                            painter = painterResource(res),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp).clip(CircleShape).padding(end = 6.dp),
                        )
                    }
                    Text(c.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                }
                Text(if (active) "当前使用" else "切换", fontSize = 13.sp, color = if (active) DeepGreen else Color(0xFF9E9E9E))
            }
        }
    }
}

private fun formatDate(ts: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))

/** 任务状态的中文说明（家长端用）。 */
private fun statusText(status: String): String = when (status) {
    "COMPLETED" -> "已完成"
    "SKIPPED" -> "已跳过"
    "IN_PROGRESS" -> "学习中"
    "LOCKED" -> "未解锁"
    "CANCELLED" -> "已取消"
    else -> "待学习"
}