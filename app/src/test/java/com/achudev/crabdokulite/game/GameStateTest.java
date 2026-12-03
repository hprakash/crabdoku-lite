package com.achudev.crabdokulite.game;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.Random;

/** Ports the flows covered by jssrc/tests/test_dom.js and test_dom2.js. */
public class GameStateTest {

    private List<Board> boards;
    private Board board;
    private GameState state;

    @Before
    public void setUp() throws Exception {
        boards = TestBoards.all();
        board = boards.get(0);
        state = GameState.newGame(board, 0, 1, new Random(1));
    }

    private int wrongTile(int n) {
        int found = 0;
        for (int t = 0; t < Board.TILES; t++) {
            if (!board.isSolutionTile(t)) {
                if (found == n) return t;
                found++;
            }
        }
        throw new AssertionError();
    }

    @Test
    public void placingAllEightGoatsWins() {
        int[] sol = board.getSolution();
        for (int i = 0; i < sol.length - 1; i++) {
            assertEquals(GameState.PlaceResult.CORRECT, state.place(sol[i]));
        }
        assertEquals(GameState.PlaceResult.SOLVED, state.place(sol[sol.length - 1]));
        assertEquals(GameState.Status.SUCCESS, state.getStatus());
        assertEquals(8, state.getPlacedCount());
        assertFalse(state.isAutoSolved());
        assertFalse(state.canUndo());
    }

    @Test
    public void threeMistakesFail() {
        assertEquals(GameState.PlaceResult.WRONG, state.place(wrongTile(0)));
        assertEquals(GameState.PlaceResult.WRONG, state.place(wrongTile(1)));
        assertEquals(2, state.getMistakes());
        assertTrue(state.isPlaying());
        assertEquals(GameState.PlaceResult.FAILED, state.place(wrongTile(2)));
        assertEquals(GameState.Status.FAILED, state.getStatus());
        assertEquals(GameState.PlaceResult.IGNORED, state.place(board.getSolution()[0]));
    }

    @Test
    public void mistakesAreNotUndoable() {
        state.place(wrongTile(0));
        assertFalse(state.canUndo());
        assertFalse(state.undo());
        assertEquals(1, state.getMistakes());
    }

    @Test
    public void singleTapTogglesMarkAndUndoReverts() {
        int t = wrongTile(5);
        assertTrue(state.toggleMark(t));
        assertTrue(state.hasManualMark(t));
        assertTrue(state.toggleMark(t));
        assertFalse(state.hasManualMark(t));
        assertTrue(state.undo());
        assertTrue(state.hasManualMark(t));
        assertTrue(state.undo());
        assertFalse(state.hasManualMark(t));
        assertFalse(state.canUndo());
    }

    @Test
    public void placingClearsMarkAndUndoRestoresIt() {
        int goat = board.getSolution()[3];
        state.toggleMark(goat);
        assertEquals(GameState.PlaceResult.CORRECT, state.place(goat));
        assertFalse(state.hasManualMark(goat));
        assertTrue(state.undo());
        assertFalse(state.hasGoat(goat));
        assertTrue(state.hasManualMark(goat));
    }

    @Test
    public void goatTileIgnoresTapsAndSecondPlacement() {
        int goat = board.getSolution()[0];
        state.place(goat);
        assertFalse(state.toggleMark(goat));
        assertEquals(GameState.PlaceResult.IGNORED, state.place(goat));
    }

    @Test
    public void autoMarksCoverRowColumnRegionAndNeighbours() {
        int goat = board.getSolution()[2];
        state.place(goat);
        boolean[] auto = state.autoMarked();
        int r = Board.row(goat), c = Board.col(goat);
        assertFalse("goat tile itself is not marked", auto[goat]);
        for (int t = 0; t < Board.TILES; t++) {
            if (t == goat) continue;
            int tr = Board.row(t), tc = Board.col(t);
            boolean expected = tr == r || tc == c
                    || (Math.abs(tr - r) <= 1 && Math.abs(tc - c) <= 1)
                    || board.regionOf(t) == board.regionOf(goat);
            assertEquals("tile " + t, expected, auto[t]);
        }
        state.undo();
        for (boolean b : state.autoMarked()) assertFalse(b);
    }

    @Test
    public void autoMarksNeverHitSolutionTiles() {
        for (int g : board.getSolution()) {
            state.place(g);
            boolean[] auto = state.autoMarked();
            for (int s : board.getSolution()) assertFalse(auto[s]);
        }
    }

    @Test
    public void hintPrefersTheOneTileRegion() {
        int[] sizes = board.regionSizes();
        int single = -1;
        for (int t = 0; t < Board.TILES; t++) if (sizes[board.regionOf(t)] == 1) single = t;
        assertEquals(single, state.findHintTile(new Random(7)));

        state.place(single);
        int hint = state.findHintTile(new Random(7));
        assertTrue(board.isSolutionTile(hint));
        assertFalse(state.hasGoat(hint));
    }

    @Test
    public void solvePlacesEverythingAndMarksAutoSolved() {
        state.toggleMark(wrongTile(0));
        state.place(board.getSolution()[1]);
        assertTrue(state.solve());
        assertEquals(GameState.Status.SUCCESS, state.getStatus());
        assertTrue(state.isAutoSolved());
        assertEquals(8, state.getPlacedCount());
        assertFalse(state.hasManualMark(wrongTile(0)));
        assertFalse(state.solve());
        assertEquals(-1, state.findHintTile(new Random()));
    }

    @Test
    public void controlsAreInertWhenNotPlaying() {
        state.solve();
        assertFalse(state.toggleMark(wrongTile(0)));
        assertFalse(state.undo());
        assertEquals(GameState.PlaceResult.IGNORED, state.place(wrongTile(0)));
    }

    @Test
    public void paletteIsAPermutation() {
        int[] p = state.getPalette();
        boolean[] seen = new boolean[8];
        for (int v : p) seen[v] = true;
        for (boolean b : seen) assertTrue(b);
    }

    @Test
    public void jsonRoundTripKeepsProgress() throws Exception {
        int[] sol = board.getSolution();
        state.place(sol[0]);
        state.place(sol[4]);
        state.toggleMark(wrongTile(3));
        state.place(wrongTile(1));

        JSONObject json = new JSONObject(state.toJson().toString());
        GameState back = GameState.fromJson(json, boards);

        assertEquals(state.getBoardIndex(), back.getBoardIndex());
        assertEquals(state.getLevel(), back.getLevel());
        assertEquals(2, back.getPlacedCount());
        assertTrue(back.hasGoat(sol[0]));
        assertTrue(back.hasGoat(sol[4]));
        assertTrue(back.hasManualMark(wrongTile(3)));
        assertEquals(1, back.getMistakes());
        assertEquals(GameState.Status.PLAYING, back.getStatus());
        assertArrayEquals(state.getPalette(), back.getPalette());
        assertFalse("undo history is not restored", back.canUndo());
    }

    @Test
    public void jsonRoundTripKeepsFailedStatus() throws Exception {
        state.place(wrongTile(0));
        state.place(wrongTile(1));
        state.place(wrongTile(2));
        GameState back = GameState.fromJson(new JSONObject(state.toJson().toString()), boards);
        assertEquals(GameState.Status.FAILED, back.getStatus());
    }
}
