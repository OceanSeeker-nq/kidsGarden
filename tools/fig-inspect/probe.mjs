// 探测 .fig 头部长度：从不同 offset 尝试解 kiwi schema，打印可读的 definition 名。
import { readFileSync } from "node:fs";
import ks from "kiwi-schema";

const buf = new Uint8Array(readFileSync(process.argv[2]));
for (let off = 8; off <= 24; off++) {
  try {
    const bb = new ks.ByteBuffer(buf.subarray(off));
    const schema = ks.decodeBinarySchema(bb);
    const names = schema.definitions.slice(0, 5).map((d) => d.name);
    const ok = names.every((n) => /^[A-Za-z_]+$/.test(n));
    console.log(`off=${off} defs=${schema.definitions.length} pos=${bb._index} first=${ok ? names.join(",") : "<garbage>"}`);
  } catch (e) {
    console.log(`off=${off} ERR ${e.message}`);
  }
}
