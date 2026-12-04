package com.xiaoya.growth.feature.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File

private val Ink = Color(0xFF0F2419)
private val Card = Color(0xFF173D2A)
private val Mint = Color(0xFFB9F6CA)
private val Sprout = Color(0xFF7CB342)

/** 模块卡配色：与触屏端同一套（内容不可改，只按顺序取）。 */
private val TvPalette = listOf(
    Color(0xFF7BC043),
    Color(0xFF33B5A5),
    Color(0xFF4F63D2),
    Color(0xFF49A7E2),
    Color(0xFFE0704F),
    Color(0xFF9B6BD6),
)

private fun Color.edge(): Color = Color(red * 0.88f, green * 0.88f, blue * 0.88f, alpha)

/**
 * TV 儿童端首页（leanback 深色），版式与手机/平板同构：
 * 顶部品牌 + Today/探索 + 孩子；标题行 今日学习 + 完成进度；
 * 一排 **模块卡（一个资源包一张）**，遥控器左右移动、焦点描边放大；
 * 点卡进模块详情：横排项卡（包里的任务），再点就开跑。
 */
@Composable
fun TvHome(
    tasks: List<TvTask>,
    onTaskClick: (TvTask) -> Unit,
    onParentEntry: () -> Unit,
    allDone: Boolean = false,
    tomorrowCount: Int = 0,
    childName: String = "小朋友",
    /** 探索页：已装包里的全部活动（试玩，不计进度）。 */
    exploreTasks: List<TvTask> = emptyList(),
    /** 多孩家庭：电视上也能切，孩子 ≥2 才弹面板。 */
    children: List<TvChildUi> = emptyList(),
    childId: String? = null,
    onSwitchChild: (String) -> Unit = {},
    /** 今日已用屏幕分钟 / 家长设置的上限（0 = 不限）。 */
    screenMinutes: Int = 0,
    screenLimitMinutes: Int = 0,
) {
    var tab by remember { mutableStateOf(0) } // 0 = Today，1 = 探索
    var showSwitcher by remember { mutableStateOf(false) }
    var openedCode by remember { mutableStateOf<String?>(null) }
    val todayModules = remember(tasks) { buildTvModules(tasks) }
    val exploreModules = remember(exploreTasks) { buildTvModules(exploreTasks, free = true) }
    val modules = if (tab == 0) todayModules else exploreModules
    val opened = modules.firstOrNull { it.code == openedCode }
    val free = tab == 1

    BoxWithConstraints(Modifier.fillMaxSize().background(Ink)) {
        val s = (maxHeight.value / 540f).coerceIn(0.7f, 1.6f)
        val pad = (48 * s).dp
        val gap = (22 * s).dp
        val done = tasks.count { it.status == "COMPLETED" }
        val total = tasks.size

        Column(Modifier.fillMaxSize().padding(horizontal = pad, vertical = (26 * s).dp)) {
            // 顶部：品牌 + 导航 + 孩子 + 家长
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("🌱", fontSize = (30 * s).sp)
                Spacer(Modifier.width((8 * s).dp))
                Text("小芽成长", fontSize = (26 * s).sp, fontWeight = FontWeight.Bold, color = Mint)
                Spacer(Modifier.width((40 * s).dp))
                TvTab("Today", selected = tab == 0, s = s, tag = "tv-tab-today") { tab = 0; openedCode = null }
                Spacer(Modifier.width((12 * s).dp))
                TvTab("探索", selected = tab == 1, s = s, tag = "tv-tab-explore") { tab = 1; openedCode = null }
                Spacer(Modifier.weight(1f))
                if (screenLimitMinutes > 0) {
                    val over = screenMinutes >= screenLimitMinutes
                    Text(
                        "屏幕 $screenMinutes/$screenLimitMinutes 分钟",
                        fontSize = (17 * s).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (over) Color(0xFFFF8A80) else Color(0xFF9CBBA9),
                    )
                    Spacer(Modifier.width((18 * s).dp))
                }
                TvChildChip(
                    name = childName,
                    canSwitch = children.size >= 2,
                    s = s,
                    onClick = { if (children.size >= 2) showSwitcher = true },
                )
            }

            Spacer(Modifier.height((14 * s).dp))

            if (opened != null) {
                // —— 模块详情：横排项卡（包里的任务）
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TvBack(onBack = { openedCode = null }, s = s)
                    Spacer(Modifier.width((16 * s).dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            opened.name,
                            fontSize = (34 * s).sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (free) "${opened.total} 项 · 随便玩，不计入今日进度"
                            else "今日 ${opened.total} 项 · 已完成 ${opened.done} 项",
                            fontSize = (17 * s).sp,
                            color = Color(0xFF9CBBA9),
                        )
                    }
                    Text("← 返回", fontSize = (16 * s).sp, color = Color(0xFF9CBBA9))
                }

                Spacer(Modifier.height((18 * s).dp))

                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val itemW = (maxWidth - gap * 3) / 4.2f
                    LazyRow(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        items(opened.tasks, key = { it.id }) { t ->
                            TvItemCard(
                                task = t,
                                accent = opened.accent,
                                s = s,
                                modifier = Modifier.width(itemW).height(itemW * 0.98f),
                                onClick = { if (!t.locked) onTaskClick(t) },
                            )
                        }
                    }
                }
            } else {
                // —— 首页：标题行 + 模块卡横排
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (free) "探索" else "今日学习",
                        fontSize = (44 * s).sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                    Spacer(Modifier.width((20 * s).dp))
                    Text(
                        when {
                            free -> if (modules.isEmpty()) "还没有可玩的内容"
                            else "${exploreTasks.size} 个活动 · 想玩哪个点哪个"
                            total == 0 -> "今天还没有任务"
                            allDone && tomorrowCount > 0 -> "🎉 全部完成 · 明天还有 $tomorrowCount 个"
                            allDone -> "🎉 今天的任务都完成啦"
                            else -> "已完成 $done/$total"
                        },
                        fontSize = (20 * s).sp,
                        fontWeight = FontWeight.Bold,
                        color = if (!free && allDone) Mint else Color(0xFFE8F5E9),
                    )
                    Spacer(Modifier.weight(1f))
                    if (!free) {
                        LinearProgressIndicator(
                            progress = { if (total > 0) done.toFloat() / total else 0f },
                            modifier = Modifier.width((260 * s).dp).height((8 * s).dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Sprout,
                            trackColor = Color(0xFF2A5B44),
                        )
                    }
                }

                Spacer(Modifier.height((16 * s).dp))

                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (modules.isEmpty()) {
                        Surface(shape = RoundedCornerShape(24.dp), color = Card, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (free) "还没有可玩的内容，请家长进入家长模式导入资源包。"
                                else "还没有学习内容，请家长进入家长模式导入资源包。",
                                fontSize = (20 * s).sp, color = Color(0xFF9CBBA9),
                                modifier = Modifier.padding((28 * s).dp),
                            )
                        }
                    } else {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            // 一屏露 3.6 张，卡宽:卡高 ≈ 1.05（比触屏略方，电视上更好看）
                            val byWidth = (maxWidth - gap * 3) / 3.6f
                            val byHeight = maxHeight / 1.05f
                            val cardW = if (byWidth < byHeight) byWidth else byHeight
                            LazyRow(
                                Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                items(modules, key = { it.code }) { m ->
                                    TvModuleCard(
                                        module = m,
                                        s = s,
                                        modifier = Modifier.width(cardW).height(cardW / 1.05f),
                                        onClick = { openedCode = m.code },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height((14 * s).dp))

            // 底部操作提示
            Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF14301F)) {
                Row(
                    Modifier.padding(horizontal = (24 * s).dp, vertical = (10 * s).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy((18 * s).dp),
                ) {
                    Text("← →  选择", fontSize = (16 * s).sp, color = Color(0xFFCFE8D8))
                    Text("◎  OK 进入", fontSize = (16 * s).sp, color = Color(0xFFCFE8D8))
                    Button(
                        onClick = onParentEntry,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Sprout, contentColor = Color.White),
                    ) { Text("家长模式", fontSize = (16 * s).sp) }
                }
            }
        }

        if (showSwitcher) {
            TvChildSwitcher(
                children = children,
                currentId = childId,
                s = s,
                onPick = { onSwitchChild(it); showSwitcher = false },
                onClose = { showSwitcher = false },
            )
        }
    }
}

