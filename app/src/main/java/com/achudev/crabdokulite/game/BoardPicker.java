package com.achudev.crabdokulite.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Picks the board for each level. The board size grows with the level (see
 * {@link #sizeForLevel}); within a size, boards are random without repeats
 * until every board of that size has been played.
 */
public final class BoardPicker {

    /** Levels played on each size before moving up one size. */
    static final int LEVELS_PER_SIZE = 3;
    /** Once the ramp reaches the largest size, later levels mix these sizes. */
    static final int MIXED_MIN_SIZE = 8;

    private final int[] boardSizes; // boardSizes[boardIndex] = n
    private final Random random;
    private final List<Integer> used = new ArrayList<>();

    public BoardPicker(int[] boardSizes, Random random) {
        if (boardSizes.length == 0) throw new IllegalArgumentException("no boards");
        this.boardSizes = boardSizes.clone();
        this.random = random;
    }

    public static BoardPicker forBoards(List<Board> boards, Random random) {
        int[] sizes = new int[boards.size()];
        for (int i = 0; i < sizes.length; i++) sizes[i] = boards.get(i).size();
        return new BoardPicker(sizes, random);
    }

    /**
     * Size ramp: levels 1-3 are 6x6, 4-6 are 7x7, and so on up to 10x10 at
     * levels 13-18. From level 19 on, the size is null
     * (meaning: mixed, see {@link #nextForLevel}).
     */
    static Integer sizeForLevel(int level) {
        int step = Math.max(0, level - 1) / LEVELS_PER_SIZE;
        int size = Board.MIN_SIZE + step;
        if (size <= Board.MAX_SIZE) return size;
        if (size == Board.MAX_SIZE + 1) return Board.MAX_SIZE; // a few more at the top size
        return null;
    }

    /** Board index for this level. */
    public int nextForLevel(int level) {
        Integer size = sizeForLevel(level);
        if (size == null) size = MIXED_MIN_SIZE + random.nextInt(Board.MAX_SIZE - MIXED_MIN_SIZE + 1);
        return next(size);
    }

    /**
     * A random unplayed board of this size. If the bank has no board of that
     * size, the nearest size that has one is used (smaller wins a tie).
     */
    public int next(int size) {
        int n = nearestAvailableSize(size);
        List<Integer> free = freeOfSize(n);
        if (free.isEmpty()) {
            // every board of this size was played: start that size's cycle again
            for (Iterator<Integer> it = used.iterator(); it.hasNext(); ) {
                if (boardSizes[it.next()] == n) it.remove();
            }
            free = freeOfSize(n);
        }
        int pick = free.get(random.nextInt(free.size()));
        used.add(pick);
        return pick;
    }

    private List<Integer> freeOfSize(int n) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < boardSizes.length; i++) {
            if (boardSizes[i] == n && !used.contains(i)) free.add(i);
        }
        return free;
    }

    private int nearestAvailableSize(int size) {
        int best = -1;
        for (int s : boardSizes) {
            if (best < 0 || Math.abs(s - size) < Math.abs(best - size)
                    || (Math.abs(s - size) == Math.abs(best - size) && s < best)) {
                best = s;
            }
        }
        return best;
    }

    public List<Integer> getUsed() {
        return new ArrayList<>(used);
    }

    public void restoreUsed(List<Integer> indices) {
        used.clear();
        for (Integer i : indices) {
            if (i != null && i >= 0 && i < boardSizes.length && !used.contains(i)) used.add(i);
        }
    }
}
