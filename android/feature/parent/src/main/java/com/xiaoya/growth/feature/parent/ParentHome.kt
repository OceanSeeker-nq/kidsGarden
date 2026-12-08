package com.xiaoya.growth.feature.parent

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Switch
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
    /** 自由练习（发现页 / 探索页试玩）的记录，卡片上标一下，和今日计划任务区分开。 */
    val freePlay: Boolean = false,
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
    onExportReport: () -> Unit = {},
    todayMinutes: Int = 0,
    dailyLimitMinutes: Int = 0,
    onSetDailyLimit: (Int) -> Unit = {},
    /** 家长开关：自由练习是否也记入学习记录（只影响记录与时长，不影响今日完成率）。 */
    freePlayRecord: Boolean = true,
    onSetFreePlayRecord: (Boolean) -> Unit = {},
    /** 家长开关：自由练习是否占用每日屏幕时间额度（默认占）。 */
    quotaIncludeFreePlay: Boolean = true,
    onSetQuotaIncludeFreePlay: (Boolean) -> Unit = {},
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
                    TabContent(tab, packages, children, activeProfileId, importing, message, today, records, streakDays, studyMinutes, packageProgress, todayTasks, onSkipTask, plans, onTogglePlan, onImportClick, onCreateChild, onSelectChild, onExportBackup, onRestoreBackup, onExportReport, todayMinutes, dailyLimitMinutes, onSetDailyLimit, freePlayRecord, onSetFreePlayRecord, quotaIncludeFreePlay, onSetQuotaIncludeFreePlay)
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
                    TabContent(tab, packages, children, activeProfileId, importing, message, today, records, streakDays, studyMinutes, packageProgress, todayTasks, onSkipTask, plans, onTogglePlan, onImportClick, onCreateChild, onSelectChild, onExportBackup, onRestoreBackup, onExportReport, todayMinutes, dailyLimitMinutes, onSetDailyLimit, freePlayRecord, onSetFreePlayRecord, quotaIncludeFreePlay, onSetQuotaIncludeFreePlay)
                }
            }
        }
    }
}

