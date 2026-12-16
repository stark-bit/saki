package dev.starkbit.saki.keyboard;

final class DeleteRepeat {
    static final long HOLD_DELAY_MS = 400;
    static final long START_INTERVAL_MS = 40;
    static final long MIN_INTERVAL_MS = 15;
    private static final float ACCELERATION = 0.97f;
    static final long THREE_WORDS_AFTER_MS = 500;

    private DeleteRepeat() {}

    static long next(long interval) {
        return Math.max(MIN_INTERVAL_MS, (long) (interval * ACCELERATION));
    }

    static int words(long interval, long heldAtTopSpeedMs) {
        if (interval > MIN_INTERVAL_MS) return 1;
        return heldAtTopSpeedMs < THREE_WORDS_AFTER_MS ? 2 : 3;
    }
}
