package com.example.firststep.map;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public final class CampusBuildingDirectoryTest {
    @Test public void findsRequestedLandmarksByTheirCampusNames() {
        String[] queries = {
                "제1학생회관", "제2학생회관", "중앙도서관", "황룡도서관", "기숙사", "대학본부",
                "자연대", "예대", "아카데미홀", "종합교육관", "인문대학", "사회대학", "사회대",
                "군산대우편취급국", "야외농구장", "노천극장", "종합체육관", "해양대"
        };
        for (String query : queries) {
            assertFalse(query, CampusBuildingDirectory.search(query).isEmpty());
        }
    }

    @Test public void buildingNamesSuppressUnrelatedDescriptionMatches() {
        List<CampusBuildingDirectory.Building> results = CampusBuildingDirectory.search("자연과학");
        org.junit.Assert.assertEquals("natural-science-1", results.get(0).id);
        assertFalse(results.contains(CampusBuildingDirectory.find("central-library")));
        assertNamesFound("스터디카페", "중앙도서관");
    }

    @Test public void genericSearchIncludesBothLibrariesAndBothStudentHalls() {
        assertNamesFound("도서관", "중앙도서관", "황룡도서관");
        assertNamesFound("학생회관", "제1학생회관", "제2학생회관");
        assertNamesFound("황룡관", "학생생활관 (기숙사)");
        assertNamesFound("나래관", "학생생활관 (기숙사)");
    }

    @Test public void engineeringFiveRemainsReachableByIdAndSearch() {
        CampusBuildingDirectory.Building engineeringFive = CampusBuildingDirectory.find("engineering-5");
        assertNotNull(engineeringFive);
        assertTrue(CampusBuildingDirectory.search("공대 5호관").contains(engineeringFive));
    }

    @Test public void timetableRoomsMapOnlyToTheirOwnBuilding() {
        org.junit.Assert.assertEquals("digital-information-hall", CampusBuildingDirectory.forTimetableRoom("[디지털정보관-101]").id);
        org.junit.Assert.assertEquals("marine-science-1", CampusBuildingDirectory.forTimetableRoom("해양1-104").id);
        org.junit.Assert.assertEquals("marine-science-2", CampusBuildingDirectory.forTimetableRoom("해양2-104").id);
        org.junit.Assert.assertNull(CampusBuildingDirectory.forTimetableRoom("원격강의"));
    }

    @Test public void officialMiryongNumbersAreSearchableAndBrowseable() {
        int numbered = 0;
        java.util.Set<String> distinctNumbers = new java.util.HashSet<>();
        for (CampusBuildingDirectory.Building building : CampusBuildingDirectory.buildings()) {
            if (building.number.isEmpty()) continue;
            numbered++;
            distinctNumbers.add(building.number);
            assertTrue(building.name, CampusBuildingDirectory.search(building.number + "동").contains(building));
            assertTrue(building.name, building.latitude > 35.93 && building.latitude < 35.96);
            assertTrue(building.name, building.longitude > 126.67 && building.longitude < 126.70);
        }
        org.junit.Assert.assertEquals(49, numbered);
        org.junit.Assert.assertEquals(47, distinctNumbers.size());
        assertNamesFound("141동", "아카데미홀", "공동실험실습관");
        assertNamesFound("504동", "스포츠과학관", "자연과학대학 4호관");
        assertNamesFound("605-301", "공과대학 5호관");
    }

    @Test public void timetableResolvesKnownHallAliasesAndLeavesSharedNumbersAmbiguous() {
        org.junit.Assert.assertEquals("engineering-2", CampusBuildingDirectory.forTimetableRoom("공학2-9211").id);
        org.junit.Assert.assertEquals("natural-science-4", CampusBuildingDirectory.forTimetableRoom("자연과학4-4101").id);
        org.junit.Assert.assertEquals("sports-sciences", CampusBuildingDirectory.forTimetableRoom("스포츠-12011").id);
        org.junit.Assert.assertEquals("dodeurim-center", CampusBuildingDirectory.forTimetableRoom("[두드림-401]").id);
        org.junit.Assert.assertEquals("engineering-5", CampusBuildingDirectory.forTimetableRoom("605-301").id);
        org.junit.Assert.assertNull(CampusBuildingDirectory.forTimetableRoom("504-101"));
    }

    @Test public void familySearchShowsConsecutiveHallNumbers() {
        for (String query : new String[] {"공대", "공과대학", "자연대", "자연과학", "해양대"}) {
            int size = query.startsWith("공") ? 5 : query.startsWith("자연") ? 4 : 2;
            List<CampusBuildingDirectory.Building> found = CampusBuildingDirectory.search(query);
            for (int hall = 1; hall <= size; hall++) {
                assertTrue(query, found.get(hall - 1).name.endsWith(" " + hall + "호관"));
            }
        }
    }

    private static void assertNamesFound(String query, String... expectedNames) {
        List<CampusBuildingDirectory.Building> results = CampusBuildingDirectory.search(query);
        for (String name : expectedNames) {
            assertTrue(query + " → " + name, results.stream().anyMatch(building -> building.name.equals(name)));
        }
    }
}
