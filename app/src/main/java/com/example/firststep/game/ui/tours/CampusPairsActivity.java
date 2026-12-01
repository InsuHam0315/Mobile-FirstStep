package com.example.firststep.game.ui.tours;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.R;
import com.example.firststep.game.composition.identity.SessionActivity;
import java.util.Random;

public final class CampusPairsActivity extends SessionActivity {
    private static final int[] CARDS = {R.id.pairs_name_0, R.id.pairs_name_1, R.id.pairs_name_2,
            R.id.pairs_service_0, R.id.pairs_service_1, R.id.pairs_service_2};
    private static final String[] BUILDING_IDS = {"central-library", "hwangryong-library", "digital-information-hall",
            "humanities", "first-student-center", "second-student-center"};
    private final Random random = new Random();
    private String[] buildings, facilities, clues;
    private CampusPairRound round;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_campus_pairs);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.pairs_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        buildings = getResources().getStringArray(R.array.pairs_buildings);
        facilities = getResources().getStringArray(R.array.pairs_facilities);
        clues = getResources().getStringArray(R.array.pairs_clues);
        if (saved != null && saved.containsKey("pairs.names")) {
            round = new CampusPairRound(saved.getIntArray("pairs.names"), saved.getIntArray("pairs.services"));
            round.matched = saved.getInt("pairs.matched");
            round.selected = saved.getInt("pairs.selected", CampusPairRound.NONE);
            round.attempts = saved.getInt("pairs.attempts");
            round.lastName = saved.getInt("pairs.lastName", CampusPairRound.NONE);
            round.lastService = saved.getInt("pairs.lastService", CampusPairRound.NONE);
            round.showHint = saved.getBoolean("pairs.hint");
        } else {
            round = CampusPairRound.deal(buildings.length, null, random);
        }
        for (int i = 0; i < CARDS.length; i++) {
            final int position = i;
            findViewById(CARDS[i]).setOnClickListener(v -> { round.pick(position); render(); });
        }
        findViewById(R.id.pairs_hint).setOnClickListener(v -> { round.showHint = true; render(); });
        findViewById(R.id.pairs_postcard).setOnClickListener(v -> {
            if (round.score() != CampusPairRound.SIZE) return;
            setResult(RESULT_OK, new Intent().putExtra("arcade.postcard", BUILDING_IDS[round.names[0]]));
            finish();
        });
        findViewById(R.id.pairs_again).setOnClickListener(v -> {
            round = CampusPairRound.deal(buildings.length, round, random);
            render();
        });
        findViewById(R.id.pairs_back).setOnClickListener(v -> finish());
        render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putIntArray("pairs.names", round.names);
        out.putIntArray("pairs.services", round.services);
        out.putInt("pairs.matched", round.matched);
        out.putInt("pairs.selected", round.selected);
        out.putInt("pairs.attempts", round.attempts);
        out.putInt("pairs.lastName", round.lastName);
        out.putInt("pairs.lastService", round.lastService);
        out.putBoolean("pairs.hint", round.showHint);
    }

    private String feedback() {
        if (round.score() == CampusPairRound.SIZE) return getString(R.string.pairs_complete);
        if (round.showHint) return clues[round.hintPair()];
        if (round.selected != CampusPairRound.NONE) {
            int pair = round.pair(round.selected);
            return round.selected < CampusPairRound.SIZE
                    ? getString(R.string.pairs_choose_service, buildings[pair])
                    : getString(R.string.pairs_choose_name, facilities[pair]);
        }
        if (round.lastName == CampusPairRound.NONE) return "";
        return getString(round.lastName == round.lastService ? R.string.pairs_hit : R.string.pairs_miss,
                buildings[round.lastName], facilities[round.lastService]);
    }

    private void render() {
        for (int i = 0; i < CARDS.length; i++) {
            Button card = findViewById(CARDS[i]);
            String label = (i < CampusPairRound.SIZE ? buildings : facilities)[round.pair(i)];
            boolean selected = round.selected == i, solved = round.solved(i);
            card.setSelected(selected);
            card.setEnabled(!solved);
            card.setText(solved ? getString(R.string.pairs_solved, label)
                    : selected ? getString(R.string.pairs_selected, label) : label);
            card.setTextColor(solved ? 0xFFCFC7DA : selected ? 0xFFF7EEDC : 0xFFFFFFFF);
        }
        ((TextView) findViewById(R.id.pairs_score)).setText(getString(R.string.pairs_score, round.score(), round.attempts));
        TextView message = findViewById(R.id.pairs_feedback);
        String feedback = feedback();
        message.setText(feedback);
        message.setVisibility(feedback.isEmpty() ? View.GONE : View.VISIBLE);
        boolean complete = round.score() == CampusPairRound.SIZE;
        findViewById(R.id.pairs_hint).setVisibility(complete ? View.GONE : View.VISIBLE);
        findViewById(R.id.pairs_postcard).setVisibility(complete ? View.VISIBLE : View.GONE);
        findViewById(R.id.pairs_again).setVisibility(complete ? View.VISIBLE : View.GONE);
    }
}
