'use strict';
const fs = require('fs');
const { JSDOM } = require('jsdom');

const html = fs.readFileSync(require('path').join(__dirname, '..', 'index.html'), 'utf8');

(async () => {
  const dom = new JSDOM(html, { runScripts: 'dangerously', resources: 'usable', pretendToBeVisual: true, url: 'http://localhost/' });
  const { window: win } = dom;
  await new Promise(r => setTimeout(r, 100));

  function tile(i){ return win.document.querySelector(`.tile[data-tile="${i}"]`); }
  function clickTile(i){ tile(i).dispatchEvent(new win.Event('click', { bubbles: true })); }
  function dtap(i){ clickTile(i); clickTile(i); }

  // Place a couple goats, then Restart, confirm board clears but same boardIndex/solution
  const sol = win.eval('Array.from(state.solution)');
  dtap(sol[0]);
  dtap(sol[1]);
  await new Promise(r => setTimeout(r, 30));
  console.log('placed before restart:', win.eval('state.placed.size'));
  win.document.getElementById('restartBtn').click();
  await new Promise(r => setTimeout(r, 30));
  console.log('placed after restart:', win.eval('state.placed.size'));
  console.log('mistakes after restart:', win.eval('state.mistakes'));
  console.log('status after restart:', win.eval('state.status'));
  console.log('boardIndex unchanged:', win.eval('state.boardIndex'));

  // Solve button: should instantly fill board and reach success with autoSolved flag
  win.document.getElementById('solveBtn').click();
  await new Promise(r => setTimeout(r, 30));
  console.log('placed after solve:', win.eval('state.placed.size'));
  console.log('status after solve:', win.eval('state.status'));
  console.log('autoSolved flag:', win.eval('state.autoSolved'));
  await new Promise(r => setTimeout(r, 400));
  console.log('overlay shows:', win.document.getElementById('overlay').classList.contains('show'));
  console.log('overlay title:', win.document.getElementById('overlayTitle').textContent);

  // buttons disabled once not playing
  console.log('undo disabled:', win.document.getElementById('undoBtn').disabled);
  console.log('hint disabled:', win.document.getElementById('hintBtn').disabled);
  console.log('restart disabled:', win.document.getElementById('restartBtn').disabled);
  console.log('solve disabled:', win.document.getElementById('solveBtn').disabled);

  console.log('ALL TESTS RAN');
  process.exit(0);
})().catch(e => { console.error('TEST FAILED', e); process.exit(1); });
