'use strict';
// Generator + solver for Aadu Puli, per spec. Simplified to greedy-with-local-retry
// (no deep cross-stage backtracking) for performance; failed attempts restart fully,
// which the spec explicitly allows ("retry with fresh randomized choices").

function mulberry32(seed) {
  return function () {
    seed |= 0;
    seed = (seed + 0x6D2B79F5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function shuffle(arr, rng) {
  const a = arr.slice();
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [a[i], a[j]] = [a[j], a[i]];
  }
  return a;
}

const N = 8;
function idx(r, c) { return r * N + c; }
function rc(i) { return [Math.floor(i / N), i % N]; }

function neighborsEdge(i) {
  const [r, c] = rc(i);
  const out = [];
  if (r > 0) out.push(idx(r - 1, c));
  if (r < N - 1) out.push(idx(r + 1, c));
  if (c > 0) out.push(idx(r, c - 1));
  if (c < N - 1) out.push(idx(r, c + 1));
  return out;
}

function neighbors8(i) {
  const [r, c] = rc(i);
  const out = [];
  for (let dr = -1; dr <= 1; dr++) {
    for (let dc = -1; dc <= 1; dc++) {
      if (dr === 0 && dc === 0) continue;
      const nr = r + dr, nc = c + dc;
      if (nr >= 0 && nr < N && nc >= 0 && nc < N) out.push(idx(nr, nc));
    }
  }
  return out;
}

function distributeSizes(rng, maxSize) {
  // Resample the cut points until the largest of the four sizes is <= maxSize.
  // A very skewed split (e.g. one 30+ tile blob) makes the board both slow to
  // generate and far less likely to have a unique solution, so we bias toward
  // the more balanced splits the cut method can already produce.
  const cap = maxSize || 20;
  for (let tries = 0; tries < 300; tries++) {
    const pool = [];
    for (let i = 1; i <= 32; i++) pool.push(i);
    const chosen = shuffle(pool, rng).slice(0, 3).sort((a, b) => a - b);
    const [c1, c2, c3] = chosen;
    const counts = [c1 - 1, c2 - c1 - 1, c3 - c2 - 1, 32 - c3];
    const sizes = counts.map((x) => x + 6);
    sizes.sort((a, b) => a - b);
    if (sizes[3] <= cap) return sizes;
  }
  // fall back to whatever the last try produced
  const pool = [];
  for (let i = 1; i <= 32; i++) pool.push(i);
  const chosen = shuffle(pool, rng).slice(0, 3).sort((a, b) => a - b);
  const [c1, c2, c3] = chosen;
  const counts = [c1 - 1, c2 - c1 - 1, c3 - c2 - 1, 32 - c3];
  return counts.map((x) => x + 6).sort((a, b) => a - b);
}

function noTouch(r1, c1, r2, c2) {
  return Math.max(Math.abs(r1 - r2), Math.abs(c1 - c2)) > 1;
}

function computeQualified(fillArr, goats) {
  const blocked = new Set();
  for (const g of goats) {
    const [gr, gc] = rc(g);
    for (let k = 0; k < N; k++) {
      blocked.add(idx(gr, k));
      blocked.add(idx(k, gc));
    }
    for (const n of neighbors8(g)) blocked.add(n);
    blocked.add(g);
  }
  const out = [];
  for (const t of fillArr) if (!blocked.has(t)) out.push(t);
  return out;
}

const MASTER = Array.from({ length: 64 }, (_, i) => i);

// Attempt one full generation. Returns null on failure (caller retries fresh).
function generateBoard(rng, opts) {
  const seedRetries = opts.seedRetries || 40;
  const growthRetries = opts.growthRetries || 8;

  const sizes4 = distributeSizes(rng, opts.maxRegionSize || 20);
  const targetSizes = [1, 2, 3, 5, ...sizes4];

  const regionMap = new Array(64).fill(-1);
  const goatByRegion = new Array(8).fill(-1);

  let fillArr = MASTER.slice();
  let qualifiedArr = MASTER.slice();

  for (let stage = 0; stage < 8; stage++) {
    const target = targetSizes[stage];
    const seeds = shuffle(qualifiedArr, rng).slice(0, Math.min(seedRetries, qualifiedArr.length));
    let committed = false;

    for (const seed of seeds) {
      if (target === 1) {
        regionMap[seed] = stage;
        goatByRegion[stage] = seed;
        fillArr = fillArr.filter((t) => t !== seed);
        committed = true;
        break;
      }
      let region = null;
      for (let t = 0; t < growthRetries; t++) {
        const fillSetLocal = new Set(fillArr);
        fillSetLocal.delete(seed);
        const reg = [seed];
        let ok = true;
        while (reg.length < target) {
          const frontier = [];
          const seen = new Set();
          for (const rtile of reg) {
            for (const nb of neighborsEdge(rtile)) {
              if (fillSetLocal.has(nb) && !seen.has(nb)) {
                seen.add(nb);
                frontier.push(nb);
              }
            }
          }
          if (frontier.length === 0) { ok = false; break; }
          const pick = frontier[Math.floor(rng() * frontier.length)];
          reg.push(pick);
          fillSetLocal.delete(pick);
        }
        if (ok) { region = reg; break; }
      }
      if (region) {
        for (const rtile of region) regionMap[rtile] = stage;
        goatByRegion[stage] = seed;
        const regionSet = new Set(region);
        fillArr = fillArr.filter((t) => !regionSet.has(t));
        committed = true;
        break;
      }
    }

    if (!committed) return null; // this whole attempt fails; caller restarts fresh
    const goatsSoFar = goatByRegion.slice(0, stage + 1);
    qualifiedArr = computeQualified(fillArr, goatsSoFar);
  }

  return { regionMap, goatByRegion, targetSizes };
}

function floodConnected(tiles) {
  if (tiles.length === 0) return true;
  const set = new Set(tiles);
  const start = tiles[0];
  const seen = new Set([start]);
  const stack = [start];
  while (stack.length) {
    const t = stack.pop();
    for (const n of neighborsEdge(t)) {
      if (set.has(n) && !seen.has(n)) {
        seen.add(n);
        stack.push(n);
      }
    }
  }
  return seen.size === tiles.length;
}

function validateRegions(regionMap) {
  const bySize = {};
  for (let i = 0; i < 64; i++) {
    const r = regionMap[i];
    if (r < 0 || r > 7) return { ok: false, reason: 'unassigned tile' };
    (bySize[r] ||= []).push(i);
  }
  const ids = Object.keys(bySize).map(Number);
  if (ids.length !== 8) return { ok: false, reason: 'not 8 regions' };
  for (const id of ids) {
    if (!floodConnected(bySize[id])) return { ok: false, reason: `region ${id} disconnected` };
  }
  return { ok: true, bySize };
}

function countSolutions(regionMap, cap = 2) {
  const solutions = [];
  const usedCols = new Array(N).fill(false);
  const usedRegions = new Array(8).fill(false);
  const placement = new Array(N).fill(-1);

  function rec(row, prevCol) {
    if (solutions.length >= cap) return;
    if (row === N) {
      solutions.push(placement.slice());
      return;
    }
    for (let col = 0; col < N; col++) {
      if (usedCols[col]) continue;
      const region = regionMap[idx(row, col)];
      if (usedRegions[region]) continue;
      if (row > 0 && Math.abs(col - prevCol) <= 1) continue;
      usedCols[col] = true;
      usedRegions[region] = true;
      placement[row] = col;
      rec(row + 1, col);
      usedCols[col] = false;
      usedRegions[region] = false;
      placement[row] = -1;
      if (solutions.length >= cap) return;
    }
  }
  rec(0, -1);
  return solutions;
}

function validateBoard(regionMap, goatByRegion, targetSizes) {
  const rv = validateRegions(regionMap);
  if (!rv.ok) return { ok: false, reason: rv.reason };
  const sizesSorted = targetSizes.slice().sort((a, b) => a - b);
  const actualSizes = Object.values(rv.bySize).map((arr) => arr.length).sort((a, b) => a - b);
  for (let i = 0; i < 8; i++) {
    if (sizesSorted[i] !== actualSizes[i]) return { ok: false, reason: 'size mismatch' };
  }
  const rows = new Set(), cols = new Set(), regs = new Set();
  for (const g of goatByRegion) {
    const [r, c] = rc(g);
    if (rows.has(r) || cols.has(c)) return { ok: false, reason: 'seed row/col clash' };
    rows.add(r); cols.add(c);
    const reg = regionMap[g];
    if (regs.has(reg)) return { ok: false, reason: 'seed region clash' };
    regs.add(reg);
  }
  for (let i = 0; i < goatByRegion.length; i++) {
    for (let j = i + 1; j < goatByRegion.length; j++) {
      const [r1, c1] = rc(goatByRegion[i]);
      const [r2, c2] = rc(goatByRegion[j]);
      if (!noTouch(r1, c1, r2, c2)) return { ok: false, reason: 'seed touch violation' };
    }
  }
  const solutions = countSolutions(regionMap, 2);
  if (solutions.length !== 1) return { ok: false, reason: `solutions=${solutions.length}` };
  const solTiles = new Set(solutions[0].map((col, row) => idx(row, col)));
  for (const g of goatByRegion) {
    if (!solTiles.has(g)) return { ok: false, reason: 'solution disagreement' };
  }
  return { ok: true };
}

function generateValidBoard(rng, outerAttempts = 4000, genOpts = {}) {
  for (let attempt = 0; attempt < outerAttempts; attempt++) {
    const result = generateBoard(rng, genOpts);
    if (!result) continue;
    const v = validateBoard(result.regionMap, result.goatByRegion, result.targetSizes);
    if (v.ok) return { ...result, attempt };
  }
  return null;
}

module.exports = {
  mulberry32, generateBoard, validateBoard, generateValidBoard, countSolutions, idx, rc, N,
};

if (require.main === module) {
  const seed = parseInt(process.argv[2] || '12345', 10);
  const rng = mulberry32(seed);
  const t0 = Date.now();
  const board = generateValidBoard(rng);
  const t1 = Date.now();
  if (!board) {
    console.log('FAILED to generate in budget');
    process.exit(1);
  }
  console.log('Generated in', t1 - t0, 'ms, attempt#', board.attempt);
  console.log('Sizes:', board.targetSizes);
  for (let r = 0; r < 8; r++) {
    let line = '';
    for (let c = 0; c < 8; c++) {
      line += board.regionMap[idx(r, c)] + ' ';
    }
    console.log(line);
  }
  console.log('Goats:', board.goatByRegion.map((g) => rc(g)));
}
