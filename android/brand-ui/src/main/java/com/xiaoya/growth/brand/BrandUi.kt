package com.xiaoya.growth.brand

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlin.math.min

/**
 * 品牌动效的单一入口（手机 / 平板 / TV 共用，全部是 **Lottie JSON**，不用视频、不用 GIF）。
 *
 * 动画文件：`assets/lottie/splash.json`（启动页）与 `assets/lottie/loading.json`（加载中）。
 * 只给宽度、高度按动画自身宽高比推出来，所以横版（556×240）和方形（600×600）都不会被压扁；
 * 想换动画只覆盖这两个 json，代码不用改。文件缺失时才回退到内置轻量动效，避免空屏。
 *
 * 尺寸口径：一律按**屏幕短边**取比例并夹上下限，5 寸手机、10 寸平板、55 寸电视占屏比例一致。
 */

private const val ASSET_SPLASH = "lottie/splash.json"
private const val ASSET_LOADING = "lottie/loading.json"

/** 双端各取一套底色，默认给触屏端。 */
object BrandColors {
    val Cream = Color(0xFFFFF9EC)
    val Ink = Color(0xFF0F2419)
    val Sprout = Color(0xFF7CB342)
    val DeepGreen = Color(0xFF2E7D32)
    val Mint = Color(0xFFB9F6CA)
}

/**
 * 启动页：整屏铺底 + 居中 Lottie 动画 + 品牌名。
 * 只负责「长什么样」，什么时候消失由宿主控制（数据就绪 + 最短停留时间）。
 */
@Composable
fun BrandSplash(
    modifier: Modifier = Modifier,
    background: Color = BrandColors.Cream,
    title: String = "小芽成长",
    subtitle: String? = "每天一点点，慢慢长高高",
    titleColor: Color = BrandColors.DeepGreen,
    subtitleColor: Color = Color(0xFF8D8D8D),
) {
    BoxWithConstraints(
        modifier.fillMaxSize().background(background),
        contentAlignment = Alignment.Center,
    ) {
        // 启动页动画宽度取短边 58%，夹在 200–440dp；横版动画按宽度走，占屏更饱满
        val artWidth = clampSize(min(maxWidth.value, maxHeight.value) * 0.58f, 200f, 440f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandLottie(
                asset = ASSET_SPLASH,
                width = artWidth.dp,
                loop = true,
                fallback = { SplashFallback((artWidth * 0.56f).dp) },
            )
            Spacer(Modifier.height((artWidth * 0.035f).coerceIn(8f, 18f).dp))
            Text(
                title,
                fontSize = (artWidth * 0.072f).coerceIn(18f, 32f).sp,
                fontWeight = FontWeight.Black,
                color = titleColor,
            )
            if (subtitle != null) {
                Spacer(Modifier.height((artWidth * 0.016f).coerceIn(4f, 8f).dp))
                Text(
                    subtitle,
                    fontSize = (artWidth * 0.028f).coerceIn(11f, 16f).sp,
                    color = subtitleColor,
                )
            }
        }
    }
}

/**
 * 加载动效（视频缓冲、导入资源包、首屏等统一用它）。
 * 居中由调用方保证；[size] 是动画宽度，方形动画高度与之相同。
 */
@Composable
fun BrandLoading(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    tint: Color = BrandColors.Sprout,
    label: String? = null,
    labelColor: Color = Color(0xFF8D8D8D),
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BrandLottie(
            asset = ASSET_LOADING,
            width = size,
            loop = true,
            fallback = { LoadingFallback(size, tint) },
        )
        if (label != null) {
            Spacer(Modifier.height((size.value * 0.08f).coerceAtLeast(4f).dp))
            Text(label, fontSize = (size.value * 0.14f).coerceIn(10f, 15f).sp, color = labelColor)
        }
    }
}

/** 按容器短边比例算加载动效尺寸，夹在 72–160dp。 */
@Composable
fun BoxWithConstraintsScope.loadingSize(ratio: Float = 0.16f): Dp =
    clampSize(min(maxWidth.value, maxHeight.value) * ratio, 72f, 160f).dp

private fun clampSize(value: Float, minValue: Float, maxValue: Float): Float =
    value.coerceIn(minValue, maxValue)

/**
 * 预热两段动画：在 Application.onCreate 里调一次，把 1MB 的 json 解析挪到启动页之前，
 * 否则解析慢的设备上启动页会先闪兜底动效再切真动画（看着就像「没生效」）。
 * Lottie 内部按 asset 名做缓存，这里解析完 `rememberLottieComposition` 直接命中缓存。
 */
fun preloadBrandAnimations(context: android.content.Context) {
    val app = context.applicationContext
    listOf(ASSET_SPLASH, ASSET_LOADING).forEach { asset ->
        runCatching { com.airbnb.lottie.LottieCompositionFactory.fromAsset(app, asset) }
    }
}

/**
 * 只给宽度，高度按动画自身宽高比算（比例常量由 `tools/import-brand-lottie.py` 生成）。
 * Lottie 6 的 `LottieAnimation` 没有 colorFilter 参数，要换色直接改 json（tint 只作用于兜底动效）。
 */
@Composable
private fun BrandLottie(
    asset: String,
    width: Dp,
    loop: Boolean,
    fallback: @Composable () -> Unit,
) {
    val composition = rememberLottieComposition(LottieCompositionSpec.Asset(asset)).value
    if (composition != null) {
        val progress by animateLottieCompositionAsState(
            composition = composition,
            iterations = if (loop) LottieConstants.IterateForever else 1,
        )
        val aspect = if (asset == ASSET_SPLASH) BrandAspect.SPLASH else BrandAspect.LOADING
        val height = (width.value / (if (aspect > 0f) aspect else 1f)).dp
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier.width(width).height(height),
        )
    } else {
        fallback()
    }
}

/** 兜底：一颗呼吸的小芽（没有动画文件时也不至于空屏）。 */
@Composable
private fun SplashFallback(size: Dp) {
    val t = rememberInfiniteTransition(label = "splash")
    val scale by t.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splashScale",
    )
    val ring by t.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "splashRing",
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size)
                .alpha((1f - ring) * 0.35f)
                .clip(CircleShape)
                .background(BrandColors.Mint),
        )
        Box(Modifier.size(size * 0.72f).clip(CircleShape).background(Color(0xFFE9F7E4)))
        Text("🌱", fontSize = (size.value * 0.40f).sp, modifier = Modifier.scale(scale))
    }
}

/** 兜底：三颗依次落下的小绿点。 */
@Composable
private fun LoadingFallback(size: Dp, tint: Color) {
    val t = rememberInfiniteTransition(label = "loading")
    val dot = size.value * 0.22f
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Row(
            horizontalArrangement = Arrangement.spacedBy((dot * 0.45f).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                val bounce by t.animateFloat(
                    initialValue = 0.55f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        tween(520, delayMillis = index * 130, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse,
                    ),
                    label = "dot$index",
                )
                Box(
                    Modifier.size(dot.dp)
                        .scale(1f, bounce)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = if (bounce > 0.8f) 1f else 0.65f)),
                )
            }
        }
    }
}
