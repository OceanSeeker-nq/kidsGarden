package com.xiaoya.growth.feature.tablet

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.xiaoya.growth.feature.parent.avatarRes
import java.io.File

/*
 * 尺寸全部来自 Untitled.fig 的真实标注（画布 1856×768 @2x → 基准 928×384 dp）。
 * 设计标注（px → 下面代码里的 dp 数字都是 px/2）：
 *   页边距 118/2=59，右 62，上 53/2=26.5
 *   头像 97→48.5（圆角 33→16.5）；名字 fs31→15.5；Level 胶囊 92×37→46×18.5，fs20→10
 *   顶部胶囊 610×117→305×58.5，选中药丸 297×100→148.5×50，Today fs37→18.5，探索 fs34→17
 *   右侧圆钮 90→45，标签 fs26→13
 *   卡片区 y 286→143；卡片 485×435→242.5×217.5，间距 24→12，圆角 38→19
 *   卡片内：上/下留白 33.5px→16.75，标题行高 47→23.5（fs39→19.5），
 *           图 405×198→202.5×99（圆角 24→12），信息区 74→37（fs29→14.5 / fs26→13），圆钮 52→26
 * 缩放系数 k = min(屏宽/928, 屏高/384)，所有数字乘 k，换任何屏幕比例都不变。
 */

private val Cream = Color(0xFFFFF9EC)
private val Brown = Color(0xFF4E342E)
private val SoftText = Color(0xFF9E9E9E)
private val Track = Color(0xFFEDE3CD)
private val CapsuleTrack = Color(0xFFF1EADB)
private val LevelGreen = Color(0xFF8BC34A)

private const val BASE_W = 928f
private const val BASE_H = 384f

/**
 * 首页 / 模块详情的尺寸口径：把随屏幕比例变化的外边距、顶栏高度、标题间距集中算一次，
 * 各组件只消费结果，不再到处写 `(26 * k).dp`。紧凑档给手机横屏这类矮屏用（可用高度 < 420dp）。
 */
internal data class HomeDims(
    val compact: Boolean,
    /** 有刘海时左侧的呼吸位（刘海本身已算一段留白），单位 dp 的裸值，便于和 59k 比较。 */
    val padStartCompact: Float,
    val padEnd: Dp,
    val padTop: Dp,
    val padBottom: Dp,
    val gapHeader: Dp,
    val gapList: Dp,
    val barHeight: Dp,
) {
    companion object {
        fun of(k: Float, compact: Boolean): HomeDims = HomeDims(
            compact = compact,
            padStartCompact = (16 * k).coerceIn(10f, 26f),
            padEnd = ((if (compact) 40f else 62f) * k).dp,
            padTop = ((if (compact) 16f else 26f) * k).dp,
            padBottom = ((if (compact) 14f else 24f) * k).dp,
            gapHeader = ((if (compact) 18f else 32f) * k).dp,
            gapList = ((if (compact) 10f else 17f) * k).dp,
            barHeight = ((if (compact) 44f else 48.5f) * k).dp,
        )
    }
}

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

/** 3D 卡片底边比卡面深一档，做出厚度（设计稿是柔和一层，别做太黑）。 */
private fun Color.edgeColor(): Color = Color(red * 0.88f, green * 0.88f, blue * 0.88f, alpha)

/** 儿童端可切换的孩子（首页头像点开）。 */
data class ChildOption(val profileId: String, val name: String)

