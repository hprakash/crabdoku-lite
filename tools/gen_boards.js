'use strict';
// Generates the Crabdoku level bank: app/src/main/assets/boards.json
//
// Usage:  node tools/gen_boards.js [perSize] [minSize] [maxSize] [seed]
//         defaults: 30 boards per size, sizes 6..10
//
// Board format (one JSON object per board):
//   size       n: the grid is n x n, there are n regions and n pieces
//   regionMap  n*n entries, row-major (tile = row * n + col); region id 0..n-1,
//              or -1 for a void cell (not part of the board, never playable)
//   solution   n piece tiles, index = row
//   sizes      region sizes, ascending (informational)
//
// Rules: one piece per row, per column and per region; no two pieces touch,
// not even diagonally. Every board has exactly one solution.
//
// The bank is append-only: boards already in the file keep their index (the
// app's save file refers to boards by index), new boards are added after them
// until every size has `perSize` boards.
//
// How a board is made:
//   1. Shape: an n x n mask with a symmetric pattern of void cells (or none).
//   2. Placement: a random valid solution on the playable cells.
//   3. Regions: one piece gets a 1-tile region (a friendly first move); the
//      other pieces seed regions that grow at random until every cell is taken.
//   4. Repair: while a second solution exists, move one of its cells into a
//      neighbouring region, which always breaks that solution. Give up and
//      start over after a fixed number of steps.

const fs = require('fs');
const path = require('path');

const BANK = path.join(__dirname, '..', 'app', 'src', 'main', 'assets', 'boards.json');

