package dev.starkbit.saki.backend;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import dev.starkbit.saki.prefs.DictionaryEntry;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class DictionaryTest {
    private static Dictionary of(String... spokenThenWritten) {
        DictionaryEntry[] entries = new DictionaryEntry[spokenThenWritten.length / 2];
        for (int i = 0; i < entries.length; i++) {
            entries[i] = new DictionaryEntry(spokenThenWritten[2 * i], spokenThenWritten[2 * i + 1]);
        }
        return new Dictionary(Arrays.asList(entries));
    }

    @Test
    public void replacesWholeWordsIgnoringCase() {
        Dictionary d = of("one", "1", "dash", "-");
        assertEquals("1 dashes 1. Someone said -", d.apply("One dashes one. Someone said dash"));
    }

    @Test
    public void edgesThatAreNotLettersMatchInsideWords() {
        assertEquals("a-b", of(" dash ", "-").apply("a dash b"));
        assertEquals("1someone", of("one ", "1").apply("one someone"));
    }

    @Test
    public void longerPhrasesWinAndReplacementsDoNotChain() {
        Dictionary d = of("one", "1", "twenty one", "21", "1", "uno");
        assertEquals("21 and 1", d.apply("twenty one and one"));
    }

    @Test
    public void writtenTextIsLiteral() {
        assertEquals("cost $1 \\o/", of("dollar", "$1", "yay", "\\o/").apply("cost dollar yay"));
    }

    @Test
    public void emptySpokenIsIgnoredAndTheFirstDuplicateWins() {
        Dictionary d = of("", "x", "dash", "-", "Dash", "_");
        assertEquals("a - b", d.apply("a dash b"));
    }

    @Test
    public void emptyDictionaryLeavesTextAlone() {
        Dictionary d = new Dictionary(Collections.emptyList());
        assertEquals("one dash", d.apply("one dash"));
        assertNull(d.apply(null));
    }
}
