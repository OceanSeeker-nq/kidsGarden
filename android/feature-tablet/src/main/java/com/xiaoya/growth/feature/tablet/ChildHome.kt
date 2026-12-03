package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaoya.growth.feature.parent.avatarRes
import java.io.File

private val Cream = Color(0xFFFFF9EC)
private val Sprout = Color(0xFF7CB342)
private val DeepGreen = Color(0xFF33691E)
private val Brown = Color(0xFF4E342E)
private val SoftText = Color(0xFF8D8D8D)

/**
 * 儿童端首页（手机+平板通用），按设计稿实现：
 * 顶部 头像 + 名字 + 内容标签 + Today 标题 + 完成进度；
 * 中部 平台固定卡位（看动画/磨耳朵/认单词/找一找/小测验），一种活动形态一张卡；
 * 底部 今日 / 发现 两个页签。
 * 所有块都由任务数据驱动，不绑定任何内容类型。
 */
@Composable
fun ChildHome(
    tasks: List<TodayTask>,
    onTaskClick: (TodayTask) -> Unit,
    onParentEntry: () -> Unit,
    onRetry: (TodayTask) -> Unit = {},
    allDone: Boolean = false,
    tomorrowCount: Int = 0,
    childName: String = "小朋友",
    avatarKey: String? = null,
    stageLabel: String = "",
    packs: List<DiscoverPack> = emptyList(),
    onFreePlay: (DiscoverActivity) -> Unit = {},
) {
    var tab by remember { mutableStateOf(0) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Cream)) {
        val compact = maxWidth < 600.dp
        val columns = when {
            maxWidth >= 1100.dp -> 5
            maxWidth >= 820.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        Column(Modifier.fillMaxSize().padding(bottom = if (compact) 84.dp else 96.dp)) {
            when (tab) {
                0 -> TodayContent(
                    tasks = tasks,
                    columns = columns,
                    compact = compact,
                    allDone = allDone,
                    tomorrowCount = tomorrowCount,
                    childName = childName,
                    avatarKey = avatarKey,
                    stageLabel = stageLabel,
                    onTaskClick = onTaskClick,
                    onParentEntry = onParentEntry,
                )
                else -> DiscoverContent(packs, compact, onFreePlay)
            }
        }

        BottomTabs(
            current = tab,
            onSelect = { tab = it },
            modifier = Modifier.align(Alignment.BottomCenter),
            compact = compact,
        )
    }
}

