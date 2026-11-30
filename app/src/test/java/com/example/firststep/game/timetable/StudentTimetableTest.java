package com.example.firststep.game.timetable;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.junit.Test;

public class StudentTimetableTest {
    @Test public void oldSelectionAndMultipleNewSelectionsShareTheSameOwnerNamespace() {
        Map<String, Object> owner = new HashMap<>();
        owner.put(MobileCourse.ID, true);
        owner.put("checked.151-102", true);
        owner.put(StudentTimetable.selectionKey(11765401), true);
        owner.put("section.2026-2.invalid", true);
        owner.put("section.2026-1.303", true);
        assertEquals(new HashSet<>(Arrays.asList(11765501, 11765401)), StudentTimetable.selectedSections(owner));
        owner.remove(StudentTimetable.selectionKey(11765501));
        assertEquals(Collections.singleton(11765401), StudentTimetable.selectedSections(owner));
        assertTrue((boolean) owner.get("checked.151-102"));
        assertTrue(StudentTimetable.selectedSections(Collections.emptyMap()).isEmpty());
    }
}
