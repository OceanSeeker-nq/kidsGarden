package com.xiaoya.growth.brand

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * 全站字体。
 *
 * - [Ui]：Nunito，圆润、字怀大，做界面正文与按钮；中文字符由系统字体（思源黑/苹方）自动兜底。
 * - [Display]：站酷快乐体，手写感，只给标题、品牌名、大号鼓励语；小字号可读性差，别用在正文。
 * - [Reading]：Baloo 2，字母 a/g 单层写法，贴近儿童认读习惯，用于单词、字母卡这类英文内容。
 *
 * 三个家族都放在 `:brand-ui` 的 `res/font` 里，双端共用，换字体只换文件不改代码。
 */
object XiaoyaFonts {

    val Ui: FontFamily = FontFamily(
        Font(R.font.nunito_regular, FontWeight.Normal),
        Font(R.font.nunito_semibold, FontWeight.SemiBold),
        Font(R.font.nunito_bold, FontWeight.Bold),
        Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
        // 900 也落到 ExtraBold：Nunito 没有 Black，避免合成粗体糊字
        Font(R.font.nunito_extrabold, FontWeight.Black),
    )

    val Display: FontFamily = FontFamily(
        Font(R.font.zcool_kuaile, FontWeight.Normal),
        Font(R.font.zcool_kuaile, FontWeight.Bold),
        Font(R.font.zcool_kuaile, FontWeight.Black),
    )

    val Reading: FontFamily = FontFamily(
        Font(R.font.baloo2_bold, FontWeight.Bold),
        Font(R.font.baloo2_extrabold, FontWeight.ExtraBold),
        Font(R.font.baloo2_extrabold, FontWeight.Black),
    )
}

/**
 * Material3 排版：标题层用站酷快乐体（中文活泼），正文/标签层用 Nunito（拉丁圆润）。
 * 代码里 `Text(fontSize = ...)` 只覆盖字号，家族仍从这里继承，所以接主题即全局生效。
 */
fun xiaoyaTypography(): Typography {
    val base = Typography()
    fun TextStyle.display() = copy(fontFamily = XiaoyaFonts.Display)
    fun TextStyle.ui() = copy(fontFamily = XiaoyaFonts.Ui)
    return Typography(
        displayLarge = base.displayLarge.display(),
        displayMedium = base.displayMedium.display(),
        displaySmall = base.displaySmall.display(),
        headlineLarge = base.headlineLarge.display(),
        headlineMedium = base.headlineMedium.display(),
        headlineSmall = base.headlineSmall.display(),
        titleLarge = base.titleLarge.display(),
        titleMedium = base.titleMedium.ui(),
        titleSmall = base.titleSmall.ui(),
        bodyLarge = base.bodyLarge.ui(),
        bodyMedium = base.bodyMedium.ui(),
        bodySmall = base.bodySmall.ui(),
        labelLarge = base.labelLarge.ui(),
        labelMedium = base.labelMedium.ui(),
        labelSmall = base.labelSmall.ui(),
    )
}

/** 包一层主题：只换字体，颜色沿用调用方已有的色彩方案。 */
@Composable
fun XiaoyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        typography = xiaoyaTypography(),
        content = content,
    )
}
