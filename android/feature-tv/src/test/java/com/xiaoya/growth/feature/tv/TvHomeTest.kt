package com.xiaoya.growth.feature.tv

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * TV 首页冒烟测试（Robolectric + Compose UI test）。
 *
 * 守的是 TV 独有的结构：一包一模块卡、点卡进详情、Today/探索 都能出来、
 * 配额文案在顶栏出现。遥控器焦点行为不做断言（Robolectric 下没有真 dpad）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1920dp-h1080dp-land")
class TvHomeTest {

    @get:Rule
    val rule = createComposeRule()

    private fun task(
        id: String,
        title: String,
        packageCode: String,
        packageName: String,
    ) = TvTask(
        id = id,
        title = title,
        status = "AVAILABLE",
        activityType = "vocabulary_card",
        configJson = "{}",
        packageCode = packageCode,
        packageName = packageName,
    )

    @Test
    fun `今日一包一卡_点卡进详情`() {
        rule.setContent {
            TvHome(
                tasks = listOf(
                    task("t1", "认识苹果", "english-basic", "英语启蒙基础包"),
                    task("t2", "数一数", "math-counting", "数学启蒙基础包"),
                ),
                onTaskClick = {},
                onParentEntry = {},
            )
        }
        rule.onNodeWithTag("tv-module-english-basic", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("tv-module-math-counting", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("tv-module-english-basic", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("tv-item-t1", useUnmergedTree = true).assertIsDisplayed()
        rule.onNode(hasText("今日 1 项", substring = true), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `探索页能列出包内试玩活动`() {
        rule.setContent {
            TvHome(
                tasks = emptyList(),
                onTaskClick = {},
                onParentEntry = {},
                exploreTasks = listOf(
                    TvTask(
                        id = "free:english-basic:letters",
                        title = "字母歌",
                        status = "FREE",
                        activityType = "video_lesson",
                        configJson = "{}",
                        packageCode = "english-basic",
                        packageName = "英语启蒙基础包",
                        freePlay = true,
                    ),
                ),
            )
        }
        rule.onNodeWithTag("tv-tab-explore", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("tv-module-explore:english-basic", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("tv-module-explore:english-basic", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("tv-item-free:english-basic:letters", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `配额文案出现在顶栏`() {
        rule.setContent {
            TvHome(
                tasks = listOf(task("t1", "认识苹果", "english-basic", "英语启蒙基础包")),
                onTaskClick = {},
                onParentEntry = {},
                screenMinutes = 30,
                screenLimitMinutes = 30,
            )
        }
        rule.onNode(hasText("屏幕 30/30 分钟", substring = true), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `孩子两个以上能打开切换面板并回传`() {
        var switched: String? = null
        rule.setContent {
            TvHome(
                tasks = emptyList(),
                onTaskClick = {},
                onParentEntry = {},
                childName = "小明",
                children = listOf(
                    TvChildUi("c1", "p1", "小明"),
                    TvChildUi("c2", "p2", "小美"),
                ),
                childId = "p1",
                onSwitchChild = { switched = it },
            )
        }
        rule.onNodeWithTag("tv-switcher", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("tv-child-chip", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitForIdle()
        rule.onNodeWithTag("tv-switcher", useUnmergedTree = true).assertExists()
        // Robolectric 下 overlay 的绘制边界不稳定，这里只验状态与回调，不验像素可见性
        rule.onNodeWithTag("tv-child-p2", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("p2", switched)
        rule.waitForIdle()
        rule.onNodeWithTag("tv-switcher", useUnmergedTree = true).assertDoesNotExist()
    }
}
