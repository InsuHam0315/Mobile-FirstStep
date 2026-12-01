package com.example.firststep.game.ui.tours;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.example.firststep.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** An optional replayable round. Its only saved state belongs to this activity instance. */
final class LibraryMemoryGame {
    private static final String KEY = "central_library_memory_round";
    private final View root;
    private final Button toggle;
    private final Button[] cards;
    private final String[] faces;
    private final TextView progress;
    private final TextView hint;
    private int[] order;
    private int matched;
    private int first = -1;
    private int second = -1;
    private int attempts;
    private boolean expanded;

    LibraryMemoryGame(View root, Bundle saved) {
        this.root = root;
        toggle = root.findViewById(R.id.memory_toggle);
        progress = root.findViewById(R.id.memory_progress);
        hint = root.findViewById(R.id.memory_hint);
        cards = new Button[]{root.findViewById(R.id.memory_card_0), root.findViewById(R.id.memory_card_1),
                root.findViewById(R.id.memory_card_2), root.findViewById(R.id.memory_card_3)};
        faces = root.getResources().getStringArray(R.array.memory_faces);
        Bundle state = saved == null ? null : saved.getBundle(KEY);
        if (state == null) {
            shuffle();
        } else {
            order = state.getIntArray("order");
            matched = state.getInt("matched");
            attempts = state.getInt("attempts");
            first = state.getInt("first", -1);
            second = state.getInt("second", -1);
            expanded = state.getBoolean("expanded");
        }
        for (int i = 0; i < cards.length; i++) {
            final int position = i;
            cards[i].setOnClickListener(v -> flip(position));
        }
        toggle.setOnClickListener(v -> { expanded = !expanded; render(); });
        root.findViewById(R.id.memory_restart).setOnClickListener(v -> { shuffle(); render(); });
        render();
    }

    void setCompleted(boolean completed) {
        root.setVisibility(completed ? View.VISIBLE : View.GONE);
    }

    void save(Bundle out) {
        Bundle state = new Bundle();
        state.putIntArray("order", order.clone());
        state.putInt("matched", matched);
        state.putInt("first", first);
        state.putInt("second", second);
        state.putInt("attempts", attempts);
        state.putBoolean("expanded", expanded);
        out.putBundle(KEY, state);
    }

    private void shuffle() {
        List<Integer> deck = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
        int[] previous = order;
        do {
            Collections.shuffle(deck);
            order = new int[]{deck.get(0), deck.get(1), deck.get(2), deck.get(3)};
        } while (Arrays.equals(order, previous));
        first = second = -1;
        attempts = matched = 0;
    }

    private boolean solved(int position) {
        return (matched & (1 << (order[position] / 2))) != 0;
    }

    private void flip(int position) {
        if (solved(position)) return;
        if (second >= 0) {
            first = second = -1;
        }
        if (position == first) return;
        if (first < 0) {
            first = position;
        } else {
            second = position;
            attempts++;
            int pair = order[first] / 2;
            if (pair == order[second] / 2) {
                matched |= 1 << pair;
                first = second = -1;
            }
        }
        render();
    }

    private String string(int id, Object... args) {
        return root.getResources().getString(id, args);
    }

    private void render() {
        toggle.setText(expanded ? R.string.memory_close : R.string.memory_open);
        root.findViewById(R.id.memory_board).setVisibility(expanded ? View.VISIBLE : View.GONE);
        for (int i = 0; i < cards.length; i++) {
            Button card = cards[i];
            boolean done = solved(i);
            boolean faceUp = done || first == i || second == i;
            String label = faceUp ? faces[order[i]] : string(R.string.memory_back, i + 1);
            card.setText(done ? string(R.string.memory_matched, label) : label);
            String description = faceUp ? string(R.string.memory_access_front, i + 1, label)
                    : string(R.string.memory_access_back, label);
            card.setContentDescription(done ? string(R.string.memory_access_matched, description) : description);
            card.setClickable(!done);
            card.setBackgroundTintList(ColorStateList.valueOf(faceUp ? 0xfff7eedc : 0xff4b3f9e));
            card.setTextColor(faceUp ? 0xff2b2542 : 0xffffffff);
        }
        progress.setText(string(R.string.memory_progress, Integer.bitCount(matched), attempts));
        List<String> hints = new ArrayList<>();
        if (second >= 0) hints.add(string(R.string.memory_miss));
        if ((matched & 1) != 0) hints.add(string(R.string.memory_desk_hint));
        if ((matched & 2) != 0) hints.add(string(R.string.memory_room_hint));
        hint.setText(android.text.TextUtils.join("\n", hints));
        hint.setVisibility(hints.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
