package com.example.firststep.game.ui.identity;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.timetable.CourseCatalog;
import com.example.firststep.game.timetable.CourseMeeting;
import com.example.firststep.game.timetable.CourseSchedule;
import com.example.firststep.game.timetable.CourseSection;
import com.example.firststep.game.timetable.MobileCourse;
import com.example.firststep.game.timetable.StudentTimetable;
import com.example.firststep.map.CampusBuildingDirectory;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Binds the active account’s timetable and device-local classroom checks to the student screens. */
final class StudentCoursePanel {
    private static final int SEARCH_LIMIT = 30;
    private static final ExecutorService CATALOG_WORK = Executors.newSingleThreadExecutor();
    private final IdentityActivity activity;
    private final Consumer<Intent> navigate;
    private final CourseCatalog catalog;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat meetingTime = new SimpleDateFormat("M월 d일 (E) HH:mm", Locale.KOREAN);
    private final SimpleDateFormat clockTime = new SimpleDateFormat("HH:mm", Locale.KOREAN);
    private final Runnable clockTick = this::renderMeeting;
    private List<CourseSection> enrolled = Collections.emptyList();
    private AlertDialog dialog;
    private String owner;
    private StudentTimetable timetable;
    private StudentTimetable.SyncState syncState;
    private Set<Integer> requestedIds;
    private Runnable refreshPicker;
    private boolean homeVisible;
    private boolean checklistExpanded;
    private Map<String, String> displayedChecks = Collections.emptyMap();
    private int enrollmentVersion;

    StudentCoursePanel(IdentityActivity activity, Consumer<Intent> navigate) {
        this.activity = activity;
        this.navigate = navigate;
        activity.findViewById(R.id.timetable_map).setOnClickListener(v -> chooseClassroom(enrolled));
        catalog = new CourseCatalog(activity.getApplicationContext());
        clockTime.setTimeZone(MobileCourse.zone());
        meetingTime.setTimeZone(MobileCourse.zone());
        activity.findViewById(R.id.timetable_manage).setOnClickListener(v -> chooseCourse());
        activity.findViewById(R.id.timetable_sync_retry).setOnClickListener(v -> {
            if (timetable != null) timetable.retrySync();
        });
        activity.findViewById(R.id.home_checklist_toggle).setOnClickListener(v -> {
            checklistExpanded = !checklistExpanded;
            renderChecklist();
        });
    }

    void bind(String uid, boolean home) {
        homeVisible = home;
        if (!Objects.equals(owner, uid)) {
            dismiss();
            StudentTimetable previous = timetable;
            owner = uid;
            timetable = uid == null ? null : new StudentTimetable(activity, uid);
            if (previous != null) previous.stopSync();
            enrolled = Collections.emptyList();
            checklistExpanded = false;
            displayedChecks = Collections.emptyMap();
            requestedIds = null;
            syncState = null;
            ++enrollmentVersion;
            if (timetable != null) {
                StudentTimetable target = timetable;
                syncState = StudentTimetable.SyncState.PENDING;
                refreshEnrollment();
                target.startSync(state -> handler.post(() -> {
                    if (timetable != target || activity.isDestroyed() || activity.isFinishing()) return;
                    syncState = state;
                    renderSyncStatus();
                    refreshEnrollment();
                }));
            }
        }
        render();
    }

    private void readCourses(Supplier<List<CourseSection>> read, Consumer<List<CourseSection>> receive) {
        CATALOG_WORK.execute(() -> {
            List<CourseSection> result;
            try {
                result = read.get();
            } catch (RuntimeException error) {
                android.util.Log.e("StudentTimetable", "Unable to read course catalog", error);
                result = null;
            }
            final List<CourseSection> rows = result;
            handler.post(() -> {
                if (!activity.isDestroyed() && !activity.isFinishing()) receive.accept(rows);
            });
        });
    }

