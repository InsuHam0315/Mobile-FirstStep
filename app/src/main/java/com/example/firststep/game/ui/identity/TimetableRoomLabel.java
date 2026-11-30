package com.example.firststep.game.ui.identity;

/** Campus VR building numbers paired with the room identifier printed in the course catalogue. */
final class TimetableRoomLabel {
    private TimetableRoomLabel() {}

    static String format(String raw, String separator) {
        int dash = raw.indexOf('-');
        if (dash < 1 || dash == raw.length() - 1) return raw;
        String building = raw.substring(0, dash).trim();
        String room = raw.substring(dash + 1).trim();
        if (room.isEmpty() || !Character.isDigit(room.charAt(0))) return raw;
        switch (building) {
            case "디지털정보관": return address(building, "151", room, separator);
            case "인문관": return address(building, "201", room, separator);
            case "사회관": return address(building, "401", room, separator);
            case "종합": return address("종합교육관", "131", room, separator);
            case "음악관": return address(building, "302", room, separator);
            case "두드림": return address("두드림센터", "124", room, separator);
            case "황룡문화관": return address(building, "161", room, separator);
            case "해양생물연구교육관": return address("해양생물연구교육센터", "707", room, separator);
            case "스포츠": return address("스포츠과학관", "504", room, separator);
            case "아카데미홀": return address(building, "141", room, separator);
            case "체육관": return address("종합체육관", "194", room, separator);
            default:
                if (building.matches("공학[1-5]")) {
                    String hall = building.substring(2);
                    return address("공대 " + hall + "호관", "60" + hall, room, separator);
                }
                if (building.matches("자연과학[1-4]")) {
                    String hall = building.substring(4);
                    return address("자연대 " + hall + "호관", "50" + hall, room, separator);
                }
                if (building.matches("해양[12]")) {
                    String hall = building.substring(2);
                    return address("해양대 " + hall + "호관", "70" + hall, room, separator);
                }
                return building + separator + room;
        }
    }

    private static String address(String name, String number, String room, String separator) {
        return name + separator + (room.startsWith(number + "-") ? room : number + "-" + room);
    }
}