// ---- random ------------------------------------------------------------------
function mulberry32(seed) {
  return function () {
    seed |= 0;
    seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}
const randInt = (rng, lo, hi) => lo + Math.floor(rng() * (hi - lo + 1)); // inclusive
function shuffle(arr, rng) {
  const a = arr.slice();
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}

// ---- grid helpers --------------------------------------------------------------
function edgeNeighbors(n, t) {
  const r = Math.floor(t / n), c = t % n, out = [];
  if (r > 0) out.push(t - n);
  if (r < n - 1) out.push(t + n);
  if (c > 0) out.push(t - 1);
  if (c < n - 1) out.push(t + 1);
  return out;
}

/** True if all cells with keep(t) are edge-connected (and there is at least one). */
function connected(n, keep) {
  let start = -1, total = 0;
  for (let t = 0; t < n * n; t++) if (keep(t)) { total++; if (start < 0) start = t; }
  if (start < 0) return false;
  const seen = new Uint8Array(n * n);
  const stack = [start];
  seen[start] = 1;
  let count = 0;
  while (stack.length) {
    const t = stack.pop();
    count++;
    for (const nb of edgeNeighbors(n, t)) {
      if (!seen[nb] && keep(nb)) { seen[nb] = 1; stack.push(nb); }
    }
  }
  return count === total;
}

// ---- 1. shapes -------------------------------------------------------------------
// Each shape returns a Uint8Array mask (1 = void). All are left/right and
// top/bottom symmetric, so the board reads as a deliberate shape.

function mirror4(n, mask, r, c) {
  mask[r * n + c] = 1;
  mask[r * n + (n - 1 - c)] = 1;
  mask[(n - 1 - r) * n + c] = 1;
  mask[(n - 1 - r) * n + (n - 1 - c)] = 1;
}

const SHAPES = {
  square: (n) => new Uint8Array(n * n),

  // corners cut diagonally: k = 1 is just the corner cell, bigger k gives an octagon
  corners: (n, rng) => {
    const mask = new Uint8Array(n * n);
    const k = randInt(rng, 1, Math.max(1, Math.floor(n / 3)));
    for (let r = 0; r < k; r++) for (let c = 0; c < k - r; c++) mirror4(n, mask, r, c);
    return mask;
  },

  // square blocks removed from each corner: a plus / cross outline
  cross: (n, rng) => {
    const mask = new Uint8Array(n * n);
    const a = randInt(rng, 1, Math.max(1, Math.floor((n - 2) / 4)));
    for (let r = 0; r < a; r++) for (let c = 0; c < a; c++) mirror4(n, mask, r, c);
    return mask;
  },

  // a bite out of the middle of each edge
  notches: (n, rng) => {
    const mask = new Uint8Array(n * n);
    const w = n % 2 === 0 ? 2 : randInt(rng, 1, 2) * 2 - 1; // width keeps it centred
    const depth = randInt(rng, 1, Math.max(1, Math.floor(n / 5)));
    const from = Math.floor((n - w) / 2);
    for (let d = 0; d < depth; d++) {
      for (let i = from; i < from + w; i++) {
        mask[d * n + i] = 1;                 // top
        mask[(n - 1 - d) * n + i] = 1;       // bottom
        mask[i * n + d] = 1;                 // left
        mask[i * n + (n - 1 - d)] = 1;       // right
      }
    }
    return mask;
  },

  // holes inside the board: a centre hole and/or four mirrored holes
  holes: (n, rng) => {
    const mask = new Uint8Array(n * n);
    const mid = Math.floor((n - 1) / 2);
    const centre = rng() < 0.7;
    if (centre) {
      const s = n % 2 === 0 ? 2 : 1;
      for (let r = 0; r < s; r++) for (let c = 0; c < s; c++) mask[(mid + r) * n + mid + c] = 1;
    }
    if (!centre || rng() < 0.5) {
      const k = randInt(rng, 1, Math.max(1, mid - 1));
      mirror4(n, mask, k, k);
    }
    return mask;
  },

  // random bites eaten in from the edge of one quadrant, mirrored: organic outlines
  eroded: (n, rng) => {
    const mask = new Uint8Array(n * n);
    const half = Math.ceil(n / 2);
    const steps = randInt(rng, 1, Math.max(2, Math.floor(n * n / 24)));
    for (let s = 0; s < steps; s++) {
      // candidates: cells in the top-left quadrant on the border or next to a void
      const cands = [];
      for (let r = 0; r < half; r++) {
        for (let c = 0; c < half; c++) {
          const t = r * n + c;
          if (mask[t]) continue;
          if (r === 0 || c === 0 || mask[t - n] || mask[t - 1]) cands.push([r, c]);
        }
      }
      if (!cands.length) break;
      const [r, c] = cands[Math.floor(rng() * cands.length)];
      mirror4(n, mask, r, c);
    }
    return mask;
  },
};

// Plain squares about a third of the time, otherwise a shape.
const SHAPE_WEIGHTS = [['square', 3], ['corners', 2], ['cross', 1], ['notches', 1], ['holes', 2], ['eroded', 2]];

function pickShape(rng) {
  const total = SHAPE_WEIGHTS.reduce((s, [, w]) => s + w, 0);
  let x = rng() * total;
  for (const [name, w] of SHAPE_WEIGHTS) { if ((x -= w) < 0) return name; }
  return 'square';
}

function maskOk(n, mask) {
  let voids = 0;
  for (let t = 0; t < n * n; t++) voids += mask[t];
  if (voids > n * n * 0.25) return false;
  for (let i = 0; i < n; i++) {
    let row = 0, col = 0;
    for (let j = 0; j < n; j++) { row += 1 - mask[i * n + j]; col += 1 - mask[j * n + i]; }
    if (row < 2 || col < 2) return false;
  }
  return connected(n, (t) => !mask[t]);
}

// ---- 2. placement ----------------------------------------------------------------
/** Random valid solution on the playable cells: col per row, or null. */
function randomPlacement(n, mask, rng) {
  const cols = new Array(n).fill(-1);
  const used = new Uint8Array(n);
  let budget = 20000;
  function rec(r) {
    if (r === n) return true;
    for (const c of shuffle([...Array(n).keys()], rng)) {
      if (--budget < 0) return false;
      if (used[c] || mask[r * n + c]) continue;
      if (r > 0 && Math.abs(c - cols[r - 1]) <= 1) continue;
      used[c] = 1; cols[r] = c;
      if (rec(r + 1)) return true;
      used[c] = 0;
    }
    return false;
  }
  return rec(0) ? cols : null;
}

// ---- 3. regions ------------------------------------------------------------------
function growRegions(n, mask, pieces, rng) {
  const map = new Int8Array(n * n).fill(-1);
  const single = Math.floor(rng() * n); // this piece's region stays 1 tile
  // region ids are shuffled so the region number says nothing about the piece's row
  const ids = shuffle([...Array(n).keys()], rng);
  const weight = [];
  for (let i = 0; i < n; i++) {
    map[pieces[i]] = ids[i];
    weight[ids[i]] = i === single ? 0 : 0.4 + rng() * 1.6; // uneven growth = uneven sizes
  }
  let free = 0;
  for (let t = 0; t < n * n; t++) if (!mask[t] && map[t] < 0) free++;
  while (free > 0) {
    // pick a region by weight among those that can still grow, then one of its frontier cells
    const frontier = new Map(); // region -> cells
    for (let t = 0; t < n * n; t++) {
      if (mask[t] || map[t] < 0 || weight[map[t]] === 0) continue;
      for (const nb of edgeNeighbors(n, t)) {
        if (!mask[nb] && map[nb] < 0) {
          if (!frontier.has(map[t])) frontier.set(map[t], new Set());
          frontier.get(map[t]).add(nb);
        }
      }
    }
    if (!frontier.size) return null; // free cells walled off by the single region
    const regs = [...frontier.keys()];
    let x = rng() * regs.reduce((s, g) => s + weight[g], 0), g = regs[regs.length - 1];
    for (const reg of regs) { if ((x -= weight[reg]) < 0) { g = reg; break; } }
    const cells = [...frontier.get(g)];
    map[cells[Math.floor(rng() * cells.length)]] = g;
    free--;
  }
  return { map, singleRegion: ids[single] };
}

// ---- solver ----------------------------------------------------------------------
/** Up to `cap` solutions, each as col per row. Void cells are never used. */
function solve(n, map, cap) {
  const out = [];
  const cols = new Array(n).fill(-1);
  const usedC = new Uint8Array(n), usedR = new Uint8Array(n);
  function rec(r) {
    if (out.length >= cap) return;
    if (r === n) { out.push(cols.slice()); return; }
    for (let c = 0; c < n; c++) {
      const reg = map[r * n + c];
      if (reg < 0 || usedC[c] || usedR[reg]) continue;
      if (r > 0 && Math.abs(c - cols[r - 1]) <= 1) continue;
      usedC[c] = 1; usedR[reg] = 1; cols[r] = c;
      rec(r + 1);
      usedC[c] = 0; usedR[reg] = 0;
      if (out.length >= cap) return;
    }
  }
  rec(0);
  return out;
}

// ---- 4. repair -------------------------------------------------------------------
function repair(n, map, pieceCols, singleRegion, rng, maxSteps) {
  const isPiece = new Uint8Array(n * n);
  pieceCols.forEach((c, r) => { isPiece[r * n + c] = 1; });
  for (let step = 0; step < maxSteps; step++) {
    const sols = solve(n, map, 2);
    if (sols.length === 1) return true;
    const alt = sols.find((s) => s.some((c, r) => c !== pieceCols[r]));
    // try the alternative's cells (not our pieces) in random order until one can move
    const cells = shuffle(alt.map((c, r) => r * n + c).filter((t) => !isPiece[t]), rng);
    let moved = false;
    for (const t of cells) {
      const from = map[t];
      const targets = shuffle([...new Set(edgeNeighbors(n, t).map((nb) => map[nb]))]
        .filter((g) => g >= 0 && g !== from && g !== singleRegion), rng);
      if (!targets.length) continue;
      // the region giving the cell up must stay connected
      if (!connected(n, (x) => x !== t && map[x] === from)) continue;
      map[t] = targets[0];
      moved = true;
      break;
    }
    if (!moved) return false;
  }
  return false;
}

// ---- one board -------------------------------------------------------------------
function makeBoard(n, rng) {
  for (let attempt = 0; attempt < 500; attempt++) {
    const shape = pickShape(rng);
    const mask = SHAPES[shape](n, rng);
    if (!maskOk(n, mask)) continue;
    const pieceCols = randomPlacement(n, mask, rng);
    if (!pieceCols) continue;
    const pieces = pieceCols.map((c, r) => r * n + c);
    const grown = growRegions(n, mask, pieces, rng);
    if (!grown) continue;
    if (!repair(n, grown.map, pieceCols, grown.singleRegion, rng, n * n * 2)) continue;
    const regionMap = Array.from(grown.map);
    const sizes = new Array(n).fill(0);
    for (const g of regionMap) if (g >= 0) sizes[g]++;
    return { size: n, shape, regionMap, solution: pieces, sizes: sizes.sort((a, b) => a - b) };
  }
  return null;
}

// ---- validation (same checks as BoardsTest.java) -----------------------------------
function validate(b) {
  const n = b.size;
  if (b.regionMap.length !== n * n || b.solution.length !== n) return 'bad lengths';
  const sizes = new Array(n).fill(0);
  for (const g of b.regionMap) {
    if (g < -1 || g >= n) return 'bad region id';
    if (g >= 0) sizes[g]++;
  }
  if (sizes.some((s) => s === 0)) return 'empty region';
  if (!sizes.includes(1)) return 'no 1-tile region';
  if (!connected(n, (t) => b.regionMap[t] >= 0)) return 'playable area not connected';
  for (let g = 0; g < n; g++) if (!connected(n, (t) => b.regionMap[t] === g)) return `region ${g} not connected`;
  const sols = solve(n, b.regionMap, 2);
  if (sols.length !== 1) return `solutions=${sols.length}`;
  if (sols[0].some((c, r) => r * n + c !== b.solution[r])) return 'stored solution differs';
  return null;
}

// Identity of a board regardless of how its regions are numbered.
function signature(b) {
  const groups = {};
  b.regionMap.forEach((g, t) => { (groups[g] ||= []).push(t); });
  return b.size + ':' + Object.values(groups).map((l) => l.join(',')).sort().join('|');
}

// ---- main ------------------------------------------------------------------------
if (require.main === module) {
  const perSize = parseInt(process.argv[2] || '30', 10);
  const minSize = parseInt(process.argv[3] || '6', 10);
  const maxSize = parseInt(process.argv[4] || '10', 10);
  const rng = mulberry32(parseInt(process.argv[5] || String(Date.now() % 1e9), 10));

  const bank = fs.existsSync(BANK) ? JSON.parse(fs.readFileSync(BANK, 'utf8')) : [];
  // older boards have no size field: they are 8 x 8
  for (const b of bank) if (!b.size) b.size = Math.round(Math.sqrt(b.regionMap.length));
  bank.forEach((b, i) => {
    const err = validate(b);
    if (err) throw new Error(`existing board ${i} is invalid: ${err}`);
  });
  const seen = new Set(bank.map(signature));

  for (let n = minSize; n <= maxSize; n++) {
    let have = bank.filter((b) => b.size === n).length;
    const t0 = Date.now();
    while (have < perSize) {
      const b = makeBoard(n, rng);
      if (!b) continue;
      const err = validate(b);
      if (err) throw new Error(`generator produced an invalid ${n}x${n} board: ${err}`);
      const sig = signature(b);
      if (seen.has(sig)) continue;
      seen.add(sig);
      delete b.shape;
      bank.push(b);
      have++;
      process.stdout.write(`\r${n}x${n}: ${have}/${perSize}  ${((Date.now() - t0) / 1000).toFixed(1)}s   `);
    }
    process.stdout.write('\n');
  }

  // one board per line keeps diffs readable
  fs.writeFileSync(BANK, '[\n' + bank.map((b) => JSON.stringify(
    { size: b.size, regionMap: b.regionMap, solution: b.solution, sizes: b.sizes })).join(',\n') + '\n]\n');
  console.log(`Saved ${bank.length} boards to ${BANK}`);
}

module.exports = { makeBoard, validate, solve, mulberry32, SHAPES };
