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

    private static final String ADMISSIONS_GUIDE = "https://www.kunsan.ac.kr/upload_data/board_data/CNT_ATCHDOWN/176714343532290.pdf";

    public static final String DIGITAL_CLASSROOM_101 = "151-101";
    public static final String MOBILE_CLASSROOM = "151-102";
    public static final String MOBILE_COURSE = "AI기반모바일프로그래밍";

    public enum Category { ALL, LIBRARY, DINING }

    public static final Building DIGITAL_INFORMATION_HALL = new Building(
            "digital-information-hall", "151", SoftwareFieldEntrance.REGION.latitude, SoftwareFieldEntrance.REGION.longitude, "디지털정보관", "디지털정보관 1층에는 공강에 공부할 수 있는 튜링홀이 있습니다. 소프트웨어학과 사무실은 1층 151-104호입니다.",
            "https://www.kunsan.ac.kr/sw/index.kunsan?menuCd=DOM_000009602000000000",
            "소프트웨어학과", "소프트웨어융합공학과", "151-104", DIGITAL_CLASSROOM_101, MOBILE_CLASSROOM, MOBILE_COURSE,
            "101", "102", "디지털정보관 101", "디지털정보관 102", "디지털정보관 " + DIGITAL_CLASSROOM_101, "디지털정보관 " + MOBILE_CLASSROOM,
            "디지털정보관 151-104");
    public static final Building HUMANITIES_OFFICE = new Building(
            "humanities", "201", 35.946387, 126.680191, "인문관", "인문관 1층에는 스터디카페가 있습니다. 국어국문학과 사무실을 찾는다면 3층 1326호로 가세요.",
            "https://www.kunsan.ac.kr/korean/index.kunsan?menuCd=DOM_000001101004000000",
            "인문대학", "국어국문학과", "1326", "인문대");

    private static final List<Building> BUILDINGS = Collections.unmodifiableList(Arrays.asList(
            DIGITAL_INFORMATION_HALL,
            new Building(Category.LIBRARY, "central-library", "111", 35.944886, 126.680008, "중앙도서관",
                    "책을 빌리거나 반납하려면 1층 창구로 가세요. 사회·자연과학 자료는 2층, 인문과학 자료는 3층에서 찾을 수 있습니다. 4층에는 스터디카페가 있습니다.",
                    "https://library.kunsan.ac.kr/main/sub.php?mno=39"),
            new Building(Category.LIBRARY, "hwangryong-library", "112", 35.946230, 126.683286, "황룡도서관",
                    "팀 과제나 발표 연습을 할 때는 2층의 그룹스터디룸과 프레젠테이션룸을 찾아보세요. 건물 안의 시설 위치는 1층 안내실에서 확인할 수 있습니다.",
                    "https://library.kunsan.ac.kr/main/sub.php?mno=39&no=1"),
            new Building(Category.DINING, "first-student-center", "121", 35.947904, 126.681877, "제1학생회관",
                    "제1학생회관 1층에 학생식당이 있습니다. 아침이나 점심을 먹으러 갈 때는 학교 식당 안내에서 그날의 메뉴와 운영 시간을 확인하세요.",
                    "https://press.kunsan.ac.kr/mulga-sangseung-sog-dandon-1-000weoneuro-sigsareul-haegyeolhal-su-issdamyeon/amp/",
                    "학생식당", "학식", "식당", "1학생회관"),
            HUMANITIES_OFFICE,
            new Building("comprehensive-education", "131", 35.946372, 126.681290, "종합교육관", "정문에서 황룡도서관과 원형 교차로를 지나면 오른쪽에 종합교육관이 있습니다. 단과대학 통합행정실에서 수업·학적 관련 업무를 담당합니다.",
                    "https://www.kunsan.ac.kr/index.kunsan?contentsSid=7356&sso=ok", "종합"),
            new Building("engineering-3", "603", 35.942096, 126.681244, "공과대학 3호관", "공과대학 3호관에서 공부할 자리를 찾는다면 지하 1층으로 내려가세요. 학생들이 이용하는 Creative Zone이 있습니다.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000",
                    "3", "공대 3호관", "공대 3", "전자공학과", "공학3호관", "공학3"),
            new Building("marine-science-1", "701", 35.941648, 126.682817, "해양과학대학 1호관", "해양과학대학 1호관에는 공강에 이용할 수 있는 북카페가 있습니다. 책을 보거나 공부할 공간을 찾는다면 1층으로 가세요.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000", "해양대학", "해양 1호관", "해양1", "해양대 1호관"),
            new Building("marine-science-2", "702", 35.941101, 126.682729, "해양과학대학 2호관", "2호관 1층에는 Campus Creative Zone이 있습니다. 해양대 수업 사이에 머물며 자율학습을 할 수 있는 공간입니다.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000", "해양대학", "해양대 2호관", "해양2", "해양 2호관", "해양과학2호관"),
            new Building("second-student-center", "122", 35.947884, 126.681236, "제2학생회관", "진로나 취업 준비에 관해 상담하고 싶다면 제2학생회관 2층 대학일자리플러스센터를 찾아가세요. 전공과 관심사를 바탕으로 일대일 상담을 받을 수 있습니다.",
                    "https://www.kunsan.ac.kr/job/index.kunsan?menuCd=DOM_000014708001000000", "2학생회관"),
            new Building("residence-hall", "", 35.948873, 126.683167, "학생생활관 (기숙사)", "이 핀은 황룡관·나래관이 함께 있는 기숙사 건물을 표시합니다. 황룡관은 남학생관, 나래관은 여학생관이며 두 관의 운영사무실은 나래관 2층에 있습니다.",
                    "https://www.kunsan.ac.kr/dormi/index.kunsan?menuCd=DOM_000000702001005000", "생활관", "황룡관", "나래관", "BTL 2차"),
            new Building("university-headquarters", "101", 35.946980, 126.681452, "대학본부", "전과·재입학·졸업 등 학적 업무를 담당하는 교무과가 대학본부 2층에 있습니다. 학적 변경을 준비할 때 담당 업무와 연락처를 확인할 수 있습니다.",
                    "https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000102003002000&sso=ok", "본부"),
            new Building("natural-science-1", "501", 35.945145, 126.681772, "자연과학대학 1호관", "학과 사무실을 찾을 때는 층을 먼저 확인하세요. 물리학과는 1층, 화학과는 2층, 생명과학과는 3층에 있습니다.",
                    "https://www.kunsan.ac.kr/gradu_kunsan/index.kunsan?menuCd=DOM_000005302003000000", "자연대학", "자연과학1호관", "자연과학1"),
            new Building("arts-college", "301", 35.943650, 126.681632, "예술대학", "예술대학 1호관 1층에 국립군산대학교 미술관 전시실이 있습니다. 전시를 보러 갈 때는 학교 공지에서 전시 기간과 관람 시간을 확인하세요.",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000008&dataSid=1387494&menuCd=DOM_000000105001001000", "예대", "예능관", "예술관", "예술1호관"),
            new Building("social-sciences", "401", 35.947654, 126.680486, "사회과학대학", "1층 입구로 들어가면 자율학습 공간인 Campus Creative Zone이 있습니다. 사회복지학과 사무실은 3층에 있습니다.",
                    "https://www.kunsan.ac.kr/ksnudp/board/view.kunsan?boardId=BBS_0001172&dataSid=1345923&menuCd=DOM_000013505002000000", "사회대학", "사회관"),
            new Building("academy-hall", "141", 35.942346, 126.683317, "아카데미홀", "입학식이나 동아리 공연을 보러 갈 때 찾는 교내 행사장입니다. 2026학년도 신입생 입학식도 이곳에서 열렸습니다.",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000008&dataSid=1366529&menuCd=DOM_000000105001001000"),
            new Building("campus-post-office", "", 35.947938, 126.684583, "군산대학교우편취급국", "교내 우편 창구는 두드림센터 1층에 있습니다. 우표를 사거나 일반우편·등기·소포를 보낼 때 찾는 곳입니다.",
                    "https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000105006008000&sso=ok", "군산대우편취급국", "우체국"),
            new Building("outdoor-basketball", "", 35.947710, 126.683038, "야외농구장", "황룡문화관 옆 노천극장 인근에 있는 야외 코트입니다. 농구장과 노천극장 일대는 가을 학술문화제 행사 장소로도 쓰입니다.",
                    "https://www.kunsan.ac.kr/dalm/board/view.kunsan?boardId=BBS_0000414&dataSid=1389257&menuCd=DOM_000009205001000000", "노천극장"),
            new Building("campus-gym", "194", 35.943164, 126.683000, "종합체육관", "전공 탐색 박람회 같은 교내 행사가 열리는 곳입니다. 행사 안내에 ‘웰니스홀’이라고 적혀 있으면 종합체육관 2층으로 가세요.",
                    "https://www.kunsan.ac.kr/board/view.kunsan?boardId=BBS_0000008&dataSid=1389558&menuCd=DOM_000000105001001000", "체육관"),
            new Building("engineering-5", "605", 35.943849, 126.678999, "공과대학 5호관", "건축공학부는 미룡캠퍼스 공과대학 5호관에 있습니다. 학부 사무실을 방문하려면 3층으로 올라가세요.",
                    "https://architecture.kunsan.ac.kr/maps", "5", "공대 5호관", "공대 5", "건축공학부", "공학5호관", "공학5"),
            footprint("marine-engine-lab", "703", "기관실습관", 35.9418266, 126.681964, 144984342, "기관실습실"),
            footprint("food-processing-lab", "704", "식품가공실습관", 35.9412856, 126.6818996, 367208822),
            footprint("fish-farm", "706", "양어장", 35.9409572, 126.6834402, 367208827),
            viewpoint("maritime-safety", "708", "해상안전교육장", 35.94138889, 126.68332333, "scene_gsuni114"),
            viewpoint("marine-biology-center", "707", "해양생물연구교육센터", 35.94172811, 126.68334878, "scene_gsuni113", "해양생물연구교육관"),
            // Building footprint: https://www.openstreetmap.org/way/367208843
            new Building("music-hall", "302", 35.9462558, 126.6778505, "음악관", "예술대학 음악과가 사용하는 음악관입니다.",
                    ADMISSIONS_GUIDE + "#page=58", "음악과"),
            // Building footprint: https://www.openstreetmap.org/way/367153985
            new Building("engineering-1", "601", 35.9427462, 126.6795754, "공과대학 1호관", "기계공학부는 2층, 신소재공학과는 4층에 있습니다.",
                    ADMISSIONS_GUIDE + "#page=58", "공대1호관", "공학1호관", "공학1", "기계공학부", "신소재공학과"),
            // Building footprint: https://www.openstreetmap.org/way/367153986
            new Building("engineering-2", "602", 35.9422806, 126.6800928, "공과대학 2호관", "화학공학과를 방문하려면 5층으로 가세요.",
                    ADMISSIONS_GUIDE + "#page=58", "공대2호관", "공학2호관", "공학2", "화학공학과"),
            footprint("engineering-4", "604", "공과대학 4호관", 35.9432326, 126.6801029, 367153984, "공대4호관", "공학4호관", "공학4"),
            viewpoint("engineering-teaching-lab", "606", "공학교육실습관", 35.94388667, 126.67864000, "scene_gsuni071"),
            viewpoint("wave-lab", "607", "조파실험실", 35.94370292, 126.67976301, "scene_gsuni075"),
            viewpoint("structural-materials-lab", "608", "구조재료실험관", 35.94369722, 126.67902278, "scene_gsuni072"),
            viewpoint("auto-components-center", "609", "자동차부품혁신센터", 35.94413222, 126.67888944, "scene_gsuni070", "TIC"),
            footprint("natural-science-2", "502", "자연과학대학 2호관", 35.9448366, 126.6820178, 367153973, "자연과학2", "자연과학2호관", "자연대학", "자연대2호관"),
            // Building footprint: https://www.openstreetmap.org/way/367153970
            new Building("natural-science-3", "503", 35.9445678, 126.6816467, "자연과학대학 3호관", "식품영양학과는 1층, 아동학부와 공간디자인융합기술학부는 2층, 의류학부는 3층에 있습니다.",
                    ADMISSIONS_GUIDE + "#page=59", "자연과학3", "자연과학3호관", "자연대학", "자연대3호관", "식품영양학과", "아동학부", "공간디자인융합기술학부", "의류학부"),
            footprint("natural-science-4", "504", "자연과학대학 4호관", 35.9451603, 126.6811504, 367153972, "자연과학4", "자연과학4호관", "자연대학", "자연대4호관"),
            viewpoint("shared-laboratory", "141", "공동실험실습관", 35.94208833, 126.68304389, "scene_gsuni110"),
            // Building footprint: https://www.openstreetmap.org/way/367153989
            new Building("dodeurim-center", "124", 35.9478561, 126.6842842, "두드림센터", "벤처창업학과는 두드림센터 2층에 있습니다. 1층에는 교내 우편 창구가 있습니다.",
                    ADMISSIONS_GUIDE + "#page=58", "두드림", "벤처창업학과"),
            footprint("industry-cooperation", "133", "산학협력관", 35.9424065, 126.6852, 697941972, "산학연"),
            footprint("business-incubator", "132", "창업보육센터", 35.9462238, 126.6788028, 367208846),
            footprint("hwangryong-culture", "161", "황룡문화관", 35.9468048, 126.6830987, 367153995, "박물관", "군산대학교박물관"),
            footprint("residence-administration", "171", "관리동", 35.9496556, 126.6832264, 367271826, "학생생활관관리동", "기숙사관리동"),
            footprint("nuri-residence", "180", "누리관", 35.9503153, 126.6822479, 1212349000, "기숙사 누리관"),
            footprint("seongnyu-residence", "176", "석류관", 35.9505944, 126.6837244, 367271830, "기숙사 석류관"),
            footprint("maehwa-residence", "177", "매화관", 35.951061, 126.6836026, 367271833, "기숙사 매화관"),
            footprint("moran-residence", "178", "모란관", 35.9508478, 126.6835334, 1212349004, "기숙사 모란관"),
            footprint("dongbaek-residence", "179", "동백관", 35.9506416, 126.6834233, 1212349003, "기숙사 동백관"),
            viewpoint("international-residence", "184", "외국인생활관", 35.95032444, 126.68296372, "scene_gsuni130", "외국인기숙사"),
            viewpoint("golf-center", "183", "골프학습장", 35.94280111, 126.68386778, "scene_gsuni150", "골프장"),
            // Building footprint: https://www.openstreetmap.org/way/144984344
            new Building("sports-sciences", "504", 35.9429895, 126.6836804, "스포츠과학관", "체육학부 사무실은 스포츠과학관 1층에 있습니다.",
                    ADMISSIONS_GUIDE + "#page=59", "스포츠", "체육학부"),
            viewpoint("power-plant", "195", "동력실", 35.94857667, 126.68390722, "scene_gsuni140"),
            footprint("rotc", "181", "학군단", 35.9503425, 126.6803915, 367271814, "문무관", "학생군사교육단", "ROTC")));

    private static Building footprint(String id, String number, String name, double latitude, double longitude,
                                      long way, String... aliases) {
        return new Building(id, number, latitude, longitude, name, "미룡캠퍼스 " + number + "번 건물입니다.",
                "https://www.openstreetmap.org/way/" + way, aliases);
    }

    private static Building viewpoint(String id, String number, String name, double latitude, double longitude,
                                      String scene, String... aliases) {
        return new Building(id, number, latitude, longitude, name,
                "미룡캠퍼스 " + number + "번 건물입니다. 핀은 학교 캠퍼스 투어에서 이 건물을 바라보는 촬영 위치입니다.",
                OFFICIAL_TOUR + "?startscene=" + scene, aliases);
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
        String prefix = normalize(room.split("-", 2)[0]);
        if (prefix.isEmpty()) return null;
        Building match = null;
        for (Building building : BUILDINGS) {
            if (building.number.equals(prefix) || building.roomPrefixes.contains(prefix)) {
                if (match != null) return null;
                match = building;
            }
        }
        return match;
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
        String raw = Normalizer.normalize(query == null ? "" : query.trim(), Normalizer.Form.NFKC);
        String term = normalize(raw);
        String buildingNumber = raw.matches("[0-9]{3}\\s*\\p{Pd}\\s*[0-9]+(?:호(?:실)?)?")
                ? raw.substring(0, 3) : "";
        boolean numeric = term.matches("[0-9]+");
        // Stable order within a tier keeps numbered halls together in the published directory order.
        List<List<Building>> tiers = new ArrayList<>();
        for (int rank = 0; rank < 4; rank++) tiers.add(new ArrayList<>());
        for (Building building : BUILDINGS) {
            if (category != Category.ALL && category != building.category) continue;
            int rank = !buildingNumber.isEmpty() && building.number.equals(buildingNumber)
                    ? 0 : building.searchRank(term, numeric);
            if (rank >= 0) tiers.get(rank).add(building);
        }
        List<Building> results = new ArrayList<>();
        for (int rank = 0; rank < 3; rank++) results.addAll(tiers.get(rank));
        if (results.isEmpty()) results.addAll(tiers.get(3));
        String family = hallFamily(term);
        if (!family.isEmpty()) {
            results.sort((left, right) -> {
                boolean leftHall = left.id.startsWith(family);
                boolean rightHall = right.id.startsWith(family);
                if (leftHall && rightHall) return left.number.compareTo(right.number);
                return Boolean.compare(rightHall, leftHall);
            });
        }
        return results;
    }

    private static String hallFamily(String term) {
        switch (term) {
            case "공대": case "공학": case "공과": case "공과대": case "공과대학":
                return "engineering-";
            case "자연": case "자연대": case "자연대학": case "자연과학": case "자연과학대": case "자연과학대학":
                return "natural-science-";
            case "해양": case "해양대": case "해양대학": case "해양과학": case "해양과학대": case "해양과학대학":
                return "marine-science-";
            default:
                return "";
        }
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\p{Z}\\p{Pd}]+", "").replaceFirst("(?<=\\d)호(?:실)?$", "");
    }

    public static final class Building {
        public final String id;
        public final String number;
        public final double latitude, longitude;
        public final String name;
        public final String detail;
        public final String sourceUrl;
        private final Category category;
        private final List<String> searchLabels;
        private final List<String> roomPrefixes;

        private Building(String id, String number, double latitude, double longitude, String name, String detail, String sourceUrl, String... aliases) {
            this(Category.ALL, id, number, latitude, longitude, name, detail, sourceUrl, aliases);
        }

        private Building(Category category, String id, String number, double latitude, double longitude, String name, String detail, String sourceUrl,
                         String... aliases) {
            this.category = category;
            this.id = id;
            this.number = number;
            this.latitude = latitude;
            this.longitude = longitude;
            this.name = name;
            this.detail = detail;
            this.sourceUrl = sourceUrl;
            roomPrefixes = new ArrayList<>();
            roomPrefixes.add(normalize(name));
            for (String alias : aliases) {
                String label = normalize(alias);
                if (!label.matches("[0-9]+")) roomPrefixes.add(label);
            }
            searchLabels = new ArrayList<>();
            searchLabels.add(normalize(name));
            if (!number.isEmpty()) {
                searchLabels.add(number);
                searchLabels.add(number + "동");
                searchLabels.add(number + "번건물");
            }
            for (String alias : aliases) searchLabels.add(normalize(alias));
            searchLabels.add(normalize(detail));
        }

        private int searchRank(String term, boolean numeric) {
            if (term.isEmpty()) return 0;
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < searchLabels.size() - 1; i++) {
                String label = searchLabels.get(i);
                if (label.equals(term)) return 0;
                if (label.startsWith(term)) best = 1;
                else if (!numeric && label.contains(term)) best = Math.min(best, 2);
            }
            if (best != Integer.MAX_VALUE) return best;
            String description = searchLabels.get(searchLabels.size() - 1);
            return !numeric && description.contains(term) ? 3 : -1;
        }

        @Override public String toString() {
            return name;
        }
    }
}
