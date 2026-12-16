package dev.starkbit.saki.recording;

import java.io.IOException;
import java.io.InputStream;

final class PipeInput implements AudioInput {
    private final InputStream stream;

    PipeInput(InputStream stream) {
        this.stream = stream;
    }

    @Override
    public int read(byte[] buffer, int length) throws IOException {
        int total = 0;
        while (total < length) {
            int read = stream.read(buffer, total, length - total);
            if (read < 0) break;
            total += read;
        }
        return total == 0 ? -1 : total;
    }

    @Override
    public void close() {
        try {
            stream.close();
        } catch (IOException ignored) {
            return;
        }
    }
}
