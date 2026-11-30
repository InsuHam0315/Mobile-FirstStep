package com.example.firststep.game.ui.tours;

import android.content.SharedPreferences;
import android.os.Bundle;

/** One request per first visit. Replays keep their own transient request. */
final class LibraryRequestPuzzle {
    enum Request { SOLO, TEAM }

    private final SharedPreferences firstVisit;
    private final long reset;
    Request request;
    boolean roomMatched;
    boolean wrong;
    int roomHints;
    int serviceHints;

    LibraryRequestPuzzle(SharedPreferences firstVisit, long reset, Bundle saved) {
        this.firstVisit = firstVisit;
        this.reset = reset;
        if (saved != null && saved.getLong("reset", -1) == reset) {
            request = decode(saved.getString("request"));
            roomMatched = saved.getBoolean("matched");
            roomHints = saved.getInt("roomHints");
            serviceHints = saved.getInt("serviceHints");
            wrong = saved.getBoolean("wrong");
        } else if (firstVisit != null && firstVisit.getLong("reset", -1) == reset) {
            request = decode(firstVisit.getString("request", null));
            roomMatched = firstVisit.getBoolean("matched", false);
            roomHints = firstVisit.getInt("roomHints", 0);
            serviceHints = firstVisit.getInt("serviceHints", 0);
        }
    }

    private static Request decode(String value) {
        if ("TEAM".equals(value)) return Request.TEAM;
        if ("SOLO".equals(value)) return Request.SOLO;
        return null;
    }

    void choose(Request selected) {
        if (request != null) return;
        request = selected;
        persist();
    }

    void match(Request location) {
        wrong = location != request;
        roomMatched = !wrong;
        persist();
    }

    void hint(boolean service) {
        if (service) serviceHints = Math.min(2, serviceHints + 1);
        else roomHints = Math.min(2, roomHints + 1);
        persist();
    }

    private void persist() {
        if (firstVisit == null || request == null) return;
        firstVisit.edit().putLong("reset", reset).putString("request", request.name())
                .putBoolean("matched", roomMatched).putInt("roomHints", roomHints)
                .putInt("serviceHints", serviceHints).apply();
    }

    Bundle snapshot() {
        Bundle out = new Bundle();
        out.putLong("reset", reset);
        if (request != null) out.putString("request", request.name());
        out.putBoolean("matched", roomMatched);
        out.putInt("roomHints", roomHints);
        out.putInt("serviceHints", serviceHints);
        out.putBoolean("wrong", wrong);
        return out;
    }
}
