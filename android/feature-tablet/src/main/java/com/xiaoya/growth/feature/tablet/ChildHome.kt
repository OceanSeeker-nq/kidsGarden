package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
private val Brown = Color(0xFF4E342E)
private val SoftText = Color(0xFF9E9E9E)
private val Track = Color(0xFFEDE3CD)

/** 首页一张模块卡 = 一个资源包（内容由包决定，平台只按模块排版）。 */
private data class HomeModule(
    val code: String,
    val name: String,
    val accent: Color,
    val cover: String?,
    val primary: String,
    val secondary: String,
    val badge: String,
    val tasks: List<TodayTask> = emptyList(),
    val activities: List<DiscoverActivity> = emptyList(),
) {
    val itemCount: Int get() = tasks.size + activities.size
    val done: Int get() = tasks.count { it.status == "COMPLETED" }
    val nextTask: TodayTask? get() = tasks.firstOrNull { !it.locked && it.status != "COMPLETED" }
}

/** 卡片配色（固定调色板，按模块顺序取，内容不可改）。 */
private val CardPalette = listOf(
    Color(0xFF7BC043),
    Color(0xFF33B5A5),
    Color(0xFF4F63D2),
    Color(0xFF49A7E2),
    Color(0xFFE0704F),
    Color(0xFF9B6BD6),
)

/** 3D 卡片底边比卡面深一档，做出厚度。 */
private fun Color.edgeColor(): Color = Color(red * 0.72f, green * 0.72f, blue * 0.72f, alpha)

