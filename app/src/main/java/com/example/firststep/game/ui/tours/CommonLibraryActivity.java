package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.CampusWebActivity;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.game.tours.CampusJourneyStore;

/** Verify arrival and discover Kangrin before accepting any library challenge answers. */
public final class CommonLibraryActivity extends SessionActivity {
    private static final String OWNER = "library.journey.owner";
    private static final String COURSE = CampusJourneyStore.LIBRARY;
    private CampusJourneyStore store;
    private LibraryMemoryGame memory;
    private Runnable stopWatch;
    private static final int NOT_RENDERED = -3, ARRIVAL = -2, DISCOVERY = -1, FIELD_READY = 0;
    private int displayed = NOT_RENDERED;
    private int fieldStage = ARRIVAL;
    private long attemptStarted;
    private final ActivityResultLauncher<Intent> checkArrival = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result ->
                    acceptFieldResult(result.getResultCode(), ARRIVAL, DISCOVERY));
    private final ActivityResultLauncher<Intent> findKangrin = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result ->
                    acceptFieldResult(result.getResultCode(), DISCOVERY, FIELD_READY));
    private static final String REPLAY = "library.replay";
    private static final String REPLAY_STEP = "library.replay.step";
    private boolean replay;
    private int replayStep;

    public static Intent intent(Context context, String uid) {
        return new Intent(context, CommonLibraryActivity.class).putExtra(OWNER, uid);
    }

    public static Intent replayIntent(Context context, String uid) {
        return intent(context, uid).putExtra(REPLAY, true);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        String uid = getIntent().getStringExtra(OWNER);
        if (uid == null || uid.isEmpty() || uid.equalsIgnoreCase("guest") || uid.equalsIgnoreCase("anonymous")) {
            finish(); return;
        }
        store = new CampusJourneyStore(this, uid);
        if (!store.ownsAccount()) { finish(); return; }
        if (saved != null && uid.equals(saved.getString(OWNER))) {
            fieldStage = saved.getInt("library.field.stage", ARRIVAL);
            attemptStarted = saved.getLong("library.field.started");
        }
        replay = getIntent().getBooleanExtra(REPLAY, false) && store.completedAt(COURSE) > 0;
        if (replay && saved != null) {
            replayStep = saved.getInt(REPLAY_STEP);
        }
        setContentView(R.layout.activity_common_library);
        memory = new LibraryMemoryGame(findViewById(R.id.library_memory_game), saved);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.library_scroll), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        findViewById(R.id.library_primary).setOnClickListener(v -> {
            if (!current()) return;
            if (displayed == ARRIVAL) {
                attemptStarted = System.currentTimeMillis();
                checkArrival.launch(RouteMapActivity.libraryArrivalIntent(this));
            } else if (displayed == DISCOVERY) {
                findKangrin.launch(SoftwareFieldDiscoveryActivity.libraryIntent(this, uid));
            } else if (displayed == 3) finish();
            else if (displayed == 0 || displayed == 1) advance(displayed);
        });
        findViewById(R.id.library_choose_two).setOnClickListener(v -> answer(2));
        findViewById(R.id.library_choose_four).setOnClickListener(v -> answer(4));
        findViewById(R.id.library_choose_three).setOnClickListener(v -> answer(3));
        findViewById(R.id.library_replay).setOnClickListener(v -> {
            if (!current() || store.completedAt(COURSE) <= 0) return;
            startActivity(replayIntent(this, uid));
            finish();
        });
        findViewById(R.id.library_open_map).setOnClickListener(v -> {
            if (current()) startActivity(RouteMapActivity.tourDestinationIntent(this, "hwangryong-library"));
        });
        findViewById(R.id.library_open_guide).setOnClickListener(v -> {
            if (current()) startActivity(CampusWebActivity.intent(this, "https://library.kunsan.ac.kr/main/sub.php?mno=39&no=1"));
        });
    }

    @Override protected void onStart() {
        super.onStart();
        if (store != null && current()) { render(); stopWatch = store.watch(this::render); }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(OWNER, getIntent().getStringExtra(OWNER));
        out.putInt("library.field.stage", fieldStage);
        out.putLong("library.field.started", attemptStarted);
        if (memory != null) memory.save(out);
        if (replay) {
            out.putInt(REPLAY_STEP, replayStep);
        }
    }

    @Override protected void onStop() {
        if (stopWatch != null) { stopWatch.run(); stopWatch = null; }
        super.onStop();
    }

    private boolean current() {
        if (!store.ownsAccount()) { finish(); return false; }
        return true;
    }

    private void advance(int expected) {
        if (!current() || fieldStage != FIELD_READY || attemptStarted <= store.resetAt()) {
            render();
            return;
        }
        if (replay) {
            if (replayStep != expected) return;
            replayStep++;
        } else {
            store.advance(COURSE, expected);
        }
        render();
    }

    private int step() { return replay ? replayStep : store.step(COURSE); }
    private void answer(int choice) {
        if (!current() || fieldStage != FIELD_READY || displayed != 2) return;
        if (choice == 2) {
            advance(2);
            return;
        }
        TextView feedback = findViewById(R.id.library_task_feedback);
        feedback.setText(R.string.library_wrong);
        feedback.setVisibility(View.VISIBLE);
    }

    private void acceptFieldResult(int resultCode, int expected, int next) {
        if (store == null || !current()) return;
        if (resultCode == RESULT_OK && fieldStage == expected && attemptStarted > store.resetAt()) {
            fieldStage = next;
        }
        render();
    }

    private void render() {
        if (!current()) return;
        if (replay && store.completedAt(COURSE) == 0) {
            replay = false;
            getIntent().removeExtra(REPLAY);
            fieldStage = ARRIVAL;
            displayed = NOT_RENDERED;
        }
        int step = step();
        if (attemptStarted <= store.resetAt()) fieldStage = ARRIVAL;
        if (step < 3 && fieldStage != FIELD_READY) step = fieldStage;
        if (displayed == step) return;
        if (displayed != NOT_RENDERED) findViewById(R.id.library_scroll).scrollTo(0, 0);
        displayed = step;
        memory.setCompleted(step >= 3);
        int completed = Math.max(0, step - 1);
        ((ProgressBar) findViewById(R.id.library_progress)).setProgress(completed);
        ((TextView) findViewById(R.id.library_progress_label)).setText(getString(R.string.library_progress, completed));
        findViewById(R.id.library_open_map).setVisibility(step < 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_open_guide).setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        int title, body, action;
        switch (step) {
            case ARRIVAL: title = R.string.library_arrival_title; body = R.string.library_arrival_body; action = R.string.library_arrival_action; break;
            case DISCOVERY: title = R.string.library_discovery_title; body = R.string.library_discovery_body; action = R.string.library_discovery_action; break;
            case 1: title = R.string.library_desk; body = R.string.library_desk_task; action = R.string.library_desk_found; break;
            case 2: title = R.string.library_floor; body = R.string.library_floor_task; action = R.string.library_done; break;
            case 3: title = R.string.library_finished; body = R.string.library_finished_detail; action = R.string.library_done; break;
            default: title = R.string.library_intro_title; body = R.string.library_intro; action = R.string.library_start;
        }
        if (replay && step == 0) title = R.string.library_replay;
        if (replay && step == 3) title = R.string.library_replay_done;
        ((TextView) findViewById(R.id.library_task_title)).setText(title);
        ((TextView) findViewById(R.id.library_task_body)).setText(body);
        ((TextView) findViewById(R.id.library_primary)).setText(action);
        findViewById(R.id.library_task_feedback).setVisibility(View.GONE);
        findViewById(R.id.library_answers).setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_primary).setVisibility(step == 2 ? View.GONE : View.VISIBLE);
        findViewById(R.id.library_replay).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_seal).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }
}
