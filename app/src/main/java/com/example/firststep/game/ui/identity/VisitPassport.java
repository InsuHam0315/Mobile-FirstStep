package com.example.firststep.game.ui.identity;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.firststep.R;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Twelve impressions per card. Only the first dated visit to a given venue earns an impression. */
final class VisitPassport {
    static final class Stamp {
        final String venue;
        final int name, seal;
        final long firstVisit;

        Stamp(String venue, int name, int seal, long firstVisit) {
            this.venue = venue;
            this.name = name;
            this.seal = seal;
            this.firstVisit = firstVisit;
        }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Stamp)) return false;
            Stamp stamp = (Stamp) other;
            return venue.equals(stamp.venue) && firstVisit == stamp.firstVisit && name == stamp.name && seal == stamp.seal;
        }

        @Override public int hashCode() { return Objects.hash(venue, firstVisit, name, seal); }
    }

    private static final int COLUMNS = 3;
    private static final int PAGE_SIZE = 12;
    private final View card;
    private final List<View> slots = new ArrayList<>(PAGE_SIZE);
    private final List<Stamp> visits = new ArrayList<>();
    private int page;

    VisitPassport(View card) {
        this.card = card;
        Context context = card.getContext();
        LinearLayout grid = card.findViewById(R.id.album_grid);
        for (int rowIndex = 0; rowIndex < PAGE_SIZE / COLUMNS; rowIndex++) {
            LinearLayout row = new LinearLayout(context);
            row.setBaselineAligned(false);
            grid.addView(row, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            for (int i = 0; i < COLUMNS; i++) {
                View slot = LayoutInflater.from(context).inflate(R.layout.visit_stamp_slot, row, false);
                row.addView(slot);
                slots.add(slot);
            }
        }
        card.findViewById(R.id.album_previous).setOnClickListener(v -> { page--; render(); });
        card.findViewById(R.id.album_next).setOnClickListener(v -> { page++; render(); });
        render();
    }

    int bind(Stamp... stamps) {
        Arrays.sort(stamps, Comparator.comparingLong((Stamp stamp) -> stamp.firstVisit)
                .thenComparing(stamp -> stamp.venue));
        Set<String> venues = new HashSet<>();
        List<Stamp> earned = new ArrayList<>();
        for (Stamp stamp : stamps) {
            if (stamp.firstVisit > 0 && venues.add(stamp.venue)) earned.add(stamp);
        }
        if (earned.equals(visits)) return visits.size();
        visits.clear();
        visits.addAll(earned);
        // Keep the next card available when the student fills the current one.
        page = Math.min(page, visits.size() / PAGE_SIZE);
        render();
        return visits.size();
    }

    private void render() {
        Context context = card.getContext();
        int pages = visits.size() / PAGE_SIZE + 1;
        TextView count = card.findViewById(R.id.album_count);
        count.setText(visits.isEmpty() ? context.getString(R.string.stamp_album_empty)
                : context.getString(R.string.stamp_album_count, visits.size()));
        DateFormat format = android.text.format.DateFormat.getDateFormat(context);
        for (int i = 0; i < slots.size(); i++) {
            int index = page * PAGE_SIZE + i;
            View slot = slots.get(i);
            Stamp stamp = index < visits.size() ? visits.get(index) : null;
            TextView position = slot.findViewById(R.id.album_position);
            ImageView seal = slot.findViewById(R.id.album_seal);
            TextView place = slot.findViewById(R.id.album_place);
            TextView date = slot.findViewById(R.id.album_date);
            int visible = stamp == null ? View.GONE : View.VISIBLE;
            position.setVisibility(stamp == null ? View.VISIBLE : View.GONE);
            seal.setVisibility(visible);
            place.setVisibility(visible);
            date.setVisibility(visible);
            if (stamp == null) {
                position.setText(String.valueOf(index + 1));
                seal.setImageDrawable(null);
                place.setText("");
                date.setText("");
                slot.setContentDescription(context.getString(R.string.stamp_album_blank, index + 1));
            } else {
                String day = format.format(new Date(stamp.firstVisit));
                seal.setImageResource(stamp.seal);
                seal.setColorFilter(context.getColor(R.color.passport_stamp_ink));
                place.setText(stamp.name);
                date.setText(day);
                slot.setContentDescription(context.getString(R.string.stamp_album_earned_description,
                        index + 1, context.getString(stamp.name), day));
            }
        }
        card.findViewById(R.id.album_navigation).setVisibility(pages > 1 ? View.VISIBLE : View.GONE);
        ((TextView) card.findViewById(R.id.album_page)).setText(context.getString(R.string.stamp_album_page, page + 1, pages));
        card.findViewById(R.id.album_previous).setEnabled(page > 0);
        card.findViewById(R.id.album_next).setEnabled(page + 1 < pages);
    }
}
