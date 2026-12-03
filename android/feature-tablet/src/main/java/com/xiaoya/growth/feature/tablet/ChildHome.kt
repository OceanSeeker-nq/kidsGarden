package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.Dp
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
 * 儿童端首页（手机 / 平板通用，强制横屏沉浸）。
 *
 * 版式固定，单屏到底、**没有任何纵向滚动**：
 *   头部（头像 + 名字 + 内容标签 + 齿轮）
 *   标题行（Today 今日学习 + 已完成 x/y + 进度条）
 *   卡位区（占满剩余高度，卡片多了就**横向滚动**）
 *   底部页签（今日 / 发现）
 * 尺寸全部按可用高度换算（scale），手机横屏 / 平板 / 大屏共用同一套比例。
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
        val s = (maxHeight.value / 460f).coerceIn(0.6f, 1.35f)
        val pad = (22 * s).dp
        val gap = (16 * s).dp

        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = pad, vertical = (12 * s).dp)) {
                if (tab == 0) {
                    TodayContent(
                        tasks = tasks,
                        s = s,
                        gap = gap,
                        allDone = allDone,
                        tomorrowCount = tomorrowCount,
                        childName = childName,
                        avatarKey = avatarKey,
                        stageLabel = stageLabel,
                        onTaskClick = onTaskClick,
                        onParentEntry = onParentEntry,
                    )
                } else {
                    DiscoverContent(packs, s, gap, onFreePlay)
                }
            }
            BottomTabs(current = tab, onSelect = { tab = it }, s = s)
        }
    }
}

