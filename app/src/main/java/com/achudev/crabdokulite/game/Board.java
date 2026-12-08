package com.achudev.crabdokulite.game;

import java.util.Arrays;

/**
 * One pre-validated puzzle. Tiles are numbered row-major: tile = row * 8 + col.
 */
public final class Board {

    public static final int N = 8;
    public static final int TILES = N * N;

    private final int[] regionMap;   // 64 entries, region id 0..7
    private final int[] solution;    // 8 piece tiles, index = row

    public Board(int[] regionMap, int[] solution) {
        if (regionMap.length != TILES) throw new IllegalArgumentException("regionMap must have 64 entries");
        if (solution.length != N) throw new IllegalArgumentException("solution must have 8 entries");
        this.regionMap = regionMap.clone();
        this.solution = solution.clone();
    }

    public int regionOf(int tile) {
        return regionMap[tile];
    }

    public int[] getRegionMap() {
        return regionMap.clone();
    }

    public int[] getSolution() {
        return solution.clone();
    }

    public boolean isSolutionTile(int tile) {
        for (int t : solution) if (t == tile) return true;
        return false;
    }

    /** Number of tiles in each region, indexed by region id. */
    public int[] regionSizes() {
        int[] counts = new int[N];
        for (int r : regionMap) counts[r]++;
        return counts;
    }

    public static int idx(int row, int col) {
        return row * N + col;
    }

    public static int row(int tile) {
        return tile / N;
    }

    public static int col(int tile) {
        return tile % N;
    }

    @Override
    public String toString() {
        return "Board{solution=" + Arrays.toString(solution) + "}";
    }
}
