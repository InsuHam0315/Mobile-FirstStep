package com.example.firststep.game.ui.tours;

import static org.junit.Assert.*;
import java.util.Random;
import org.junit.Test;

public class ArcadeBoardTest {
    @Test public void everyShuffledLightPuzzleStartsBrokenAndCanBeSolvedByRotating() {
        Random random = new Random(157);
        for (int round = 0; round < 48; round++) {
            int[] board = ArcadeBoard.pipes(random);
            assertFalse(ArcadeBoard.connected(board));
            assertTrue(hasSolution(board, 0));
        }
    }

    private boolean hasSolution(int[] board, int cell) {
        if (cell == board.length) return ArcadeBoard.connected(board);
        int original = board[cell];
        do {
            if (hasSolution(board, cell + 1)) return true;
            board[cell] = ArcadeBoard.rotate(board[cell]);
        } while (board[cell] != original);
        return false;
    }

    @Test public void restoredPhotoIsReachableUsingOnlyStudentMoves() {
        Random random = new Random(112);
        for (int round = 0; round < 200; round++) {
            int[] tiles = ArcadeBoard.shuffled(4, random);
            assertFalse(ArcadeBoard.inOrder(tiles));
            for (int i = 0; i < 4; i++) {
                int from = 0;
                while (tiles[from] != i) from++;
                ArcadeBoard.swap(tiles, i, from);
            }
            assertTrue(ArcadeBoard.inOrder(tiles));
        }
    }
}