/**
 * 儿童端首页（手机 / 平板通用，强制横屏沉浸，单屏到底，无纵向滚动）。
 *
 * 结构（对齐设计稿）：
 *   顶栏：头像 + 名字 + Level 徽标 ｜ 中间 Today/探索 胶囊切换 ｜ 右侧 搜索 / 家长
 *   今日：Today 一行（今日进度 + 进度条） + 模块卡横排
 *   探索：探索 一行（包数/活动数） + 模块卡横排（高度与今日相近，少进度条、多活动数）
 *   点卡片标题/卡面 → 模块详情页（同样横排的 3D 小卡，一项一张）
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
    var openedCode by remember { mutableStateOf<String?>(null) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Cream)) {
        val s = (maxHeight.value / 460f).coerceIn(0.6f, 1.4f)
        val pad = (24 * s).dp
        val gap = (16 * s).dp

        val todayModules = remember(tasks, packs) { buildTodayModules(tasks, packs) }
        val exploreModules = remember(packs) { buildExploreModules(packs) }
        val opened = (todayModules + exploreModules).firstOrNull { it.code == openedCode }

        if (opened != null) {
            ModuleDetail(
                module = opened,
                s = s,
                gap = gap,
                onBack = { openedCode = null },
                onTaskClick = onTaskClick,
                onFreePlay = onFreePlay,
            )
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = pad, vertical = (12 * s).dp),
                verticalArrangement = Arrangement.spacedBy((10 * s).dp),
            ) {
                TopBar(
                    childName = childName,
                    avatarKey = avatarKey,
                    s = s,
                    tab = tab,
                    onTab = { tab = it },
                    onParentEntry = onParentEntry,
                )
                if (tab == 0) {
                    TodaySection(
                        modules = todayModules,
                        tasks = tasks,
                        s = s,
                        gap = gap,
                        onOpen = { openedCode = it.code },
                        onQuickStart = { onTaskClick(it) },
                    )
                } else {
                    ExploreSection(
                        modules = exploreModules,
                        s = s,
                        gap = gap,
                        onOpen = { openedCode = it.code },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 顶栏

@Composable
private fun TopBar(
    childName: String,
    avatarKey: String?,
    s: Float,
    tab: Int,
    onTab: (Int) -> Unit,
    onParentEntry: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AvatarBadge(avatarKey, (48 * s).dp)
        Spacer(Modifier.width((8 * s).dp))
        Column(verticalArrangement = Arrangement.spacedBy((3 * s).dp)) {
            Text(
                childName,
                fontSize = (19 * s).sp,
                fontWeight = FontWeight.Black,
                color = Brown,
                maxLines = 1,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy((6 * s).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = Color(0xFF8BC34A)) {
                    Text(
                        "Level 1",
                        fontSize = (10 * s).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = (8 * s).dp, vertical = (1 * s).dp),
                    )
                }
                Text("⭐", fontSize = (13 * s).sp)
                Text("💠", fontSize = (13 * s).sp)
            }
        }

        Spacer(Modifier.weight(1f))
        Segmented(tab, s, onTab)
        Spacer(Modifier.weight(1f))

        CircleIcon("🔍", s, onClick = null)
        Spacer(Modifier.width((4 * s).dp))
        Text("搜索", fontSize = (11 * s).sp, color = Color(0xFF5A5A5A))
        Spacer(Modifier.width((14 * s).dp))
        CircleIcon("👨‍👩‍👧", s, onClick = onParentEntry)
        Spacer(Modifier.width((4 * s).dp))
        Text("家长", fontSize = (11 * s).sp, color = Color(0xFF5A5A5A))
    }
}

@Composable
private fun CircleIcon(emoji: String, s: Float, onClick: (() -> Unit)?) {
    val modifier = Modifier.size((32 * s).dp)
    if (onClick == null) {
        Surface(shape = CircleShape, color = Color.White, shadowElevation = (2 * s).dp, modifier = modifier) {
            Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = (15 * s).sp) }
        }
    } else {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.White,
            shadowElevation = (2 * s).dp,
            modifier = modifier,
        ) {
            Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = (15 * s).sp) }
        }
    }
}

@Composable
private fun Segmented(tab: Int, s: Float, onTab: (Int) -> Unit) {
    Surface(
        shape = CircleShape,
        color = Color(0xFFF6F0E4),
        shadowElevation = (5 * s).dp,
    ) {
        Row(Modifier.padding((4 * s).dp), horizontalArrangement = Arrangement.spacedBy((2 * s).dp)) {
            SegItem("🥕", "Today", tab == 0, s) { onTab(0) }
            SegItem("🐟", "探索", tab == 1, s) { onTab(1) }
        }
    }
}

@Composable
private fun SegItem(emoji: String, label: String, active: Boolean, s: Float, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) Color.White else Color.Transparent,
        shadowElevation = if (active) (3 * s).dp else 0.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy((8 * s).dp),
            modifier = Modifier.padding(horizontal = (28 * s).dp, vertical = (9 * s).dp),
        ) {
            Text(emoji, fontSize = (19 * s).sp)
            Text(
                label,
                fontSize = (17 * s).sp,
                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                color = if (active) Brown else Color(0xFF7A7A7A),
            )
        }
    }
}

// ---------------------------------------------------------------- 今日 / 探索

@Composable
private fun ColumnScope.TodaySection(
    modules: List<HomeModule>,
    tasks: List<TodayTask>,
    s: Float,
    gap: Dp,
    onOpen: (HomeModule) -> Unit,
    onQuickStart: (TodayTask) -> Unit,
) {
    val total = tasks.size
    val done = tasks.count { it.status == "COMPLETED" }
    val pct = if (total > 0) (done * 100 / total) else 0

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Today", fontSize = (21 * s).sp, fontWeight = FontWeight.Black, color = Brown)
        Spacer(Modifier.width((10 * s).dp))
        Text(
            if (total > 0) "今日已完成 $done/$total 项" else "今天还没有安排任务",
            fontSize = (12 * s).sp,
            color = Color(0xFF6D6D6D),
            maxLines = 1,
        )
        Spacer(Modifier.width((12 * s).dp))
        LinearProgressIndicator(
            progress = { if (total > 0) done.toFloat() / total else 0f },
            modifier = Modifier.width((120 * s).dp).height((6 * s).dp).clip(RoundedCornerShape(4.dp)),
            color = Color(0xFF8BC34A),
            trackColor = Track,
        )
        Spacer(Modifier.width((6 * s).dp))
        Text("$pct%", fontSize = (12 * s).sp, color = Color(0xFF6D6D6D))
    }

    ModuleRow(
        modules = modules,
        s = s,
        gap = gap,
        emptyHint = "今天还没有任务，去「探索」里看看内容吧",
        onOpen = onOpen,
        onQuickStart = onQuickStart,
    )
}

@Composable
private fun ColumnScope.ExploreSection(
    modules: List<HomeModule>,
    s: Float,
    gap: Dp,
    onOpen: (HomeModule) -> Unit,
) {
    val activityCount = modules.sumOf { it.itemCount }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("探索", fontSize = (21 * s).sp, fontWeight = FontWeight.Black, color = Brown)
        Spacer(Modifier.width((10 * s).dp))
        Text(
            "共 ${modules.size} 个内容包 · $activityCount 个活动",
            fontSize = (12 * s).sp,
            color = Color(0xFF6D6D6D),
            maxLines = 1,
        )
    }

    ModuleRow(
        modules = modules,
        s = s,
        gap = gap,
        emptyHint = "还没有内容包，请家长在「家长 → 资源管理」里导入",
        onOpen = onOpen,
        onQuickStart = null,
    )
}

@Composable
private fun ColumnScope.ModuleRow(
    modules: List<HomeModule>,
    s: Float,
    gap: Dp,
    emptyHint: String,
    onOpen: (HomeModule) -> Unit,
    onQuickStart: ((TodayTask) -> Unit)?,
) {
    Box(Modifier.fillMaxWidth().weight(1f)) {
        if (modules.isEmpty()) {
            Surface(
                shape = RoundedCornerShape((22 * s).dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth().align(Alignment.Center),
            ) {
                Text(
                    emptyHint,
                    fontSize = (14 * s).sp,
                    color = SoftText,
                    modifier = Modifier.padding((22 * s).dp),
                )
            }
            return@Box
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // 设计稿卡宽:卡高 ≈ 1.11:1，一屏露出约 3.45 张。
            val byWidth = (maxWidth - gap * 3) / 3.45f
            val byHeight = maxHeight / 1.11f
            val cardW = if (byWidth < byHeight) byWidth else byHeight
            val cardH = cardW / 1.11f
            Row(
                Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.Top,
            ) {
                modules.forEach { m ->
                    ModuleCard3D(
                        module = m,
                        s = s,
                        modifier = Modifier.width(cardW).height(cardH),
                        onOpen = { onOpen(m) },
                        onQuickStart = onQuickStart?.let { cb -> { m.nextTask?.let { cb(it) } } },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 3D 卡片

@Composable
private fun ModuleCard3D(
    module: HomeModule,
    s: Float,
    modifier: Modifier,
    onOpen: () -> Unit,
    onQuickStart: (() -> Unit)?,
) {
    BoxWithConstraints(modifier.clickable(onClick = onOpen)) {
        // 卡内一切尺寸按卡宽换算（设计稿卡宽 ≈300dp 为基准），换屏幕不变形。
        val cs = (maxWidth.value / 300f).coerceIn(0.62f, 1.9f)
        val shape = RoundedCornerShape((20 * cs).dp)
        val depth = (9 * cs).dp
        // 底层：深一档同色，露出底边形成 3D 厚度
        Box(Modifier.matchParentSize().clip(shape).background(module.accent.edgeColor()))
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().padding(bottom = depth).clip(shape)
                .background(module.accent)
                .padding(horizontal = (14 * cs).dp, vertical = (12 * cs).dp),
            verticalArrangement = Arrangement.spacedBy((7 * cs).dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    module.name,
                    fontSize = (20 * cs).sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                Text("›", fontSize = (24 * cs).sp, fontWeight = FontWeight.Bold, color = Color.White)
            }

            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((14 * cs).dp))
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                val cover = module.cover
                if (cover != null) {
                    AsyncImage(
                        model = File(cover),
                        contentDescription = module.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(module.badge, fontSize = (46 * cs).sp)
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((1 * cs).dp)) {
                    Text(
                        module.primary,
                        fontSize = (16 * cs).sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        module.secondary,
                        fontSize = (12 * cs).sp,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width((6 * cs).dp))
                Surface(
                    onClick = { onQuickStart?.invoke() ?: onOpen() },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.26f),
                    modifier = Modifier.size((40 * cs).dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(module.badge, fontSize = (18 * cs).sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 模块详情

@Composable
private fun ModuleDetail(
    module: HomeModule,
    s: Float,
    gap: Dp,
    onBack: () -> Unit,
    onTaskClick: (TodayTask) -> Unit,
    onFreePlay: (DiscoverActivity) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = (24 * s).dp, vertical = (12 * s).dp),
        verticalArrangement = Arrangement.spacedBy((10 * s).dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White,
                shadowElevation = (2 * s).dp,
                modifier = Modifier.size((38 * s).dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("←", fontSize = (18 * s).sp, fontWeight = FontWeight.Bold, color = Brown)
                }
            }
            Spacer(Modifier.width((10 * s).dp))
            Column(Modifier.weight(1f)) {
                Text(
                    module.name,
                    fontSize = (22 * s).sp,
                    fontWeight = FontWeight.Black,
                    color = Brown,
                    maxLines = 1,
                )
                Text(
                    if (module.tasks.isNotEmpty()) {
                        "今日 ${module.tasks.size} 项 · 已完成 ${module.done} 项"
                    } else {
                        "${module.activities.size} 个活动 · 随便玩，不计成绩"
                    },
                    fontSize = (11 * s).sp,
                    color = SoftText,
                )
            }
            Text(module.badge, fontSize = (20 * s).sp)
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (module.itemCount == 0) {
                Surface(
                    shape = RoundedCornerShape((20 * s).dp),
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                ) {
                    Text(
                        "这个模块还没有可玩的内容。",
                        fontSize = (14 * s).sp,
                        color = SoftText,
                        modifier = Modifier.padding((20 * s).dp),
                    )
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 详情项卡：宽:高 ≈ 1:1.22，一屏约 4.2 张
                    val byWidth = (maxWidth - gap * 3) / 4.2f
                    val byHeight = maxHeight / 1.22f
                    val cardW = if (byWidth < byHeight) byWidth else byHeight
                    val cardH = cardW * 1.22f
                    Row(
                        Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (module.tasks.isNotEmpty()) {
                            module.tasks.forEach { t ->
                                ItemCard3D(
                                    title = t.title,
                                    typeLabel = ActivityStyles.labelOf(t.activityType),
                                    emoji = ActivityStyles.emojiOf(t.activityType),
                                    accent = ActivityStyles.of(t.activityType).accent,
                                    cover = t.coverPath,
                                    statusLabel = when {
                                        t.status == "COMPLETED" -> "已完成 ✓"
                                        t.locked -> "未解锁 🔒"
                                        else -> "开始 ▶"
                                    },
                                    s = s,
                                    modifier = Modifier.width(cardW).height(cardH),
                                    onClick = { if (!t.locked) onTaskClick(t) },
                                )
                            }
                        } else {
                            module.activities.forEach { a ->
                                ItemCard3D(
                                    title = a.title,
                                    typeLabel = a.typeLabel,
                                    emoji = a.emoji,
                                    accent = ActivityStyles.of(a.activityType).accent,
                                    cover = a.coverPath,
                                    statusLabel = "试玩 ▶",
                                    s = s,
                                    modifier = Modifier.width(cardW).height(cardH),
                                    onClick = { onFreePlay(a) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemCard3D(
    title: String,
    typeLabel: String,
    emoji: String,
    accent: Color,
    cover: String?,
    statusLabel: String,
    s: Float,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    BoxWithConstraints(modifier.clickable(onClick = onClick)) {
        // 项卡内部也按卡宽换算（基准 190dp），保证任何屏幕上图文比例一致。
        val cs = (maxWidth.value / 190f).coerceIn(0.6f, 2.0f)
        val shape = RoundedCornerShape((18 * cs).dp)
        val depth = (7 * cs).dp
        Box(Modifier.matchParentSize().clip(shape).background(accent.edgeColor()))
        Column(
            Modifier.fillMaxWidth().fillMaxHeight().padding(bottom = depth).clip(shape)
                .background(Color.White)
                .padding((11 * cs).dp),
            verticalArrangement = Arrangement.spacedBy((7 * cs).dp),
        ) {
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((13 * cs).dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = File(cover),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(emoji, fontSize = (34 * cs).sp)
                }
            }
            Text(
                title,
                fontSize = (13 * cs).sp,
                fontWeight = FontWeight.Bold,
                color = Brown,
                maxLines = 2,
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$emoji $typeLabel", fontSize = (10 * cs).sp, color = SoftText, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.14f)) {
                    Text(
                        statusLabel,
                        fontSize = (10 * cs).sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = (7 * cs).dp, vertical = (2 * cs).dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 头像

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

// ---------------------------------------------------------------- 模块数据

/** 今日模块：只收今天有任务的包；一个包一张卡，卡面取第一项任务做缩略。 */
private fun buildTodayModules(tasks: List<TodayTask>, packs: List<DiscoverPack>): List<HomeModule> {
    val byPack = tasks.groupBy { it.packageCode ?: it.packageName ?: "module" }
    return byPack.entries.mapIndexed { index, entry ->
        val list = entry.value
        val pack = packs.firstOrNull { it.packageCode == entry.key }
        val first = list.first()
        HomeModule(
            code = entry.key,
            name = pack?.packageName ?: first.packageName ?: "学习模块",
            accent = CardPalette[index % CardPalette.size],
            cover = first.coverPath ?: pack?.cover,
            primary = list.firstOrNull { it.status != "COMPLETED" }?.title ?: "今天的都完成啦",
            secondary = "${list.size} 项 · 已完成 ${list.count { it.status == "COMPLETED" }}",
            badge = ActivityStyles.emojiOf(first.activityType),
            tasks = list,
        )
    }
}

/** 探索模块：所有已装包，包里全部活动都可试玩。 */
private fun buildExploreModules(packs: List<DiscoverPack>): List<HomeModule> =
    packs.mapIndexed { index, p ->
        val first = p.activities.firstOrNull()
        HomeModule(
            code = p.packageCode,
            name = p.packageName,
            accent = CardPalette[index % CardPalette.size],
            cover = p.cover,
            primary = first?.title ?: "暂无活动",
            secondary = "${p.activities.size} 个活动 · v${p.version}",
            badge = first?.emoji ?: "📦",
            activities = p.activities,
        )
    }
