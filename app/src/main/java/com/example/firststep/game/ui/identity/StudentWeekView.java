package com.example.firststep.game.ui.identity;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.firststep.R;
import com.example.firststep.game.timetable.CourseMeeting;
import com.example.firststep.game.timetable.CourseSection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Displays the student's regular teaching week; irregular or unconfirmed sections remain accessible. */
public final class StudentWeekView extends LinearLayout {
    private static final String[] DAYS = {"월", "화", "수", "목", "금", "토", "일"};
    private static final int[] COLORS = {0xff374c91, 0xff216267, 0xff694c78, 0xff795030, 0xff345f86, 0xff704657};
    private List<CourseSection> displayed;

    public StudentWeekView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
    }

    void show(List<CourseSection> courses, Consumer<CourseSection> open) {
        if (displayed == courses) return;
        displayed = courses;
        removeAllViews();
        if (courses.isEmpty()) return;
        List<Block> blocks = new ArrayList<>();
        List<CourseSection> unscheduled = new ArrayList<>();
        for (int i = 0; i < courses.size(); i++) {
            CourseSection section = courses.get(i);
            if (section.meetings.isEmpty()) unscheduled.add(section);
            for (CourseMeeting meeting : section.meetings) blocks.add(new Block(section, meeting, COLORS[i % COLORS.length]));
        }
        TextView heading = label(getResources().getString(R.string.student_week_heading, courses.size()), 17, true);
        heading.setPadding(0, dp(14), 0, dp(8));
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        addView(heading);
        if (!blocks.isEmpty()) {
            HorizontalScrollView scroll = new HorizontalScrollView(getContext());
            scroll.setFillViewport(true);
            scroll.addView(new Grid(blocks, open));
            addView(scroll, new LayoutParams(-1, -2));
        }
        for (CourseSection section : unscheduled) {
            TextView row = label(section.title + " · " + getResources().getString(R.string.timetable_section, section.section)
                    + "\n" + getResources().getString(section.scheduleConflict ? R.string.student_week_conflict : R.string.student_week_pending)
                    + (section.roomRaw.isEmpty() ? "" : " · " + section.roomRaw), 14, false);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinHeight(dp(52));
            row.setOnClickListener(v -> open.accept(section));
            addView(row);
        }
    }

    private int dp(int value) { return Math.round(getResources().getDisplayMetrics().density * value); }

    private TextView label(String text, int size, boolean bold) {
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextColor(0xffffffff);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private static final class Block {
        final CourseSection section;
        final CourseMeeting meeting;
        final int color;
        int lane;

        Block(CourseSection section, CourseMeeting meeting, int color) {
            this.section = section;
            this.meeting = meeting;
            this.color = color;
        }
    }

    private final class Grid extends ViewGroup {
        final List<Block> blocks;
        final int[] lanes = new int[DAYS.length];
        final Paint line = new Paint();
        final int axis = dp(27), header = dp(23), cell;
        int dayCount = 5, periods = 8, availableWidth, units;

        Grid(List<Block> blocks, Consumer<CourseSection> open) {
            super(StudentWeekView.this.getContext());
            this.blocks = blocks;
            cell = Math.max(dp(40), Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,
                    40, getResources().getDisplayMetrics())));
            blocks.sort(Comparator.comparingInt((Block b) -> b.meeting.weekday).thenComparingInt(b -> b.meeting.periodStart));
            List<Integer> ends = new ArrayList<>();
            int previousDay = 0;
            for (Block b : blocks) {
                int day = b.meeting.weekday;
                if (day != previousDay) { ends.clear(); previousDay = day; }
                int lane = 0;
                while (lane < ends.size() && ends.get(lane) >= b.meeting.periodStart) lane++;
                if (lane == ends.size()) ends.add(b.meeting.periodEnd);
                else ends.set(lane, b.meeting.periodEnd);
                b.lane = lane;
                lanes[day - 1] = Math.max(lanes[day - 1], lane + 1);
                dayCount = Math.max(dayCount, day);
                periods = Math.max(periods, b.meeting.periodEnd);
            }
            for (int d = 0; d < dayCount; d++) {
                lanes[d] = Math.max(1, lanes[d]);
                units += lanes[d];
                TextView day = label(getResources().getStringArray(R.array.week_days)[d], 13, true);
                day.setGravity(Gravity.CENTER);
                addView(day);
            }
            for (int p = 1; p <= periods; p++) {
                TextView hour = label(getResources().getString(R.string.week_period, p, 8 + p), 10, false);
                hour.setTextColor(0xffd2dcf3);
                hour.setGravity(Gravity.CENTER_VERTICAL);
                addView(hour);
            }
            for (Block b : blocks) {
                CourseMeeting m = b.meeting;
                String room = m.roomRaw.isEmpty() ? getResources().getString(R.string.timetable_no_room) : m.roomRaw;
                LinearLayout event = new LinearLayout(getContext());
                event.setOrientation(LinearLayout.VERTICAL);
                event.setPadding(dp(2), dp(1), dp(2), dp(1));
                TextView courseName = label(b.section.title, 11, true);
                courseName.setIncludeFontPadding(false);
                courseName.setEllipsize(TextUtils.TruncateAt.END);
                courseName.setMaxLines(Math.max(1, 3 * (m.periodEnd - m.periodStart + 1) - 1));
                event.addView(courseName, new LinearLayout.LayoutParams(-1, 0, 1));
                String address = TimetableRoomLabel.format(room, "\n");
                int split = address.indexOf('\n');
                if (split >= 0) {
                    TextView building = label(address.substring(0, split), 9, false);
                    building.setSingleLine(true);
                    building.setIncludeFontPadding(false);
                    building.setEllipsize(TextUtils.TruncateAt.END);
                    building.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    event.addView(building, new LinearLayout.LayoutParams(-1, -2));
                }
                TextView location = label(address.substring(split + 1), 10, false);
                location.setIncludeFontPadding(false);
                location.setTextColor(0xffe3e9fd);
                location.setSingleLine(true);
                location.setEllipsize(TextUtils.TruncateAt.END);
                event.addView(location, new LinearLayout.LayoutParams(-1, -2));
                courseName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                location.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(b.color);
                shape.setCornerRadius(dp(5));
                event.setBackground(shape);
                event.setContentDescription(b.section.title + " " + b.section.section + "분반, " +
                        DAYS[m.weekday - 1] + "요일 " + m.periodStart + "–" + m.periodEnd + "교시, " + TimetableRoomLabel.format(room, " "));
                event.setOnClickListener(v -> open.accept(b.section));
                addView(event);
            }
            line.setColor(0xff44516d);
            setWillNotDraw(false);
        }

        private int x(int unit) { return axis + Math.round(availableWidth * ((float) unit / units)); }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = resolveSize(axis + units * Math.max(dp(44), Math.round(TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_SP, 44, getResources().getDisplayMetrics()))), widthSpec);
            availableWidth = width - axis;
            setMeasuredDimension(width, header + periods * cell);
            placeChildren(false);
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { placeChildren(true); }

        private void placeChildren(boolean layout) {
            int[] starts = new int[dayCount];
            int unit = 0;
            for (int d = 0; d < dayCount; d++) {
                starts[d] = unit;
                place(getChildAt(d), x(unit), 0, x(unit + lanes[d]), header, layout);
                unit += lanes[d];
            }
            for (int p = 0; p < periods; p++)
                place(getChildAt(dayCount + p), 0, header + p * cell, axis, header + (p + 1) * cell, layout);
            int i = dayCount + periods;
            for (Block b : blocks) {
                int start = starts[b.meeting.weekday - 1] + b.lane;
                place(getChildAt(i++), x(start) + dp(1), header + (b.meeting.periodStart - 1) * cell + dp(1),
                        x(start + 1) - dp(1), header + b.meeting.periodEnd * cell - dp(1), layout);
            }
        }

        private void place(View child, int l, int t, int r, int b, boolean layout) {
            if (layout) child.layout(l, t, r, b);
            else child.measure(MeasureSpec.makeMeasureSpec(r - l, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(b - t, MeasureSpec.EXACTLY));
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            for (int p = 0; p <= periods; p++)
                canvas.drawLine(axis, header + p * cell, getWidth(), header + p * cell, line);
            int unit = 0;
            for (int d = 0; d < dayCount; d++) {
                canvas.drawLine(x(unit), header, x(unit), getHeight(), line);
                unit += lanes[d];
            }
        }
    }
}