/**
 * 儿童端首页（手机 / 平板通用，强制横屏沉浸，单屏到底，无纵向滚动）。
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
    children: List<ChildOption> = emptyList(),
    currentProfileId: String? = null,
    onSwitchChild: (String) -> Unit = {},
    screenMinutes: Int = 0,
    screenLimitMinutes: Int = 0,
    /** 左侧安全区（刘海/挖孔）宽度，由宿主量好后传入；刘海本身已是一段留白，不再叠加设计留白。 */
    leftInsetDp: Float = 0f,
) {
    var tab by remember { mutableStateOf(0) }
    var openedCode by remember { mutableStateOf<String?>(null) }
    var showSwitcher by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Cream)) {
        val k = minOf(maxWidth.value / BASE_W, maxHeight.value / BASE_H).coerceIn(0.45f, 3f)
        // 手机横屏这类矮屏（可用高度 < 420dp）走紧凑口径：收窄顶/底/外侧边距与标题间距，
        // 把省下来的高度让给卡片；平板保持设计稿比例。
        val compact = maxHeight.value < 420f
        val dims = remember(k, compact) { HomeDims.of(k, compact) }
        val todayModules = remember(tasks, packs) { buildTodayModules(tasks, packs) }
        val exploreModules = remember(packs) { buildExploreModules(packs) }
        val opened = (todayModules + exploreModules).firstOrNull { it.code == openedCode }

        if (opened != null) {
            ModuleDetail(
                module = opened,
                k = k,
                dims = dims,
                leftInsetDp = leftInsetDp,
                onBack = { openedCode = null },
                onTaskClick = onTaskClick,
                onFreePlay = onFreePlay,
            )
        } else {
            // 左侧：刘海/挖孔已经由外层避让过一次，再叠设计留白就成了「刘海 + 一段空白」两段。
            // 有刘海时只补一点呼吸位；没有刘海的设备仍按设计稿的 59k。
            val startPad = if (leftInsetDp > 0.5f) dims.padStartCompact else (59 * k)
            Column(
                Modifier.fillMaxSize()
                    .padding(
                        start = startPad.dp,
                        end = dims.padEnd,
                        top = dims.padTop,
                        bottom = dims.padBottom,
                    ),
            ) {
                TopBar(
                    childName = childName,
                    avatarKey = avatarKey,
                    k = k,
                    height = dims.barHeight,
                    tab = tab,
                    onTab = { tab = it },
                    onParentEntry = onParentEntry,
                    onAvatarClick = { if (children.size > 1) showSwitcher = true },
                    onSearch = { showSearch = true },
                )
                Spacer(Modifier.height(dims.gapHeader))
                if (tab == 0) {
                    TodaySection(
                        modules = todayModules,
                        tasks = tasks,
                        k = k,
                        dims = dims,
                        onOpen = { openedCode = it.code },
                        onQuickStart = { onTaskClick(it) },
                        screenMinutes = screenMinutes,
                        screenLimitMinutes = screenLimitMinutes,
                    )
                } else {
                    ExploreSection(
                        modules = exploreModules,
                        k = k,
                        dims = dims,
                        onOpen = { openedCode = it.code },
                    )
                }
            }
        }

        if (showSwitcher) {
            ChildSwitcher(
                k = k,
                children = children,
                currentProfileId = currentProfileId,
                onPick = { pid -> showSwitcher = false; onSwitchChild(pid) },
                onDismiss = { showSwitcher = false },
            )
        }

        if (showSearch) {
            SearchOverlay(
                k = k,
                tasks = tasks,
                packs = packs,
                onDismiss = { showSearch = false },
                onOpenTask = { t -> showSearch = false; onTaskClick(t) },
                onOpenActivity = { a -> showSearch = false; onFreePlay(a) },
            )
        }
    }
}

// ---------------------------------------------------------------- 顶栏

@Composable
private fun TopBar(
    childName: String,
    avatarKey: String?,
    k: Float,
    height: Dp,
    tab: Int,
    onTab: (Int) -> Unit,
    onParentEntry: () -> Unit,
    onAvatarClick: () -> Unit = {},
    onSearch: () -> Unit = {},
) {
    Row(Modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.clickable(onClick = onAvatarClick).testTag("home-avatar")) {
            AvatarBadge(avatarKey, height, (16.5f * k).dp)
        }
        Spacer(Modifier.width((11 * k).dp))
        Column(verticalArrangement = Arrangement.spacedBy((3.5f * k).dp)) {
            Text(
                childName,
                fontSize = (15.5f * k).sp,
                fontWeight = FontWeight.Black,
                color = Brown,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy((5 * k).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(shape = CircleShape, color = LevelGreen) {
                    Text(
                        "Level 1",
                        fontSize = (10 * k).sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = (8 * k).dp, vertical = (1.5f * k).dp),
                    )
                }
                Text("⭐", fontSize = (10.5f * k).sp)
                Text("💠", fontSize = (10.5f * k).sp)
            }
        }

        Spacer(Modifier.weight(1f))
        Segmented(tab, k, onTab)
        Spacer(Modifier.weight(1f))

        CircleIcon("🔍", k, onClick = onSearch, tag = "home-search")
        Spacer(Modifier.width((4 * k).dp))
        Text("搜索", fontSize = (13 * k).sp, color = Color(0xFF4A4A4A))
        Spacer(Modifier.width((13 * k).dp))
        CircleIcon("👨‍👩‍👧", k, onClick = onParentEntry, tag = "home-parent")
        Spacer(Modifier.width((4 * k).dp))
        Text("家长", fontSize = (13 * k).sp, color = Color(0xFF4A4A4A))
    }
}