/** 顶部孩子胶囊：孩子 ≥2 时可点开切换面板。 */
@Composable
private fun TvChildChip(name: String, canSwitch: Boolean, s: Float, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        enabled = canSwitch,
        shape = RoundedCornerShape((24 * s).dp),
        color = when {
            focused -> Color(0xFF2A5B44)
            else -> Card
        },
        border = if (focused) androidx.compose.foundation.BorderStroke((3 * s).dp, Mint) else null,
        modifier = Modifier.onFocusChanged { focused = it.isFocused }.testTag("tv-child-chip"),
    ) {
        Row(
            Modifier.padding(start = (16 * s).dp, end = (14 * s).dp, top = (7 * s).dp, bottom = (7 * s).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, fontSize = (20 * s).sp, fontWeight = FontWeight.Bold, color = Color(0xFFE8F5E9))
            Spacer(Modifier.width((8 * s).dp))
            Text("🌱", fontSize = (20 * s).sp)
            if (canSwitch) {
                Spacer(Modifier.width((6 * s).dp))
                Text("⌄", fontSize = (18 * s).sp, color = Color(0xFF9CBBA9))
            }
        }
    }
}

/** 「谁在学？」面板：遥控器左右选、OK 确认。 */
@Composable
private fun TvChildSwitcher(
    children: List<TvChildUi>,
    currentId: String?,
    s: Float,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000)).testTag("tv-switcher"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape((28 * s).dp), color = Color(0xFF14301F)) {
            Column(
                Modifier.padding((36 * s).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("谁在学？", fontSize = (34 * s).sp, fontWeight = FontWeight.Black, color = Color.White)
                Spacer(Modifier.height((20 * s).dp))
                Row(horizontalArrangement = Arrangement.spacedBy((16 * s).dp)) {
                    children.forEach { c ->
                        val selected = c.profileId == currentId
                        var focused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = { onPick(c.profileId) },
                            shape = RoundedCornerShape((20 * s).dp),
                            color = if (selected) Mint else if (focused) Color(0xFF2A5B44) else Card,
                            border = if (focused) androidx.compose.foundation.BorderStroke((3 * s).dp, Mint) else null,
                            modifier = Modifier.onFocusChanged { focused = it.isFocused }
                                .testTag("tv-child-${c.profileId}"),
                        ) {
                            Column(
                                Modifier.padding(horizontal = (28 * s).dp, vertical = (18 * s).dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("🌱", fontSize = (34 * s).sp)
                                Spacer(Modifier.height((6 * s).dp))
                                Text(
                                    c.name,
                                    fontSize = (20 * s).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Ink else Color.White,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height((18 * s).dp))
                Surface(
                    onClick = onClose,
                    shape = RoundedCornerShape((16 * s).dp),
                    color = Color(0xFF2A5B44),
                ) {
                    Text(
                        "返回",
                        fontSize = (18 * s).sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = (24 * s).dp, vertical = (8 * s).dp),
                    )
                }
            }
        }
    }
}

/** 按资源包分组：一个包一张模块卡（和手机/平板语义一致）。 */
private fun buildTvModules(tasks: List<TvTask>, free: Boolean = false): List<TvModule> {
    val byPack = tasks.groupBy { it.packageCode ?: it.packageName ?: "module" }
    return byPack.entries.mapIndexed { index, entry ->
        val list = entry.value
        val first = list.first()
        TvModule(
            code = if (free) "explore:${entry.key}" else entry.key,
            name = first.packageName ?: "学习模块",
            accent = TvPalette[index % TvPalette.size],
            coverPath = list.firstNotNullOfOrNull { it.coverPath },
            primary = if (free) "随便玩，不计进度"
            else list.firstOrNull { it.status != "COMPLETED" }?.title ?: "今天的都完成啦",
            secondary = if (free) "${list.size} 项 · 全部开放"
            else "${list.size} 项 · 已完成 ${list.count { it.status == "COMPLETED" }}",
            tasks = list,
        )
    }
}

/** 顶部导航胶囊：Today / 探索（遥控器可聚焦）。 */
@Composable
private fun TvTab(label: String, selected: Boolean, s: Float, tag: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape((18 * s).dp),
        color = when {
            selected -> Mint
            focused -> Color(0xFF2A5B44)
            else -> Color(0xFF17301F)
        },
        modifier = Modifier.onFocusChanged { focused = it.isFocused }.testTag(tag),
    ) {
        Text(
            label,
            fontSize = (21 * s).sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) Ink else Color.White,
            modifier = Modifier.padding(horizontal = (20 * s).dp, vertical = (7 * s).dp),
        )
    }
}

