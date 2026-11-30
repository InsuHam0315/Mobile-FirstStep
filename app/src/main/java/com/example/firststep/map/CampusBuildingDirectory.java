package com.example.firststep.map;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Building references and browse-only marker positions. Building centers never verify physical arrival. */
public final class CampusBuildingDirectory {
    public static final String OFFICIAL_TOUR = "https://www.kunsan.ac.kr/vrtour/miryong/index.html";

    public static final String MOBILE_CLASSROOM = "151-102";
    public static final String MOBILE_COURSE = "AI기반모바일프로그래밍";

    public enum Category { ALL, LIBRARY, DINING }

    public static final Building DIGITAL_INFORMATION_HALL = new Building(
            "digital-information-hall", SoftwareFieldEntrance.REGION.latitude, SoftwareFieldEntrance.REGION.longitude, "디지털정보관", "소프트웨어학과 사무실 · 1층 151-104호",
            "https://www.kunsan.ac.kr/sw/index.kunsan?menuCd=DOM_000009602000000000",
            "소프트웨어학과", "소프트웨어융합공학과", "151-104", MOBILE_CLASSROOM, MOBILE_COURSE, "디지털정보관 " + MOBILE_CLASSROOM,
            "디지털정보관 151-104");
    public static final Building HUMANITIES_OFFICE = new Building(
            "humanities", 35.946387, 126.680191, "인문관", "국어국문학과 사무실 · 3층 1326호",
            "https://www.kunsan.ac.kr/korean/index.kunsan?menuCd=DOM_000001101004000000",
            "인문대학", "국어국문학과", "1326");

    private static final List<Building> BUILDINGS = Collections.unmodifiableList(Arrays.asList(
            DIGITAL_INFORMATION_HALL,
            new Building(Category.LIBRARY, "central-library", 35.944886, 126.680008, "중앙도서관",
                    "1층 대출·반납과 장애인 열람실",
                    "https://library.kunsan.ac.kr/main/sub.php?mno=39"),
            new Building(Category.LIBRARY, "hwangryong-library", 35.946230, 126.683286, "황룡도서관",
                    "일반 열람실과 24시간 열람실 이용 안내",
                    "https://library.kunsan.ac.kr/main/sub.php?mno=29&no=2"),
            new Building(Category.DINING, "first-student-center", 35.947904, 126.681877, "제1학생회관",
                    "학생식당 · 운영 시간과 메뉴는 학교 식당 안내에서 확인",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000641&dataSid=85943&menuCd=DOM_000000105006001000",
                    "학생식당", "학식", "식당", "1학생회관"),
            HUMANITIES_OFFICE,
            new Building("comprehensive-education", 35.946372, 126.681290, "종합교육관", "통합행정실",
                    "https://www.kunsan.ac.kr/index.kunsan?contentsSid=8474&sso=ok"),
            new Building("engineering-3", 35.942096, 126.681244, "공과대학 3호관", "전자공학과 사무실 · 1층",
                    "https://www.kunsan.ac.kr/electronic/index.kunsan?menuCd=DOM_000008801000000000",
                    "3", "공대 3호관", "공대 3", "전자공학과"),
            new Building("engineering-5", 35.943849, 126.678999, "공과대학 5호관", "건축공학부 · 3층",
                    "https://architecture.kunsan.ac.kr/maps", "5", "공대 5호관", "공대 5", "건축공학부")));

    private CampusBuildingDirectory() {}

    public static List<Building> buildings() { return BUILDINGS; }

    public static boolean matchesMobileClassroom(String query) {
        String term = normalize(query);
        return !term.isEmpty() && (term.endsWith("151102") || normalize(MOBILE_COURSE).contains(term));
    }

    public static Building find(String id) {
        for (Building building : BUILDINGS) {
            if (building.id.equals(id)) return building;
        }
        return null;
    }

    public static List<Building> search(String query) {
        return search(query, Category.ALL);
    }

    public static List<Building> search(String query, Category category) {
        String term = normalize(query);
        boolean numeric = term.matches("[0-9]+");
        List<Building> results = new ArrayList<>();
        for (Building building : BUILDINGS) {
            if (category != Category.ALL && category != building.category) continue;
            for (String label : building.searchLabels) {
                if (numeric ? label.startsWith(term) : label.contains(term)) {
                    results.add(building);
                    break;
                }
            }
        }
        return results;
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\p{Z}\\p{Pd}]+", "").replaceFirst("(?<=\\d)호(?:실)?$", "");
    }

    public static final class Building {
        public final String id;
        public final double latitude, longitude;
        public final String name;
        public final String detail;
        public final String sourceUrl;
        private final Category category;
        private final List<String> searchLabels;

        private Building(String id, double latitude, double longitude, String name, String detail, String sourceUrl, String... aliases) {
            this(Category.ALL, id, latitude, longitude, name, detail, sourceUrl, aliases);
        }

        private Building(Category category, String id, double latitude, double longitude, String name, String detail, String sourceUrl,
                         String... aliases) {
            this.category = category;
            this.id = id;
            this.latitude = latitude;
            this.longitude = longitude;
            this.name = name;
            this.detail = detail;
            this.sourceUrl = sourceUrl;
            searchLabels = new ArrayList<>();
            searchLabels.add(normalize(name));
            for (String alias : aliases) searchLabels.add(normalize(alias));
            searchLabels.add(normalize(detail));
        }

        @Override public String toString() {
            return name;
        }
    }
}
