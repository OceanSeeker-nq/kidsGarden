package com.xiaoya.growth.feature.tablet

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 儿童端首页冒烟测试（Robolectric + Compose UI test）。
 *
 * 只守「结构别断」：一包一卡、点卡进详情、Today/探索 切页、
 * 搜索能命中并回调、多孩能切档。排版像素不在这里管（那个靠看实机）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class ChildHomeTest {

    @get:Rule
    val rule = createComposeRule()

    private fun task(
        id: String,
        title: String,
        packageCode: String = "english-basic",
        packageName: String = "英语启蒙基础包",
        status: String = "AVAILABLE",
    ) = TodayTask(
        id = id,
        title = title,
        status = status,
        activityType = "vocabulary_card",
        configJson = "{}",
        packageCode = packageCode,
        packageName = packageName,
    )

    private fun pack(
        code: String = "english-basic",
        name: String = "英语启蒙基础包",
        activities: List<String>,
    ) = DiscoverPack(
        packageName = name,
        packageCode = code,
        version = "1.0.0",
        coverPath = null,
        activities = activities.map {
            DiscoverActivity(code = it, activityType = "vocabulary_card", title = it, configJson = "{}")
        },
    )

    @Test
    fun `今日页一包一卡_点卡进详情`() {
        rule.setContent {
            ChildHome(
                tasks = listOf(task("t1", "认识苹果")),
                onTaskClick = {},
                onParentEntry = {},
                packs = listOf(pack(activities = listOf("认识苹果"))),
            )
        }
        rule.onNodeWithTag("home-module-english-basic", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home-module-english-basic", useUnmergedTree = true).performClick()
        rule.onNode(hasText("今日 1 项", substring = true), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home-item-t1", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `探索页能列出包内活动`() {
        rule.setContent {
            ChildHome(
                tasks = emptyList(),
                onTaskClick = {},
                onParentEntry = {},
                packs = listOf(pack(activities = listOf("字母歌", "水果卡"))),
            )
        }
        rule.onNodeWithTag("home-tab-explore", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("home-module-english-basic", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("home-item-字母歌", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `搜索命中活动并回调试玩`() {
        var picked: String? = null
        rule.setContent {
            ChildHome(
                tasks = emptyList(),
                onTaskClick = {},
                onParentEntry = {},
                packs = listOf(pack(activities = listOf("字母歌", "水果卡"))),
                onFreePlay = { picked = it.code },
            )
        }
        rule.onNodeWithTag("home-search", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("home-search-input", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("home-search-input", useUnmergedTree = true).performTextInput("字母")
        rule.onNodeWithTag("home-hit-act-字母歌", useUnmergedTree = true).performClick()
        assertEquals("字母歌", picked)
    }

    @Test
    fun `搜不到时给空结果提示`() {
        rule.setContent {
            ChildHome(
                tasks = emptyList(),
                onTaskClick = {},
                onParentEntry = {},
                packs = listOf(pack(activities = listOf("字母歌"))),
            )
        }
        rule.onNodeWithTag("home-search", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("home-search-input", useUnmergedTree = true).performClick()
        rule.onNodeWithTag("home-search-input", useUnmergedTree = true).performTextInput("数学")
        rule.onNode(hasText("没有找到", substring = true), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `孩子两个以上才弹切换面板`() {
        var switched: String? = null
        rule.setContent {
            ChildHome(
                tasks = emptyList(),
                onTaskClick = {},
                onParentEntry = {},
                children = listOf(ChildOption("p1", "小明"), ChildOption("p2", "小美")),
                currentProfileId = "p1",
                onSwitchChild = { switched = it },
            )
        }
        rule.onNodeWithTag("home-avatar", useUnmergedTree = true).performClick()
        rule.onNode(hasText("谁在学？", substring = true), useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithTag("home-child-p2", useUnmergedTree = true).performClick()
        assertEquals("p2", switched)
    }
}
