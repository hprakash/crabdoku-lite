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
        board = boards.get(0); // an 8x8 board from the original bank
        state = GameState.newGame(board, 0, 1, new Random(1));
    }

    private int wrongTile(int n) {
        return wrongTile(board, n);
    }

    /** The n-th playable tile that is not part of the solution. */
    private static int wrongTile(Board board, int n) {
        int found = 0;
        for (int t = 0; t < board.tiles(); t++) {
            if (board.isPlayable(t) && !board.isSolutionTile(t)) {
                if (found == n) return t;
                found++;
            }
        }
        throw new AssertionError();
    }

    @Test
    public void placingAllPiecesWins() {
        int[] sol = board.getSolution();
        for (int i = 0; i < sol.length - 1; i++) {
            assertEquals(GameState.PlaceResult.CORRECT, state.place(sol[i]));
        }
        assertEquals(GameState.PlaceResult.SOLVED, state.place(sol[sol.length - 1]));
        assertEquals(GameState.Status.SUCCESS, state.getStatus());
        assertEquals(board.size(), state.getPlacedCount());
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
        int piece = board.getSolution()[3];
        state.toggleMark(piece);
        assertEquals(GameState.PlaceResult.CORRECT, state.place(piece));
        assertFalse(state.hasManualMark(piece));
        assertTrue(state.undo());
        assertFalse(state.hasPiece(piece));
        assertTrue(state.hasManualMark(piece));
    }

    @Test
    public void pieceTileIgnoresTapsAndSecondPlacement() {
        int piece = board.getSolution()[0];
        state.place(piece);
        assertFalse(state.toggleMark(piece));
        assertEquals(GameState.PlaceResult.IGNORED, state.place(piece));
    }

    @Test
    public void autoMarksCoverRowColumnRegionAndNeighbours() {
        int piece = board.getSolution()[2];
        state.place(piece);
        boolean[] auto = state.autoMarked();
        int r = board.row(piece), c = board.col(piece);
        assertFalse("piece tile itself is not marked", auto[piece]);
        for (int t = 0; t < board.tiles(); t++) {
            if (t == piece) continue;
            int tr = board.row(t), tc = board.col(t);
            boolean expected = board.isPlayable(t) && (tr == r || tc == c
                    || (Math.abs(tr - r) <= 1 && Math.abs(tc - c) <= 1)
                    || board.regionOf(t) == board.regionOf(piece));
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
        for (int t = 0; t < board.tiles(); t++) {
            if (board.isPlayable(t) && sizes[board.regionOf(t)] == 1) single = t;
        }
        assertEquals(single, state.findHintTile(new Random(7)));

        state.place(single);
        int hint = state.findHintTile(new Random(7));
        assertTrue(board.isSolutionTile(hint));
        assertFalse(state.hasPiece(hint));
    }

    @Test
    public void solvePlacesEverythingAndMarksAutoSolved() {
        state.toggleMark(wrongTile(0));
        state.place(board.getSolution()[1]);
        assertTrue(state.solve());
        assertEquals(GameState.Status.SUCCESS, state.getStatus());
        assertTrue(state.isAutoSolved());
        assertEquals(board.size(), state.getPlacedCount());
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
    public void paletteHasADistinctColourPerRegion() {
        for (Board b : boards) {
            int[] p = GameState.newGame(b, 0, 1, new Random(b.size())).getPalette();
            assertEquals(b.size(), p.length);
            boolean[] seen = new boolean[GameState.PALETTE_SIZE];
            for (int v : p) {
                assertTrue(v >= 0 && v < GameState.PALETTE_SIZE);
                assertFalse("colour used twice", seen[v]);
                seen[v] = true;
            }
        }
    }

    @Test
    public void oldEightColourPaletteIsKept() {
        Board eight = firstBoard(8, false);
        int[] old = {3, 1, 4, 0, 7, 5, 2, 6}; // a save from before the 12-colour palette
        assertArrayEquals(old, new GameState(eight, 0, 1, old).getPalette());
    }

    @Test
    public void paletteOfWrongLengthIsReplaced() {
        Board six = firstBoard(6, false);
        int[] p = new GameState(six, 0, 1, new int[]{0, 1, 2, 3, 4, 5, 6, 7}).getPalette();
        assertEquals(6, p.length);
    }

    // ------------------------------------------------------------------ sizes and shapes

    /** First board of this size, with (shaped) or without void cells. */
    private Board firstBoard(int size, boolean shaped) {
        for (Board b : boards) {
            if (b.size() != size) continue;
            boolean hasVoid = false;
            for (int t = 0; t < b.tiles(); t++) if (!b.isPlayable(t)) hasVoid = true;
            if (hasVoid == shaped) return b;
        }
        throw new AssertionError("no " + (shaped ? "shaped " : "") + size + "x" + size + " board");
    }

    private Board anyShapedBoard() {
        for (int n = Board.MAX_SIZE; n >= Board.MIN_SIZE; n--) {
            for (Board b : boards) {
                if (b.size() != n) continue;
                for (int t = 0; t < b.tiles(); t++) if (!b.isPlayable(t)) return b;
            }
        }
        throw new AssertionError("no shaped board");
    }

    private static int voidTile(Board b) {
        for (int t = 0; t < b.tiles(); t++) if (!b.isPlayable(t)) return t;
        throw new AssertionError();
    }

    @Test
    public void voidCellsIgnoreTapsAndNeverCountAsMistakes() {
        Board shaped = anyShapedBoard();
        GameState s = GameState.newGame(shaped, 0, 1, new Random(2));
        int v = voidTile(shaped);
        assertFalse(s.toggleMark(v));
        assertEquals(GameState.PlaceResult.IGNORED, s.place(v));
        assertEquals(0, s.getMistakes());
        assertFalse(s.canUndo());
        assertEquals(-1, s.colorSlotOfTile(v));
    }

    @Test
    public void voidCellsAreNeverAutoMarked() {
        Board shaped = anyShapedBoard();
        GameState s = GameState.newGame(shaped, 0, 1, new Random(2));
        for (int g : shaped.getSolution()) {
            s.place(g);
            boolean[] auto = s.autoMarked();
            assertEquals(shaped.tiles(), auto.length);
            for (int t = 0; t < auto.length; t++) if (!shaped.isPlayable(t)) assertFalse(auto[t]);
        }
    }

    @Test
    public void everySizeCanBeWon() {
        for (int n = Board.MIN_SIZE; n <= Board.MAX_SIZE; n++) {
            Board b = null;
            for (Board x : boards) if (x.size() == n) { b = x; break; }
            GameState s = GameState.newGame(b, 0, 1, new Random(n));
            int[] sol = b.getSolution();
            for (int i = 0; i < sol.length - 1; i++) assertEquals(GameState.PlaceResult.CORRECT, s.place(sol[i]));
            assertEquals(n + "x" + n, GameState.PlaceResult.SOLVED, s.place(sol[sol.length - 1]));
            assertEquals(n, s.getPlacedCount());
        }
    }

    @Test
    public void jsonRoundTripOnShapedBoardDropsVoidMarks() throws Exception {
        Board shaped = anyShapedBoard();
        int index = boards.indexOf(shaped);
        GameState s = GameState.newGame(shaped, index, 5, new Random(4));
        s.place(shaped.getSolution()[1]);
        s.toggleMark(wrongTile(shaped, 2));
        JSONObject json = new JSONObject(s.toJson().toString());
        json.getJSONArray("manualMarks").put(voidTile(shaped)); // a corrupt save
        GameState back = GameState.fromJson(json, boards);
        assertTrue(back.hasPiece(shaped.getSolution()[1]));
        assertTrue(back.hasManualMark(wrongTile(shaped, 2)));
        assertFalse(back.hasManualMark(voidTile(shaped)));
        assertArrayEquals(s.getPalette(), back.getPalette());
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
        assertTrue(back.hasPiece(sol[0]));
        assertTrue(back.hasPiece(sol[4]));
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
