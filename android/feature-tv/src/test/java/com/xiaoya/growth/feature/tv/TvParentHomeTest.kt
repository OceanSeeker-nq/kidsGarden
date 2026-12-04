package com.xiaoya.growth.feature.tv

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * TV 家长端冒烟测试：确认备份导出/恢复、学习报告导出这三个动作都接到了回调上，
 * 不再是只有资源包列表的「跛脚」家长端。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1920dp-h1080dp-land")
class TvParentHomeTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `备份与报告三个动作都能触发回调`() {
        val hits = mutableListOf<String>()
        rule.setContent {
            TvParentHome(
                packages = listOf(TvPackageUi("英语启蒙基础包", "english-basic", "1.3.0")),
                message = null,
                onImport = { hits += "import" },
                onExit = { hits += "exit" },
                onExportBackup = { hits += "export-backup" },
                onRestoreBackup = { hits += "restore-backup" },
                onExportReport = { hits += "export-report" },
            )
        }
        listOf(
            "tv-parent-export-backup",
            "tv-parent-restore-backup",
            "tv-parent-export-report",
        ).forEach { tag ->
            rule.onNodeWithTag(tag, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.OnClick)
        }
        assertEquals(
            listOf("export-backup", "restore-backup", "export-report"),
            hits,
        )
    }

    @Test
    fun `资源包与今日概览都能渲染`() {
        rule.setContent {
            TvParentHome(
                packages = listOf(TvPackageUi("英语启蒙基础包", "english-basic", "1.3.0")),
                message = "备份已导出（1024 KB）",
                onImport = {},
                onExit = {},
                today = TvTodayUi(total = 4, completed = 3, rate = 0.75),
            )
        }
        rule.onNodeWithText("任务 3/4", substring = true).assertExists()
        rule.onNodeWithText("完成率 75%", substring = true).assertExists()
        rule.onNodeWithText("备份已导出", substring = true).assertExists()
        rule.onNodeWithText("1.3.0", substring = true).assertExists()
    }
}
