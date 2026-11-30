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
    private LibraryRequestPuzzle puzzle;
    private long puzzleReset;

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
        initPuzzle(saved != null && uid.equals(saved.getString(OWNER)) ? saved.getBundle("library.puzzle") : null);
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
            else if (canPlay(0) && puzzle.request != null) advance(0);

        });
        findViewById(R.id.library_mission_solo).setOnClickListener(v -> choose(LibraryRequestPuzzle.Request.SOLO));
        findViewById(R.id.library_mission_team).setOnClickListener(v -> choose(LibraryRequestPuzzle.Request.TEAM));
        findViewById(R.id.library_room_seat).setOnClickListener(v -> match(LibraryRequestPuzzle.Request.SOLO));
        findViewById(R.id.library_room_group).setOnClickListener(v -> match(LibraryRequestPuzzle.Request.TEAM));
        findViewById(R.id.library_room_continue).setOnClickListener(v -> {
            if (canPlay(1) && puzzle.roomMatched) { puzzle.wrong = false; advance(1); }
        });
        findViewById(R.id.library_hint).setOnClickListener(v -> {
            if (puzzle.request != null && (canPlay(1) || canPlay(2))) {
                puzzle.hint(displayed == 2);
                renderPuzzle(displayed);
            }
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
        if (puzzle != null) out.putBundle("library.puzzle", puzzle.snapshot());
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
    private void initPuzzle(Bundle saved) {
        puzzleReset = store.resetAt();
        puzzle = new LibraryRequestPuzzle(replay ? null : getSharedPreferences(
                "hwangryong_requests_" + getIntent().getStringExtra(OWNER), MODE_PRIVATE), puzzleReset, saved);
    }

    private boolean canPlay(int expected) {
        return current() && fieldStage == FIELD_READY && attemptStarted > store.resetAt()
                && displayed == expected && step() == expected;
    }

    private void choose(LibraryRequestPuzzle.Request request) {
        if (puzzle.request != null || displayed < 0 || displayed > 2 || !canPlay(displayed)) return;
        puzzle.choose(request);
        if (displayed == 0) advance(0);
        else renderPuzzle(displayed);
    }

    private void match(LibraryRequestPuzzle.Request location) {
        if (!canPlay(1) || puzzle.request == null || puzzle.roomMatched) return;
        puzzle.match(location);
        renderPuzzle(1);
    }

    private void answer(int choice) {
        if (!canPlay(2) || puzzle.request == null) return;
        boolean team = puzzle.request == LibraryRequestPuzzle.Request.TEAM;
        if (choice == (team ? 3 : 2)) { puzzle.wrong = false; advance(2); }
        else { puzzle.wrong = true; renderPuzzle(2); }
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
        if (store.resetAt() != puzzleReset) {
            initPuzzle(null);
            displayed = NOT_RENDERED;
        }
        int step = step();
        if (attemptStarted <= store.resetAt()) fieldStage = ARRIVAL;
        if (step < 3 && fieldStage != FIELD_READY) step = fieldStage;
        if (displayed == step) return;
        if (displayed >= 0 && displayed != step) puzzle.wrong = false;
        if (displayed != NOT_RENDERED) findViewById(R.id.library_scroll).scrollTo(0, 0);
        displayed = step;
        memory.setCompleted(step >= 3);
        int completed = Math.max(0, step - 1);
        ((ProgressBar) findViewById(R.id.library_progress)).setProgress(completed);
        ((TextView) findViewById(R.id.library_progress_label)).setText(getString(R.string.library_progress, completed));
        findViewById(R.id.library_open_map).setVisibility(step < 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_open_guide).setVisibility(step == 1 || step == 2 ? View.VISIBLE : View.GONE);
        if (step == ARRIVAL) {
            label(R.id.library_task_title, R.string.library_arrival_title);
            label(R.id.library_task_body, R.string.library_arrival_body);
            label(R.id.library_primary, R.string.library_arrival_action);
        } else if (step == DISCOVERY) {
            label(R.id.library_task_title, R.string.library_discovery_title);
            label(R.id.library_task_body, R.string.library_discovery_body);
            label(R.id.library_primary, R.string.library_discovery_action);
        } else if (step == 3) {
            label(R.id.library_task_title, replay ? R.string.library_replay_done : R.string.library_finished);
            label(R.id.library_task_body, R.string.library_finished_detail);
            label(R.id.library_primary, R.string.library_done);
        } else if (step == 0) {
            label(R.id.library_task_title, R.string.library_intro_title);
            label(R.id.library_task_body, R.string.library_intro);
            label(R.id.library_primary, R.string.library_start);
        }
        renderPuzzle(step);
        show(R.id.library_primary, step < 0 || step == 3 || (step == 0 && puzzle.request != null));
        findViewById(R.id.library_replay).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_seal).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }
    private void renderPuzzle(int step) {
        boolean selecting = step >= 0 && step < 3 && puzzle.request == null;
        boolean room = step == 1 && !selecting;
        boolean service = step == 2 && !selecting;
        boolean team = puzzle.request == LibraryRequestPuzzle.Request.TEAM;
        show(R.id.library_requests, selecting);
        show(R.id.library_rooms, room && !puzzle.roomMatched);
        show(R.id.library_room_continue, room && puzzle.roomMatched);
        show(R.id.library_answers, service);
        if (selecting) {
            label(R.id.library_task_title, R.string.library_intro_title);
            label(R.id.library_task_body, R.string.library_intro);
        } else if (room || service) {
            label(R.id.library_task_title, room ? R.string.library_desk : R.string.library_floor);
            label(R.id.library_task_body, room ? (team ? R.string.library_team_room : R.string.library_desk_task)
                    : (team ? R.string.library_team_service : R.string.library_floor_task));
        } else if (step == 3 && puzzle.request != null) {
            label(R.id.library_task_body, team ? R.string.library_team_recap : R.string.library_solo_recap);
        }
        boolean correctRoom = room && puzzle.roomMatched;
        boolean feedback = correctRoom || ((room || service) && puzzle.wrong);
        show(R.id.library_task_feedback, feedback);
        if (feedback) label(R.id.library_task_feedback, correctRoom
                ? (team ? R.string.library_team_matched : R.string.library_solo_matched)
                : team ? R.string.library_team_wrong : R.string.library_wrong);
        int hints = service ? puzzle.serviceHints : puzzle.roomHints;
        boolean canHint = service || (room && !correctRoom);
        show(R.id.library_hint, canHint && hints < 2);
        show(R.id.library_clue, canHint && hints > 0);
        if (canHint && hints > 0) {
            int clue;
            if (room && team) clue = hints == 1 ? R.string.library_hint_room_team1 : R.string.library_hint_room_team2;
            else if (room) clue = hints == 1 ? R.string.library_hint_room_solo1 : R.string.library_hint_room_solo2;
            else if (team) clue = hints == 1 ? R.string.library_hint_team1 : R.string.library_hint_team2;
            else clue = hints == 1 ? R.string.library_hint_solo1 : R.string.library_hint_solo2;
            label(R.id.library_clue, clue);
        }
    }

    private void label(int id, int text) { ((TextView) findViewById(id)).setText(text); }
    private void show(int id, boolean visible) { findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE); }

}
