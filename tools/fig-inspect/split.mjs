import { readFileSync, writeFileSync } from "node:fs";
import zlib from "node:zlib";

const raw = readFileSync(process.argv[2]);
const start = 16;

function works(end) {
  try { zlib.inflateRawSync(raw.subarray(start, end)); return true; } catch { return false; }
}

let lo = start + 1, hi = raw.length;
if (!works(hi)) { console.log("whole buffer fails"); process.exit(1); }
while (lo < hi) {
  const mid = (lo + hi) >> 1;
  if (works(mid)) hi = mid; else lo = mid + 1;
}
const boundary = lo;
const first = zlib.inflateRawSync(raw.subarray(start, boundary));
console.log("stream1 bytes:", boundary - start, "-> out", first.length);

const rest = raw.subarray(boundary);
console.log("rest bytes:", rest.length, [...rest.subarray(0, 12)].map(b => b.toString(16).padStart(2, "0")).join(" "));
try {
  const second = zlib.inflateRawSync(rest);
  writeFileSync("canvas-schema.bin", first);
  writeFileSync("canvas-message.bin", second);
  console.log("stream2 out:", second.length, "head:", [...second.subarray(0, 24)].map(b => b.toString(16).padStart(2, "0")).join(" "));
} catch (e) {
  console.log("stream2 fail:", e.message);
  writeFileSync("canvas-schema.bin", first);
}
