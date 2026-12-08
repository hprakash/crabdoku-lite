'use strict';
const fs = require('fs');
const g = require('./generator.js');

const TARGET_COUNT = parseInt(process.argv[2] || '80', 10);
const TIME_BUDGET_MS = parseInt(process.argv[3] || '180000', 10);

function signature(regionMap) {
  // Normalize: for each region id 0..7, sorted sorted-tile-list; then sort the
  // 8 lists by (size, first tile) so renaming colors doesn't matter.
  const bySize = {};
  for (let i = 0; i < 64; i++) {
    (bySize[regionMap[i]] ||= []).push(i);
  }
  const lists = Object.values(bySize).map((l) => l.slice().sort((a, b) => a - b));
  lists.sort((a, b) => (a.length - b.length) || (a[0] - b[0]));
  return JSON.stringify(lists);
}

const seen = new Set();
const boards = [];
const t0 = Date.now();
let rngSeedCounter = Date.now() % 1000000;
let totalAttempts = 0;

while (boards.length < TARGET_COUNT && Date.now() - t0 < TIME_BUDGET_MS) {
  rngSeedCounter += 104729; // step by a prime for decorrelation
  const rng = g.mulberry32(rngSeedCounter);
  // run this rng stream for a bounded slice of time looking for one board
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
      boards.push({
        regionMap: found.regionMap,
        solution, // array of 8 tile indices, index = row
        sizes: found.targetSizes.slice().sort((a, b) => a - b),
      });
      process.stdout.write(`\rboards: ${boards.length}/${TARGET_COUNT}  attempts: ${totalAttempts}  elapsed: ${Math.round((Date.now() - t0) / 1000)}s   `);
    }
  }
}
console.log('\nDone.', boards.length, 'boards,', totalAttempts, 'total attempts,', Math.round((Date.now() - t0) / 1000), 's');

fs.writeFileSync(require('path').join(__dirname, 'boards.json'), JSON.stringify(boards));
console.log('Saved to boards.json');
