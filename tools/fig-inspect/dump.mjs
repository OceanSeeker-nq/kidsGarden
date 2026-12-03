// .fig (fig-kiwi) 解析：header = "fig-kiwi" + ver(u32) + schemaLen(u32)
// schema 段 = raw deflate；message 段 = u32 长度 + zstd。
// 用法: node dump.mjs <canvas.fig> [out.json]
import { readFileSync, writeFileSync } from "node:fs";
import zlib from "node:zlib";
import ks from "kiwi-schema";

export function loadFig(path) {
  const raw = readFileSync(path);
  if (raw.toString("latin1", 0, 8) !== "fig-kiwi") throw new Error("not a fig-kiwi file");
  const version = raw.readUInt32LE(8);
  const schemaLen = raw.readUInt32LE(12);
  const schemaBytes = zlib.inflateRawSync(raw.subarray(16, 16 + schemaLen));
  const msgOff = 16 + schemaLen;
  const msgLen = raw.readUInt32LE(msgOff);
  const msgBytes = zlib.zstdDecompressSync(raw.subarray(msgOff + 4, msgOff + 4 + msgLen));

  const bb = new ks.ByteBuffer(new Uint8Array(schemaBytes));
  const schema = ks.decodeBinarySchema(bb);
  const compiled = ks.compileSchema(schema);
  const message = compiled.decodeMessage(new ks.ByteBuffer(new Uint8Array(msgBytes)));
  return { version, schema, message };
}

const path = process.argv[2];
const outJson = process.argv[3] || "fig-nodes.json";
const { version, message } = loadFig(path);
const changes = message.nodeChanges || [];

const children = new Map();
const key = (g) => (g ? `${g.sessionID}:${g.localID}` : "root");
for (const c of changes) {
  const p = c.parentIndex ? key(c.parentIndex.guid) : null;
  if (!children.has(p)) children.set(p, []);
  children.get(p).push(c);
}

const id = (t) =>
  t ? { a: t.m00 ?? 1, b: t.m10 ?? 0, c: t.m01 ?? 0, d: t.m11 ?? 1, e: t.m02 ?? 0, f: t.m12 ?? 0 } : { a: 1, b: 0, c: 0, d: 1, e: 0, f: 0 };
const mul = (p, q) => ({
  a: p.a * q.a + p.c * q.b, b: p.b * q.a + p.d * q.b,
  c: p.a * q.c + p.c * q.d, d: p.b * q.c + p.d * q.d,
  e: p.a * q.e + p.c * q.f + p.e, f: p.b * q.e + p.d * q.f + p.f,
});

const SKIP = new Set(["guid", "parentIndex", "phase", "type", "name", "size", "transform", "style", "styleId",
  "vectorData", "fillGeometry", "strokeGeometry", "stackChildren", "children", "fillPaints", "strokePaints", "frameMaskDisabled"]);

const rows = [];
function walk(c, parentM, depth, parentPath) {
  const m = mul(parentM, id(c.transform));
  const w = (c.size?.x ?? 0) * Math.hypot(m.a, m.b);
  const h = (c.size?.y ?? 0) * Math.hypot(m.c, m.d);
  const row = { depth, type: c.type, name: c.name || "", x: +m.e.toFixed(2), y: +m.f.toFixed(2), w: +w.toFixed(2), h: +h.toFixed(2) };
  for (const [k, v] of Object.entries(c)) {
    if (SKIP.has(k) || v === undefined || v === null) continue;
    if (typeof v === "object") {
      if (v.value !== undefined && (typeof v.value === "number")) row[k] = +v.value.toFixed(2);
      else if (Array.isArray(v)) row[k] = v.map((x) => (x && x.value !== undefined ? x.value : x));
      else if (v.r !== undefined) row[k] = `#${[v.r, v.g, v.b].map((n) => Math.round(n * 255).toString(16).padStart(2, "0")).join("")}`;
      else if (v.x !== undefined) row[k] = `${+v.x.toFixed(1)},${+v.y.toFixed(1)}`;
    } else if (typeof v === "number") row[k] = +v.toFixed(2);
    else row[k] = v;
  }
  rows.push(row);
  const p = parentPath ? `${parentPath}/${row.name}` : row.name;
  for (const ch of children.get(key(c.guid)) || []) walk(ch, m, depth + 1, p);
}

for (const root of children.get(null) || []) walk(root, { a: 1, b: 0, c: 0, d: 1, e: 0, f: 0 }, 0, "");
writeFileSync(outJson, JSON.stringify({ version, rows }, null, 1), "utf8");

for (const r of rows) {
  const bits = [`${"  ".repeat(r.depth)}${r.type} "${r.name}"`, `${r.w}x${r.h}@${r.x},${r.y}`];
  if (r.characters) bits.push(`«${String(r.characters).replace(/\n/g, "\\n").slice(0, 30)}»`);
  if (r.fontSize) bits.push(`fs=${r.fontSize}`);
  if (r.cornerRadius) bits.push(`r=${r.cornerRadius}`);
  if (r.stackHorizontalPadding !== undefined) bits.push(`padH=${r.stackHorizontalPadding}`);
  if (r.stackVerticalPadding !== undefined) bits.push(`padV=${r.stackVerticalPadding}`);
  if (r.stackSpacing) bits.push(`gap=${r.stackSpacing}`);
  if (r.stackMode) bits.push(`mode=${r.stackMode}`);
  if (r.background) bits.push(`bg=${r.background}`);
  console.log(bits.join("  "));
}
console.log(`\n# version=${version} nodes=${rows.length} -> ${outJson}`);
