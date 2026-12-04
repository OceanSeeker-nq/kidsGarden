package com.xiaoya.growth.feature.parent

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 家长门冒烟测试（Robolectric + Compose UI test，不需要模拟器）。
 *
 * 覆盖三件最容易回归的事：键盘 0-9 齐全且没有确认/取消按钮、
 * 答对自动放行、答错不放行。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land")
class ParentGateTest {

    @get:Rule
    val rule = createComposeRule()

    private val cn = listOf("壹", "贰", "叁", "肆", "伍", "陆", "柒", "捌", "玖")

    /** 从「玖 X 玖 =」里读回两个因数。 */
    private fun factors(): Pair<Int, Int> {
        val node = rule.onNode(hasText("=", substring = true)).fetchSemanticsNode()
        val text = node.config[SemanticsProperties.Text].joinToString("") { it.text }.filterNot { it.isWhitespace() }
        val m = Regex("""(.)X(.)""").find(text) ?: error("算式读不出来：$text")
        val a = cn.indexOf(m.groupValues[1]) + 1
        val b = cn.indexOf(m.groupValues[2]) + 1
        assertTrue("算式解析失败：$text", a in 1..9 && b in 1..9)
        return a to b
    }

    private fun typeNumber(value: Int) = value.toString().forEach { d ->
        rule.onNodeWithText(d.toString()).performClick()
    }

    @Test
    fun `数字键齐全并且没有确认取消按钮`() {
        rule.setContent { ParentGate(onPass = {}, onCancel = {}) }
        (0..9).forEach { rule.onNodeWithText(it.toString()).assertIsDisplayed() }
        rule.onNodeWithText("确认").assertDoesNotExist()
        rule.onNodeWithText("取消").assertDoesNotExist()
        rule.onNodeWithText("家长确认").assertIsDisplayed()
    }

    @Test
    fun `答对自动放行`() {
        var passed = false
        rule.setContent { ParentGate(onPass = { passed = true }, onCancel = {}) }

        val (a, b) = factors()
        typeNumber(a * b)
        rule.mainClock.advanceTimeBy(800)

        assertTrue("答对后应自动 onPass", passed)
    }

    @Test
    fun `答错不放行`() {
        var passed = false
        rule.setContent { ParentGate(onPass = { passed = true }, onCancel = {}) }

        // 两位数最大乘积 81，输 99 一定不对
        typeNumber(99)
        rule.mainClock.advanceTimeBy(800)

        assertEquals(false, passed)
    }

    @Test
    fun `连错三次进入冷却`() {
        rule.setContent { ParentGate(onPass = {}, onCancel = {}) }
        repeat(3) {
            typeNumber(99)
            rule.mainClock.advanceTimeBy(700)
        }
        rule.onNode(hasText("秒后再试", substring = true)).assertIsDisplayed()
    }
}
