package dev.starkbit.saki.backend;

import dev.starkbit.saki.prefs.DictionaryEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Dictionary {
    private static final String WORD_CHAR = "[\\p{L}\\p{N}_]";

    private final Map<String, String> written = new HashMap<>();
    private final Pattern spoken;

    public Dictionary(List<DictionaryEntry> entries) {
        List<String> phrases = new ArrayList<>();
        for (DictionaryEntry entry : entries) {
            if (entry.spoken().isEmpty() || written.containsKey(key(entry.spoken()))) continue;
            written.put(key(entry.spoken()), entry.written());
            phrases.add(entry.spoken());
        }
        phrases.sort(Comparator.comparingInt(String::length).reversed());
        List<String> alternatives = new ArrayList<>();
        for (String phrase : phrases) alternatives.add(asWhole(phrase));
        spoken = phrases.isEmpty()
                ? null
                : Pattern.compile(String.join("|", alternatives), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    public String apply(String text) {
        if (spoken == null || text == null) return text;
        Matcher m = spoken.matcher(text);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(written.getOrDefault(key(m.group()), m.group())));
        }
        m.appendTail(out);
        return out.toString();
    }

    private static String asWhole(String phrase) {
        String quoted = Pattern.quote(phrase);
        if (isWordChar(phrase.charAt(0))) quoted = "(?<!" + WORD_CHAR + ")" + quoted;
        if (isWordChar(phrase.charAt(phrase.length() - 1))) quoted = quoted + "(?!" + WORD_CHAR + ")";
        return quoted;
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static String key(String phrase) {
        return phrase.toLowerCase(Locale.ROOT);
    }
}
