package com.example.firststep.game.ui.tours;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Random;
import org.junit.Test;

public final class CampusPairRoundTest {
    @Test public void mismatchDoesNotScoreAndBothSelectionOrdersWork() {
        CampusPairRound round = new CampusPairRound(new int[]{0, 1, 2}, new int[]{2, 0, 1});
        round.pick(0);
        round.pick(3);
        assertEquals(0, round.score());
        assertEquals(1, round.attempts);
        round.pick(4);
        round.pick(0);
        assertEquals(1, round.score());
        round.pick(0);
        assertEquals(CampusPairRound.NONE, round.selected);
        round.pick(1);
        round.pick(5);
        round.pick(2);
        round.pick(3);
        assertEquals(3, round.score());
        assertEquals(4, round.attempts);
    }

    @Test public void subsequentDealsAlwaysIncludeADifferentPair() {
        Random random = new Random(13);
        CampusPairRound previous = CampusPairRound.deal(6, null, random);
        for (int deal = 0; deal < 100; deal++) {
            CampusPairRound next = CampusPairRound.deal(6, previous, random);
            int[] before = previous.names.clone(), after = next.names.clone(), clues = next.services.clone();
            Arrays.sort(before); Arrays.sort(after); Arrays.sort(clues);
            assertFalse(Arrays.equals(before, after));
            assertArrayEquals(after, clues);
            assertTrue(after[0] != after[1] && after[1] != after[2]);
            previous = next;
        }
    }
}
