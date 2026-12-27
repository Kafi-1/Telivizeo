const fs = require("fs");
const file = process.argv[2];
const buf = fs.readFileSync(file);
function u2(o) { return buf.readUInt16LE(o); }
function u4(o) { return buf.readUInt32LE(o); }

let strings = [];
let resMap = [];
let pos = 8;
let patched = false;

function readPool(off) {
  const hsize = u2(off + 2), cnt = u4(off + 8), flags = u4(off + 16), so = u4(off + 20);
  const utf8 = (flags & 256) !== 0;
  const res = [];
  for (let i = 0; i < cnt; i++) {
    let p = off + so + u4(off + hsize + i * 4);
    if (utf8) {
      let l = buf[p++]; if (l & 0x80) p++;
      let l2 = buf[p++]; if (l2 & 0x80) p++;
      let e = buf.indexOf(0, p);
      res.push(buf.slice(p, e).toString("utf8"));
    } else {
      let l = u2(p); p += 2;
      if (l & 0x8000) p += 2;
      let e = p; while (u2(e) !== 0) e += 2;
      res.push(buf.slice(p, e).toString("utf16le"));
    }
  }
  return res;
}

while (pos < buf.length) {
  const type = u2(pos), hsize = u2(pos + 2), size = u4(pos + 4);
  if (size === 0) break;
  if (type === 0x0001) {
    strings = readPool(pos);
  } else if (type === 0x0180) {
    const n = (size - hsize) / 4;
    for (let i = 0; i < n; i++) resMap.push(u4(pos + hsize + i * 4));
  } else if (type === 0x0102) {
    const name = strings[u4(pos + 20)];
    if (name === "uses-sdk") {
      const attrStart = u2(pos + 24), attrSize = u2(pos + 26), attrCnt = u2(pos + 28);
      for (let i = 0; i < attrCnt; i++) {
        const a = pos + 16 + attrStart + i * attrSize;
        const nm = strings[u4(a + 4)];
        const raw = u4(a + 8);
        const res0 = u4(a + 13);
        const dt = buf[a + 15];
        const data = u4(a + 16);
        if (nm === "minSdkVersion" || res0 === 0x0101020c) {
          console.log("found uses-sdk minSdkVersion:", data, "type:", dt, "raw:", raw);
          if (dt === 0x10 && data === 21) {
            buf.writeUInt32LE(19, a + 16);
            patched = true;
            console.log("patched minSdkVersion 21 -> 19");
          } else if (dt === 0x10 && data <= 19) {
            console.log("minSdk already <=", data);
          } else {
            console.log("unexpected minSdk value/type");
          }
        }
      }
    }
  }
  pos += size;
}

if (!patched) {
  console.error("minSdkVersion 21 not found / not patched");
  process.exit(1);
}
fs.writeFileSync(file, buf);
console.log("wrote", file);
