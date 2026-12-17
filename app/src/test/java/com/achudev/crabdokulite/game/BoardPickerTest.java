package com.achudev.crabdokulite.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class BoardPickerTest {

    @Test
    public void noRepeatsUntilAllBoardsOfASizeUsed() {
        int[] sizes = {6, 6, 6, 7, 7, 6};
        BoardPicker picker = new BoardPicker(sizes, new Random(3));
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 4; i++) {
            int b = picker.next(6);
            assertEquals(6, sizes[b]);
            assertTrue(seen.add(b));
        }
        int seven = picker.next(7);
        assertEquals(7, sizes[seven]);
        int next = picker.next(6); // the 6x6 cycle restarts, the 7x7 pick stays used
        assertEquals(6, sizes[next]);
        assertEquals(Arrays.asList(seven, next), picker.getUsed());
    }

    @Test
    public void missingSizeFallsBackToNearest() {
        int[] sizes = {6, 8, 10};
        BoardPicker picker = new BoardPicker(sizes, new Random(1));
        assertEquals(1, picker.next(9));   // 8 is nearest
        assertEquals(0, picker.next(7));   // tie between 6 and 8: smaller wins
        assertEquals(2, picker.next(12)); // above the largest size
    }

    @Test
    public void sizeRampsUpWithLevel() {
        assertEquals(Integer.valueOf(6), BoardPicker.sizeForLevel(1));
        assertEquals(Integer.valueOf(6), BoardPicker.sizeForLevel(3));
        assertEquals(Integer.valueOf(7), BoardPicker.sizeForLevel(4));
        assertEquals(Integer.valueOf(10), BoardPicker.sizeForLevel(13));
        assertEquals(Integer.valueOf(10), BoardPicker.sizeForLevel(18));
        assertNull(BoardPicker.sizeForLevel(19));
        int prev = 0;
        for (int level = 1; level <= 18; level++) {
            int s = BoardPicker.sizeForLevel(level);
            assertTrue("never shrinks", s >= prev);
            prev = s;
        }
    }

    @Test
    public void lateLevelsMixSizes() throws Exception {
        List<Board> boards = TestBoards.all();
        BoardPicker picker = BoardPicker.forBoards(boards, new Random(9));
        Set<Integer> sizes = new HashSet<>();
        for (int i = 0; i < 60; i++) {
            int s = boards.get(picker.nextForLevel(100)).size();
            assertTrue(s >= BoardPicker.MIXED_MIN_SIZE && s <= Board.MAX_SIZE);
            sizes.add(s);
        }
        assertEquals(Board.MAX_SIZE - BoardPicker.MIXED_MIN_SIZE + 1, sizes.size());
    }

    @Test
    public void restoreSkipsUsedAndBadIndices() {
        BoardPicker picker = new BoardPicker(new int[]{6, 6, 6}, new Random(5));
        picker.restoreUsed(Arrays.asList(0, 1, 7, -1, 1));
        assertEquals(Arrays.asList(0, 1), picker.getUsed());
        assertEquals(2, picker.next(6));
        assertFalse(picker.getUsed().isEmpty());
    }
}
