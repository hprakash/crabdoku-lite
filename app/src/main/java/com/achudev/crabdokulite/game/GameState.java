package com.achudev.crabdokulite.game;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Rules and state of one attempt at one board. Pure Java (no Android views),
 * so it can be unit-tested on the JVM. Port of the attempt logic in
 * jssrc/index.html.
 */
public final class GameState {

    public static final int MAX_MISTAKES = 3;
    /**
     * Number of region colours (and sea creatures) in R.array.region_palette.
     * More than the largest board needs, so boards differ in which colours they use.
     */
    public static final int PALETTE_SIZE = 12;

    public enum Status { PLAYING, SUCCESS, FAILED }

    public enum PlaceResult {
        /** Not playing, a void cell, or a piece is already on the tile. Nothing changed. */
        IGNORED,
        /** Correct piece, puzzle not finished yet. */
        CORRECT,
        /** Correct piece and it was the last one: status is now SUCCESS. */
        SOLVED,
        /** Wrong tile: one mistake added, still playing. */
        WRONG,
        /** Wrong tile and it was the third mistake: status is now FAILED. */
        FAILED
    }

    private static final class Move {
        final boolean place;          // false = mark toggle
        final int tile;
        final boolean hadManualMark;  // only for place

        Move(boolean place, int tile, boolean hadManualMark) {
            this.place = place;
            this.tile = tile;
            this.hadManualMark = hadManualMark;
        }
    }

    private final Board board;
    private final int boardIndex;
    private final int level;
    private final int[] palette; // palette[regionId] = distinct colour slot 0..PALETTE_SIZE-1

    private final Set<Integer> placed = new LinkedHashSet<>();
    private final Set<Integer> manualMarks = new LinkedHashSet<>();
    private final Deque<Move> history = new ArrayDeque<>();
    private int mistakes;
    private Status status = Status.PLAYING;
    private boolean autoSolved;

    public GameState(Board board, int boardIndex, int level, int[] palette) {
        this.board = board;
        this.boardIndex = boardIndex;
        this.level = level;
        this.palette = isValidPalette(palette, board.size()) ? palette.clone() : identityPalette(board.size());
    }

    public static GameState newGame(Board board, int boardIndex, int level) {
        int[] boardPalette = board.getPalette();
        int[] palette = isValidPalette(boardPalette, board.size())
                ? boardPalette
                : identityPalette(board.size());
        return new GameState(board, boardIndex, level, palette);
    }

    public static GameState newGame(Board board, int boardIndex, int level, Random random) {
        return newGame(board, boardIndex, level);
    }

    // ------------------------------------------------------------------ queries

    public Board getBoard() { return board; }
    public int getBoardIndex() { return boardIndex; }
    public int getLevel() { return level; }
    public int getMistakes() { return mistakes; }
    public Status getStatus() { return status; }
    public boolean isPlaying() { return status == Status.PLAYING; }
    public boolean isAutoSolved() { return autoSolved; }
    public boolean canUndo() { return isPlaying() && !history.isEmpty(); }
    public int getPlacedCount() { return placed.size(); }
    public boolean hasPiece(int tile) { return placed.contains(tile); }
    public boolean hasManualMark(int tile) { return manualMarks.contains(tile); }

    /** Colour slot (0..PALETTE_SIZE-1) for the region of this tile, or -1 for a void cell. */
    public int colorSlotOfTile(int tile) {
        int reg = board.regionOf(tile);
        return reg == Board.VOID ? -1 : palette[reg];
    }

    public int[] getPalette() { return palette.clone(); }

