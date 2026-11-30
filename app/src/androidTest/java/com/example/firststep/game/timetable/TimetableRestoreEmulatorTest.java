package com.example.firststep.game.timetable;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.firststep.game.composition.identity.StudentLearningHistoryEmulatorTest.Client;
import com.google.android.gms.tasks.Tasks;
import java.util.Arrays;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class TimetableRestoreEmulatorTest {
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();

    private Context device(String name) {
        return new ContextWrapper(runner.getTargetContext()) {
            @Override public Context getApplicationContext() { return this; }
            @Override public SharedPreferences getSharedPreferences(String file, int mode) {
                return getBaseContext().getSharedPreferences(name + file, mode);
            }
        };
    }

    private AtomicReference<StudentTimetable.SyncState> listen(StudentTimetable table) {
        AtomicReference<StudentTimetable.SyncState> state = new AtomicReference<>();
        runner.runOnMainSync(() -> table.startSync(state::set));
        return state;
    }

    private void expect(StudentTimetable table, AtomicReference<StudentTimetable.SyncState> state,
                        Integer... ids) {
        var expected = new HashSet<>(Arrays.asList(ids));
        long deadline = SystemClock.elapsedRealtime() + 30000;
        do {
            if (table.registeredIds().equals(expected) && state.get() == StudentTimetable.SyncState.SYNCED) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < deadline);
        assertEquals(expected, table.registeredIds());
        assertEquals(StudentTimetable.SyncState.SYNCED, state.get());
    }

    @Test public void existingTimetablesMergeAndOfflineDeletionSurvivesAStaleInstallation() throws Exception {
        assumeTrue("Requires dedicated Firebase emulators", "true".equals(
                InstrumentationRegistry.getArguments().getString("timetableSdk")));
        String run = UUID.randomUUID().toString();
        Context a = device(run + "a"), b = device(run + "b"), stale = device(run + "stale");
        int first = 11765501, second = 10001101;
        try (Client writer = new Client(runner.getTargetContext(), run + "writer", 19174, 18174);
             Client reader = new Client(runner.getTargetContext(), run + "reader", 19174, 18174)) {
            String uid = writer.signIn(run);
            assertEquals(uid, reader.signIn(run));
            String file = "student_timetable_v1_" + uid;
            a.getSharedPreferences(file, 0).edit().putBoolean(MobileCourse.ID, true).commit();
            b.getSharedPreferences(file, 0).edit().putBoolean(StudentTimetable.selectionKey(second), true).commit();
            stale.getSharedPreferences(file, 0).edit().putBoolean(MobileCourse.ID, true).commit();
            StudentTimetable one = new StudentTimetable(a, uid, writer.app);
            StudentTimetable two = new StudentTimetable(b, uid, reader.app);
            var firstState = listen(one);
            var secondState = listen(two);
            try {
                expect(one, firstState, first, second);
                expect(two, secondState, first, second);
                Tasks.await(reader.db.disableNetwork(), 10, TimeUnit.SECONDS);
                runner.runOnMainSync(() -> two.setRegistered(first, false));
                assertFalse(two.registeredIds().contains(first));
                runner.runOnMainSync(two::stopSync);
                Tasks.await(reader.db.enableNetwork(), 10, TimeUnit.SECONDS);
                StudentTimetable reopened = new StudentTimetable(b, uid, reader.app);
                var restored = listen(reopened);
                try {
                    expect(reopened, restored, second);
                    expect(one, firstState, second);
                } finally { runner.runOnMainSync(reopened::stopSync); }
                StudentTimetable emptyPhone = new StudentTimetable(device(run + "fresh"), uid, reader.app);
                var fresh = listen(emptyPhone);
                try {
                    expect(emptyPhone, fresh, second);
                    runner.runOnMainSync(() -> emptyPhone.setRegistered(first, true));
                    expect(one, firstState, first, second);
                    runner.runOnMainSync(() -> emptyPhone.setRegistered(first, false));
                    expect(one, firstState, second);
                } finally { runner.runOnMainSync(emptyPhone::stopSync); }
                StudentTimetable oldInstall = new StudentTimetable(stale, uid, reader.app);
                var migrated = listen(oldInstall);
                try { expect(oldInstall, migrated, second); }
                finally { runner.runOnMainSync(oldInstall::stopSync); }
            } finally {
                runner.runOnMainSync(one::stopSync);
                runner.runOnMainSync(two::stopSync);
            }
        }
    }
}
