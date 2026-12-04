package com.xiaoya.growth.brand

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
 * 启动页：整屏铺底 + 居中 Lottie 动画，**不叠任何文字**（动画自己就是画面）。
 * 只负责「长什么样」，什么时候消失由宿主控制（数据就绪 + 最短停留时间）。
 * 底色要和 Activity 主题里的 `windowSplashScreenBackground` 一致，系统屏切过来才看不出接缝。
 */
@Composable
fun BrandSplash(
    modifier: Modifier = Modifier,
    background: Color = BrandColors.Cream,
) {
    BoxWithConstraints(
        modifier.fillMaxSize().background(background),
        contentAlignment = Alignment.Center,
    ) {
        // 没有文字后动画可以做大：宽取短边 62%，夹在 220–560dp；横版动画按宽度走
        val artWidth = clampSize(min(maxWidth.value, maxHeight.value) * 0.62f, 220f, 560f)
        BrandLottie(
            asset = ASSET_SPLASH,
            width = artWidth.dp,
            loop = true,
            fallback = { SplashFallback((artWidth * 0.5f).dp) },
            // 解析没完成时先顶一张「动画第 0 帧」的静态图：
            // 画面立刻就有，解析完动画从第 0 帧接着走，接缝看不出来；
            // 既不会空一段像卡死，也不会先闪一个多余的 logo。
            placeholder = { SplashFirstFrame(artWidth.dp) },
        )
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
 * 预热两段动画：在 Application.onCreate 里调一次，把 1MB 的 json 解析提前到启动页之前。
 * 注意 `fromAsset` 是**异步**的，只负责把解析往前挪，并不保证首帧就有缓存；
 * 解析没完成时 `BrandLottie` 保持宿主底色（不画兜底），所以不会闪出多余的 logo。
 * Lottie 内部按 asset 名做缓存，解析完成后 `rememberLottieComposition` 会直接命中。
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
    placeholder: @Composable () -> Unit = {},
) {
    val state = rememberLottieComposition(LottieCompositionSpec.Asset(asset))
    val composition = state.value
    when {
        composition != null -> {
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
        }
        // 还在解析：交给调用方决定先放什么（启动页放静态首帧，加载动效放空）。
        !state.isFailure -> placeholder()
        // 只有 json 真的解析失败（文件缺失/损坏）才退回兜底动效，避免永远空屏
        else -> fallback()
    }
}

/**
 * 启动动画第 0 帧的静态快照，从 `assets/lottie/splash.json` 渲染导出（见 `tools/render-splash-frame.js`）。
 * 尺寸口径与 [BrandLottie] 完全一致，所以切到真动画时人物位置分毫不差。
 */
@Composable
private fun SplashFirstFrame(width: Dp) {
    val aspect = BrandAspect.SPLASH
    Image(
        painter = painterResource(R.drawable.splash_first_frame),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .width(width)
            .height((width.value / (if (aspect > 0f) aspect else 1f)).dp),
    )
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
