package dev.starkbit.saki.prefs;

import java.util.Objects;

public final class DictionaryEntry {
    private final String spoken;
    private final String written;

    public DictionaryEntry(String spoken, String written) {
        this.spoken = spoken;
        this.written = written;
    }

    public String spoken() {
        return spoken;
    }

    public String written() {
        return written;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof DictionaryEntry)) return false;
        DictionaryEntry other = (DictionaryEntry) o;
        return spoken.equals(other.spoken) && written.equals(other.written);
    }

    @Override
    public int hashCode() {
        return Objects.hash(spoken, written);
    }

    @Override
    public String toString() {
        return spoken + " -> " + written;
    }
}
