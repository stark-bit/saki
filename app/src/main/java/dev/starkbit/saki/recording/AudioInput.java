package dev.starkbit.saki.recording;

import java.io.IOException;

interface AudioInput {
    int read(byte[] buffer, int length) throws IOException;

    void close();
}
