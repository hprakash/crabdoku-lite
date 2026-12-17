package com.achudev.crabdokulite.game;

import java.util.Arrays;

/**
 * One pre-validated puzzle on an n x n grid (n = {@link #MIN_SIZE}..{@link #MAX_SIZE}).
 * There are n regions and n pieces: one per row, column and region.
 * Tiles are numbered row-major: tile = row * n + col.
 * <p>
 * Some cells can be {@link #VOID}: they are not part of the board, so the
 * playable area can have any outline (cut corners, holes, notches) inside
 * its square bounding box.
 */
public final class Board {

    public static final int MIN_SIZE = 6;
    public static final int MAX_SIZE = 10;

    /** Region id of a cell that is not part of the board. */
    public static final int VOID = -1;

    private final int id;
    private final int size;
    private final int[] regionMap;   // size*size entries, region id 0..size-1 or VOID
    private final int[] solution;    // size piece tiles, index = row
    private final int[] palette;     // optional pre-defined colour slots, length size

    public Board(int[] regionMap, int[] solution) {
        this(-1, regionMap, solution, null);
    }

    public Board(int[] regionMap, int[] solution, int[] palette) {
        this(-1, regionMap, solution, palette);
    }

    public Board(int id, int[] regionMap, int[] solution, int[] palette) {
        int n = (int) Math.round(Math.sqrt(regionMap.length));
        if (n < 1 || n * n != regionMap.length) {
            throw new IllegalArgumentException("regionMap must be square, got " + regionMap.length + " entries");
        }
        if (solution.length != n) throw new IllegalArgumentException("solution must have " + n + " entries");
        for (int r : regionMap) {
            if (r < VOID || r >= n) throw new IllegalArgumentException("bad region id " + r);
        }
        for (int t : solution) {
            if (t < 0 || t >= regionMap.length || regionMap[t] == VOID) {
                throw new IllegalArgumentException("solution tile " + t + " is not playable");
            }
        }
        this.id = id;
        this.size = n;
        this.regionMap = regionMap.clone();
        this.solution = solution.clone();
        this.palette = palette != null ? palette.clone() : null;
    }

    /** Primary key of this board (1000+ in boards.json, or -1 if constructed without one). */
    public int getId() {
        return id;
    }

    /** Side length of the grid; also the number of regions and pieces. */
    public int size() {
        return size;
    }

    /** Cells in the bounding square, void ones included. */
    public int tiles() {
        return size * size;
    }

    public boolean isPlayable(int tile) {
        return tile >= 0 && tile < regionMap.length && regionMap[tile] != VOID;
    }

    /** Region id of the tile, or {@link #VOID}. */
    public int regionOf(int tile) {
        return regionMap[tile];
    }

    public int[] getRegionMap() {
        return regionMap.clone();
    }

    public int[] getSolution() {
        return solution.clone();
    }

    public int[] getPalette() {
        return palette == null ? null : palette.clone();
    }

    public boolean isSolutionTile(int tile) {
        for (int t : solution) if (t == tile) return true;
        return false;
    }

    /** Number of tiles in each region, indexed by region id. */
    public int[] regionSizes() {
        int[] counts = new int[size];
        for (int r : regionMap) if (r != VOID) counts[r]++;
        return counts;
    }

    public int idx(int row, int col) {
        return row * size + col;
    }

    public int row(int tile) {
        return tile / size;
    }

    public int col(int tile) {
        return tile % size;
    }

    @Override
    public String toString() {
        return "Board{id=" + id + ", size=" + size + ", solution=" + Arrays.toString(solution) + "}";
    }
}
