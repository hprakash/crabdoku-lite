'use strict';
const fs = require('fs');
const { JSDOM } = require('jsdom');

const html = fs.readFileSync(require('path').join(__dirname, '..', 'index.html'), 'utf8');

(async () => {
  const dom = new JSDOM(html, { runScripts: 'dangerously', resources: 'usable', pretendToBeVisual: true, url: 'http://localhost/' });
  const { window } = dom;

  // give init() a moment
  await new Promise((res) => setTimeout(res, 100));

  const win = window;
  function log(...a){ console.log(...a); }

  // Basic render checks
  const tiles = win.document.querySelectorAll('.tile');
  log('tile count:', tiles.length);
  log('level value:', win.document.getElementById('levelValue').textContent);
  log('progress value:', win.document.getElementById('progressValue').textContent);

  // Access internal state via window (vars declared with `let`/`const` at top level of inline script
  // attach to module scope, not window, in classic script... actually classic (non-module) scripts'
  // top-level `let`/`const` do NOT become window properties. Need another way to inspect: use eval in window context.
  const stateStr = win.eval('JSON.stringify({level: state.level, boardIndex: state.boardIndex, solutionSize: state.solution.size, regionMapLen: state.regionMap.length})');
  log('state snapshot:', stateStr);

  // Simulate placing all 8 correct goats via double-tap (two quick clicks) on each solution tile
  const solutionTiles = win.eval('Array.from(state.solution)');
  log('solution tiles:', solutionTiles);

  function clickTile(i){
    const el = tiles[i];
    el.dispatchEvent(new win.Event('click', { bubbles: true }));
  }

  for (const t of solutionTiles){
    clickTile(t); // first tap -> schedules mark
    clickTile(t); // second tap within timer -> treated as double tap -> places goat
  }

  await new Promise((res) => setTimeout(res, 50));
  const progress = win.document.getElementById('progressValue').textContent;
  log('progress after placing all solution tiles:', progress);
  const status = win.eval('state.status');
  log('status:', status);

  // Test wrong placement + mistake flow on a fresh level
  win.eval('startLevel(1, 0)');
  await new Promise((res) => setTimeout(res, 20));
  const solSet = new Set(win.eval('Array.from(state.solution)'));
  let wrongTile = -1;
  for (let i=0;i<64;i++){ if (!solSet.has(i)) { wrongTile = i; break; } }
  log('attempting wrong tile', wrongTile);
  clickTile(wrongTile); clickTile(wrongTile);
  await new Promise((res) => setTimeout(res, 50));
  log('mistakes after 1 wrong:', win.eval('state.mistakes'));
  log('animating flag right after (expect true then false after 900ms):', win.eval('state.animating'));
  await new Promise((res) => setTimeout(res, 1000));
  log('animating flag after wait:', win.eval('state.animating'));

  // single tap only -> should toggle manual mark, not place
  win.eval('startLevel(1, 0)');
  await new Promise((res) => setTimeout(res, 20));
  const markTile = 5;
  clickTile(markTile);
  await new Promise((res) => setTimeout(res, 350)); // let single-tap timer resolve
  log('manual marks after single tap:', win.eval('Array.from(state.manualMarks)'));
  log('placed size (should be 0):', win.eval('state.placed.size'));

  // Undo test: toggle mark, then undo
  win.eval('startLevel(1, 0)');
  await new Promise((res) => setTimeout(res, 20));
  clickTile(10);
  await new Promise((res) => setTimeout(res, 350));
  log('before undo marks:', win.eval('Array.from(state.manualMarks)'));
  win.eval('doUndo()');
  log('after undo marks:', win.eval('Array.from(state.manualMarks)'));

  log('ALL TESTS RAN');
  process.exit(0);
})().catch(e => { console.error('TEST FAILED', e); process.exit(1); });