    private void refreshEnrollment() {
        if (timetable == null) return;
        Set<Integer> ids = timetable.registeredIds();
        if (ids.equals(requestedIds)) return;
        requestedIds = ids;
        final int version = ++enrollmentVersion;
        if (refreshPicker != null) refreshPicker.run();
        if (ids.isEmpty()) {
            enrolled = Collections.emptyList();
            render();
            return;
        }
        readCourses(() -> catalog.enrolled(ids), rows -> {
            if (version != enrollmentVersion) return;
            if (rows == null) {
                requestedIds = null;
                android.widget.Toast.makeText(activity, R.string.timetable_error, android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            enrolled = rows;
            render();
        });
    }

    void pause() {
        bind(null, false);
        handler.removeCallbacks(clockTick);
    }

    private void renderMeeting() {
        handler.removeCallbacks(clockTick);
        if (!homeVisible || enrolled.isEmpty()) return;
        long now = System.currentTimeMillis();
        CourseSchedule.Occurrence next = CourseSchedule.next(enrolled, now);

        if (next == null) {
            label(R.id.timetable_next_state, text(CourseSchedule.hasClassToday(enrolled, now) ? R.string.timetable_today_done : R.string.timetable_no_schedule));
            label(R.id.timetable_next_title, activity.getString(R.string.timetable_registered_list, enrolled.size()));
            label(R.id.timetable_next_room, "");
        } else {
            String state;
            if (next.startMillis <= now) {
                state = activity.getString(R.string.timetable_current, clockTime.format(new Date(next.endMillis)));
            } else if (CourseSchedule.sameSchoolDay(now, next.startMillis)) {
                state = activity.getString(R.string.timetable_countdown,
                        CourseSchedule.minutesUntil(next.startMillis, now), clockTime.format(new Date(next.startMillis)));
            } else {
                String today = text(CourseSchedule.hasClassToday(enrolled, now)
                        ? R.string.timetable_today_done : R.string.timetable_today_free);
                state = today + "\n" + activity.getString(R.string.timetable_next, meetingTime.format(new Date(next.startMillis)));
            }
            label(R.id.timetable_next_state, state);
            label(R.id.timetable_next_title, title(next.course));
            String room = cleanRoom(next.meeting.roomRaw);
            Intent location = mapIntent(next.course, room);
            label(R.id.timetable_next_room, join(" · ", TimetableRoomLabel.format(roomName(room), " "), location == null && isVisitRoom(room) ? text(R.string.timetable_no_pin) : ""));
        }
        handler.postDelayed(clockTick, 60000 - (now % 60000));
    }

    private void renderSyncStatus() {
        View statusRow = activity.findViewById(R.id.timetable_sync_row);
        statusRow.setVisibility(syncState == null ? View.GONE : View.VISIBLE);
        if (syncState == null) return;
        int message;
        switch (syncState) {
            case SYNCED: message = R.string.timetable_sync_saved; break;
            case OFFLINE: message = R.string.timetable_sync_offline; break;
            case ERROR: message = R.string.timetable_sync_error; break;
            default: message = R.string.timetable_sync_pending;
        }
        label(R.id.timetable_sync_status, text(message));
        activity.findViewById(R.id.timetable_sync_retry).setVisibility(
                syncState == StudentTimetable.SyncState.ERROR ? View.VISIBLE : View.GONE);
    }

    private void render() {
        renderSyncStatus();
        StudentWeekView week = activity.findViewById(R.id.student_week_grid);
        week.show(enrolled, course -> confirmCourse(timetable, course));
        boolean registered = !enrolled.isEmpty();
        activity.findViewById(R.id.student_next_class).setVisibility(registered ? View.VISIBLE : View.GONE);
        label(R.id.timetable_manage, text(registered ? R.string.timetable_manage : R.string.timetable_register));
        renderMeeting();
        renderChecklist();
    }

    private void renderChecklist() {
        activity.findViewById(R.id.home_visit_checklist).setVisibility(timetable == null ? View.GONE : View.VISIBLE);
        if (timetable == null) return;

        Map<String, String> labels = new LinkedHashMap<>();
        labels.put(MobileCourse.LIBRARY, activity.getString(R.string.home_checklist_facility, text(R.string.timetable_library)));
        labels.put(MobileCourse.DINING, activity.getString(R.string.home_checklist_facility, text(R.string.timetable_dining)));
        for (CourseSection course : enrolled) {
            for (String room : rooms(course)) {
                if (isVisitRoom(room)) labels.put(checkKey(room), activity.getString(R.string.home_checklist_room,
                        TimetableRoomLabel.format(room, " ")));
            }
        }
        int checked = 0;
        for (String key : labels.keySet()) if (timetable.checked(key)) checked++;
        TextView toggle = activity.findViewById(R.id.home_checklist_toggle);
        String summary = activity.getString(R.string.home_checklist_summary, checked, labels.size());
        toggle.setText(activity.getString(checklistExpanded ? R.string.home_checklist_open_label
                : R.string.home_checklist_closed_label, summary));
        toggle.setContentDescription(summary);
        androidx.core.view.ViewCompat.setStateDescription(toggle, text(checklistExpanded
                ? R.string.home_checklist_expanded : R.string.home_checklist_collapsed));
        LinearLayout items = activity.findViewById(R.id.home_checklist_items);
        items.setVisibility(checklistExpanded ? View.VISIBLE : View.GONE);
        if (!checklistExpanded) return;
        if (!labels.equals(displayedChecks)) {
            items.removeAllViews();
            StudentTimetable active = timetable;
            for (Map.Entry<String, String> entry : labels.entrySet()) {
                String key = entry.getKey();
                CheckBox item = (CheckBox) activity.getLayoutInflater().inflate(R.layout.home_visit_check_item, items, false);
                item.setText(entry.getValue());
                item.setTag(key);
                item.setOnClickListener(v -> {
                    if (timetable != active) return;
                    active.setChecked(key, item.isChecked());
                    renderChecklist();
                });
                items.addView(item);
            }
            displayedChecks = labels;
        }
        for (int i = 0; i < items.getChildCount(); i++) {
            CheckBox item = (CheckBox) items.getChildAt(i);
            item.setChecked(timetable.checked((String) item.getTag()));
        }
    }

    private void chooseCourse() {
        if (timetable == null) return;
        StudentTimetable target = timetable;
        View form = activity.getLayoutInflater().inflate(R.layout.student_timetable_picker, null);
        EditText query = form.findViewById(R.id.timetable_query);
        TextView status = form.findViewById(R.id.timetable_course_result);
        ListView list = form.findViewById(R.id.timetable_sections);
        AlertDialog picker = new AlertDialog.Builder(activity).setView(form).create();
        dialog = picker;
        picker.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        picker.show();
        form.findViewById(R.id.picker_close).setOnClickListener(v -> picker.dismiss());
        android.view.Window window = picker.getWindow();
        window.setBackgroundDrawableResource(R.color.timetable_surface);
        window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        int[] request = {0};
        Runnable search = () -> {
            int version = ++request[0];
            String term = query.getText().toString().trim();
            Set<Integer> ids = target.registeredIds();
            boolean mine = term.isEmpty() && !ids.isEmpty();
            list.setAdapter(null);
            status.setText(R.string.timetable_loading);
            readCourses(() -> mine ? catalog.enrolled(ids) : catalog.search(term, SEARCH_LIMIT + 1), rows -> {
                if (timetable != target || !picker.isShowing() || version != request[0]) return;
                if (rows == null || rows.isEmpty()) {
                    status.setText(rows == null ? R.string.timetable_error : R.string.timetable_empty_search);
                    return;
                }
                boolean capped = !mine && rows.size() > SEARCH_LIMIT;
                List<CourseSection> visible = capped ? rows.subList(0, SEARCH_LIMIT) : rows;
                status.setText(mine ? activity.getString(R.string.timetable_registered_list, rows.size())
                        : capped ? activity.getString(R.string.timetable_refine, SEARCH_LIMIT) : activity.getString(R.string.timetable_result_count, rows.size()));
                list.setAdapter(new ArrayAdapter<CourseSection>(activity, R.layout.timetable_section_row, visible) {
                    @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                        View row = recycled != null ? recycled : activity.getLayoutInflater()
                                .inflate(R.layout.timetable_section_row, parent, false);
                        CourseSection course = getItem(position);
                        String section = activity.getString(R.string.timetable_section, course.section);
                        String state = ids.contains(course.id) ? text(R.string.timetable_enrolled_short) : "";
                        ((TextView) row.findViewById(R.id.course_row_section)).setText(join("  ·  ", section, state));
                        ((TextView) row.findViewById(R.id.course_row_title)).setText(course.title);
                        ((TextView) row.findViewById(R.id.course_row_people))
                                .setText(join(" · ", course.instructor, course.department, course.courseCode));
                        ((TextView) row.findViewById(R.id.course_row_time)).setText(meetingSummary(course));
                        return row;
                    }
                });
                list.setOnItemClickListener((parent, row, position, id) -> {
                    picker.dismiss();
                    confirmCourse(target, visible.get(position));
                });
            });
        };
        refreshPicker = search;
        picker.setOnDismissListener(ignored -> {
            if (refreshPicker == search) refreshPicker = null;
        });
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { search.run(); }
            @Override public void afterTextChanged(Editable value) {}
        });
        search.run();
    }

    private String meetingSummary(CourseSection course) {
        if (course.scheduleConflict) return text(R.string.timetable_conflicting_times);
        List<String> meetings = new ArrayList<>();
        for (CourseMeeting meeting : course.meetings) {
            if (meeting.weekday < 1 || meeting.weekday > 7) continue;
            String day = "월화수목금토일".substring(meeting.weekday - 1, meeting.weekday);
            String periods = meeting.periodStart == meeting.periodEnd ? String.valueOf(meeting.periodStart)
                    : meeting.periodStart + "–" + meeting.periodEnd;
            meetings.add(join("   ·   ", day + " " + periods + "교시", TimetableRoomLabel.format(cleanRoom(meeting.roomRaw), " ")));
        }
        if (!meetings.isEmpty()) return TextUtils.join("\n", meetings);
        return join(" · ", text(R.string.timetable_unpublished_time), cleanRoom(course.roomRaw));
    }

    private void confirmCourse(StudentTimetable target, CourseSection course) {
        boolean registered = target.registeredIds().contains(course.id);
        AlertDialog.Builder details = new AlertDialog.Builder(activity, R.style.TimetableDetailDialog).setTitle(title(course))
                .setMessage(join("\n", join(" · ", course.courseCode, course.instructor, course.department),
                        meetingSummary(course)))
                .setPositiveButton(registered ? R.string.timetable_remove : R.string.timetable_add, (d, w) -> {
                    if (timetable != target) return;
                    target.setRegistered(course.id, !registered);
                    refreshEnrollment();
                }).setNegativeButton(R.string.timetable_close, null);
        if (registered) details.setNeutralButton(R.string.timetable_location,
                (d, w) -> chooseClassroom(Collections.singletonList(course)));
        dialog = details.show();
    }

    private String title(CourseSection course) {
        return join(" · ", course.title, TextUtils.isEmpty(course.section) ? "" : activity.getString(R.string.timetable_section, course.section));
    }

    private static String join(String separator, String... values) {
        List<String> parts = new ArrayList<>();
        for (String value : values) if (!TextUtils.isEmpty(value)) parts.add(value);
        return TextUtils.join(separator, parts);
    }

    private Set<String> rooms(CourseSection course) {
        Set<String> result = new LinkedHashSet<>();
        for (CourseMeeting meeting : course.meetings) {
            String room = cleanRoom(meeting.roomRaw);
            if (!room.isEmpty()) result.add(room);
        }
        if (result.isEmpty() && !TextUtils.isEmpty(course.roomRaw)) {
            for (String value : course.roomRaw.split(",")) {
                String room = cleanRoom(value);
                if (!room.isEmpty()) result.add(room);
            }
        }
        return result;
    }

    private static String cleanRoom(String room) {
        if (room == null) return "";
        String value = room.trim();
        if (value.startsWith("[") && value.endsWith("]")) return value.substring(1, value.length() - 1).trim();
        return value;
    }

    private static boolean isVisitRoom(String room) {
        return !room.isEmpty() && !room.startsWith("원격강의") && !room.startsWith("실시간강의")
                && !room.startsWith("집중강의") && !room.startsWith("산업체") && !room.startsWith("해림호")
                && !room.contains("미정");
    }

    private String roomName(String room) {
        return TextUtils.isEmpty(room) ? text(R.string.timetable_no_room) : room;
    }

    private static String checkKey(String room) {
        return "디지털정보관-102".equals(room) || "디지털정보관-102(PC실)".equals(room) ? MobileCourse.ROOM : room;
    }

    private Intent mapIntent(CourseSection course, String room) {
        if (!isVisitRoom(room)) return null;
        if (MobileCourse.ROOM.equals(checkKey(room)) && "117655".equals(course.courseCode)) {
            return RouteMapActivity.mobileProgrammingRoomIntent(activity);
        }
        CampusBuildingDirectory.Building building = CampusBuildingDirectory.forTimetableRoom(room);
        return building == null ? null : RouteMapActivity.classroomIntent(activity, building.id, course.title, room);
    }

    private void chooseClassroom(List<CourseSection> courses) {
        if (timetable == null) return;
        if (courses.isEmpty()) {
            chooseCourse();
            return;
        }
        List<CourseSection> choices = new ArrayList<>();
        List<String> destinations = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (CourseSection course : courses) {
            for (String room : rooms(course)) {
                if (!isVisitRoom(room)) continue;
                choices.add(course);
                destinations.add(room);
                String name = join("\n", title(course), TimetableRoomLabel.format(room, " "));
                if (mapIntent(course, room) == null) name = join("\n", name, text(R.string.timetable_no_pin));
                labels.add(timetable.checked(checkKey(room))
                        ? activity.getString(R.string.timetable_done_marker, name) : name);
            }
        }
        if (choices.isEmpty()) {
            dialog = new AlertDialog.Builder(activity).setTitle(R.string.timetable_class_preview)
                    .setMessage(R.string.timetable_no_visit_room).setNegativeButton(R.string.timetable_close, null).show();
            return;
        }
        java.util.function.IntConsumer select = i -> {
            CourseSection course = choices.get(i);
            String room = destinations.get(i);
            Intent location = mapIntent(course, room);
            if (location != null) navigate.accept(location);
            else showClassroom(course, room);
        };
        if (choices.size() == 1) {
            select.accept(0);
            return;
        }
        dialog = new AlertDialog.Builder(activity, R.style.TimetableDetailDialog).setTitle(R.string.timetable_select_room)
                .setItems(labels.toArray(new String[0]), (d, i) -> select.accept(i))
                .setNegativeButton(R.string.timetable_close, null).show();
    }

    private void showClassroom(CourseSection course, String room) {
        Intent map = mapIntent(course, room);
        String key = checkKey(room);
        boolean mobile = MobileCourse.ROOM.equals(key);
        String message = join("\n", TimetableRoomLabel.format(roomName(room), " "), mobile ? text(R.string.timetable_room_guide) : "",
                map == null ? text(R.string.timetable_no_pin) : "");
        AlertDialog.Builder card = new AlertDialog.Builder(activity, R.style.TimetableDetailDialog).setTitle(title(course)).setMessage(message)
                .setNegativeButton(R.string.timetable_close, null);
        if (map != null) card.setPositiveButton(R.string.timetable_open_map, (d, w) -> navigate.accept(map));
        addCheckButton(card, key, R.string.timetable_check_here);
        dialog = card.show();
    }

    private void addCheckButton(AlertDialog.Builder card, String key, int checkLabel) {
        StudentTimetable target = timetable;
        boolean checked = target.checked(key);
        card.setNeutralButton(checked ? R.string.timetable_undo_check : checkLabel, (d, w) -> {
            if (timetable != target) return;
            target.setChecked(key, !checked);
            render();
        });
    }

    private void label(int id, String value) { ((TextView) activity.findViewById(id)).setText(value); }
    private String text(int id) { return activity.getString(id); }
    private void dismiss() {
        refreshPicker = null;
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
    }
}
