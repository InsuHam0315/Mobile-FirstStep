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

    @Test public void pendingRemovalHidesConfirmedCourseWhileOfflineAndPendingAddSurvivesEmptyServer() {
        Map<String, Object> local = new HashMap<>();
        local.put(MobileCourse.ID, true);
        local.put("account.2026-2.pending.11765501", "-remove");
        local.put("account.2026-2.pending.11765401", "+add");
        assertEquals(Collections.singleton(11765401), StudentTimetable.selectedSections(local));
        local.put("account.2026-2.pending.11765501", "+newer-add");
        assertEquals(new HashSet<>(Arrays.asList(11765501, 11765401)), StudentTimetable.selectedSections(local));
    }

    @Test public void importOnlyShowsActualLegacyEnrollmentAndIgnoresNonCanonicalSectionIds() {
        Map<String, Object> local = new HashMap<>();
        local.put("account.2026-2.pending.11765501", StudentTimetable.IMPORT);
        local.put("account.2026-2.pending.01", "+invalid");
        local.put("section.2026-2.-1", true);
        local.put("account.2026-2.pending.123", false);
        local.put("section.2026-2.999999999999", true);
        assertTrue(StudentTimetable.selectedSections(local).isEmpty());
        assertEquals(Collections.singletonMap(11765501, StudentTimetable.IMPORT),
                StudentTimetable.operations(local));
        local.put(MobileCourse.ID, true);
        assertEquals(Collections.singleton(11765501), StudentTimetable.selectedSections(local));
    }
}
