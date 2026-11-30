package com.example.firststep.game.data.remote;

import java.io.IOException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

/** Summaries derived only from date-matched Kunsan National University bulletin tables. */
public final class CampusBulletin {
    public enum Kind { LUNCH, CALENDAR }

    public static final String FOOD_URL = "https://www.kunsan.ac.kr/board/list.kunsan"
            + "?boardId=BBS_0000641&contentsSid=4369&menuCd=DOM_000000105006001000";
    public static final String CALENDAR_URL = "https://www.kunsan.ac.kr/index.kunsan"
            + "?menuCd=DOM_000000103001000000&sso=ok";
    private static final Pattern FULL_DATE = Pattern.compile("(\\d{4})\\.\\s*(\\d{1,2})\\.\\s*(\\d{1,2})");
    private static final Pattern MONTH_DAY = Pattern.compile("(\\d{1,2})\\s*/\\s*(\\d{1,2})");
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("M.d", Locale.KOREA);

    private CampusBulletin() {}

    public static String fetch(Kind kind, LocalDate date) throws IOException {
        String url = kind == Kind.LUNCH ? FOOD_URL : CALENDAR_URL + "&sYear=" + academicYear(date);
        Document page = Jsoup.connect(url).timeout(8000).maxBodySize(2 * 1024 * 1024)
                .userAgent("FirstStep-Android/1.0").get();
        return kind == Kind.LUNCH ? lunch(page, date) : academicEvent(page, date);
    }

    private static int academicYear(LocalDate date) {
        return date.getMonthValue() < 3 ? date.getYear() - 1 : date.getYear();
    }

    static String lunch(Document page, LocalDate date) throws IOException {
        Element range = page.selectFirst(".bbs_txt02 span.fc01");
        Element table = page.selectFirst("table:has(caption:contains(주간 점심/저녁 식단))");
        if (range == null || table == null) throw new IOException("Missing published meal table");
        Matcher dates = FULL_DATE.matcher(range.text());
        LocalDate first = fullDate(dates);
        LocalDate last = fullDate(dates);
        if (date.isBefore(first) || date.isAfter(last)) return "";
        Elements days = table.select("thead th");
        int column = 0;
        for (Element day : days) {
            Matcher md = MONTH_DAY.matcher(day.text());
            if (!md.find()) continue;
            if (number(md, 1) == date.getMonthValue() && number(md, 2) == date.getDayOfMonth()) {
                return lunchItem(table, column);
            }
            column++;
        }
        return "";
    }

    private static String lunchItem(Element table, int column) {
        boolean lunch = false;
        for (Element row : table.select("tbody tr")) {
            for (Element label : row.select("th")) {
                String value = label.text().trim();
                if (value.equals("점심")) lunch = true;
                if (value.equals("저녁") || value.equals("아침")) lunch = false;
                if (lunch && (value.equals("일품") || value.equals("학생일품"))) {
                    Elements cells = row.select("td");
                    if (column >= cells.size()) return "";
                    Element menu = cells.get(column).clone();
                    for (Element br : menu.select("br")) br.before(" · ");
                    return menu.text().replaceAll("^(?:·\\s*)+|(?:\\s*·)+$", "").trim();
                }
            }
        }
        return "";
    }

    private static LocalDate fullDate(Matcher dates) throws IOException {
        if (!dates.find()) throw new IOException("Missing published meal dates");
        return LocalDate.of(number(dates, 1), number(dates, 2), number(dates, 3));
    }

    private static int number(Matcher match, int group) {
        return Integer.parseInt(match.group(group));
    }

    static String academicEvent(Document page, LocalDate date) throws IOException {
        Element table = page.selectFirst("table:has(caption:contains(학부 학사 일정))");
        int year = academicYear(date);
        if (table == null || !table.select("caption").text().contains(year + "학년도")) {
            throw new IOException("Missing requested academic year");
        }
        LocalDate nearest = null;
        String summary = "";
        for (Element row : table.select("tbody tr")) {
            Elements cells = row.select("td");
            if (cells.size() < 2) continue;
            Matcher dates = MONTH_DAY.matcher(cells.get(0).text());
            if (!dates.find()) continue;
            LocalDate start = inAcademicYear(year, dates);
            LocalDate end = dates.find() ? inAcademicYear(year, dates) : start;
            if (end.isBefore(start)) end = end.plusYears(1);
            if (end.isBefore(date)) continue;
            LocalDate rank = start.isBefore(date) ? date : start;
            if (nearest == null || rank.isBefore(nearest)) {
                nearest = rank;
                String period = start.format(SHORT_DATE);
                if (!start.equals(end)) period += "–" + end.format(SHORT_DATE);
                summary = period + "  " + cells.get(1).text();
            }
        }
        return summary;
    }

    private static LocalDate inAcademicYear(int year, Matcher matcher) throws IOException {
        int month = number(matcher, 1);
        try {
            return LocalDate.of(month < 3 ? year + 1 : year, month, number(matcher, 2));
        } catch (DateTimeException malformed) {
            throw new IOException("Invalid academic calendar date", malformed);
        }
    }
}
