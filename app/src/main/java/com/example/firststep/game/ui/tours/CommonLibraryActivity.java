package com.example.firststep.game.ui.tours;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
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
    private Runnable stopWatch;
    private int displayed = -1;

    public static Intent intent(Context context, String uid) {
        return new Intent(context, CommonLibraryActivity.class).putExtra(OWNER, uid);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        String uid = getIntent().getStringExtra(OWNER);
        if (uid == null || uid.isEmpty() || uid.equalsIgnoreCase("guest") || uid.equalsIgnoreCase("anonymous")) {
            finish(); return;
        }
        store = new CampusJourneyStore(this, uid);
        if (!store.ownsAccount()) { finish(); return; }
        setContentView(R.layout.activity_common_library);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.library_scroll), (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        findViewById(R.id.library_primary).setOnClickListener(v -> {
            if (!current()) return;
            if (displayed == 3) finish();
            else if (displayed == 0 || displayed == 1) advance(displayed);
        });
        findViewById(R.id.library_choose_two).setOnClickListener(v -> wrong());
        findViewById(R.id.library_choose_four).setOnClickListener(v -> wrong());
        findViewById(R.id.library_choose_three).setOnClickListener(v -> { if (current()) advance(2); });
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

    @Override protected void onStop() {
        if (stopWatch != null) { stopWatch.run(); stopWatch = null; }
        super.onStop();
    }

    private boolean current() {
        if (!store.ownsAccount()) { finish(); return false; }
        return true;
    }

    private void advance(int expected) {
        store.advance(COURSE, expected);
        render();
    }

    private void wrong() {
        if (!current() || displayed != 2) return;
        TextView feedback = findViewById(R.id.library_task_feedback);
        feedback.setText(R.string.library_wrong);
        feedback.setVisibility(View.VISIBLE);
    }

    private void render() {
        if (!current()) return;
        int step = store.step(COURSE);
        if (displayed == step) return;
        displayed = step;
        int completed = Math.max(0, step - 1);
        ((ProgressBar) findViewById(R.id.library_progress)).setProgress(completed);
        ((TextView) findViewById(R.id.library_progress_label)).setText(getString(R.string.library_progress, completed));
        findViewById(R.id.library_open_map).setVisibility(step < 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_open_guide).setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        int title, body, action;
        switch (step) {
            case 1: title = R.string.library_desk; body = R.string.library_desk_task; action = R.string.library_desk_found; break;
            case 2: title = R.string.library_floor; body = R.string.library_floor_task; action = R.string.library_done; break;
            case 3: title = R.string.library_finished; body = R.string.library_finished_detail; action = R.string.library_done; break;
            default: title = R.string.library_intro_title; body = R.string.library_intro; action = R.string.library_start;
        }
        ((TextView) findViewById(R.id.library_task_title)).setText(title);
        ((TextView) findViewById(R.id.library_task_body)).setText(body);
        ((TextView) findViewById(R.id.library_primary)).setText(action);
        findViewById(R.id.library_task_feedback).setVisibility(View.GONE);
        findViewById(R.id.library_answers).setVisibility(step == 2 ? View.VISIBLE : View.GONE);
        findViewById(R.id.library_primary).setVisibility(step == 2 ? View.GONE : View.VISIBLE);
        findViewById(R.id.library_seal).setVisibility(step == 3 ? View.VISIBLE : View.GONE);
    }
}
