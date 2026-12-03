package com.achudev.crabdokulite.game;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public class BoardPickerTest {

    @Test
    public void noRepeatsUntilAllBoardsUsed() {
        BoardPicker picker = new BoardPicker(10, new Random(3));
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 10; i++) assertTrue(seen.add(picker.next()));
        int next = picker.next(); // cycle restarts
        assertTrue(next >= 0 && next < 10);
        assertEquals(1, picker.getUsed().size());
    }

    @Test
    public void restoreSkipsUsedAndBadIndices() {
        BoardPicker picker = new BoardPicker(3, new Random(5));
        picker.restoreUsed(Arrays.asList(0, 1, 7, -1, 1));
        assertEquals(Arrays.asList(0, 1), picker.getUsed());
        assertEquals(2, picker.next());
        assertFalse(picker.getUsed().isEmpty());
    }
}
