package dev.starkbit.saki;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.Test;

public class NamingTest {
    private static final Set<String> ABOUT_THE_MODEL = new HashSet<>(Arrays.asList(
            "WhisperModel",
            "WhisperModelTest",
            "WHISPER",
            "ENGINE_WHISPER",
            "offerWhisper",
            "chooseWhisper",
            "benchWhisper",
            "defaultIsWhisper",
            "row_whisper",
            "summary_whisper",
            "model_whisper",
            "setup_whisper_title",
            "setup_whisper_summary",
            "backend_whisper_description"));

    private static final Pattern MODEL_WORD = Pattern.compile("\\b\\w*(?i:whisper)\\w*\\b");
    private static final Pattern JAVA_STRINGS_AND_COMMENTS =
            Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|//[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern XML_TEXT = Pattern.compile(">[^<]*<");
    private static final String[] SOURCE_ROOTS = {"src/main", "src/debug", "src/test", "src/androidTest"};

    @Test
    public void onlyCodeAboutTheModelIsNamedAfterIt() throws IOException {
        List<String> wrong = new ArrayList<>();
        for (String root : SOURCE_ROOTS) {
            Path dir = Paths.get(root);
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                    check(file, wrong);
                }
            }
        }
        assertTrue(
                "Whisper is one of the backends, so only code about the Whisper small model may be named after it."
                        + " Name the rest after what it does (Transcriber, ServerTranscriber, SakiKeyboard)."
                        + " If a name really is about the Whisper model, add it to ABOUT_THE_MODEL: " + wrong,
                wrong.isEmpty());
    }

    private static void check(Path file, List<String> wrong) throws IOException {
        String path = file.toString().replace('\\', '/');
        if (path.contains("/thirdparty/")) return;
        String name = file.getFileName().toString();
        String base = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
        collect(path + " (file name)", base, wrong);
        if (name.endsWith(".java")) {
            collect(path, JAVA_STRINGS_AND_COMMENTS.matcher(read(file)).replaceAll(""), wrong);
        } else if (name.endsWith(".xml")) {
            collect(path, XML_TEXT.matcher(read(file)).replaceAll("><"), wrong);
        }
    }

    private static void collect(String where, String text, List<String> wrong) {
        Matcher m = MODEL_WORD.matcher(text);
        while (m.find()) {
            if (!ABOUT_THE_MODEL.contains(m.group())) wrong.add(where + ": " + m.group());
        }
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
