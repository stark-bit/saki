package dev.starkbit.saki.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DeleteRepeatTest {
    @Test
    public void holdingStartsAtTheOldTopSpeed() {
        assertEquals(40, DeleteRepeat.START_INTERVAL_MS);
    }

    @Test
    public void holdingKeepsGettingFasterUntilTheFloor() {
        long interval = DeleteRepeat.START_INTERVAL_MS;
        long held = 0;
        while (interval > DeleteRepeat.MIN_INTERVAL_MS) {
            long next = DeleteRepeat.next(interval);
            assertTrue(next < interval);
            held += interval;
            interval = next;
        }
        assertTrue("reaches top speed within about a second, took " + held + " ms", held < 1200);
        assertEquals(DeleteRepeat.MIN_INTERVAL_MS, DeleteRepeat.next(DeleteRepeat.MIN_INTERVAL_MS));
    }

    @Test
    public void deletesOneWordPerRepeatUntilTopSpeed() {
        assertEquals(1, DeleteRepeat.words(DeleteRepeat.START_INTERVAL_MS, 0));
        assertEquals(1, DeleteRepeat.words(DeleteRepeat.MIN_INTERVAL_MS + 1, 10_000));
    }

    @Test
    public void deletesTwoWordsAtTopSpeedThenThreeAfterHalfASecond() {
        long top = DeleteRepeat.MIN_INTERVAL_MS;
        assertEquals(2, DeleteRepeat.words(top, 0));
        assertEquals(2, DeleteRepeat.words(top, DeleteRepeat.THREE_WORDS_AFTER_MS - 1));
        assertEquals(3, DeleteRepeat.words(top, DeleteRepeat.THREE_WORDS_AFTER_MS));
        assertEquals(3, DeleteRepeat.words(top, 60_000));
    }
}
