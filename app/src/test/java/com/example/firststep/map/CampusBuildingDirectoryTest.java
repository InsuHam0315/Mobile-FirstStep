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

    @Test public void genericSearchIncludesBothLibrariesAndBothStudentHalls() {
        assertNamesFound("도서관", "중앙도서관", "황룡도서관");
        assertNamesFound("학생회관", "제1학생회관", "제2학생회관");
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

    private static void assertNamesFound(String query, String... expectedNames) {
        List<CampusBuildingDirectory.Building> results = CampusBuildingDirectory.search(query);
        for (String name : expectedNames) {
            assertTrue(query + " → " + name, results.stream().anyMatch(building -> building.name.equals(name)));
        }
    }
}
