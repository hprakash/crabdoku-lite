# Aadu Puli · ஆடு புலி

An 8×8 logic puzzle: place eight goats so that every row, column and coloured region holds exactly one goat, and no two goats touch (not even diagonally). Every board has exactly one solution.

## Files

```
index.html                 The whole game: HTML, CSS, JS and the level bank. Open it in any browser.
tools/generator.js         Board maker (Fill One → Eight) + validator + uniqueness solver
tools/batch_generate.js    Generates a fresh boards.json offline
tools/batch_generate_more.js  Appends more unique boards to boards.json
tools/boards.json          26 validated boards (index.html currently ships the first 20)
tests/test_dom.js          jsdom tests: win flow, mistake flow, single tap, undo
tests/test_dom2.js         jsdom tests: Restart, Solve, button states
tests/check_square.js      Headless Chrome check that the board stays square at 5 viewport sizes
```

## Running

- Play: open `index.html`. No build step, no server, no dependencies.
- Tests: `npm install`, then `npm test`. `npm run test:square` needs Chrome (set `CHROME_PATH` if it isn't at `/usr/bin/google-chrome`).
- More levels: `npm run generate:more`, then paste the contents of `tools/boards.json` over the `BOARDS_DATA` array in `index.html`.

## Game logic (index.html)

**Board data.** Tiles are numbered row-major, `tile = row * 8 + col` (A1 = 0, H8 = 63). Each level is `{ regionMap: number[64], solution: number[8], sizes: number[8] }`, where `regionMap[tile]` is a region ID 0–7 and `solution` holds the 8 goat tiles.

**Attempt state** (`newAttempt`): placed goats (`Map tile → region`), manual marks (`Set`), mistakes (0–3), undo history, status (`playing | success | failed`), and a per-level shuffled palette so colours don't follow region size.

**Gestures** (`onTileClick`): the first tap starts a 300 ms timer. A second tap on the same tile inside the window cancels it and calls `attemptPlacement`; otherwise the timer fires `toggleMark`. So a double tap never leaves a stray mark.

**Placement** (`attemptPlacement`): a tile is correct only if it is in the level's solution set. A correct goat clears any manual mark on its tile and goes onto the undo stack. Eight goats → `success`. A wrong tile calls `doMistake`: mistake count +1, red cross on the tile, tiger-chomp animation, input locked for 900 ms. The third mistake → `failed`. Mistakes are never undoable.

**Automatic marks** (`autoMarkedTiles`): never stored. On each render they are recomputed from all placed goats (row + column + region + 8 neighbours, minus goat tiles). This is why Undo always shows the right overlaps.

**Undo** pops the last mark toggle or correct placement (restoring a mark the goat had cleared). **Hint** pulses the 1-tile region first, then a random unplaced solution tile. **Restart** reloads the same board. **Solve** places all remaining goats and shows a "Solved" sheet.

**Layout.** A fixed 9:16 stage, letterboxed. `fitBoardSquare` + `ResizeObserver` pins the board to `min(width, height)` in pixels, because CSS `aspect-ratio` alone stretched it inside the flex column.

**Persistence.** Progress is saved to `localStorage` (best-effort, wrapped in try/catch), so a refresh resumes the same attempt.

## Board generation (tools/generator.js)

Follows section 5 of the spec:

1. **Sizes.** Regions are 1, 2, 3, 5, then four sizes ≥ 6 totalling 53, using the three-cut method. One change from the spec: cuts are resampled until the largest region is ≤ 20 tiles. Very large blobs almost never give a unique solution.
2. **Fill stages.** For each stage in ascending size, pick a seed from the *qualified* array (uncoloured tiles not sharing a row or column with, or touching, any earlier goat), then grow the region by picking random tiles from a deduplicated edge frontier until it reaches the target size. Tiles blocked as goat seeds can still be used as region fill.
3. **Retry.** If no seed fits or the frontier dries up, the attempt is dropped and restarted with fresh random choices (a few local retries per stage). This was much faster than deep cross-stage backtracking.
4. **Validation** (`validateBoard`): 64 assigned tiles; exactly 8 regions of the prescribed sizes, each edge-connected (flood fill); the seed goats obey every rule; and `countSolutions`, which sees only the colour map, finds exactly one solution, matching the seeds.

**Solver** (`countSolutions`): row-by-row backtracking with used-column and used-region flags. Because rows and columns are already unique, the no-touch rule only needs `|col − prevCol| > 1` between consecutive rows. It stops at 2 solutions.

**Why a pre-built bank.** Only about 1 in 20,000–100,000 random attempts is unique, which is several seconds to minutes of CPU. That is too slow for a phone at play time, so boards are generated offline and embedded. The spec allows this ("keep prevalidated levels available").
