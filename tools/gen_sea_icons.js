'use strict';
// Generates the Crabdoku creature icons from one shape list:
//   - Android vector drawables in app/src/main/res/drawable/
//   - an HTML preview sheet (path given as the first argument, optional)
//
// Usage:  node tools/gen_sea_icons.js [preview.html]
//
// Every creature is drawn on a 100x100 canvas with a white body and a dark
// outline, so it reads on any of the 8 region colours. Shapes are drawn in
// list order (later shapes on top).

const fs = require('fs');
const path = require('path');

const INK = '#20201E';
const BODY = '#FFFFFF';
const BLUSH = '#F6A8C4';
const SHARK = '#8FA9BC';
const SHARK_BELLY = '#E4EDF3';
const MOUTH = '#7A2E2E';

// ---- shape helpers -------------------------------------------------------
const ellipseD = (cx, cy, rx, ry) =>
  `M${cx - rx},${cy} a${rx},${ry} 0 1,0 ${2 * rx},0 a${rx},${ry} 0 1,0 ${-2 * rx},0 Z`;
const circleD = (cx, cy, r) => ellipseD(cx, cy, r, r);

const fill = (d, color, sw, extra) => ({ d, fill: color, stroke: sw ? INK : null, sw, ...extra });
const line = (d, sw, extra) => ({ d, fill: null, stroke: INK, sw, cap: 'round', join: 'round', ...extra });
const dot = (cx, cy, r, color) => ({ d: circleD(cx, cy, r), fill: color || INK });
const eye = (cx, cy, r) => [
  { d: circleD(cx, cy, r), fill: INK },
  { d: circleD(cx - r * 0.35, cy - r * 0.4, r * 0.38), fill: '#FFFFFF' },
];
const cheeks = (x1, x2, y) => [
  { d: ellipseD(x1, y, 4.2, 2.6), fill: BLUSH },
  { d: ellipseD(x2, y, 4.2, 2.6), fill: BLUSH },
];
// outlined "tube" (tentacle, leg): dark wide stroke, then a white narrower one
const tube = (d, w) => [
  { d, fill: null, stroke: INK, sw: w + 6, cap: 'round', join: 'round' },
  { d, fill: null, stroke: BODY, sw: w, cap: 'round', join: 'round' },
];
const mirrorX = (d) => d.replace(/([MLQCT])([^MLQCTZ]*)/g, (m, cmd, nums) => {
  const v = nums.trim().split(/[\s,]+/).map(Number);
  for (let i = 0; i < v.length; i += 2) v[i] = +(100 - v[i]).toFixed(2);
  const pairs = [];
  for (let i = 0; i < v.length; i += 2) pairs.push(v[i] + ',' + v[i + 1]);
  return cmd + pairs.join(' ') + ' ';
}).trim();
const both = (d, make) => [make(d), make(mirrorX(d))];

// ---- creatures -------------------------------------------------------------
function star(cx, cy, ro, ri) {
  const pts = [];
  for (let k = 0; k < 10; k++) {
    const r = k % 2 === 0 ? ro : ri;
    const a = (-90 + k * 36) * Math.PI / 180;
    pts.push([+(cx + r * Math.cos(a)).toFixed(1), +(cy + r * Math.sin(a)).toFixed(1)]);
  }
  return 'M' + pts.map((p) => p.join(',')).join(' L') + ' Z';
}

function spikes(cx, cy, r1, r2, angles) {
  return angles.map((deg) => {
    const a = deg * Math.PI / 180;
    const p = (r) => `${+(cx + r * Math.cos(a)).toFixed(1)},${+(cy + r * Math.sin(a)).toFixed(1)}`;
    return `M${p(r1)} L${p(r2)}`;
  }).join(' ');
}

