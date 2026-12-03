// 猜压缩方式：对 header 之后的数据试 inflate / inflateRaw / brotli。
import { readFileSync } from "node:fs";
import zlib from "node:zlib";

const buf = readFileSync(process.argv[2]);
for (const off of [12, 16, 20]) {
  const slice = buf.subarray(off);
  for (const [name, fn] of [
    ["inflate", () => zlib.inflateSync(slice)],
    ["inflateRaw", () => zlib.inflateRawSync(slice)],
    ["brotli", () => zlib.brotliDecompressSync(slice)],
    ["gunzip", () => zlib.gunzipSync(slice)],
  ]) {
    try {
      const out = fn();
      const head = [...out.subarray(0, 16)].map((b) => b.toString(16).padStart(2, "0")).join(" ");
      console.log(`off=${off} ${name} OK len=${out.length} head=${head}`);
      break;
    } catch (e) {
      console.log(`off=${off} ${name} fail ${e.code || e.message}`);
    }
  }
}
