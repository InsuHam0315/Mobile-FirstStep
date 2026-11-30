package com.example.firststep.game.ui.identity;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.timetable.MobileCourse;
import com.example.firststep.game.timetable.StudentTimetable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/** Renders the account's selected course and independent student-reported previsit checklist. */
final class StudentCoursePanel {
    private final IdentityActivity activity;
    private final Consumer<Intent> navigate;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat meetingTime = new SimpleDateFormat("M월 d일 (E) HH:mm", Locale.KOREAN);
    private final Runnable clockTick = this::renderMeeting;
    private AlertDialog dialog;
    private String owner;
    private StudentTimetable timetable;
    private boolean homeVisible;

    StudentCoursePanel(IdentityActivity activity, Consumer<Intent> navigate) {
        this.activity = activity;
        this.navigate = navigate;
        meetingTime.setTimeZone(MobileCourse.zone());
        activity.findViewById(R.id.timetable_manage).setOnClickListener(v -> chooseCourse());
        activity.findViewById(R.id.timetable_map).setOnClickListener(v ->
                navigate.accept(RouteMapActivity.mobileProgrammingRoomIntent(activity)));
        activity.findViewById(R.id.course_common_open).setOnClickListener(v -> chooseCommonStop());
        activity.findViewById(R.id.course_class_open).setOnClickListener(v -> {
            if (timetable == null) return;
            if (timetable.registered()) showStop(MobileCourse.ROOM);
            else chooseCourse();
        });
    }

    void bind(String uid, boolean home) {
        if (!Objects.equals(owner, uid)) {
            dismiss();
            owner = uid;
            timetable = uid == null ? null : new StudentTimetable(activity, uid);
        }
        homeVisible = home;
        render();
    }

    void pause() {
        homeVisible = false;
        handler.removeCallbacks(clockTick);
        dismiss();
    }

    private void renderMeeting() {
        handler.removeCallbacks(clockTick);
        if (!homeVisible || timetable == null || !timetable.registered()) return;
        long now = System.currentTimeMillis();
        long next = MobileCourse.nextStart(now);
        String state = next < 0 ? text(R.string.timetable_ended)
                : next <= now ? text(R.string.timetable_current)
                : activity.getString(R.string.timetable_next, meetingTime.format(new Date(next)));
        label(R.id.timetable_next_state, state);
        handler.postDelayed(clockTick, 60000 - (now % 60000));
    }

    private void render() {
        boolean registered = timetable != null && timetable.registered();
        activity.findViewById(R.id.student_next_class).setVisibility(registered ? View.VISIBLE : View.GONE);
        label(R.id.timetable_manage, text(registered ? R.string.timetable_manage : R.string.timetable_register));
        renderMeeting();
        if (timetable == null) return;
        int basics = (timetable.checked(MobileCourse.LIBRARY) ? 1 : 0)
                + (timetable.checked(MobileCourse.DINING) ? 1 : 0);
        label(R.id.course_common_progress, text(R.string.timetable_common_details) + " · "
                + activity.getString(R.string.timetable_preview_count, basics, 2));
        label(R.id.course_class_progress, registered ? text(R.string.timetable_room) + " · "
                + activity.getString(R.string.timetable_preview_count, timetable.checked(MobileCourse.ROOM) ? 1 : 0, 1)
                : text(R.string.timetable_class_empty));
        label(R.id.course_class_open, text(registered ? R.string.timetable_class_start : R.string.timetable_register));
    }

    private void chooseCourse() {
        if (timetable == null) return;
        final StudentTimetable target = timetable;
        boolean registered = target.registered();
        View form = activity.getLayoutInflater().inflate(R.layout.student_timetable_picker, null);
        EditText query = form.findViewById(R.id.timetable_query);
        TextView result = form.findViewById(R.id.timetable_course_result);
        String description = activity.getString(R.string.timetable_result, text(R.string.timetable_course),
                text(R.string.timetable_schedule), text(R.string.timetable_room));
        result.setText(description);
        query.setVisibility(registered ? View.GONE : View.VISIBLE);
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.timetable_term).setView(form)
                .setPositiveButton(registered ? R.string.timetable_remove : R.string.timetable_add, (d, which) -> {
                    if (timetable == target) {
                        target.setRegistered(!registered);
                        render();
                    }
                })
                .setNegativeButton(R.string.timetable_close, null).create();
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        Button action = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean match = normalized(description + " 117655").contains(normalized(s.toString()));
                result.setText(match ? description : text(R.string.timetable_empty_search));
                action.setEnabled(match);
            }
            @Override public void afterTextChanged(Editable value) {}
        });
    }

    private static String normalized(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[\\s·-]+", "");
    }

    private void chooseCommonStop() {
        if (timetable == null) return;
        String[] stops = {MobileCourse.LIBRARY, MobileCourse.DINING};
        String[] names = new String[stops.length];
        for (int i = 0; i < stops.length; i++) {
            String name = text(i == 0 ? R.string.timetable_library : R.string.timetable_dining);
            names[i] = timetable.checked(stops[i]) ? activity.getString(R.string.timetable_done_marker, name) : name;
        }
        dialog = new AlertDialog.Builder(activity).setTitle(R.string.timetable_common)
                .setItems(names, (d, which) -> showStop(stops[which]))
                .setNegativeButton(R.string.timetable_close, null).show();
    }

    private void showStop(String stop) {
        if (timetable == null) return;
        final StudentTimetable target = timetable;
        boolean classroom = MobileCourse.ROOM.equals(stop);
        boolean library = MobileCourse.LIBRARY.equals(stop);
        int name = classroom ? R.string.timetable_room : library ? R.string.timetable_library : R.string.timetable_dining;
        int guide = classroom ? R.string.timetable_room_guide : library ? R.string.timetable_library_guide : R.string.timetable_dining_guide;
        boolean checked = target.checked(stop);
        dialog = new AlertDialog.Builder(activity).setTitle(name).setMessage(guide)
                .setPositiveButton(R.string.timetable_open_map, (d, which) -> navigate.accept(classroom
                        ? RouteMapActivity.mobileProgrammingRoomIntent(activity) : RouteMapActivity.buildingIntent(activity, stop)))
                .setNeutralButton(checked ? R.string.timetable_undo_check : classroom ? R.string.timetable_check_here
                        : R.string.timetable_check_public, (d, which) -> {
                    if (timetable == target) {
                        target.setChecked(stop, !checked);
                        render();
                    }
                }).setNegativeButton(R.string.timetable_close, null).show();
    }

    private void label(int id, String value) { ((TextView) activity.findViewById(id)).setText(value); }
    private String text(int id) { return activity.getString(id); }
    private void dismiss() {
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
    }
}
