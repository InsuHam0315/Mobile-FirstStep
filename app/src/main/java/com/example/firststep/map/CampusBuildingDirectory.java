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

    public static final String DIGITAL_CLASSROOM_101 = "151-101";
    public static final String MOBILE_CLASSROOM = "151-102";
    public static final String MOBILE_COURSE = "AI기반모바일프로그래밍";

    public enum Category { ALL, LIBRARY, DINING }

    public static final Building DIGITAL_INFORMATION_HALL = new Building(
            "digital-information-hall", SoftwareFieldEntrance.REGION.latitude, SoftwareFieldEntrance.REGION.longitude, "디지털정보관", "디지털정보관 1층에는 공강에 공부할 수 있는 튜링홀이 있습니다. 소프트웨어학과 사무실은 1층 151-104호입니다.",
            "https://www.kunsan.ac.kr/sw/index.kunsan?menuCd=DOM_000009602000000000",
            "소프트웨어학과", "소프트웨어융합공학과", "151-104", DIGITAL_CLASSROOM_101, MOBILE_CLASSROOM, MOBILE_COURSE,
            "101", "102", "디지털정보관 101", "디지털정보관 102", "디지털정보관 " + DIGITAL_CLASSROOM_101, "디지털정보관 " + MOBILE_CLASSROOM,
            "디지털정보관 151-104");
    public static final Building HUMANITIES_OFFICE = new Building(
            "humanities", 35.946387, 126.680191, "인문관", "인문관 1층에는 스터디카페가 있습니다. 국어국문학과 사무실을 찾는다면 3층 1326호로 가세요.",
            "https://www.kunsan.ac.kr/korean/index.kunsan?menuCd=DOM_000001101004000000",
            "인문대학", "국어국문학과", "1326");

    private static final List<Building> BUILDINGS = Collections.unmodifiableList(Arrays.asList(
            DIGITAL_INFORMATION_HALL,
            new Building(Category.LIBRARY, "central-library", 35.944886, 126.680008, "중앙도서관",
                    "책을 빌리거나 반납하려면 1층 창구로 가세요. 사회·자연과학 자료는 2층, 인문과학 자료는 3층에서 찾을 수 있습니다. 4층에는 스터디카페가 있습니다.",
                    "https://library.kunsan.ac.kr/main/sub.php?mno=39"),
            new Building(Category.LIBRARY, "hwangryong-library", 35.946230, 126.683286, "황룡도서관",
                    "팀 과제나 발표 연습을 할 때는 2층의 그룹스터디룸과 프레젠테이션룸을 찾아보세요. 건물 안의 시설 위치는 1층 안내실에서 확인할 수 있습니다.",
                    "https://library.kunsan.ac.kr/main/sub.php?mno=39&no=1"),
            new Building(Category.DINING, "first-student-center", 35.947904, 126.681877, "제1학생회관",
                    "제1학생회관 1층에 학생식당이 있습니다. 아침이나 점심을 먹으러 갈 때는 학교 식당 안내에서 그날의 메뉴와 운영 시간을 확인하세요.",
                    "https://press.kunsan.ac.kr/mulga-sangseung-sog-dandon-1-000weoneuro-sigsareul-haegyeolhal-su-issdamyeon/amp/",
                    "학생식당", "학식", "식당", "1학생회관"),
            HUMANITIES_OFFICE,
            new Building("comprehensive-education", 35.946372, 126.681290, "종합교육관", "정문에서 황룡도서관과 원형 교차로를 지나면 오른쪽에 종합교육관이 있습니다. 단과대학 통합행정실에서 수업·학적 관련 업무를 담당합니다.",
                    "https://www.kunsan.ac.kr/index.kunsan?contentsSid=7356&sso=ok"),
            new Building("engineering-3", 35.942096, 126.681244, "공과대학 3호관", "공과대학 3호관에서 공부할 자리를 찾는다면 지하 1층으로 내려가세요. 학생들이 이용하는 Creative Zone이 있습니다.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000",
                    "3", "공대 3호관", "공대 3", "전자공학과"),
            new Building("marine-science-1", 35.941648, 126.682817, "해양과학대학 1호관", "해양과학대학 1호관에는 공강에 이용할 수 있는 북카페가 있습니다. 책을 보거나 공부할 공간을 찾는다면 1층으로 가세요.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000", "해양대학"),
            new Building("marine-science-2", 35.941101, 126.682729, "해양과학대학 2호관", "2호관 1층에는 Campus Creative Zone이 있습니다. 해양대 수업 사이에 머물며 자율학습을 할 수 있는 공간입니다.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000", "해양대 2호관", "해양2"),
            new Building("second-student-center", 35.947884, 126.681236, "제2학생회관", "진로나 취업 준비에 관해 상담하고 싶다면 제2학생회관 2층 대학일자리플러스센터를 찾아가세요. 전공과 관심사를 바탕으로 일대일 상담을 받을 수 있습니다.",
                    "https://www.kunsan.ac.kr/job/index.kunsan?menuCd=DOM_000014708001000000", "2학생회관"),
            new Building("residence-hall", 35.948873, 126.683167, "학생생활관 (기숙사)", "관생들이 생활하는 기숙사 구역입니다. 생활관에는 공동으로 이용하는 독서실과 스터디카페가 있고, 운동할 수 있는 체력단련실과 탁구장도 있습니다.",
                    "https://www.kunsan.ac.kr/dormi/index.kunsan?menuCd=DOM_000000701000000000", "생활관"),
            new Building("university-headquarters", 35.946980, 126.681452, "대학본부", "전과·재입학·졸업 등 학적 업무를 담당하는 교무과가 대학본부 2층에 있습니다. 학적 변경을 준비할 때 담당 업무와 연락처를 확인할 수 있습니다.",
                    "https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000102003002000&sso=ok", "본부"),
            new Building("natural-science-1", 35.945145, 126.681772, "자연과학대학 1호관", "학과 사무실을 찾을 때는 층을 먼저 확인하세요. 물리학과는 1층, 화학과는 2층, 생명과학과는 3층에 있습니다.",
                    "https://www.kunsan.ac.kr/gradu_kunsan/index.kunsan?menuCd=DOM_000005302003000000", "자연대학"),
            new Building("arts-college", 35.943650, 126.681632, "예술대학", "예술대학 1호관 1층에 국립군산대학교 미술관 전시실이 있습니다. 전시를 보러 갈 때는 학교 공지에서 전시 기간과 관람 시간을 확인하세요.",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000008&dataSid=1387494&menuCd=DOM_000000105001001000", "예대"),
            new Building("social-sciences", 35.947654, 126.680486, "사회과학대학", "1층 입구로 들어가면 자율학습 공간인 Campus Creative Zone이 있습니다. 사회복지학과 사무실은 3층에 있습니다.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000", "사회대학"),
            new Building("academy-hall", 35.942346, 126.683317, "아카데미홀", "입학식이나 동아리 공연을 보러 갈 때 찾는 교내 행사장입니다. 2026학년도 신입생 입학식도 이곳에서 열렸습니다.",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000008&dataSid=1366529&menuCd=DOM_000000105001001000"),
            new Building("campus-post-office", 35.947938, 126.684583, "군산대학교우편취급국", "교내 우편 창구는 두드림센터 1층에 있습니다. 우표를 사거나 일반우편·등기·소포를 보낼 때 찾는 곳입니다.",
                    "https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000105006008000&sso=ok", "군산대우편취급국", "우체국"),
            new Building("outdoor-basketball", 35.947710, 126.683038, "야외농구장", "황룡문화관 옆 노천극장 인근에 있는 야외 코트입니다. 농구장과 노천극장 일대는 가을 학술문화제 행사 장소로도 쓰입니다.",
                    "https://www.kunsan.ac.kr/dalm/board/view.kunsan?boardId=BBS_0000414&dataSid=1389257&menuCd=DOM_000009205001000000", "노천극장"),
            new Building("campus-gym", 35.943164, 126.683000, "종합체육관", "전공 탐색 박람회 같은 교내 행사가 열리는 곳입니다. 행사 안내에 ‘웰니스홀’이라고 적혀 있으면 종합체육관 2층으로 가세요.",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000008&dataSid=1389558&menuCd=DOM_000000105001001000")));

    // The overview shows one engineering hall. Detailed searches still include the fifth hall.
    private static final List<Building> SEARCHABLE;
    static {
        List<Building> all = new ArrayList<>(BUILDINGS);
        all.add(new Building("engineering-5", 35.943849, 126.678999, "공과대학 5호관", "건축공학부는 미룡캠퍼스 공과대학 5호관에 있습니다. 학부 사무실을 방문하려면 3층으로 올라가세요.",
                    "https://architecture.kunsan.ac.kr/maps", "5", "공대 5호관", "공대 5", "건축공학부"));
        SEARCHABLE = Collections.unmodifiableList(all);
    }

    private CampusBuildingDirectory() {}

    public static List<Building> buildings() { return BUILDINGS; }

    public static boolean matchesMobileClassroom(String query) {
        String term = normalize(query);
        return !term.isEmpty() && (matchesDigitalRoom(term, "102") || normalize(MOBILE_COURSE).contains(term));
    }

    /** Only an identified classroom query opens its room card. General building searches stay general. */
    public static String classroomForSearch(Building building, String query) {
        if (building != DIGITAL_INFORMATION_HALL) return null;
        if (matchesDigitalRoom(normalize(query), "101")) return DIGITAL_CLASSROOM_101;
        return matchesMobileClassroom(query) ? MOBILE_CLASSROOM : null;
    }

    private static boolean matchesDigitalRoom(String term, String number) {
        return term.equals(number) || term.equals("151" + number)
                || term.equals("디지털정보관" + number) || term.equals("디지털정보관151" + number);
    }

    /** Resolve a single published classroom to a known building; preserve unmapped room labels in the timetable. */
    public static Building forTimetableRoom(String officialRoom) {
        if (officialRoom == null) return null;
        String room = officialRoom.trim();
        if (room.startsWith("[") && room.endsWith("]")) room = room.substring(1, room.length() - 1);
        String prefix = room.split("-", 2)[0].trim();
        switch (prefix) {
            case "디지털정보관": return DIGITAL_INFORMATION_HALL;
            case "인문관": return HUMANITIES_OFFICE;
            case "사회관": return find("social-sciences");
            case "공학3": return find("engineering-3");
            case "공학5": return find("engineering-5");
            case "자연과학1": return find("natural-science-1");
            case "해양2": return find("marine-science-2");
            case "해양1": return find("marine-science-1");
            case "예술관": return find("arts-college");
            case "종합": return find("comprehensive-education");
            case "아카데미홀": return find("academy-hall");
            case "체육관": return find("campus-gym");
            default: return null;
        }
    }

    public static Building find(String id) {
        for (Building building : SEARCHABLE) {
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
        for (Building building : SEARCHABLE) {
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
