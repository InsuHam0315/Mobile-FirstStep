package com.example.firststep.game.ui.identity;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class TimetableRoomLabelTest {
    @Test public void showsVerifiedBuildingNumbersAndPreservesOfficialRoomIdentifiers() {
        assertEquals("디지털정보관\n151-101", TimetableRoomLabel.format("디지털정보관-101", "\n"));
        assertEquals("종합교육관 131-118", TimetableRoomLabel.format("종합-131-118", " "));
        assertEquals("인문관 201-1339", TimetableRoomLabel.format("인문관-1339", " "));
        assertEquals("미등록관 201", TimetableRoomLabel.format("미등록관-201", " "));
        assertEquals("원격강의", TimetableRoomLabel.format("원격강의", " "));
    }
}
