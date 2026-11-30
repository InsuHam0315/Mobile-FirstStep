package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.CampusWebActivity;
import com.example.firststep.R;
import com.example.firststep.RouteMapActivity;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.game.tours.CampusJourneyStore;

/** A student-reported visit and a floor-directory challenge inside the Central Library. */
public final class CommonLibraryActivity extends SessionActivity {
    private static final String OWNER = "library.journey.owner";
    private static final String COURSE = CampusJourneyStore.LIBRARY;
    private CampusJourneyStore store;
    private LibraryMemoryGame memory;
    private SharedPreferences requests;
    private static final String SCIENCE = "science";
    private Runnable stopWatch;
    private int displayed = -1;
    private static final String REPLAY = "library.replay";
    private static final String REPLAY_STEP = "library.replay.step";
    private static final String REPLAY_BOOK = "library.replay.book";
    private boolean replay;
    private int replayStep;
    private Boolean replayScience;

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
        replay = getIntent().getBooleanExtra(REPLAY, false) && store.completedAt(COURSE) > 0;
        if (replay && saved != null) {
            replayStep = saved.getInt(REPLAY_STEP);
            if (saved.containsKey(REPLAY_BOOK)) replayScience = saved.getBoolean(REPLAY_BOOK);
        }
        requests = getSharedPreferences("library_book_request_" + uid, MODE_PRIVATE);
        setContentView(R.layout.activity_common_library);
        memory = new LibraryMemoryGame(findViewById(R.id.library_memory_game), saved);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.library_scroll), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        RadioGroup books = findViewById(R.id.library_books);
        if (hasBook()) {
            books.check(science() ? R.id.library_science : R.id.library_humanities);
        }
        books.setOnCheckedChangeListener((group, id) -> {
            if (id == View.NO_ID || !current() || step() >= 3) return;
            boolean chosenScience = id == R.id.library_science;
            if (replay) replayScience = chosenScience;
            else requests.edit().putBoolean(SCIENCE, chosenScience).apply();
            displayed = -1;
            render();
        });
        findViewById(R.id.library_primary).setOnClickListener(v -> {
            if (!current()) return;
            if (displayed == 3) finish();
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
            if (current()) startActivity(RouteMapActivity.tourDestinationIntent(this, "central-library"));
        });
        findViewById(R.id.library_open_guide).setOnClickListener(v -> {
            if (current()) startActivity(CampusWebActivity.intent(this, "https://library.kunsan.ac.kr/main/sub.php?mno=39"));
        });
    }

    @Override protected void onStart() {
        super.onStart();
        if (store != null && current()) { render(); stopWatch = store.watch(this::render); }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (memory != null) memory.save(out);
        if (replay) {
            out.putInt(REPLAY_STEP, replayStep);
            if (replayScience != null) out.putBoolean(REPLAY_BOOK, replayScience);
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
        if (replay) {
            if (replayStep != expected) return;
            replayStep++;
        } else {
            store.advance(COURSE, expected);
        }
        render();
    }

    private int step() { return replay ? replayStep : store.step(COURSE); }
    private boolean hasBook() { return replay ? replayScience != null : requests.contains(SCIENCE); }
    private boolean science() { return replay ? Boolean.TRUE.equals(replayScience) : requests.getBoolean(SCIENCE, false); }

    private void answer(int floor) {
        if (!current() || displayed != 2 || !hasBook()) return;
        if (floor == (science() ? 2 : 3)) {
            advance(2);
            return;
        }
        TextView feedback = findViewById(R.id.library_task_feedback);
        feedback.setText(science() ? R.string.library_wrong_science : R.string.library_wrong);
        feedback.setVisibility(View.VISIBLE);
    }

    private void render() {
        if (!current()) return;
        if (replay && store.completedAt(COURSE) == 0) {
            replay = false;
            getIntent().removeExtra(REPLAY);
            displayed = -1;
        }
        int step = step();
        if (displayed == step) return;
        if (displayed >= 0) findViewById(R.id.library_scroll).scrollTo(0, 0);
        displayed = step;
        memory.setCompleted(step >= 3);
        int completed = Math.max(0, step - 1);
        ((ProgressBar) findViewById(R.id.library_progress)).setProgress(completed);
        ((TextView) findViewById(R.id.library_progress_label)).setText(getString(R.string.library_progress, completed));
        findViewById(R.id.library_open_map).setVisibility(step < 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_open_guide).setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        int title, body, action;
        switch (step) {
            case 1: title = R.string.library_desk; body = R.string.library_desk_task; action = R.string.library_desk_found; break;
            case 2: title = R.string.library_floor; body = science() ? R.string.library_floor_science : R.string.library_floor_task; action = R.string.library_done; break;
            case 3: title = R.string.library_finished; body = science() ? R.string.library_finished_science : R.string.library_finished_detail; action = R.string.library_done; break;
            default: title = R.string.library_intro_title; body = R.string.library_intro; action = R.string.library_start;
        }
        boolean requestMissing = !hasBook();
        if (requestMissing) ((RadioGroup) findViewById(R.id.library_books)).clearCheck();
        if (requestMissing && (step == 1 || step == 2)) body = R.string.library_resume_book;
        if (requestMissing && step == 3) body = R.string.library_finished_restored;
        if (replay && step == 0) title = R.string.library_replay;
        if (replay && step == 3) title = R.string.library_replay_done;
        ((TextView) findViewById(R.id.library_task_title)).setText(title);
        ((TextView) findViewById(R.id.library_task_body)).setText(body);
        ((TextView) findViewById(R.id.library_primary)).setText(action);
        findViewById(R.id.library_task_feedback).setVisibility(View.GONE);
        findViewById(R.id.library_books).setVisibility(step == 0 || (requestMissing && step < 3) ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_clue_card).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_primary).setEnabled(!requestMissing || step == 3);
        findViewById(R.id.library_answers).setVisibility(step == 2 && !requestMissing ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_primary).setVisibility(step == 2 ? View.GONE : View.VISIBLE);
        findViewById(R.id.library_replay).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_seal).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }
}