const CREATURES = {
  crab: [
    ...both('M24,62 L10,64 M25,70 L11,78 M30,76 L21,88', (d) => line(d, 4.2)),
    ...both('M30,52 Q20,50 20,42', (d) => line(d, 4.2)),
    ...both('M20,44 C8,42 5,26 13,17 L20,26 L24,15 C35,21 33,40 20,44 Z', (d) => fill(d, BODY, 4, { join: 'round' })),
    fill(ellipseD(50, 60, 30, 20), BODY, 4.5),
    ...both('M43,43 L40,30', (d) => line(d, 4)),
    fill(circleD(40, 27, 6), BODY, 3.4),
    fill(circleD(60, 27, 6), BODY, 3.4),
    dot(40.5, 27.5, 2.8),
    dot(59.5, 27.5, 2.8),
    ...cheeks(34, 66, 62),
    line('M43,62 Q50,68 57,62', 3.6),
  ],

  fish: [
    fill('M68,52 L92,32 L87,52 L92,72 Z', BODY, 4, { join: 'round' }),
    fill('M32,34 Q46,12 62,34 Z', BODY, 4, { join: 'round' }),
    fill('M40,68 Q46,84 58,72 Z', BODY, 3.6, { join: 'round' }),
    fill(ellipseD(44, 52, 30, 22), BODY, 4.5),
    line('M50,37 Q57,52 50,67', 3.2),
    line('M60,44 q4,4 0,8 M66,48 q4,4 0,8 M60,56 q4,4 0,8', 2.6),
    fill(circleD(29, 47, 7.5), BODY, 3.2),
    ...eye(28, 47.5, 3.8),
    line('M14,57 Q18,60 22,56', 3.2),
    line(circleD(12, 26, 4) + ' ' + circleD(20, 14, 2.6), 2.4),
  ],

  octopus: [
    ...tube('M30,58 Q22,74 12,74', 6.5),
    ...tube('M41,61 Q38,78 30,88', 6.5),
    ...tube('M59,61 Q62,78 70,88', 6.5),
    ...tube('M70,58 Q78,74 88,74', 6.5),
    fill('M22,58 C20,14 80,14 78,58 Q50,68 22,58 Z', BODY, 4.5, { join: 'round' }),
    ...eye(40, 44, 4.6),
    ...eye(60, 44, 4.6),
    ...cheeks(31, 69, 53),
    line('M45,54 Q50,58 55,54', 3.4),
    line('M34,24 Q38,20 44,19', 2.6),
  ],

  turtle: [
    ...both('M32,38 Q12,24 9,38 Q16,48 32,46 Z', (d) => fill(d, BODY, 4, { join: 'round' })),
    ...both('M32,72 Q16,78 19,90 Q30,88 36,78 Z', (d) => fill(d, BODY, 4, { join: 'round' })),
    fill('M46,82 L50,93 L54,82 Z', BODY, 3.6, { join: 'round' }),
    fill(circleD(50, 18, 11), BODY, 4),
    fill(ellipseD(50, 56, 26, 29), BODY, 4.5),
    line('M50,42 L60,48 L60,61 L50,67 L40,61 L40,48 Z', 3),
    line('M50,42 L50,27 M60,48 L74,42 M60,61 L74,68 M50,67 L50,85 M40,61 L26,68 M40,48 L26,42', 3),
    dot(45.5, 16, 2.4),
    dot(54.5, 16, 2.4),
    line('M46.5,22 Q50,25 53.5,22', 2.6),
  ],

  starfish: [
    fill(star(50, 54, 44, 21), BODY, 5, { join: 'round' }),
    dot(50, 25, 2), dot(78, 45, 2), dot(67, 79, 2), dot(33, 79, 2), dot(22, 45, 2),
    ...eye(43.5, 51, 3.6),
    ...eye(56.5, 51, 3.6),
    ...cheeks(37, 63, 59),
    line('M45,60 Q50,65 55,60', 3.2),
  ],

  jellyfish: [
    line('M30,56 q-5,7 0,13 q5,7 0,12', 3.8),
    line('M43,58 q-5,7 0,13 q5,7 0,13 q-4,5 0,9', 3.8),
    line('M57,58 q5,7 0,13 q-5,7 0,13 q4,5 0,9', 3.8),
    line('M70,56 q5,7 0,13 q-5,7 0,12', 3.8),
    fill('M18,52 C18,10 82,10 82,52 Q74,60 66,52 Q58,60 50,52 Q42,60 34,52 Q26,60 18,52 Z', BODY, 4.5, { join: 'round' }),
    ...eye(40, 36, 4.2),
    ...eye(60, 36, 4.2),
    ...cheeks(31, 69, 44),
    line('M45,44 Q50,49 55,44', 3.4),
    line('M28,26 Q32,19 40,17', 2.6),
  ],

  puffer: [
    line(spikes(48, 52, 26, 37, [-150, -115, -80, -45, 45, 80, 115, 150, 180]), 4.2),
    fill('M72,52 L92,38 L89,52 L92,66 Z', BODY, 4, { join: 'round' }),
    fill(circleD(48, 52, 29), BODY, 4.5),
    fill(circleD(37, 44, 8.5), BODY, 3.2),
    ...eye(36, 45, 4.4),
    fill('M54,50 Q68,46 66,62 Q58,62 54,50 Z', BODY, 3.2, { join: 'round' }),
    fill(ellipseD(22, 60, 3.6, 4.4), BLUSH, 3),
    dot(40, 68, 1.8), dot(48, 72, 1.8), dot(56, 68, 1.8),
  ],

  seahorse: [
    fill('M70,44 Q90,48 74,66 Z', BODY, 4, { join: 'round' }),
    line('M50,16 L47,6 L55,12 L59,4 L63,15', 3.6),
    fill('M56,14 C71,14 78,28 69,38 C82,44 82,63 67,71 C60,75 58,81 62,86 C67,93 57,97 51,90 C45,84 49,75 53,68 ' +
         'C42,64 39,50 49,42 L41,44 L25,41 C20,40 20,33 25,32 L41,30 C43,20 47,14 56,14 Z', BODY, 4.5, { join: 'round' }),
    ...eye(53, 26, 3.6),
    { d: ellipseD(61, 33, 3.6, 2.2), fill: BLUSH },
    line('M52,52 h8 M51,58 h10 M53,64 h7', 2.6),
  ],
};

