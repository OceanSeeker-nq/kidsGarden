#!/usr/bin/env node
/**
 * 把 Lottie 启动动画的「第 0 帧」渲染成静态 PNG，供启动页在解析完成前占位。
 *
 * 为什么要它：`splash.json` 有 1MB，Lottie 是异步解析，Compose 首帧拿不到 composition。
 * 如果这时画兜底动效，用户会看到「先一个 logo 再动图」；如果什么都不画，就是一段纯色留白，
 * 观感像卡死。贴一张和动画第 0 帧完全重合的静态图，画面立刻就有，解析完从第 0 帧接着播，
 * 中间没有空窗，也没有多余元素。
 *
 * 换启动动画后重跑一次即可（占位图必须和动画首帧对齐，否则切换会跳）：
 *
 *   npm i --no-save lottie-web playwright-core
 *   node tools/render-splash-frame.js \
 *     android/app-tablet/src/main/assets/lottie/splash.json \
 *     android/brand-ui/src/main/res/drawable-nodpi/splash_first_frame.png
 *
 * 浏览器默认复用 Playwright 已下载的 chrome-headless-shell；也可用 CHROME_PATH 指定。
 */

const fs = require('fs');
const path = require('path');
const os = require('os');

const [, , jsonPath, outPath] = process.argv;
if (!jsonPath || !outPath) {
  console.error('用法: node tools/render-splash-frame.js <splash.json> <out.png>');
  process.exit(1);
}

const data = JSON.parse(fs.readFileSync(jsonPath, 'utf8'));
const width = data.w || 556;
const height = data.h || 240;
const scale = Number(process.env.SCALE || 2);

function findChrome() {
  if (process.env.CHROME_PATH) return process.env.CHROME_PATH;
  const base = path.join(os.homedir(), 'AppData', 'Local', 'ms-playwright');
  if (!fs.existsSync(base)) return undefined;
  for (const dir of fs.readdirSync(base)) {
    if (!dir.startsWith('chromium_headless_shell')) continue;
    const root = path.join(base, dir);
    for (const sub of fs.readdirSync(root)) {
      const exe = path.join(root, sub, 'chrome-headless-shell.exe');
      if (fs.existsSync(exe)) return exe;
    }
  }
  return undefined;
}

(async () => {
  const { chromium } = require('playwright-core');
  const lottieJs = fs.readFileSync(require.resolve('lottie-web/build/player/lottie.min.js'), 'utf8');

  const browser = await chromium.launch({ executablePath: findChrome() });
  const page = await browser.newPage({
    viewport: { width, height },
    deviceScaleFactor: scale,
  });
  await page.setContent(
    `<html><body style="margin:0;background:transparent">
       <div id="stage" style="width:${width}px;height:${height}px"></div>
     </body></html>`,
  );
  await page.addScriptTag({ content: lottieJs });
  await page.evaluate(
    ([animationData, w, h]) =>
      new Promise((resolve, reject) => {
        const anim = lottie.loadAnimation({
          container: document.getElementById('stage'),
          renderer: 'svg',
          loop: false,
          autoplay: false,
          animationData,
        });
        anim.addEventListener('DOMLoaded', () => {
          anim.goToAndStop(0, true);
          setTimeout(resolve, 250); // 等 SVG 真正上屏再截
        });
        anim.addEventListener('data_failed', reject);
      }),
    [data, width, height],
  );

  fs.mkdirSync(path.dirname(path.resolve(outPath)), { recursive: true });
  await page.locator('#stage').screenshot({ path: outPath, omitBackground: true });
  await browser.close();

  const kb = (fs.statSync(outPath).size / 1024).toFixed(1);
  console.log(`OK ${outPath}  ${width * scale}x${height * scale}  ${kb} KB`);
})();