@Composable
private fun TodayContent(
    tasks: List<TodayTask>,
    s: Float,
    gap: Dp,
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

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy((10 * s).dp)) {
        // 头部：头像 + 名字 + 内容标签 + 齿轮
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AvatarBadge(avatarKey, (52 * s).dp)
            Spacer(Modifier.width((10 * s).dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((3 * s).dp)) {
                Text(childName, fontSize = (24 * s).sp, fontWeight = FontWeight.Bold, color = Brown, maxLines = 1)
                if (stageLabel.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFEFF7DC)) {
                        Text(
                            "🌱 $stageLabel",
                            fontSize = (12 * s).sp,
                            color = Color(0xFF558B2F),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = (10 * s).dp, vertical = (3 * s).dp),
                        )
                    }
                }
            }
            Surface(
                onClick = onParentEntry,
                shape = CircleShape,
                color = Color(0xFFF0EEE4),
                modifier = Modifier.size((44 * s).dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("⚙", fontSize = (20 * s).sp, color = Color(0xFF6D6D6D))
                }
            }
        }

        // 标题行：Today 今日学习 + 完成进度
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today", fontSize = (44 * s).sp, fontWeight = FontWeight.Black, color = Sprout)
            Spacer(Modifier.width((8 * s).dp))
            Text(
                "今日学习",
                fontSize = (24 * s).sp,
                fontWeight = FontWeight.Bold,
                color = Brown,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy((4 * s).dp)) {
                Text(
                    when {
                        total == 0 -> "今天还没有任务"
                        allDone && tomorrowCount > 0 -> "🎉 全部完成 · 明天还有 $tomorrowCount 个"
                        allDone -> "🎉 今天的任务都完成啦"
                        else -> "已完成 $done/$total"
                    },
                    fontSize = (13 * s).sp,
                    fontWeight = FontWeight.Bold,
                    color = if (allDone) DeepGreen else Brown,
                    maxLines = 1,
                )
                LinearProgressIndicator(
                    progress = { if (total > 0) done.toFloat() / total else 0f },
                    modifier = Modifier.width((150 * s).dp).height((7 * s).dp).clip(RoundedCornerShape(4.dp)),
                    color = Sprout,
                    trackColor = Color(0xFFEDE7D8),
                )
            }
            Spacer(Modifier.width((8 * s).dp))
            Text("☀️", fontSize = (22 * s).sp)
        }

        // 卡位区：占满剩余高度，横向滚动，绝不纵向滚动
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (groups.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape((22 * s).dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                ) {
                    Text(
                        "还没有学习内容哦～请家长点右上角 ⚙ 导入资源包。",
                        fontSize = (15 * s).sp,
                        color = SoftText,
                        modifier = Modifier.padding((24 * s).dp),
                    )
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 设计稿：正在学的那张卡有绿色描边 + 抬升，指引孩子从哪开始。
                    val currentGroup = groups.firstOrNull { !it.allDone && !it.locked }
                    val visible = groups.size.coerceAtMost(4)
                    val byWidth = (maxWidth - gap * (visible - 1)) / visible
                    val byHeight = maxHeight * 0.78f
                    val cardWidth = if (byWidth < byHeight) byWidth else byHeight
                    val fits = cardWidth * groups.size + gap * (groups.size - 1) <= maxWidth
                    Row(
                        Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(
                            gap,
                            if (fits) Alignment.CenterHorizontally else Alignment.Start,
                        ),
                    ) {
                        groups.forEach { g ->
                            GroupCard(
                                group = g,
                                s = s,
                                modifier = Modifier.width(cardWidth).fillMaxHeight(),
                                isCurrent = g == currentGroup,
                                onClick = { (g.next ?: g.tasks.firstOrNull())?.let(onTaskClick) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCard(
    group: TodayGroup,
    s: Float,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape((24 * s).dp),
        color = group.surface,
        border = if (isCurrent) {
            androidx.compose.foundation.BorderStroke((3 * s).dp.coerceAtLeast(2.dp), Sprout)
        } else {
            null
        },
        shadowElevation = if (isCurrent) (10 * s).dp else (2 * s).dp,
        modifier = modifier,
    ) {
        Column(
            Modifier.padding((12 * s).dp),
            verticalArrangement = Arrangement.spacedBy((8 * s).dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(group.emoji, fontSize = (18 * s).sp)
                Spacer(Modifier.width((6 * s).dp))
                Text(
                    group.label,
                    fontSize = (17 * s).sp,
                    fontWeight = FontWeight.Bold,
                    color = group.accent,
                    maxLines = 1,
                )
            }

            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((16 * s).dp)),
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
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.75f), group.surface))
                        ),
                        contentAlignment = Alignment.Center,
                    ) { Text(group.emoji, fontSize = (52 * s).sp) }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = RoundedCornerShape(20.dp), color = Color.White.copy(alpha = 0.85f)) {
                    Text(
                        "${group.total} 个任务" + if (group.allDone) " ✓" else "",
                        fontSize = (12 * s).sp,
                        fontWeight = FontWeight.Bold,
                        color = group.accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = (10 * s).dp, vertical = (4 * s).dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = when {
                        group.locked -> Color(0xFFE0E0E0)
                        group.allDone -> Color(0xFF66BB6A)
                        else -> group.accent
                    },
                    modifier = Modifier.size((38 * s).dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            when {
                                group.locked -> "🔒"
                                group.allDone -> "✓"
                                else -> "▶"
                            },
                            fontSize = (15 * s).sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** 发现页：已装资源包横排，点开进包内活动（同样横排）。内容多只横向滚动。 */
@Composable
private fun DiscoverContent(
    packs: List<DiscoverPack>,
    s: Float,
    gap: Dp,
    onFreePlay: (DiscoverActivity) -> Unit,
) {
    var openedCode by remember { mutableStateOf<String?>(null) }
    val opened = packs.firstOrNull { it.packageCode == openedCode }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy((10 * s).dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (opened != null) {
                Surface(
                    onClick = { openedCode = null },
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.size((44 * s).dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("←", fontSize = (20 * s).sp, color = Brown, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width((12 * s).dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    opened?.packageName ?: "发现",
                    fontSize = (34 * s).sp,
                    fontWeight = FontWeight.Black,
                    color = if (opened != null) Brown else Sprout,
                    maxLines = 1,
                )
                Text(
                    if (opened != null) "v${opened.version} · ${opened.activities.size} 个活动 · 随便玩，不计成绩"
                    else "已安装的内容都在这里，换一个资源包，界面内容就会变。",
                    fontSize = (12 * s).sp,
                    color = SoftText,
                    maxLines = 1,
                )
            }
        }

        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            when {
                opened != null && opened.activities.isEmpty() -> EmptyHint("这个包还没有可玩的活动。", s)
                opened == null && packs.isEmpty() -> EmptyHint("还没有内容包，请家长点右上角 ⚙ 导入。", s)
                else -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val items = opened?.activities
                    val count = items?.size ?: packs.size
                    val ratio = if (items != null) 0.8f else 1.15f
                    val visible = count.coerceAtMost(if (items != null) 4 else 3)
                    val byWidth = (maxWidth - gap * (visible - 1)) / visible
                    val byHeight = maxHeight * ratio
                    val cardWidth = if (byWidth < byHeight) byWidth else byHeight
                    val fits = cardWidth * count + gap * (count - 1) <= maxWidth
                    Row(
                        Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(
                            gap,
                            if (fits) Alignment.CenterHorizontally else Alignment.Start,
                        ),
                    ) {
                        if (items != null) {
                            items.forEach { a ->
                                ActivityCard(a, s, Modifier.width(cardWidth).fillMaxHeight()) { onFreePlay(a) }
                            }
                        } else {
                            packs.forEach { p ->
                                PackCard(p, s, Modifier.width(cardWidth).fillMaxHeight()) { openedCode = p.packageCode }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String, s: Float) {
    Surface(
        shape = RoundedCornerShape((20 * s).dp),
        color = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(text, fontSize = (14 * s).sp, color = SoftText, modifier = Modifier.padding((22 * s).dp))
    }
}

@Composable
private fun PackCard(p: DiscoverPack, s: Float, modifier: Modifier, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape((24 * s).dp), color = Color.White, modifier = modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding((12 * s).dp), verticalArrangement = Arrangement.spacedBy((8 * s).dp)) {
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((16 * s).dp))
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
                    Text("📦", fontSize = (44 * s).sp)
                }
            }
            Text(p.packageName, fontSize = (17 * s).sp, fontWeight = FontWeight.Bold, color = Brown, maxLines = 1)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("v${p.version}", fontSize = (11 * s).sp, color = SoftText)
                Text(
                    if (p.taskCount > 0) "${p.taskCount} 个活动 ▶" else "内容包",
                    fontSize = (12 * s).sp,
                    color = Sprout,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ActivityCard(a: DiscoverActivity, s: Float, modifier: Modifier, onClick: () -> Unit) {
    val style = ActivityStyles.of(a.activityType)
    Surface(shape = RoundedCornerShape((22 * s).dp), color = style.surface, modifier = modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding((12 * s).dp), verticalArrangement = Arrangement.spacedBy((8 * s).dp)) {
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((14 * s).dp))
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
                    Text(a.emoji, fontSize = (40 * s).sp)
                }
            }
            Text(a.title, fontSize = (15 * s).sp, fontWeight = FontWeight.Bold, color = style.accent, maxLines = 1)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${a.emoji} ${a.typeLabel}", fontSize = (11 * s).sp, color = SoftText, maxLines = 1)
                Text("试玩 ▶", fontSize = (12 * s).sp, fontWeight = FontWeight.Bold, color = style.accent)
            }
        }
    }
}

@Composable
private fun AvatarBadge(avatarKey: String?, size: Dp) {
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
            Box(contentAlignment = Alignment.Center) { Text("🌱", fontSize = 20.sp) }
        }
    }
}

@Composable
private fun BottomTabs(current: Int, onSelect: (Int) -> Unit, s: Float) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(topStart = (26 * s).dp, topEnd = (26 * s).dp),
        shadowElevation = 10.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = (8 * s).dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem("🌱", "今日", current == 0, s) { onSelect(0) }
            TabItem("🔍", "发现", current == 1, s) { onSelect(1) }
        }
    }
}

@Composable
private fun TabItem(emoji: String, label: String, selected: Boolean, s: Float, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(16.dp), color = Color.Transparent) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((6 * s).dp),
            modifier = Modifier.padding(horizontal = (24 * s).dp, vertical = (4 * s).dp),
        ) {
            Text(emoji, fontSize = (18 * s).sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label,
                    fontSize = (14 * s).sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) Sprout else Color(0xFF9E9E9E),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height((2 * s).dp))
                Box(
                    Modifier.width(if (selected) (22 * s).dp else 0.dp).height((3 * s).dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (selected) Sprout else Color.Transparent)
                )
            }
        }
    }
}