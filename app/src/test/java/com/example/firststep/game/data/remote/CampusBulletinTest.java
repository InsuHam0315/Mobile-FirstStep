package com.example.firststep.game.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.time.LocalDate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.Test;

public class CampusBulletinTest {
    private static Document meal() {
        return Jsoup.parse("<div class=bbs_txt02><span class=fc01>월(2026. 11. 30) ~ 금(2026. 12. 04)</span></div>"
                + "<table><caption>주간 점심/저녁 식단 정보표</caption>"
                + "<thead><tr><th>구분</th><th>식당명</th><th>월(11/30)</th><th>화(12/01)</th></tr></thead>"
                + "<tbody><tr><th>아침</th><th>천원밥상</th><td>토스트</td></tr>"
                + "<tr><th>점심</th><!--<th>학생일품</th><td>이전메뉴</td>--></tr>"
                + "<tr><th>백반</th><td>백반메뉴</td></tr>"
                + "<tr><th>일품</th><td>돈가스<br>우동</td><td></td></tr>"
                + "<tr><th>저녁</th><th>일품</th><td>저녁메뉴</td></tr></tbody></table>");
    }

    @Test public void studentLunchMatchesKoreanCalendarDateAndMeal() throws IOException {
        assertEquals("돈가스 · 우동", CampusBulletin.lunch(meal(), LocalDate.of(2026, 11, 30)));
        assertEquals("", CampusBulletin.lunch(meal(), LocalDate.of(2026, 12, 1)));
        assertEquals("", CampusBulletin.lunch(meal(), LocalDate.of(2027, 11, 30)));
    }

    @Test public void missingPageStructureIsNotPublishedEmptyData() {
        assertThrows(IOException.class, () -> CampusBulletin.lunch(Jsoup.parse(""), LocalDate.of(2026, 11, 30)));
        assertThrows(IOException.class, () -> CampusBulletin.academicEvent(Jsoup.parse(""), LocalDate.of(2026, 11, 30)));
    }

    @Test public void currentAndUpcomingEventsIncludeAcademicYearRollover() throws IOException {
        Document calendar = Jsoup.parse("<table><caption>2026학년도 학부 학사 일정</caption><tbody>"
                + "<tr><td>12/29(화) ~ <font>01</font>/03(일)</td><td>겨울 행사</td></tr>"
                + "<tr><td>02/10(수)</td><td>새학기 신청</td></tr></tbody></table>");
        assertEquals("12.29–1.3  겨울 행사", CampusBulletin.academicEvent(calendar, LocalDate.of(2027, 1, 1)));
        assertEquals("2.10  새학기 신청", CampusBulletin.academicEvent(calendar, LocalDate.of(2027, 2, 1)));
        assertEquals("", CampusBulletin.academicEvent(calendar, LocalDate.of(2027, 2, 28)));
    }
}