@Composable
private fun TodayContent(
    tasks: List<TodayTask>,
    columns: Int,
    compact: Boolean,
    allDone: Boolean,
    tomorrowCount: Int,
    childName: String,
    avatarKey: String?,
    stageLabel: String,
    onTaskClick: (TodayTask) -> Unit,
    onParentEntry: () -> Unit,
) {
    val done = tasks.count { it.status == "COMPLETED" }
    val total = tasks.size
    val groups = remember(tasks) {
        ActivityStyles.order.mapNotNull { type ->
            val items = tasks.filter { (it.activityType ?: "vocabulary_card") == type }
            if (items.isEmpty()) null
            else ActivityStyles.of(type).copy(
                tasks = items,
                coverPath = items.firstNotNullOfOrNull { it.coverPath },
            )
        }
    }
    val pad = if (compact) 20.dp else 32.dp
    val gap = if (compact) 14.dp else 20.dp

    Column(
        Modifier.fillMaxSize().padding(horizontal = pad, vertical = if (compact) 16.dp else 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        // 头部：头像 + 名字 + 内容标签 + 齿轮
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AvatarBadge(avatarKey, if (compact) 44.dp else 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    childName,
                    fontSize = if (compact) 20.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = Brown,
                )
                if (stageLabel.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFEFF7DC)) {
                        Text(
                            "🌱 $stageLabel",
                            fontSize = if (compact) 11.sp else 13.sp,
                            color = Color(0xFF558B2F),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Surface(
                onClick = onParentEntry,
                shape = CircleShape,
                color = Color(0xFFF0EEE4),
                modifier = Modifier.size(if (compact) 40.dp else 48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("⚙", fontSize = if (compact) 18.sp else 22.sp, color = Color(0xFF6D6D6D))
                }
            }
        }

        // Today 标题 + 完成进度
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(
                "Today",
                fontSize = if (compact) 34.sp else 52.sp,
                fontWeight = FontWeight.Black,
                color = Sprout,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "今日学习",
                fontSize = if (compact) 20.sp else 30.sp,
                fontWeight = FontWeight.Bold,
                color = Brown,
                modifier = Modifier.padding(bottom = if (compact) 6.dp else 8.dp),
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (total > 0) "已完成 $done/$total" else "今天还没有任务",
                    fontSize = if (compact) 12.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Brown,
                )
                LinearProgressIndicator(
                    progress = { if (total > 0) done.toFloat() / total else 0f },
                    modifier = Modifier.width(if (compact) 90.dp else 160.dp).height(8.dp),
                    color = Sprout,
                    trackColor = Color(0xFFEDE7D8),
                )
            }
        }

        if (allDone) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFEFF7DC), modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (tomorrowCount > 0) "🎉 今天的任务都完成啦，明天还有 $tomorrowCount 个新任务" else "🎉 今天的任务都完成啦",
                    fontSize = if (compact) 13.sp else 15.sp,
                    color = DeepGreen,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        if (groups.isEmpty()) {
            Surface(shape = RoundedCornerShape(24.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "还没有学习内容哦～请家长导入资源包后开始学习。",
                    fontSize = if (compact) 14.sp else 16.sp,
                    color = SoftText,
                    modifier = Modifier.padding(if (compact) 20.dp else 28.dp),
                )
            }
        } else {
            groups.chunked(columns).forEach { rowGroups ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
                    rowGroups.forEach { g ->
                        GroupCard(
                            group = g,
                            compact = compact,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val target = g.next ?: g.tasks.firstOrNull()
                                target?.let(onTaskClick)
                            },
                        )
                    }
                    repeat(columns - rowGroups.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(
    group: TodayGroup,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (compact) 20.dp else 26.dp),
        color = group.surface,
        modifier = modifier.aspectRatio(0.78f),
    ) {
        Column(Modifier.padding(if (compact) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(group.emoji, fontSize = if (compact) 16.sp else 20.sp)
                Text(
                    group.label,
                    fontSize = if (compact) 14.sp else 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = group.accent,
                    maxLines = 1,
                )
            }

            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(if (compact) 14.dp else 18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val cover = group.coverPath
                if (cover != null) {
                    AsyncImage(
                        model = File(cover),
                        contentDescription = group.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.75f), group.surface)
                            )
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(group.emoji, fontSize = if (compact) 46.sp else 64.sp)
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.85f),
                ) {
                    Text(
                        "${group.total} 个任务",
                        fontSize = if (compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = group.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = when {
                        group.locked -> Color(0xFFE0E0E0)
                        group.allDone -> Color(0xFF66BB6A)
                        else -> group.accent
                    },
                    modifier = Modifier.size(if (compact) 34.dp else 42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            when {
                                group.locked -> "🔒"
                                group.allDone -> "✓"
                                else -> "▶"
                            },
                            fontSize = if (compact) 14.sp else 17.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** 发现页：把已装资源包平铺出来，内容由包决定，平台只排版。 */
@Composable
private fun DiscoverContent(
    packs: List<DiscoverPack>,
    compact: Boolean,
    onFreePlay: (DiscoverActivity) -> Unit = {},
) {
    var openedCode by remember { mutableStateOf<String?>(null) }
    val opened = packs.firstOrNull { it.packageCode == openedCode }
    if (opened != null) {
        PackDetail(opened, compact, onFreePlay) { openedCode = null }
        return
    }
    val pad = if (compact) 20.dp else 32.dp
    Column(
        Modifier.fillMaxSize().padding(horizontal = pad, vertical = if (compact) 16.dp else 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 20.dp),
    ) {
        Text("发现", fontSize = if (compact) 30.sp else 44.sp, fontWeight = FontWeight.Black, color = Sprout)
        Text(
            "已安装的内容都在这里，换一个资源包，界面上的内容就会变。",
            fontSize = if (compact) 12.sp else 14.sp,
            color = SoftText,
        )
        if (packs.isEmpty()) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "还没有内容包，请家长在「资源管理」里导入。",
                    fontSize = 14.sp,
                    color = SoftText,
                    modifier = Modifier.padding(20.dp),
                )
            }
            return
        }
        val perRow = if (compact) 1 else 2
        packs.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { p ->
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        modifier = Modifier.weight(1f).clickable { openedCode = p.packageCode },
                    ) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(if (compact) 64.dp else 84.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFF1F8E9)),
                                contentAlignment = Alignment.Center,
                            ) {
                                val cover = p.cover
                                if (cover != null) {
                                    AsyncImage(
                                        model = File(cover),
                                        contentDescription = p.packageName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text("📦", fontSize = 28.sp)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    p.packageName,
                                    fontSize = if (compact) 15.sp else 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Brown,
                                    maxLines = 1,
                                )
                                Text("v${p.version}", fontSize = 11.sp, color = SoftText)
                                Text(
                                    if (p.taskCount > 0) "${p.taskCount} 个活动 · 点开试玩" else "内容包",
                                    fontSize = 11.sp,
                                    color = Sprout,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 包内活动列表：点一张卡就能玩，不占今日任务、不计成绩（平台只提供播放/作答能力）。 */
@Composable
private fun PackDetail(
    pack: DiscoverPack,
    compact: Boolean,
    onFreePlay: (DiscoverActivity) -> Unit,
    onBack: () -> Unit,
) {
    val pad = if (compact) 20.dp else 32.dp
    Column(
        Modifier.fillMaxSize().padding(horizontal = pad, vertical = if (compact) 16.dp else 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(if (compact) 40.dp else 46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("←", fontSize = 20.sp, color = Brown, fontWeight = FontWeight.Bold)
                }
            }
            Column {
                Text(
                    pack.packageName,
                    fontSize = if (compact) 22.sp else 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Brown,
                    maxLines = 1,
                )
                Text(
                    "v${pack.version} · ${pack.activities.size} 个活动 · 随便玩，不计成绩",
                    fontSize = 12.sp,
                    color = SoftText,
                )
            }
        }
        if (pack.activities.isEmpty()) {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "这个包还没有可玩的活动。",
                    fontSize = 14.sp,
                    color = SoftText,
                    modifier = Modifier.padding(20.dp),
                )
            }
            return
        }
        val perRow = if (compact) 2 else 3
        pack.activities.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { a ->
                    ActivityCard(a, compact, Modifier.weight(1f)) { onFreePlay(a) }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ActivityCard(
    a: DiscoverActivity,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val style = ActivityStyles.of(a.activityType)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = style.surface,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            Modifier.padding(if (compact) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height(if (compact) 84.dp else 118.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                val cover = a.coverPath
                if (cover != null) {
                    AsyncImage(
                        model = File(cover),
                        contentDescription = a.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(a.emoji, fontSize = if (compact) 30.sp else 38.sp)
                }
            }
            Text(
                a.title,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                color = style.accent,
                maxLines = 2,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${a.emoji} ${a.typeLabel}", fontSize = 11.sp, color = SoftText)
                Text("试玩 ▶", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = style.accent)
            }
        }
    }
}

@Composable
private fun AvatarBadge(avatarKey: String?, size: androidx.compose.ui.unit.Dp) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(2.dp, Color(0xFFE8DFC8)),
        modifier = Modifier.size(size),
    ) {
        val res = avatarRes(avatarKey)
        if (res != null) {
            Image(
                painter = painterResource(res),
                contentDescription = "头像",
                modifier = Modifier.padding(4.dp).clip(CircleShape),
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text("🌱", fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun BottomTabs(
    current: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 10.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = if (compact) 10.dp else 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("🌱", "今日", current == 0, compact) { onSelect(0) }
            TabItem("🔍", "发现", current == 1, compact) { onSelect(1) }
        }
    }
}

@Composable
private fun TabItem(emoji: String, label: String, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = Color.Transparent) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp),
        ) {
            Text(emoji, fontSize = if (compact) 18.sp else 22.sp)
            Text(
                label,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) Sprout else Color(0xFF9E9E9E),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(3.dp))
            Box(
                Modifier
                    .width(if (selected) 22.dp else 0.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (selected) Sprout else Color.Transparent)
            )
        }
    }
}
