import { readFileSync } from "node:fs";
import zlib from "node:zlib";
import ks from "kiwi-schema";

const raw = readFileSync(process.argv[2]);
const data = new Uint8Array(zlib.inflateRawSync(raw.subarray(16)));
console.log("inflated len", data.length);
console.log("head:", [...data.subarray(0, 32)].map((b) => b.toString(16).padStart(2, "0")).join(" "));

for (let off = 0; off <= 4; off++) {
  try {
    const bb = new ks.ByteBuffer(data.subarray(off));
    const schema = ks.decodeBinarySchema(bb);
    const names = schema.definitions.slice(0, 6).map((d) => d.name);
    const good = names.every((n) => /^[A-Za-z][A-Za-z0-9_]*$/.test(n));
    console.log(`off=${off} defs=${schema.definitions.length} pos=${bb._index} first=${good ? names.join(",") : "<bad>"}`);
    if (good && schema.definitions.length > 20) {
      const compiled = ks.compileSchema(schema);
      const msg = compiled.decodeMessage(bb);
      console.log("message keys:", Object.keys(msg).slice(0, 12).join(","), "pos", bb._index, "/", data.length);
      const nc = msg.nodeChanges || [];
      console.log("nodeChanges:", nc.length);
      if (nc.length) {
        const n = nc[0];
        console.log("node0:", JSON.stringify({ type: n.type, name: n.name, size: n.size, transform: n.transform }).slice(0, 400));
        const t = nc.find((x) => x.characters);
        if (t) console.log("text node:", JSON.stringify({ name: t.name, characters: t.characters, fontSize: t.fontSize, size: t.size }).slice(0, 300));
      }
    }
  } catch (e) {
    console.log(`off=${off} ERR ${e.message}`);
  }
}
