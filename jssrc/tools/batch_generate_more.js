'use strict';
const fs = require('fs');
const g = require('./generator.js');

const TARGET_COUNT = parseInt(process.argv[2] || '50', 10);
const TIME_BUDGET_MS = parseInt(process.argv[3] || '600000', 10);

function signature(regionMap) {
  const bySize = {};
  for (let i = 0; i < 64; i++) (bySize[regionMap[i]] ||= []).push(i);
  const lists = Object.values(bySize).map((l) => l.slice().sort((a, b) => a - b));
  lists.sort((a, b) => (a.length - b.length) || (a[0] - b[0]));
  return JSON.stringify(lists);
}

const existing = JSON.parse(fs.readFileSync(require('path').join(__dirname, 'boards.json'), 'utf8'));
const seen = new Set(existing.map(b => signature(b.regionMap)));
const boards = existing.slice();
const t0 = Date.now();
let rngSeedCounter = Date.now() % 1000000;
let totalAttempts = 0;

while (boards.length < TARGET_COUNT && Date.now() - t0 < TIME_BUDGET_MS) {
  rngSeedCounter += 104729;
  const rng = g.mulberry32(rngSeedCounter);
  const sliceEnd = Date.now() + 4000;
  let found = null;
  while (Date.now() < sliceEnd) {
    totalAttempts++;
    const cand = g.generateBoard(rng, {});
    if (!cand) continue;
    const v = g.validateBoard(cand.regionMap, cand.goatByRegion, cand.targetSizes);
    if (v.ok) { found = cand; break; }
  }
  if (found) {
    const sig = signature(found.regionMap);
    if (!seen.has(sig)) {
      seen.add(sig);
      const sols = g.countSolutions(found.regionMap, 1);
      const solution = sols[0].map((col, row) => g.idx(row, col));
      boards.push({ regionMap: found.regionMap, solution, sizes: found.targetSizes.slice().sort((a,b)=>a-b) });
      fs.writeFileSync(require('path').join(__dirname, 'boards.json'), JSON.stringify(boards));
      console.log(new Date().toISOString(), 'boards:', boards.length, 'attempts:', totalAttempts);
    }
  }
}
console.log('DONE', boards.length, 'boards total,', totalAttempts, 'attempts this run');