    /**
     * Tiles that are automatically crossed out by the pieces on the board:
     * each piece's row, column, region and 8 neighbours, minus piece tiles
     * and void cells. Never stored, always recomputed, so undo stays correct.
     */
    public boolean[] autoMarked() {
        int n = board.size();
        boolean[] marked = new boolean[board.tiles()];
        for (int tile : placed) {
            int r = board.row(tile), c = board.col(tile);
            int reg = board.regionOf(tile);
            for (int k = 0; k < n; k++) {
                marked[board.idx(r, k)] = true;
                marked[board.idx(k, c)] = true;
            }
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    int nr = r + dr, nc = c + dc;
                    if (nr >= 0 && nr < n && nc >= 0 && nc < n) marked[board.idx(nr, nc)] = true;
                }
            }
            for (int i = 0; i < marked.length; i++) if (board.regionOf(i) == reg) marked[i] = true;
        }
        for (int tile : placed) marked[tile] = false;
        for (int i = 0; i < marked.length; i++) if (!board.isPlayable(i)) marked[i] = false;
        return marked;
    }

    // ------------------------------------------------------------------ actions

    /** Single tap. Returns false if ignored. */
    public boolean toggleMark(int tile) {
        if (!isPlaying() || !board.isPlayable(tile) || placed.contains(tile)) return false;
        if (!manualMarks.remove(tile)) manualMarks.add(tile);
        history.push(new Move(false, tile, false));
        return true;
    }

    /** Double tap: try to place a creature. */
    public PlaceResult place(int tile) {
        if (!isPlaying() || !board.isPlayable(tile) || placed.contains(tile)) return PlaceResult.IGNORED;
        if (board.isSolutionTile(tile)) {
            boolean hadMark = manualMarks.remove(tile);
            placed.add(tile);
            history.push(new Move(true, tile, hadMark));
            if (placed.size() == board.size()) {
                status = Status.SUCCESS;
                return PlaceResult.SOLVED;
            }
            return PlaceResult.CORRECT;
        }
        mistakes++;
        if (mistakes >= MAX_MISTAKES) {
            status = Status.FAILED;
            return PlaceResult.FAILED;
        }
        return PlaceResult.WRONG;
    }

    /** Undo the last mark toggle or correct piece. Mistakes are never undone. */
    public boolean undo() {
        if (!canUndo()) return false;
        Move last = history.pop();
        if (last.place) {
            placed.remove(last.tile);
            if (last.hadManualMark) manualMarks.add(last.tile);
        } else if (!manualMarks.remove(last.tile)) {
            manualMarks.add(last.tile);
        }
        return true;
    }

    /**
     * Tile to highlight as a hint: the 1-tile region first (if its piece is not
     * placed yet), otherwise a random unplaced solution tile. -1 if none.
     */
    public int findHintTile(Random random) {
        if (!isPlaying()) return -1;
        int[] sizes = board.regionSizes();
        for (int reg = 0; reg < sizes.length; reg++) {
            if (sizes[reg] == 1) {
                for (int t = 0; t < board.tiles(); t++) {
                    if (board.regionOf(t) == reg && !placed.contains(t)) return t;
                }
                break;
            }
        }
        List<Integer> remaining = new ArrayList<>();
        for (int t : board.getSolution()) if (!placed.contains(t)) remaining.add(t);
        if (remaining.isEmpty()) return -1;
        return remaining.get(random.nextInt(remaining.size()));
    }

    /** Place every remaining piece and finish as "Solved". */
    public boolean solve() {
        if (!isPlaying()) return false;
        for (int t : board.getSolution()) placed.add(t);
        manualMarks.clear();
        status = Status.SUCCESS;
        autoSolved = true;
        return true;
    }

    // ------------------------------------------------------------------ persistence

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("boardId", board.getId());
        o.put("boardIndex", boardIndex);
        o.put("level", level);
        o.put("placed", toJsonArray(placed));
        o.put("manualMarks", toJsonArray(manualMarks));
        o.put("mistakes", mistakes);
        o.put("status", status.name());
        o.put("autoSolved", autoSolved);
        JSONArray pal = new JSONArray();
        for (int p : palette) pal.put(p);
        o.put("palette", pal);
        return o;
    }

    /** Rebuilds an attempt from {@link #toJson()}. Undo history is not restored. */
    public static GameState fromJson(JSONObject o, List<Board> boards) throws JSONException {
        int boardIndex = o.has("boardId") ? BoardRepository.indexOfId(boards, o.getInt("boardId")) : -1;
        if (boardIndex < 0) boardIndex = o.getInt("boardIndex");
        if (boardIndex < 0 || boardIndex >= boards.size()) throw new JSONException("bad boardIndex");
        Board board = boards.get(boardIndex);
        int[] palette = o.has("palette") ? BoardRepository.toIntArray(o.getJSONArray("palette")) : null;
        GameState s = new GameState(board, boardIndex, Math.max(1, o.optInt("level", 1)), palette);
        JSONArray placedArr = o.optJSONArray("placed");
        if (placedArr != null) {
            for (int i = 0; i < placedArr.length(); i++) {
                int t = placedArr.getInt(i);
                if (board.isSolutionTile(t)) s.placed.add(t);
            }
        }
        JSONArray marksArr = o.optJSONArray("manualMarks");
        if (marksArr != null) {
            for (int i = 0; i < marksArr.length(); i++) {
                int t = marksArr.getInt(i);
                if (board.isPlayable(t) && !s.placed.contains(t)) s.manualMarks.add(t);
            }
        }
        s.mistakes = Math.min(MAX_MISTAKES, Math.max(0, o.optInt("mistakes", 0)));
        try {
            s.status = Status.valueOf(o.optString("status", Status.PLAYING.name()));
        } catch (IllegalArgumentException e) {
            s.status = Status.PLAYING;
        }
        s.autoSolved = o.optBoolean("autoSolved", false);
        // keep status consistent with the restored board
        if (s.placed.size() == board.size()) s.status = Status.SUCCESS;
        else if (s.mistakes >= MAX_MISTAKES) s.status = Status.FAILED;
        else if (s.status != Status.PLAYING) s.status = Status.PLAYING;
        return s;
    }

    // ------------------------------------------------------------------ helpers

    /**
     * One distinct colour slot per region, picked at random from all
     * PALETTE_SIZE colours, so colours don't follow region size and small
     * boards don't always use the same few colours.
     */
    public static int[] shuffledPalette(int regions, Random random) {
        int[] all = new int[PALETTE_SIZE];
        for (int i = 0; i < all.length; i++) all[i] = i;
        for (int i = all.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int tmp = all[i];
            all[i] = all[j];
            all[j] = tmp;
        }
        int[] a = new int[regions];
        System.arraycopy(all, 0, a, 0, regions);
        return a;
    }

    private static int[] identityPalette(int regions) {
        int[] a = new int[regions];
        for (int i = 0; i < a.length; i++) a[i] = i;
        return a;
    }

    private static boolean isValidPalette(int[] p, int regions) {
        if (p == null || p.length != regions) return false;
        boolean[] seen = new boolean[PALETTE_SIZE];
        for (int v : p) {
            if (v < 0 || v >= PALETTE_SIZE || seen[v]) return false;
            seen[v] = true;
        }
        return true;
    }

    private static JSONArray toJsonArray(Set<Integer> set) {
        JSONArray a = new JSONArray();
        for (int v : set) a.put(v);
        return a;
    }
}
