package dev.starkbit.saki.voiceinput;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import android.speech.SpeechRecognizer;
import dev.starkbit.saki.backend.TranscriptionStatus;
import org.junit.Test;

public class VoiceInputServiceTest {
    @Test
    public void everyProblemTellsTheCallerWhatWentWrong() {
        for (TranscriptionStatus status : TranscriptionStatus.values()) {
            if (!status.isProblem) continue;
            assertNotEquals(status.name(), SpeechRecognizer.ERROR_NO_MATCH, VoiceInputService.errorFor(status));
        }
    }

    @Test
    public void anEmptyTranscriptionIsNoMatch() {
        assertEquals(
                SpeechRecognizer.ERROR_NO_MATCH, VoiceInputService.errorFor(TranscriptionStatus.EMPTY_TRANSCRIPTION));
    }

    @Test
    public void aNetworkErrorIsReportedAsOne() {
        assertEquals(SpeechRecognizer.ERROR_NETWORK, VoiceInputService.errorFor(TranscriptionStatus.NETWORK_ERROR));
    }
}