// The predator shown on a wrong placement.
const PREDATORS = {
  shark: [
    ...both('M16,60 L2,76 L22,70 Z', (d) => fill(d, SHARK, 4, { join: 'round' })),
    fill('M38,32 L52,3 L64,32 Z', SHARK, 4.5, { join: 'round' }),
    fill(ellipseD(50, 56, 38, 31), SHARK, 5),
    fill('M20,64 Q50,96 80,64 Q50,82 20,64 Z', SHARK_BELLY, 0),
    fill('M24,58 Q50,92 76,58 Q50,68 24,58 Z', MOUTH, 4, { join: 'round' }),
    fill('M28,61 L32,70 L36,62.5 Z M38,63.5 L42,72.5 L46,64.5 Z M54,64.5 L58,72.5 L62,63.5 Z M64,62.5 L68,70 L72,61 Z', '#FFFFFF', 2, { join: 'round' }),
    fill('M42,84 L46,77 L50,84 Z M50,84 L54,77 L58,84 Z', '#FFFFFF', 2, { join: 'round' }),
    fill(circleD(34, 42, 6.5), '#FFFFFF', 3),
    fill(circleD(66, 42, 6.5), '#FFFFFF', 3),
    dot(35.5, 43, 3.2), dot(64.5, 43, 3.2),
    line('M24,31 L41,36 M76,31 L59,36', 4.5),
    line('M19,44 q-3,5 0,10 M81,44 q3,5 0,10', 3),
  ],
};

// ---- output ------------------------------------------------------------------
function toSvg(shapes, size) {
  const els = shapes.map((s) => {
    const a = [`d="${s.d}"`, `fill="${s.fill || 'none'}"`];
    if (s.stroke && s.sw) {
      a.push(`stroke="${s.stroke}"`, `stroke-width="${s.sw}"`);
      if (s.cap) a.push(`stroke-linecap="${s.cap}"`);
      if (s.join) a.push(`stroke-linejoin="${s.join}"`);
    }
    return `<path ${a.join(' ')}/>`;
  }).join('');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="${size}" height="${size}">${els}</svg>`;
}

function toVector(name, shapes) {
  const els = shapes.map((s) => {
    const a = [`android:pathData="${s.d}"`];
    if (s.fill) a.push(`android:fillColor="${s.fill}"`);
    if (s.stroke && s.sw) {
      a.push(`android:strokeColor="${s.stroke}"`, `android:strokeWidth="${s.sw}"`);
      if (s.cap) a.push(`android:strokeLineCap="${s.cap}"`);
      if (s.join) a.push(`android:strokeLineJoin="${s.join}"`);
    }
    return `    <path\n        ${a.join('\n        ')} />`;
  }).join('\n');
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by tools/gen_sea_icons.js (${name}). Edit the generator, not this file. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="100dp"
    android:height="100dp"
    android:viewportWidth="100"
    android:viewportHeight="100">
${els}
</vector>
`;
}

const drawableDir = path.join(__dirname, '..', 'app', 'src', 'main', 'res', 'drawable');
const all = { ...CREATURES, ...PREDATORS };
for (const [name, shapes] of Object.entries(CREATURES)) {
  fs.writeFileSync(path.join(drawableDir, `ic_sea_${name}.xml`), toVector(name, shapes));
}
for (const [name, shapes] of Object.entries(PREDATORS)) {
  fs.writeFileSync(path.join(drawableDir, `ic_${name}.xml`), toVector(name, shapes));
}
console.log('Wrote', Object.keys(all).length, 'drawables to', drawableDir);

const previewPath = process.argv[2];
if (previewPath) {
  const palette = ['#FDE48A', '#C9B6E8', '#F7B77E', '#F6A8C4', '#7FD4C1', '#A9D98C', '#EF8E8E', '#9FC6ED'];
  const cells = Object.entries(all).map(([name, shapes], i) => `
    <figure>
      <div class="big">${toSvg(shapes, 180)}</div>
      <div class="row">${palette.map((c) => `<div class="tile" style="background:${c}">${toSvg(shapes, 40)}</div>`).join('')}</div>
      <figcaption>${name}</figcaption>
    </figure>`).join('');
  fs.writeFileSync(previewPath, `<!doctype html><meta charset="utf-8"><title>Sea icons</title>
<style>body{background:#FBF4E6;font-family:system-ui;margin:16px}main{display:flex;flex-wrap:wrap;gap:16px}
figure{margin:0;background:#fff;border-radius:12px;padding:10px;text-align:center}
.big{background:#9FC6ED;border-radius:8px}.row{display:flex;gap:2px;margin-top:6px}
.tile{width:48px;height:48px;display:flex;align-items:center;justify-content:center;border-radius:3px}
figcaption{font-weight:700;color:#1F4D3A;margin-top:4px}</style><main>${cells}</main>`);
  console.log('Preview:', previewPath);
}
