package com.achudev.crabdokulite.game;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Re-checks every shipped board with the same rules as jssrc/tools/generator.js:
 * 8 edge-connected regions covering all 64 tiles, a 1-tile region, and exactly
 * one solution that matches the stored one.
 */
public class BoardsTest {

    @Test
    public void bankIsNotEmpty() throws Exception {
        assertTrue(TestBoards.all().size() >= 20);
    }

    @Test
    public void everyBoardIsValidAndUnique() throws Exception {
        List<Board> boards = TestBoards.all();
        for (int b = 0; b < boards.size(); b++) {
            Board board = boards.get(b);
            String name = "board " + b;

            int[] sizes = board.regionSizes();
            int total = 0;
            boolean hasSingle = false;
            for (int s : sizes) {
                assertTrue(name + " has an empty region", s > 0);
                total += s;
                if (s == 1) hasSingle = true;
            }
            assertEquals(name, Board.TILES, total);
            assertTrue(name + " has no 1-tile region", hasSingle);

            for (int reg = 0; reg < Board.N; reg++) {
                assertTrue(name + " region " + reg + " is not connected", isConnected(board, reg));
            }

            List<int[]> solutions = solve(board, 2);
            assertEquals(name + " must have exactly one solution", 1, solutions.size());
            assertArrayEquals(name + " stored solution differs", board.getSolution(), solutions.get(0));
        }
    }

    private static boolean isConnected(Board board, int reg) {
        List<Integer> tiles = new ArrayList<>();
        for (int i = 0; i < Board.TILES; i++) if (board.regionOf(i) == reg) tiles.add(i);
        boolean[] seen = new boolean[Board.TILES];
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(tiles.get(0));
        seen[tiles.get(0)] = true;
        int count = 0;
        while (!stack.isEmpty()) {
            int t = stack.pop();
            count++;
            int r = Board.row(t), c = Board.col(t);
            int[][] nbs = {{r - 1, c}, {r + 1, c}, {r, c - 1}, {r, c + 1}};
            for (int[] n : nbs) {
                if (n[0] < 0 || n[0] >= Board.N || n[1] < 0 || n[1] >= Board.N) continue;
                int nt = Board.idx(n[0], n[1]);
                if (!seen[nt] && board.regionOf(nt) == reg) {
                    seen[nt] = true;
                    stack.push(nt);
                }
            }
        }
        return count == tiles.size();
    }

    /** Row-by-row backtracking, same as countSolutions in generator.js. Returns tile per row. */
    private static List<int[]> solve(Board board, int cap) {
        List<int[]> out = new ArrayList<>();
        rec(board, 0, -1, new boolean[Board.N], new boolean[Board.N], new int[Board.N], out, cap);
        return out;
    }

    private static void rec(Board board, int row, int prevCol, boolean[] usedCols, boolean[] usedRegs,
                            int[] placement, List<int[]> out, int cap) {
        if (out.size() >= cap) return;
        if (row == Board.N) {
            int[] tiles = new int[Board.N];
            for (int r = 0; r < Board.N; r++) tiles[r] = Board.idx(r, placement[r]);
            out.add(tiles);
            return;
        }
        for (int col = 0; col < Board.N; col++) {
            if (usedCols[col]) continue;
            int reg = board.regionOf(Board.idx(row, col));
            if (usedRegs[reg]) continue;
            if (row > 0 && Math.abs(col - prevCol) <= 1) continue;
            usedCols[col] = true;
            usedRegs[reg] = true;
            placement[row] = col;
            rec(board, row + 1, col, usedCols, usedRegs, placement, out, cap);
            usedCols[col] = false;
            usedRegs[reg] = false;
            if (out.size() >= cap) return;
        }
    }
}
