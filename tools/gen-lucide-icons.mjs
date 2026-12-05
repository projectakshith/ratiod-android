// Writes LucideIcons.kt with the named lucide-react icons. Pass every icon the app uses, not just new ones:
//   node gen-lucide-icons.mjs node_modules/lucide-react ../android/app/src/main/java/com/ratiod/portalprobe/ui/icons/LucideIcons.kt Zap Calculator ...
import fs from 'fs';
import path from 'path';
const [,, root, out, ...names] = process.argv;
const index = fs.readFileSync(path.join(root, 'dist/esm/lucide-react.js'), 'utf8');
const fileFor = {};
for (const line of index.split('\n')) {
  const m = line.match(/^export \{(.*)\} from '\.\/icons\/(.*)\.js';/);
  if (!m) continue;
  for (const part of m[1].split(',')) {
    const a = part.trim().match(/default as (\w+)/);
    if (a) fileFor[a[1]] = m[2];
  }
}
const num = (v) => Number(v);
const toPath = ([tag, a]) => {
  switch (tag) {
    case 'path': return a.d;
    case 'circle': { const cx=num(a.cx), cy=num(a.cy), r=num(a.r);
      return `M${cx - r} ${cy}a${r} ${r} 0 1 0 ${2*r} 0a${r} ${r} 0 1 0 ${-2*r} 0Z`; }
    case 'ellipse': { const cx=num(a.cx), cy=num(a.cy), rx=num(a.rx), ry=num(a.ry);
      return `M${cx - rx} ${cy}a${rx} ${ry} 0 1 0 ${2*rx} 0a${rx} ${ry} 0 1 0 ${-2*rx} 0Z`; }
    case 'line': return `M${a.x1} ${a.y1}L${a.x2} ${a.y2}`;
    case 'polyline': return 'M' + a.points.trim().split(/\s+/).join('L');
    case 'polygon': return 'M' + a.points.trim().split(/\s+/).join('L') + 'Z';
    case 'rect': {
      const x=num(a.x||0), y=num(a.y||0), w=num(a.width), h=num(a.height);
      let rx = a.rx != null ? num(a.rx) : (a.ry != null ? num(a.ry) : 0);
      let ry = a.ry != null ? num(a.ry) : rx;
      rx = Math.min(rx, w/2); ry = Math.min(ry, h/2);
      if (!rx) return `M${x} ${y}H${x+w}V${y+h}H${x}Z`;
      return `M${x+rx} ${y}H${x+w-rx}A${rx} ${ry} 0 0 1 ${x+w} ${y+ry}V${y+h-ry}A${rx} ${ry} 0 0 1 ${x+w-rx} ${y+h}H${x+rx}A${rx} ${ry} 0 0 1 ${x} ${y+h-ry}V${y+ry}A${rx} ${ry} 0 0 1 ${x+rx} ${y}Z`;
    }
    default: throw new Error('unsupported ' + tag);
  }
};
let kt = `package com.ratiod.portalprobe.ui.icons\n\n// Generated from lucide-react v0.475.0 (ISC license) by tools/gen-lucide-icons.mjs.\n// Each icon is a list of SVG path strings in a 24x24 viewBox, stroked by LucideIcon.\n\nobject Lucide {\n`;
for (const name of [...new Set(names)].sort()) {
  const file = fileFor[name];
  if (!file) throw new Error('unknown icon ' + name);
  const src = fs.readFileSync(path.join(root, 'dist/esm/icons', file + '.js'), 'utf8');
  const body = src.match(/const __iconNode = (\[[\s\S]*?\]);\n/)[1];
  const nodes = Function('return ' + body)();
  const paths = nodes.map(toPath).map((d) => JSON.stringify(d));
  kt += `    val ${name} = LucideIconData("${name}", listOf(\n        ${paths.join(',\n        ')}\n    ))\n`;
}
kt += '}\n';
fs.writeFileSync(out, kt);
console.log('wrote', names.length, 'icons');
