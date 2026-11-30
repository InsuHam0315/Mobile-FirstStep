package com.example.firststep.game.ui.tours;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Three building cards and three service cards. Each column is shuffled independently. */
final class CampusPairRound {
    static final int SIZE = 3;
    static final int NONE = -1;
    final int[] names, services;
    int matched, selected = NONE, attempts, lastName = NONE, lastService = NONE;
    boolean showHint;

    CampusPairRound(int[] names, int[] services) {
        this.names = names;
        this.services = services;
    }

    static CampusPairRound deal(int count, CampusPairRound previous, Random random) {
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < count; i++) pool.add(i);
        Collections.shuffle(pool, random);
        if (previous != null && pool.subList(0, SIZE).containsAll(
                java.util.Arrays.asList(previous.names[0], previous.names[1], previous.names[2]))) {
            Collections.swap(pool, SIZE - 1, SIZE);
        }
        List<Integer> clues = new ArrayList<>(pool.subList(0, SIZE));
        Collections.shuffle(clues, random);
        int[] names = new int[SIZE], services = new int[SIZE];
        for (int i = 0; i < SIZE; i++) {
            names[i] = pool.get(i);
            services[i] = clues.get(i);
        }
        return new CampusPairRound(names, services);
    }

    int pair(int card) { return card < SIZE ? names[card] : services[card - SIZE]; }
    boolean solved(int card) { return (matched & (1 << pair(card))) != 0; }
    int score() { return Integer.bitCount(matched); }

    void pick(int card) {
        if (solved(card)) return;
        showHint = false;
        lastName = lastService = NONE;
        if (selected == NONE || (selected < SIZE) == (card < SIZE)) {
            selected = selected == card ? NONE : card;
            return;
        }
        lastName = pair(card < SIZE ? card : selected);
        lastService = pair(card < SIZE ? selected : card);
        attempts++;
        if (lastName == lastService) matched |= 1 << lastName;
        selected = NONE;
    }

    int hintPair() {
        if (selected != NONE) return pair(selected);
        for (int i = 0; i < SIZE; i++) if (!solved(i)) return names[i];
        return NONE;
    }
}
