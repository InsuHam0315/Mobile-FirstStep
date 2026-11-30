package com.example.firststep.game.ui.tours;

import static com.example.firststep.game.ui.tours.LibraryRequestPuzzle.Request.SOLO;
import static com.example.firststep.game.ui.tours.LibraryRequestPuzzle.Request.TEAM;
import static org.junit.Assert.*;

import org.junit.Test;

public final class LibraryRequestPuzzleTest {
    @Test public void cannotReplaceRequestAfterChoosingAndWrongRoomCanBeRetried() {
        LibraryRequestPuzzle puzzle = new LibraryRequestPuzzle(null, 0, null);
        puzzle.choose(TEAM);
        puzzle.choose(SOLO);
        assertEquals(TEAM, puzzle.request);
        puzzle.match(SOLO);
        assertTrue(puzzle.wrong);
        assertFalse(puzzle.roomMatched);
        puzzle.match(TEAM);
        assertFalse(puzzle.wrong);
        assertTrue(puzzle.roomMatched);
    }

    @Test public void hintsBelongToTheirChallengeAndStopAfterTwo() {
        LibraryRequestPuzzle puzzle = new LibraryRequestPuzzle(null, 0, null);
        puzzle.choose(SOLO);
        puzzle.hint(false);
        puzzle.hint(false);
        puzzle.hint(false);
        assertEquals(2, puzzle.roomHints);
        assertEquals(0, puzzle.serviceHints);
        puzzle.hint(true);
        assertEquals(1, puzzle.serviceHints);
    }
}