@Composable
private fun SideNav(tabs: List<String>, current: Int, onSelect: (Int) -> Unit, onExit: () -> Unit) {
    Surface(color = Color.White, modifier = Modifier.width(200.dp).fillMaxHeight(), shadowElevation = 2.dp) {
        Column(
            Modifier.fillMaxHeight().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("家长模式", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("小芽成长", fontSize = 12.sp, color = Color(0xFF9E9E9E))
            Box(Modifier.padding(vertical = 8.dp))
            // 导航项放在可滚动区域：屏幕矮或系统字体放大时，靠下的项不会再被挤出屏幕点不到；
            // 退出按钮固定在底部，任何情况下都能点到。
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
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
            }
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
    onExportReport: () -> Unit = {},
    todayMinutes: Int = 0,
    dailyLimitMinutes: Int = 0,
    onSetDailyLimit: (Int) -> Unit = {},
    freePlayRecord: Boolean = true,
    onSetFreePlayRecord: (Boolean) -> Unit = {},
    quotaIncludeFreePlay: Boolean = true,
    onSetQuotaIncludeFreePlay: (Boolean) -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (today != null) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF1F8E9), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("今日概览", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Text("任务 ${today.completed}/${today.total}", fontSize = 14.sp, color = Color(0xFF6D6D6D))
                    Text("完成率 ${(today.rate * 100).toInt()}%", fontSize = 14.sp, color = Color(0xFF6D6D6D))
                }
            }
        }
        // 内容区占满剩余高度：所有列表一律横向滚动，页面本身不纵向滚动。
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (tab) {
                0 -> ResourceTab(packages, importing, message, onImportClick)
                1 -> RecordsTab(
                    records, streakDays, studyMinutes, packageProgress, todayTasks, onSkipTask, plans, onTogglePlan,
                    todayMinutes = todayMinutes, dailyLimitMinutes = dailyLimitMinutes, onSetDailyLimit = onSetDailyLimit,
                    freePlayRecord = freePlayRecord, onSetFreePlayRecord = onSetFreePlayRecord,
                    quotaIncludeFreePlay = quotaIncludeFreePlay, onSetQuotaIncludeFreePlay = onSetQuotaIncludeFreePlay,
                )
                2 -> ChildrenTab(children, activeProfileId, onCreateChild, onSelectChild)
                3 -> BackupTab(message, onExportBackup, onRestoreBackup, onExportReport)
                else -> AboutTab(packages)
            }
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
    todayMinutes: Int = 0,
    dailyLimitMinutes: Int = 0,
    onSetDailyLimit: (Int) -> Unit = {},
    freePlayRecord: Boolean = true,
    onSetFreePlayRecord: (Boolean) -> Unit = {},
    quotaIncludeFreePlay: Boolean = true,
    onSetQuotaIncludeFreePlay: (Boolean) -> Unit = {},
) {
    // 记录过滤：false = 全部（含自由练习），true = 只看今日计划任务
    var onlyPlan by remember { mutableStateOf(false) }
    val shown = if (onlyPlan) records.filter { !it.freePlay } else records
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("学习记录", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("只读 · 内容多时左右滑动", fontSize = 12.sp, color = Color(0xFF8D8D8D))
            Spacer(Modifier.weight(1f))
            listOf(false, true).forEach { planOnly ->
                val active = onlyPlan == planOnly
                Surface(
                    onClick = { onlyPlan = planOnly },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) Sprout else Color(0xFFF1F8E9),
                ) {
                    Text(
                        if (planOnly) "只看计划" else "全部",
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) Color.White else DeepGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.width(170.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("连续学习", if (streakDays > 0) "$streakDays 天" else "今天还没开始")
                StatCard("累计时长", if (studyMinutes >= 60) "${studyMinutes / 60} 时 ${studyMinutes % 60} 分" else "$studyMinutes 分钟")
            }

            // 每日总时长（跨所有资源包累计），超限后孩子端点卡要家长确认
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.width(300.dp).fillMaxHeight()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("每日屏幕时间", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Text(
                        if (dailyLimitMinutes <= 0) "今日已用 $todayMinutes 分钟 · 未设上限"
                        else "今日已用 $todayMinutes / $dailyLimitMinutes 分钟",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dailyLimitMinutes > 0 && todayMinutes >= dailyLimitMinutes) Color(0xFFD9534F) else DeepGreen,
                    )
                    Text(
                        "所有资源包合并计算。到点后孩子点任何任务都要先过家长确认。",
                        fontSize = 11.sp,
                        color = Color(0xFF9E9E9E),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 45, 60, 0).forEach { m ->
                            val active = dailyLimitMinutes == m
                            Surface(
                                onClick = { onSetDailyLimit(m) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) Sprout else Color(0xFFF1F8E9),
                            ) {
                                Text(
                                    if (m == 0) "不限" else "$m 分",
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) Color.White else DeepGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                    // 口径开关：自由练习算不算额度
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("自由练习占额度", fontSize = 12.sp, color = DeepGreen)
                            Text(
                                if (quotaIncludeFreePlay) "孩子自己挑的练习也算进今日用量" else "只有今日计划任务的时长算进今日用量",
                                fontSize = 10.sp, color = Color(0xFF9E9E9E),
                            )
                        }
                        Switch(checked = quotaIncludeFreePlay, onCheckedChange = onSetQuotaIncludeFreePlay)
                    }
                }
            }

            // 自由练习记录开关：默认开；关掉后孩子试玩不落结果，回到纯试玩
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.width(260.dp).fillMaxHeight()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("自由练习记录", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (freePlayRecord) "已开启" else "已关闭",
                            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DeepGreen,
                        )
                        Spacer(Modifier.weight(1f))
                        Switch(checked = freePlayRecord, onCheckedChange = onSetFreePlayRecord)
                    }
                    Text(
                        if (freePlayRecord) "孩子从发现页 / 探索页自己挑的活动也会记进这里，并计入今日屏幕时间；今日任务完成率不受影响。"
                        else "孩子可以自由试玩，但试玩不会出现在记录里，也不计入今日屏幕时间。",
                        fontSize = 11.sp, color = Color(0xFF9E9E9E),
                    )
                }
            }

            if (plans.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.width(300.dp).fillMaxHeight()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("学习计划", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                        plans.forEach { p ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontSize = 14.sp, color = Color(0xFF4E342E), maxLines = 1)
                                    Text(
                                        if (p.paused) "已暂停 · 不安排新任务" else "进行中",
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
                            fontSize = 11.sp,
                            color = Color(0xFF9E9E9E),
                        )
                    }
                }
            }

            todayTasks.forEach { t ->
                Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.width(230.dp).fillMaxHeight()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("今日任务", fontSize = 11.sp, color = Color(0xFF9E9E9E))
                        Text(t.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4E342E), maxLines = 2)
                        Text(
                            "${t.typeLabel} · ${statusText(t.status)}" + if (t.locked) " · 未解锁" else "",
                            fontSize = 12.sp, color = Color(0xFF9E9E9E),
                        )
                        Spacer(Modifier.weight(1f))
                        if (t.status == "AVAILABLE" || t.status == "IN_PROGRESS") {
                            TextButton(onClick = { onSkipTask(t.id) }) {
                                Text("跳过这个任务", fontSize = 13.sp, color = Color(0xFF8D6E63))
                            }
                        }
                    }
                }
            }

            packageProgress.forEach { p ->
                Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.width(220.dp).fillMaxHeight()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("资源包进度", fontSize = 11.sp, color = Color(0xFF9E9E9E))
                        Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4E342E), maxLines = 2)
                        Text(
                            if (p.total > 0) "${p.completed}/${p.total}" else "—",
                            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen,
                        )
                        LinearProgressIndicator(
                            progress = { if (p.total > 0) (p.completed.toFloat() / p.total).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth(),
                            color = Sprout,
                            trackColor = Color(0xFFE8F5E9),
                        )
                    }
                }
            }

            if (shown.isEmpty()) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFFFF8E1), modifier = Modifier.width(260.dp).fillMaxHeight()) {
                    Text(
                        if (onlyPlan) "还没有计划任务的完成记录，完成一次今日任务后就会出现在这里。"
                        else "还没有完成记录，完成一次活动后就会出现在这里。",
                        fontSize = 13.sp, color = Color(0xFF8D6E63), modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                shown.forEach { r ->
                    Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.width(210.dp).fillMaxHeight()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (r.freePlay) "自由练习" else "完成记录",
                                fontSize = 11.sp,
                                color = if (r.freePlay) Color(0xFF558B2F) else Color(0xFF9E9E9E),
                            )
                            Text(r.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4E342E), maxLines = 2)
                            Text(r.timeLabel, fontSize = 12.sp, color = Color(0xFF9E9E9E))
                            Spacer(Modifier.weight(1f))
                            Text(r.scoreLabel, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupTab(
    message: String?,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onExportReport: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFEEEEEE)))
    Text("学习报告", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    Text("导出当前孩子的学习记录（任务、得分、时间），CSV 可直接用 Excel / WPS 打开。", fontSize = 13.sp, color = Color(0xFF8D8D8D))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onExportReport,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D4C41)),
        ) {
            Text("导出学习报告 CSV")
        }
    }
    }
}

