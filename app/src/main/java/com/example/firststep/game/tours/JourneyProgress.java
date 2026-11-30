package com.example.firststep.game.tours;

/** Monotonic checkpoints. Two completed devices converge on the earliest reported visit. */
final class JourneyProgress {
    static final int COMPLETE = 3;
    static final long MAX_DATE = 253402300799999L;
    static final JourneyProgress EMPTY = new JourneyProgress(0, 0);
    final int step;
    final long completedAt;

    JourneyProgress(int step, long completedAt) {
        if (step < 0 || step > COMPLETE || completedAt < 0 || completedAt > MAX_DATE
                || (step == COMPLETE) != (completedAt > 0)) throw new IllegalArgumentException("Invalid checkpoint");
        this.step = step;
        this.completedAt = completedAt;
    }

    JourneyProgress advance(int expected, long now) {
        if (step != expected || step == COMPLETE) return this;
        return new JourneyProgress(step + 1, step + 1 == COMPLETE ? now : 0);
    }

    JourneyProgress merge(JourneyProgress other) {
        if (step != other.step) return step > other.step ? this : other;
        return completedAt <= other.completedAt ? this : other;
    }

    boolean same(JourneyProgress other) {
        return step == other.step && completedAt == other.completedAt;
    }
}
