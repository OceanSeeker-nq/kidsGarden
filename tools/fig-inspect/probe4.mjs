import { readFileSync, writeFileSync } from "node:fs";
import zlib from "node:zlib";
import ks from "kiwi-schema";

const raw = readFileSync(process.argv[2]);
const data = new Uint8Array(zlib.inflateRawSync(raw.subarray(16)));
writeFileSync("inflated.bin", data);

const s = Buffer.from(data).toString("latin1");
for (const probe of ["NodeChange", "TextNode", "nodeChanges", "FigKiwi", "message", "MessageType"]) {
  const hits = [];
  let i = s.indexOf(probe);
  while (i >= 0 && hits.length < 6) { hits.push(i); i = s.indexOf(probe, i + 1); }
  console.log(probe, "->", hits.join(","));
}

const bb = new ks.ByteBuffer(data);
const schema = ks.decodeBinarySchema(bb);
console.log("defs", schema.definitions.length, "consumed", bb._index, "of", data.length);
// 打印后 6 个 definition 与字段数，判断 schema 是否读到垃圾
for (const d of schema.definitions.slice(-4)) console.log("def", d.name, "fields", d.fields.length, "kind", d.kind);
console.log("left bytes head:", [...data.subarray(bb._index, bb._index + 24)].map((b) => b.toString(16).padStart(2, "0")).join(" "));
