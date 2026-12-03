package com.achudev.crabdokulite.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Picks random boards without repeating until every board has been played. */
public final class BoardPicker {

    private final int boardCount;
    private final Random random;
    private final List<Integer> used = new ArrayList<>();

    public BoardPicker(int boardCount, Random random) {
        if (boardCount <= 0) throw new IllegalArgumentException("no boards");
        this.boardCount = boardCount;
        this.random = random;
    }

    public int next() {
        if (used.size() >= boardCount) used.clear();
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < boardCount; i++) if (!used.contains(i)) free.add(i);
        int pick = free.get(random.nextInt(free.size()));
        used.add(pick);
        return pick;
    }

    public List<Integer> getUsed() {
        return new ArrayList<>(used);
    }

    public void restoreUsed(List<Integer> indices) {
        used.clear();
        for (Integer i : indices) {
            if (i != null && i >= 0 && i < boardCount && !used.contains(i)) used.add(i);
        }
    }
}