@Composable
private fun CircleIcon(emoji: String, k: Float, onClick: (() -> Unit)?, tag: String? = null) {
    val modifier = Modifier.size((45 * k).dp).then(if (tag != null) Modifier.testTag(tag) else Modifier)
    if (onClick == null) {
        Surface(shape = CircleShape, color = Color.White, shadowElevation = (2 * k).dp, modifier = modifier) {
            Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = (17 * k).sp) }
        }
    } else {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.White,
            shadowElevation = (2 * k).dp,
            modifier = modifier,
        ) {
            Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = (17 * k).sp) }
        }
    }
}

/** 顶部胶囊：底板 305×58.5，里面一颗 148.5×50 的白药丸（设计稿 610×117 / 297×100）。 */
@Composable
private fun Segmented(tab: Int, k: Float, onTab: (Int) -> Unit) {
    Surface(
        shape = CircleShape,
        color = CapsuleTrack,
        shadowElevation = (3 * k).dp,
    ) {
        Row(Modifier.padding((4.25f * k).dp)) {
            SegItem("🥕", "Today", tab == 0, k, tag = "home-tab-today") { onTab(0) }
            SegItem("🐟", "探索", tab == 1, k, tag = "home-tab-explore") { onTab(1) }
        }
    }
}

@Composable
private fun SegItem(
    emoji: String,
    label: String,
    active: Boolean,
    k: Float,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) Color.White else Color.Transparent,
        shadowElevation = if (active) (2 * k).dp else 0.dp,
        modifier = Modifier.width((148.5f * k).dp).height((50 * k).dp).testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Text(emoji, fontSize = ((if (active) 20f else 18f) * k).sp)
            Spacer(Modifier.width((7 * k).dp))
            Text(
                label,
                fontSize = ((if (active) 18.5f else 17f) * k).sp,
                fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                color = if (active) Brown else Color(0xFF6F6F6F),
                maxLines = 1,
            )
        }
    }
}

// ---------------------------------------------------------------- 今日 / 探索

