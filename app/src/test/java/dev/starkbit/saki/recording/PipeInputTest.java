package dev.starkbit.saki.recording;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.junit.Test;

public class PipeInputTest {
    private static InputStream trickling(byte[] data) {
        return new ByteArrayInputStream(data) {
            @Override
            public synchronized int read(byte[] buffer, int offset, int length) {
                return super.read(buffer, offset, Math.min(length, 3));
            }
        };
    }

    @Test
    public void fillsAWholeFrameFromPartialReads() throws IOException {
        PipeInput input = new PipeInput(trickling(new byte[10]));
        assertEquals(8, input.read(new byte[8], 8));
    }

    @Test
    public void returnsTheTailThenEndOfStream() throws IOException {
        PipeInput input = new PipeInput(trickling(new byte[10]));
        byte[] buffer = new byte[8];
        input.read(buffer, 8);
        assertEquals(2, input.read(buffer, 8));
        assertEquals(-1, input.read(buffer, 8));
    }
}
