package com.achudev.crabdokulite.game;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * Re-checks every shipped board with the same rules as tools/gen_boards.js:
 * n edge-connected regions covering every playable cell, a connected playable
 * area, every row and column playable, a 1-tile region, and exactly one
 * solution that matches the stored one.
 */
public class BoardsTest {

    private static final int MIN_BOARDS_PER_SIZE = 20;

    @Test
    public void bankHasEverySize() throws Exception {
        int[] count = new int[Board.MAX_SIZE + 1];
        for (Board b : TestBoards.all()) {
            assertTrue("size " + b.size(), b.size() >= Board.MIN_SIZE && b.size() <= Board.MAX_SIZE);
            count[b.size()]++;
        }
        for (int n = Board.MIN_SIZE; n <= Board.MAX_SIZE; n++) {
            assertTrue(n + "x" + n + " boards: " + count[n], count[n] >= MIN_BOARDS_PER_SIZE);
        }
    }

    @Test
    public void everyBoardHasUniqueIdFrom1000() throws Exception {
        Set<Integer> ids = new HashSet<>();
        for (Board b : TestBoards.all()) {
            assertTrue("board id must be >= 1000, got " + b.getId(), b.getId() >= 1000);
            assertTrue("duplicate board id " + b.getId(), ids.add(b.getId()));
        }
    }

    @Test
    public void bankHasShapedBoards() throws Exception {
        int shaped = 0;
        for (Board b : TestBoards.all()) {
            for (int t = 0; t < b.tiles(); t++) {
                if (!b.isPlayable(t)) {
                    shaped++;
                    break;
                }
            }
        }
        assertTrue("shaped boards: " + shaped, shaped > 0);
    }

    @Test
    public void everyBoardIsValidAndUnique() throws Exception {
        List<Board> boards = TestBoards.all();
        for (int b = 0; b < boards.size(); b++) {
            Board board = boards.get(b);
            int n = board.size();
            String name = "board " + b + " (" + n + "x" + n + ")";

            int playable = 0;
            for (int t = 0; t < board.tiles(); t++) if (board.isPlayable(t)) playable++;

            int[] sizes = board.regionSizes();
            assertEquals(name, n, sizes.length);
            int total = 0;
            boolean hasSingle = false;
            for (int s : sizes) {
                assertTrue(name + " has an empty region", s > 0);
                total += s;
                if (s == 1) hasSingle = true;
            }
            assertEquals(name, playable, total);
            assertTrue(name + " has no 1-tile region", hasSingle);

            for (int i = 0; i < n; i++) {
                boolean rowOk = false, colOk = false;
                for (int j = 0; j < n; j++) {
                    rowOk |= board.isPlayable(board.idx(i, j));
                    colOk |= board.isPlayable(board.idx(j, i));
                }
                assertTrue(name + " row " + i + " is all void", rowOk);
                assertTrue(name + " column " + i + " is all void", colOk);
            }

            assertTrue(name + " playable area is not connected", isConnected(board, board::isPlayable));
            for (int reg = 0; reg < n; reg++) {
                final int r = reg;
                assertTrue(name + " region " + reg + " is not connected",
                        isConnected(board, t -> board.regionOf(t) == r));
            }

            List<int[]> solutions = solve(board, 2);
            assertEquals(name + " must have exactly one solution", 1, solutions.size());
            assertArrayEquals(name + " stored solution differs", board.getSolution(), solutions.get(0));
        }
    }

    private static boolean isConnected(Board board, IntPredicate keep) {
        List<Integer> tiles = new ArrayList<>();
        for (int i = 0; i < board.tiles(); i++) if (keep.test(i)) tiles.add(i);
        if (tiles.isEmpty()) return false;
        int n = board.size();
        boolean[] seen = new boolean[board.tiles()];
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(tiles.get(0));
        seen[tiles.get(0)] = true;
        int count = 0;
        while (!stack.isEmpty()) {
            int t = stack.pop();
            count++;
            int r = board.row(t), c = board.col(t);
            int[][] nbs = {{r - 1, c}, {r + 1, c}, {r, c - 1}, {r, c + 1}};
            for (int[] nb : nbs) {
                if (nb[0] < 0 || nb[0] >= n || nb[1] < 0 || nb[1] >= n) continue;
                int nt = board.idx(nb[0], nb[1]);
                if (!seen[nt] && keep.test(nt)) {
                    seen[nt] = true;
                    stack.push(nt);
                }
            }
        }
        return count == tiles.size();
    }

    /** Row-by-row backtracking, same as solve() in gen_boards.js. Returns tile per row. */
    private static List<int[]> solve(Board board, int cap) {
        int n = board.size();
        List<int[]> out = new ArrayList<>();
        rec(board, 0, -1, new boolean[n], new boolean[n], new int[n], out, cap);
        return out;
    }

    private static void rec(Board board, int row, int prevCol, boolean[] usedCols, boolean[] usedRegs,
                            int[] placement, List<int[]> out, int cap) {
        int n = board.size();
        if (out.size() >= cap) return;
        if (row == n) {
            int[] tiles = new int[n];
            for (int r = 0; r < n; r++) tiles[r] = board.idx(r, placement[r]);
            out.add(tiles);
            return;
        }
        for (int col = 0; col < n; col++) {
            if (usedCols[col]) continue;
            int reg = board.regionOf(board.idx(row, col));
            if (reg == Board.VOID || usedRegs[reg]) continue;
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