@Composable
private fun ColumnScope.TodaySection(
    modules: List<HomeModule>,
    tasks: List<TodayTask>,
    k: Float,
    dims: HomeDims,
    onOpen: (HomeModule) -> Unit,
    onQuickStart: (TodayTask) -> Unit,
    screenMinutes: Int = 0,
    screenLimitMinutes: Int = 0,
) {
    val total = tasks.size
    val done = tasks.count { it.status == "COMPLETED" }
    val pct = if (total > 0) (done * 100 / total) else 0
    val overLimit = screenLimitMinutes > 0 && screenMinutes >= screenLimitMinutes

    Row(
        Modifier.height((18 * k).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Today", fontSize = (15 * k).sp, fontWeight = FontWeight.Black, color = Brown)
        Spacer(Modifier.width((5 * k).dp))
        Text(
            if (total > 0) "今日已完成 $done/$total 项" else "今天还没有安排任务",
            fontSize = (13.5f * k).sp,
            color = Color(0xFF5E5E5E),
            maxLines = 1,
        )
        Spacer(Modifier.width((10 * k).dp))
        LinearProgressIndicator(
            progress = { if (total > 0) done.toFloat() / total else 0f },
            modifier = Modifier.width((27 * k).dp).height((7 * k).dp)
                .clip(RoundedCornerShape((3.5f * k).dp)),
            color = LevelGreen,
            trackColor = Track,
        )
        Spacer(Modifier.width((7 * k).dp))
        Text("$pct%", fontSize = (11 * k).sp, color = Color(0xFF5E5E5E))
        if (screenLimitMinutes > 0) {
            Spacer(Modifier.width((14 * k).dp))
            Text(
                if (overLimit) "屏幕时间用完啦 · $screenMinutes/$screenLimitMinutes 分钟"
                else "屏幕 $screenMinutes/$screenLimitMinutes 分钟",
                fontSize = (12 * k).sp,
                fontWeight = if (overLimit) FontWeight.Bold else FontWeight.Normal,
                color = if (overLimit) Color(0xFFD9534F) else Color(0xFF8D8D8D),
                maxLines = 1,
            )
        }
    }

    Spacer(Modifier.height(dims.gapList))
    ModuleRow(
        modules = modules,
        k = k,
        emptyHint = "今天还没有任务，去「探索」里看看内容吧",
        onOpen = onOpen,
        onQuickStart = onQuickStart,
    )
}

@Composable
private fun ColumnScope.ExploreSection(
    modules: List<HomeModule>,
    k: Float,
    dims: HomeDims,
    onOpen: (HomeModule) -> Unit,
) {
    val activityCount = modules.sumOf { it.itemCount }
    Row(Modifier.height((18 * k).dp), verticalAlignment = Alignment.CenterVertically) {
        Text("探索", fontSize = (15 * k).sp, fontWeight = FontWeight.Black, color = Brown)
        Spacer(Modifier.width((5 * k).dp))
        Text(
            "共 ${modules.size} 个内容包 · $activityCount 个活动",
            fontSize = (13.5f * k).sp,
            color = Color(0xFF5E5E5E),
            maxLines = 1,
        )
    }

    Spacer(Modifier.height(dims.gapList))
    ModuleRow(
        modules = modules,
        k = k,
        emptyHint = "还没有内容包，请家长在「家长 → 资源管理」里导入",
        onOpen = onOpen,
        onQuickStart = null,
    )
}

@Composable
private fun ColumnScope.ModuleRow(
    modules: List<HomeModule>,
    k: Float,
    emptyHint: String,
    onOpen: (HomeModule) -> Unit,
    onQuickStart: ((TodayTask) -> Unit)?,
) {
    val cardW = (242.5f * k).dp
    // 卡片不再钉死设计稿的 232k：吃掉标题行以下的剩余高度，首页底部不会悬着一大块空白；
    // 上限按卡宽 1.5 倍夹住，4:3 这类矮屏上也别拉成瘦条。
    val cardMaxH = cardW * 1.5f
    if (modules.isEmpty()) {
        Surface(
            shape = RoundedCornerShape((19 * k).dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().weight(1f).heightIn(max = cardMaxH),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    emptyHint,
                    fontSize = (14 * k).sp,
                    color = SoftText,
                    modifier = Modifier.padding((20 * k).dp),
                )
            }
        }
        return
    }
    // 卡片多了要能横向拖：内容超宽时右边露一道渐隐 + 箭头，
    // 否则孩子只看得到眼前三张，以为没有更多了。
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxWidth().weight(1f).heightIn(max = cardMaxH)) {
        Row(
            Modifier.fillMaxSize().horizontalScroll(scroll),
            horizontalArrangement = Arrangement.spacedBy((18 * k).dp),
            verticalAlignment = Alignment.Top,
        ) {
            modules.forEach { m ->
                ModuleCard3D(
                    module = m,
                    k = k,
                    modifier = Modifier.width(cardW).fillMaxHeight(),
                    onOpen = { onOpen(m) },
                    onQuickStart = onQuickStart?.let { cb -> { m.nextTask?.let { cb(it) } } },
                )
            }
        }
        if (scroll.canScrollForward) {
            Box(
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().width((64 * k).dp)
                    .background(
                        Brush.horizontalGradient(
                            0f to Cream.copy(alpha = 0f),
                            1f to Cream.copy(alpha = 0.96f),
                        ),
                    ),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = (2 * k).dp,
                    modifier = Modifier.size((34 * k).dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("›", fontSize = (22 * k).sp, fontWeight = FontWeight.Bold, color = Brown)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 3D 卡片（485×435 → 242.5×217.5）

@Composable
private fun ModuleCard3D(
    module: HomeModule,
    k: Float,
    modifier: Modifier,
    onOpen: () -> Unit,
    onQuickStart: (() -> Unit)?,
) {
    val shape = RoundedCornerShape((26 * k).dp)
    val depth = (5 * k).dp
    Box(modifier.shadow((9 * k).dp, shape, clip = false).clickable(onClick = onOpen)
        .testTag("home-module-${module.code}")) {
        // 底层：同色浅一档，只在底部露一条，做出柔和厚度（不做硬黑边）
        Box(
            Modifier.matchParentSize().padding(top = depth).clip(shape).background(module.accent.edgeColor())
        )
        Column(
            Modifier.fillMaxSize().padding(bottom = depth).clip(shape)
                .background(module.accent)
                .padding(horizontal = (20 * k).dp, vertical = (16.75f * k).dp),
        ) {
            // 标题行 23.5
            Row(
                Modifier.fillMaxWidth().height((23.5f * k).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    module.name,
                    fontSize = (19.5f * k).sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width((6 * k).dp))
                Text("›", fontSize = (16 * k).sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.height((12.25f * k).dp))

            // 图：占满中间剩余高度（设计稿 202.5×99，卡变高时图跟着长，文字区永不被裁）
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((14 * k).dp))
                    .background(Color.White.copy(alpha = 0.18f)),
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
                    Text(module.badge, fontSize = (36 * k).sp)
                }
            }
            Spacer(Modifier.height((12.25f * k).dp))

            // 信息区：左文案 + 右圆钮 26（不锁死高度，避免两行字被裁）
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((2 * k).dp)) {
                    Text(
                        module.primary,
                        fontSize = (14.5f * k).sp,
                        lineHeight = (18 * k).sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        module.secondary,
                        fontSize = (13 * k).sp,
                        lineHeight = (16 * k).sp,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width((6 * k).dp))
                Surface(
                    onClick = { onQuickStart?.invoke() ?: onOpen() },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size((26 * k).dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(module.badge, fontSize = (13 * k).sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 模块详情（横排项卡）

@Composable
private fun ModuleDetail(
    module: HomeModule,
    k: Float,
    dims: HomeDims,
    leftInsetDp: Float,
    onBack: () -> Unit,
    onTaskClick: (TodayTask) -> Unit,
    onFreePlay: (DiscoverActivity) -> Unit,
) {
    val startPad = if (leftInsetDp > 0.5f) dims.padStartCompact else (59 * k)
    Column(
        Modifier.fillMaxSize()
            .padding(
                start = startPad.dp,
                end = dims.padEnd,
                top = dims.padTop,
                bottom = dims.padBottom,
            ),
    ) {
        Row(Modifier.fillMaxWidth().height(dims.barHeight), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White,
                shadowElevation = (2 * k).dp,
                modifier = Modifier.size((45 * k).dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("←", fontSize = (18 * k).sp, fontWeight = FontWeight.Bold, color = Brown)
                }
            }
            Spacer(Modifier.width((12 * k).dp))
            Column(Modifier.weight(1f)) {
                Text(
                    module.name,
                    fontSize = (17 * k).sp,
                    fontWeight = FontWeight.Black,
                    color = Brown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (module.tasks.isNotEmpty()) {
                        "今日 ${module.tasks.size} 项 · 已完成 ${module.done} 项"
                    } else {
                        "${module.activities.size} 个活动 · 随便玩，不计成绩"
                    },
                    fontSize = (12 * k).sp,
                    color = SoftText,
                    maxLines = 1,
                )
            }
            Text(module.badge, fontSize = (20 * k).sp)
        }

        Spacer(Modifier.height((30 * k).dp))
        if (module.itemCount == 0) {
            Surface(
                shape = RoundedCornerShape((19 * k).dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth().height((217.5f * k).dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        "这个模块还没有可玩的内容。",
                        fontSize = (14 * k).sp,
                        color = SoftText,
                        modifier = Modifier.padding((20 * k).dp),
                    )
                }
            }
        } else {
            val cardW = (190 * k).dp
            val cardH = (232 * k).dp
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy((12 * k).dp),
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
                            k = k,
                            modifier = Modifier.width(cardW).height(cardH),
                            onClick = { if (!t.locked) onTaskClick(t) },
                            tag = "home-item-${t.id}",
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
                            k = k,
                            modifier = Modifier.width(cardW).height(cardH),
                            onClick = { onFreePlay(a) },
                            tag = "home-item-${a.code}",
                        )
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
    k: Float,
    modifier: Modifier,
    onClick: () -> Unit,
    tag: String? = null,
) {
    val shape = RoundedCornerShape((16 * k).dp)
    val depth = (5 * k).dp
    Box(modifier.clickable(onClick = onClick).then(if (tag != null) Modifier.testTag(tag) else Modifier)) {
        Box(Modifier.matchParentSize().padding(top = depth).clip(shape).background(accent.edgeColor()))
        Column(
            Modifier.fillMaxSize().padding(bottom = depth).clip(shape)
                .background(Color.White)
                .padding((13 * k).dp),
        ) {
            Box(
                Modifier.fillMaxWidth().height((132 * k).dp).clip(RoundedCornerShape((11 * k).dp))
                    .background(accent.copy(alpha = 0.16f)),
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
                    Text(emoji, fontSize = (38 * k).sp)
                }
            }
            Spacer(Modifier.height((9 * k).dp))
            Text(
                title,
                fontSize = (13.5f * k).sp,
                fontWeight = FontWeight.Bold,
                color = Brown,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = (17 * k).sp,
            )
            Spacer(Modifier.height((5 * k).dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$emoji $typeLabel",
                    fontSize = (10.5f * k).sp,
                    color = SoftText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width((4 * k).dp))
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.16f)) {
                    Text(
                        statusLabel,
                        fontSize = (10 * k).sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = (7 * k).dp, vertical = (2.5f * k).dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 切换孩子

/** 点头像弹出：谁在学？点一张卡就切档（数据、计划、进度全部按 profile 走）。 */
@Composable
private fun ChildSwitcher(
    k: Float,
    children: List<ChildOption>,
    currentProfileId: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape((24 * k).dp),
            color = Cream,
            shadowElevation = (14 * k).dp,
            modifier = Modifier
                .width((330 * k).dp)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(Modifier.padding((22 * k).dp), verticalArrangement = Arrangement.spacedBy((8 * k).dp)) {
                Text("谁在学？", fontSize = (18 * k).sp, fontWeight = FontWeight.Black, color = Brown)
                Text(
                    "点名字切换，学习进度各自独立",
                    fontSize = (12 * k).sp,
                    color = Color(0xFF8D8D8D),
                )
                Spacer(Modifier.height((4 * k).dp))
                children.forEach { c ->
                    val active = c.profileId == currentProfileId
                    Surface(
                        onClick = { onPick(c.profileId) },
                        shape = RoundedCornerShape((16 * k).dp),
                        color = if (active) Color(0xFFE8F5D8) else Color.White,
                        border = if (active) BorderStroke((2 * k).dp, LevelGreen) else null,
                        modifier = Modifier.fillMaxWidth().height((60 * k).dp)
                            .testTag("home-child-${c.profileId}"),
                    ) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = (14 * k).dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(shape = CircleShape, color = LevelGreen.copy(alpha = 0.18f)) {
                                Box(Modifier.size((40 * k).dp), contentAlignment = Alignment.Center) {
                                    Text(c.name.take(1), fontSize = (18 * k).sp, fontWeight = FontWeight.Black, color = Brown)
                                }
                            }
                            Spacer(Modifier.width((12 * k).dp))
                            Text(
                                c.name,
                                fontSize = (16 * k).sp,
                                fontWeight = FontWeight.Bold,
                                color = Brown,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (active) Text("✓", fontSize = (16 * k).sp, color = LevelGreen, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 头像

@Composable
private fun AvatarBadge(avatarKey: String?, size: Dp, corner: Dp) {
    Surface(
        shape = RoundedCornerShape(corner),
        color = Color.White,
        border = BorderStroke(1.5.dp, Color(0xFFE8DFC8)),
        modifier = Modifier.size(size),
    ) {
        val res = avatarRes(avatarKey)
        if (res != null) {
            Image(
                painter = painterResource(res),
                contentDescription = "头像",
                contentScale = ContentScale.Crop,
                modifier = Modifier.padding(3.dp).clip(RoundedCornerShape(corner)).fillMaxSize(),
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

// ---------------------------------------------------------------- 搜索

/**
 * 搜索浮层：范围是「今天的任务 + 所有已装包里的活动」，按标题/包名模糊匹配。
 * 点今日任务 = 正常开跑（判锁与配额）；点包内活动 = 试玩（不落库）。
 */
@Composable
private fun SearchOverlay(
    k: Float,
    tasks: List<TodayTask>,
    packs: List<DiscoverPack>,
    onDismiss: () -> Unit,
    onOpenTask: (TodayTask) -> Unit,
    onOpenActivity: (DiscoverActivity) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val taskHits = remember(q, tasks) {
        (if (q.isEmpty()) tasks else tasks.filter { it.title.contains(q, true) }).take(10)
    }
    val activityHits = remember(q, packs) {
        packs.flatMap { p -> p.activities.map { p to it } }
            .distinctBy { it.second.code }
            .filter { (p, a) -> q.isEmpty() || a.title.contains(q, true) || p.packageName.contains(q, true) }
            .take(12)
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color(0xB3000000)).clickable(onClick = onDismiss))
        Surface(
            shape = RoundedCornerShape((26 * k).dp),
            color = Color.White,
            shadowElevation = (12 * k).dp,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.66f)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) {},
        ) {
            Column(Modifier.padding(horizontal = (30 * k).dp, vertical = (24 * k).dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("搜索", fontSize = (22 * k).sp, fontWeight = FontWeight.Black, color = Brown)
                    Spacer(Modifier.weight(1f))
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = Color(0xFFF1EADB),
                        modifier = Modifier.size((36 * k).dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", fontSize = (16 * k).sp, color = Brown)
                        }
                    }
                }
                Spacer(Modifier.height((12 * k).dp))
                Surface(
                    shape = RoundedCornerShape((16 * k).dp),
                    color = Color(0xFFF7F3EA),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = (17 * k).sp,
                            color = Brown,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = (16 * k).dp, vertical = (12 * k).dp)
                            .testTag("home-search-input"),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text("搜任务、活动，比如「字母」「水果」", fontSize = (16 * k).sp, color = Color(0xFF9A9A9A))
                            }
                            inner()
                        },
                    )
                }
                Spacer(Modifier.height((16 * k).dp))
                if (taskHits.isEmpty() && activityHits.isEmpty()) {
                    Text("没有找到「$q」，换个词试试？", fontSize = (16 * k).sp, color = Color(0xFF8D8D8D))
                } else {
                    if (taskHits.isNotEmpty()) {
                        Text("今天的任务", fontSize = (13 * k).sp, color = Color(0xFF8D8D8D))
                        Spacer(Modifier.height((8 * k).dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy((12 * k).dp),
                        ) {
                            taskHits.forEach { t ->
                                SearchHitCard(
                                    k = k,
                                    emoji = ActivityStyles.emojiOf(t.activityType),
                                    title = t.title,
                                    sub = if (t.locked) "🔒 还没解锁" else if (t.status == "COMPLETED") "已完成" else "开始 ▶",
                                    tag = "home-hit-task-${t.id}",
                                    onClick = { onOpenTask(t) },
                                )
                            }
                        }
                        Spacer(Modifier.height((16 * k).dp))
                    }
                    if (activityHits.isNotEmpty()) {
                        Text("所有内容", fontSize = (13 * k).sp, color = Color(0xFF8D8D8D))
                        Spacer(Modifier.height((8 * k).dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy((12 * k).dp),
                        ) {
                            activityHits.forEach { (p, a) ->
                                SearchHitCard(
                                    k = k,
                                    emoji = a.emoji,
                                    title = a.title,
                                    sub = "${p.packageName} · 试玩",
                                    tag = "home-hit-act-${a.code}",
                                    onClick = { onOpenActivity(a) },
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
private fun SearchHitCard(
    k: Float,
    emoji: String,
    title: String,
    sub: String,
    onClick: () -> Unit,
    tag: String? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape((18 * k).dp),
        color = Color(0xFFF7F3EA),
        modifier = Modifier.width((168 * k).dp).then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Column(Modifier.padding((14 * k).dp)) {
            Text(emoji, fontSize = (24 * k).sp)
            Spacer(Modifier.height((8 * k).dp))
            Text(
                title,
                fontSize = (15 * k).sp,
                fontWeight = FontWeight.Black,
                color = Brown,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height((4 * k).dp))
            Text(
                sub,
                fontSize = (12 * k).sp,
                color = Color(0xFF8D8D8D),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
