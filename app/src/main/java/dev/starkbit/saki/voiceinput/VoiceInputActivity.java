package dev.starkbit.saki.voiceinput;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import dev.starkbit.saki.R;
import dev.starkbit.saki.backend.Transcriber;
import dev.starkbit.saki.backend.TranscriptionStatus;
import dev.starkbit.saki.recording.Recorder;
import dev.starkbit.saki.recording.RecorderEvent;
import dev.starkbit.saki.ui.Components;
import dev.starkbit.saki.ui.HapticFeedback;
import dev.starkbit.saki.ui.Labels;
import dev.starkbit.saki.ui.RecordGlow;
import java.util.ArrayList;

public class VoiceInputActivity extends AppCompatActivity {
    private static final String TAG = "VoiceInputActivity";
    private TextView tvStatus;
    private Recorder mRecorder;
    private Transcriber mTranscriber;
    private RecordGlow glow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        initModel();
        setContentView(R.layout.activity_recognize);

        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.width = WindowManager.LayoutParams.MATCH_PARENT;
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;
        params.gravity = Gravity.BOTTOM;

        tvStatus = findViewById(R.id.tv_status);
        ImageButton btnRecord = findViewById(R.id.btnRecord);
        glow = new RecordGlow(
                btnRecord, 8, getColor(R.color.ime_key_pressed), R.drawable.ime_mic_background, this::runOnUiThread);

        mRecorder = new Recorder(this);
        mRecorder.setListener((event, detail) -> onRecorderUpdate(event));

        btnRecord.setOnClickListener(v -> onMicTapped());
        ImageButton btnCancel = findViewById(R.id.btnCancel);
        btnCancel.setOnClickListener(v -> cancel());

        listen();
    }

    private void onMicTapped() {
        if (mRecorder.isInProgress()) {
            mRecorder.stop();
            return;
        }
        if (mTranscriber.isInProgress()) {
            showStatus(getString(R.string.please_wait), false);
            return;
        }
        listen();
    }

    private void listen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            showStatus(getString(R.string.need_record_audio_permission), true);
            return;
        }
        HapticFeedback.vibrate(this);
        showStatus(getString(R.string.voice_input_listening), false);
        glow.start();
        mRecorder.initVad();
        mRecorder.start();
    }

    private void onRecorderUpdate(RecorderEvent event) {
        switch (event) {
            case DONE:
                HapticFeedback.vibrate(this);
                glow.stop();
                transcribe();
                break;
            case TOO_SHORT:
                HapticFeedback.vibrate(this);
                glow.stop();
                showStatus(getString(R.string.error_no_input), true);
                break;
            default:
                break;
        }
    }

    private void transcribe() {
        showStatus(getString(R.string.processing), false);
        mTranscriber.start();
        Log.d(TAG, "Start Transcription");
    }

    private void initModel() {
        mTranscriber = new Transcriber(this);
        if (mTranscriber.isModelMissing()) Components.openSetup(this);
        mTranscriber.loadModel();
        mTranscriber.setListener(new Transcriber.Listener() {
            @Override
            public void onUpdateReceived(TranscriptionStatus status, String detail) {
                onTranscriberUpdate(status, detail);
            }

            @Override
            public void onResultReceived(String transcript) {
                String result = transcript.trim();
                if (!result.isEmpty()) runOnUiThread(() -> sendResult(result));
            }
        });
    }

    private void onTranscriberUpdate(TranscriptionStatus status, String detail) {
        if (status == TranscriptionStatus.EMPTY_TRANSCRIPTION) {
            showStatus(getString(R.string.error_no_input), true);
            return;
        }
        if (status.isProblem) showStatus(Labels.problem(this, status, detail), true);
    }

    private void showStatus(String message, boolean problem) {
        runOnUiThread(() -> {
            tvStatus.setText(message);
            tvStatus.setTextColor(getColor(problem ? R.color.ime_error : R.color.ime_on_key_dim));
        });
    }

    private void sendResult(String result) {
        Intent sendResultIntent = new Intent();
        ArrayList<String> results = new ArrayList<>();
        results.add(result);
        sendResultIntent.putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, results);
        sendResultIntent.putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, new float[] {1.0f});
        setResult(RESULT_OK, sendResultIntent);
        Log.i(TAG, "Returned a result");
        finish();
    }

    private void cancel() {
        setResult(RESULT_CANCELED);
        finish();
    }

    @Override
    public void onDestroy() {
        mRecorder.setListener(null);
        if (mRecorder.isInProgress()) mRecorder.stop();
        mRecorder.release();
        if (mTranscriber != null) {
            mTranscriber.stop();
            mTranscriber.unloadModel();
            mTranscriber = null;
        }
        super.onDestroy();
    }
}
