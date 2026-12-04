package com.xiaoya.growth.feature.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF0F2419)
private val Card = Color(0xFF173D2A)
private val Mint = Color(0xFFB9F6CA)
private val Sprout = Color(0xFF7CB342)

data class TvPackageUi(
    val packageName: String,
    val packageCode: String,
    val version: String,
)

/** TV 家长端今日概览（只读）。 */
data class TvTodayUi(
    val total: Int,
    val completed: Int,
    val rate: Double,
)

/** TV 家长端学习记录条目（只读）。 */
data class TvRecordUi(
    val title: String,
    val scoreLabel: String,
    val timeLabel: String,
)

/**
 * TV 家长模式（轻量）：今日概览 + 最近学习记录 + 资源维护。
 * 全部卡片可遥控器聚焦；不提供删除/编辑等高风险操作。
 */
@Composable
fun TvParentHome(
    packages: List<TvPackageUi>,
    message: String?,
    onImport: () -> Unit,
    onExit: () -> Unit,
    today: TvTodayUi? = null,
    records: List<TvRecordUi> = emptyList(),
    onExportBackup: () -> Unit = {},
    onRestoreBackup: () -> Unit = {},
    onExportReport: () -> Unit = {},
) {
    Box(Modifier.fillMaxSize().background(Ink)) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("家长模式", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Mint)
                Text("今日概览 · 学习记录 · 资源维护（离线资源包）", fontSize = 17.sp, color = Color(0xFF9CBBA9))
            }

            if (today != null) {
                Surface(shape = RoundedCornerShape(18.dp), color = Card, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                    ) {
                        Text("任务 ${today.completed}/${today.total}", fontSize = 18.sp, color = Color(0xFFF1F8E9))
                        Text("完成率 ${(today.rate * 100).toInt()}%", fontSize = 18.sp, color = Mint)
                    }
                }
            }

            if (message != null) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF1F4E37)) {
                    Text(message, fontSize = 16.sp, color = Mint, modifier = Modifier.padding(14.dp))
                }
            }

            // 记录与资源包一律横排，遥控器左右移动；页面本身不纵向滚动。
            Row(
                Modifier.fillMaxWidth().weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                records.forEach { r ->
                    Surface(shape = RoundedCornerShape(16.dp), color = Card, modifier = Modifier.width(300.dp).fillMaxHeight()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("学习记录", fontSize = 14.sp, color = Color(0xFF7E9C8B))
                            Text(r.title, fontSize = 19.sp, color = Color(0xFFF1F8E9), maxLines = 2)
                            Text(r.timeLabel, fontSize = 15.sp, color = Color(0xFF9CBBA9))
                            Spacer(Modifier.weight(1f))
                            Text(r.scoreLabel, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Mint)
                        }
                    }
                }
                packages.forEach { p ->
                    Surface(shape = RoundedCornerShape(16.dp), color = Card, modifier = Modifier.width(320.dp).fillMaxHeight()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("📦", fontSize = 30.sp)
                            Text(p.packageName, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF1F8E9), maxLines = 2)
                            Text("${p.packageCode} · v${p.version}", fontSize = 15.sp, color = Color(0xFF9CBBA9))
                        }
                    }
                }
                if (packages.isEmpty() && records.isEmpty()) {
                    Text("还没有安装资源包，也没有学习记录。", fontSize = 18.sp, color = Color(0xFF9CBBA9))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                FocusButton("导入资源包", Sprout, "tv-parent-import") { onImport() }
                FocusButton("导出备份", Color(0xFF2E5C46), "tv-parent-export-backup") { onExportBackup() }
                FocusButton("恢复备份", Color(0xFF2E5C46), "tv-parent-restore-backup") { onRestoreBackup() }
                FocusButton("导出学习报告", Color(0xFF2E5C46), "tv-parent-export-report") { onExportReport() }
                FocusButton("退出家长模式", Color(0xFF2E5C46), "tv-parent-exit") { onExit() }
            }
        }
    }
}

@Composable
private fun FocusButton(label: String, color: Color, tag: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        modifier = Modifier
            .onFocusChanged { focused = it.isFocused }
            .testTag(tag)
            .border(
                width = if (focused) 4.dp else 0.dp,
                color = if (focused) Mint else Color.Transparent,
                shape = RoundedCornerShape(16.dp),
            ),
    ) { Text(label, fontSize = 18.sp) }
}