@Composable
private fun AboutTab(packages: List<ParentPackageUi>) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text("关于", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
    Text("小芽成长 · 儿童教育平台（本地化，无后端）", fontSize = 14.sp, color = Color(0xFF6D6D6D))
    Text("资源与软件分离：教学内容来自可导入的资源包，全部离线运行。", fontSize = 13.sp, color = Color(0xFF8D8D8D))
    Text("已安装资源包 ${packages.size} 个", fontSize = 13.sp, color = Color(0xFF8D8D8D))
    }
}

@Composable
private fun ResourceTab(
    packages: List<ParentPackageUi>,
    importing: Boolean,
    message: String?,
    onImportClick: () -> Unit,
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("资源管理", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
                Text("导入内容资源包（.zip），离线可用", fontSize = 13.sp, color = Color(0xFF8D8D8D))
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
            Row(
                Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                packages.forEach { p ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.width(260.dp).fillMaxHeight(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("📦", fontSize = 28.sp)
                            Text(p.packageName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen, maxLines = 2)
                            Text("${p.packageCode} · v${p.version}", fontSize = 12.sp, color = Color(0xFF9E9E9E))
                            Spacer(Modifier.weight(1f))
                            Text(p.installedAt?.let { formatDate(it) } ?: "", fontSize = 12.sp, color = Color(0xFF9E9E9E))
                        }
                    }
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

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("孩子管理", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            Text("为每个孩子建立独立的学习档案", fontSize = 13.sp, color = Color(0xFF8D8D8D))
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("选个头像", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = DeepGreen)
            AVATAR_KEYS.forEach { key ->
                val selected = key == avatar
                Surface(
                    onClick = { avatar = if (selected) null else key },
                    shape = CircleShape,
                    color = if (selected) Color(0xFFFFF6DA) else Color.White,
                    border = if (selected) BorderStroke(2.dp, Sprout) else BorderStroke(1.dp, Color(0xFFEDEDED)),
                    modifier = Modifier.size(48.dp),
                ) {
                    avatarRes(key)?.let {
                        Image(painter = painterResource(it), contentDescription = key, modifier = Modifier.padding(5.dp))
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

        Row(
            Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            children.forEach { c ->
                val active = c.profileId == activeProfileId
                Surface(
                    onClick = { onSelectChild(c.profileId) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) Color(0xFFF1F8E9) else Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.width(190.dp).fillMaxHeight(),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val res = avatarRes(c.avatarKey)
                        if (res != null) {
                            Image(
                                painter = painterResource(res),
                                contentDescription = null,
                                modifier = Modifier.size(56.dp).clip(CircleShape),
                            )
                        }
                        Text(c.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DeepGreen, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (active) "当前使用" else "点击切换",
                            fontSize = 13.sp,
                            color = if (active) DeepGreen else Color(0xFF9E9E9E),
                        )
                    }
                }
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