@Composable
private fun TvBack(onBack: () -> Unit, s: Float) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onBack,
        shape = CircleShape,
        color = if (focused) Mint else Card,
        modifier = Modifier.size((46 * s).dp).onFocusChanged { focused = it.isFocused },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("←", fontSize = (20 * s).sp, fontWeight = FontWeight.Bold, color = if (focused) Ink else Color.White)
        }
    }
}

/** 模块卡：彩色卡面 + 底部一条深色做出 3D 厚度，焦点放大 + 描边。 */
@Composable
private fun TvModuleCard(module: TvModule, s: Float, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.045f else 1f, label = "moduleFocus")
    val shape = RoundedCornerShape((26 * s).dp)
    val depth = (6 * s).dp

    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale }.testTag("tv-module-${module.code}")) {
        Box(
            Modifier.matchParentSize().padding(top = depth).clip(shape)
                .background(if (module.locked) Card else module.accent.edge())
        )
        Surface(
            onClick = onClick,
            shape = shape,
            color = if (module.locked) Card else module.accent,
            border = if (focused) androidx.compose.foundation.BorderStroke((4 * s).dp, Mint) else null,
            modifier = Modifier.fillMaxSize().padding(bottom = depth).onFocusChanged { focused = it.isFocused },
        ) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = (22 * s).dp, vertical = (18 * s).dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        module.name,
                        fontSize = (22 * s).sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text("›", fontSize = (20 * s).sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Spacer(Modifier.height((12 * s).dp))
                Box(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((16 * s).dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                ) {
                    val cover = module.coverPath
                    if (cover != null) {
                        AsyncImage(
                            model = File(cover),
                            contentDescription = module.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("📦", fontSize = (48 * s).sp)
                        }
                    }
                    if (module.locked) {
                        Box(
                            Modifier.fillMaxSize().background(Color(0x99000000)),
                            contentAlignment = Alignment.Center,
                        ) { Text("🔒", fontSize = (36 * s).sp) }
                    }
                }
                Spacer(Modifier.height((12 * s).dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            module.primary,
                            fontSize = (17 * s).sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            module.secondary,
                            fontSize = (14 * s).sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (focused) Mint else Color.White.copy(alpha = 0.28f),
                        modifier = Modifier.size((40 * s).dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "▶",
                                fontSize = (15 * s).sp,
                                color = if (focused) Ink else Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 详情项卡：一张任务一张卡（封面 + 标题 + 状态），遥控器可聚焦。 */
@Composable
private fun TvItemCard(task: TvTask, accent: Color, s: Float, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "itemFocus")
    val shape = RoundedCornerShape((20 * s).dp)

    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale }.testTag("tv-item-${task.id}")) {
        Box(
            Modifier.matchParentSize().padding(top = (5 * s).dp).clip(shape)
                .background(Color(0xFF0B1F14))
        )
        Surface(
            onClick = onClick,
            shape = shape,
            color = Color.White,
            border = if (focused) androidx.compose.foundation.BorderStroke((4 * s).dp, Mint) else null,
            modifier = Modifier.fillMaxSize().padding(bottom = (5 * s).dp).onFocusChanged { focused = it.isFocused },
        ) {
            Column(Modifier.fillMaxSize().padding((12 * s).dp)) {
                Box(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape((14 * s).dp))
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    val cover = task.coverPath
                    if (cover != null) {
                        AsyncImage(
                            model = File(cover),
                            contentDescription = task.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text("🌱", fontSize = (40 * s).sp)
                    }
                    if (task.locked) {
                        Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                            Text("🔒", fontSize = (28 * s).sp)
                        }
                    }
                }
                Spacer(Modifier.height((8 * s).dp))
                Text(
                    task.title,
                    fontSize = (16 * s).sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height((2 * s).dp))
                Text(
                    when {
                        task.freePlay -> "试玩 ▶"
                        task.status == "COMPLETED" -> "已完成 ✓"
                        task.locked -> "先完成前面的任务"
                        else -> "开始 ▶"
                    },
                    fontSize = (13 * s).sp,
                    color = if (task.status == "COMPLETED") Sprout else Color(0xFF8D8D8D),
                    maxLines = 1,
                )
            }
        }
    }
}

/** TV 家长门：复用统一的大写数字乘法门（遥控器可聚焦按键操作）。 */
@Composable
fun TvParentGate(onPass: () -> Unit, onCancel: () -> Unit, hint: String? = null) {
    com.xiaoya.growth.feature.parent.ParentGate(onPass = onPass, onCancel = onCancel, hint = hint)
}

/** TV 家长模式占位（实际使用 TvParentHome）。 */
@Composable
fun TvParentPlaceholder(onExit: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("家长模式", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Mint)
            Button(
                onClick = onExit,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Sprout, contentColor = Color.White),
            ) { Text("退出家长模式", fontSize = 20.sp) }
        }
    }
}
