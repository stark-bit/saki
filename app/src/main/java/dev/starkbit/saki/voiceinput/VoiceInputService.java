package dev.starkbit.saki.voiceinput;

import static android.speech.SpeechRecognizer.ERROR_AUDIO;
import static android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS;
import static android.speech.SpeechRecognizer.ERROR_NETWORK;
import static android.speech.SpeechRecognizer.ERROR_NO_MATCH;
import static android.speech.SpeechRecognizer.ERROR_SERVER;
import static android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT;

import android.content.Context;
import android.content.ContextParams;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.speech.RecognitionService;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Log;
import android.widget.Toast;
import androidx.core.content.ContextCompat;
import dev.starkbit.saki.R;
import dev.starkbit.saki.backend.Transcriber;
import dev.starkbit.saki.backend.TranscriptionStatus;
import dev.starkbit.saki.endpoint.EndpointSender;
import dev.starkbit.saki.prefs.Prefs;
import dev.starkbit.saki.recording.Recorder;
import dev.starkbit.saki.recording.RecorderEvent;
import dev.starkbit.saki.ui.Components;
import dev.starkbit.saki.ui.HapticFeedback;
import dev.starkbit.saki.ui.Labels;
import java.io.InputStream;
import java.util.ArrayList;

public class VoiceInputService extends RecognitionService {
    private static final String TAG = "VoiceInputService";
    private Recorder mRecorder = null;
    private Transcriber mTranscriber = null;
    private boolean recognitionCancelled = false;
    private boolean answered = false;
    private boolean sendToEndpoint = false;

    @Override
    protected void onStartListening(Intent recognizerIntent, Callback callback) {
        checkRecordPermission(callback);

        initModel(callback);

        answered = false;
        sendToEndpoint = recognizerIntent.getBooleanExtra(EndpointRequest.EXTRA_SEND_TO_ENDPOINT, false);
        mRecorder = new Recorder(recordingContext(callback));
        InputStream audioPipe = audioPipe(recognizerIntent);
        if (audioPipe != null) mRecorder.setAudioPipe(audioPipe);
        mRecorder.setListener((event, detail) -> onRecorderUpdate(event, callback));

        if (!mTranscriber.isInProgress()) {
            HapticFeedback.vibrate(this);
            startRecording();
            call(callback::beginningOfSpeech);
        }
    }

    // External: since Android 13 a caller may stream its own audio through EXTRA_AUDIO_SOURCE
    private static InputStream audioPipe(Intent recognizerIntent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null;
        ParcelFileDescriptor pipe =
                recognizerIntent.getParcelableExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, ParcelFileDescriptor.class);
        return pipe == null ? null : new ParcelFileDescriptor.AutoCloseInputStream(pipe);
    }

    private Context recordingContext(Callback callback) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this;
        // External: Android 12+ silences a background RecognitionService unless it records for its caller
        return createContext(new ContextParams.Builder()
                .setNextAttributionSource(callback.getCallingAttributionSource())
                .build());
    }

    private void onRecorderUpdate(RecorderEvent event, Callback callback) {
        switch (event) {
            case RECORDING:
                call(() -> callback.rmsChanged(10));
                break;
            case DONE:
                HapticFeedback.vibrate(this);
                call(() -> callback.rmsChanged(-20.0f));
                startTranscription();
                break;
            case TOO_SHORT:
                fail(callback, ERROR_SPEECH_TIMEOUT);
                break;
            case NO_PERMISSION:
                fail(callback, ERROR_INSUFFICIENT_PERMISSIONS);
                break;
            case FAILED:
                fail(callback, ERROR_AUDIO);
                break;
        }
    }

    private interface RemoteCall {
        void run() throws RemoteException;
    }

    private static void call(RemoteCall remoteCall) {
        try {
            remoteCall.run();
        } catch (RemoteException e) {
            throw new RuntimeException(e);
        }
    }

    private void stopRecording() {
        if (mRecorder != null && mRecorder.isInProgress()) {
            mRecorder.stop();
        }
    }

    @Override
    protected void onCancel(Callback callback) {
        Log.d(TAG, "cancel");
        stopRecording();
        deinitModel();
        recognitionCancelled = true;
    }

    @Override
    protected void onStopListening(Callback callback) {
        Log.d(TAG, "StopListening");
        stopRecording();
    }

    private void initModel(Callback callback) {
        mTranscriber = new Transcriber(this);
        if (mTranscriber.isModelMissing()) Components.openSetup(this);
        mTranscriber.loadModel();
        mTranscriber.setListener(new Transcriber.Listener() {
            @Override
            public void onUpdateReceived(TranscriptionStatus status, String detail) {
                if (status.isProblem || status == TranscriptionStatus.EMPTY_TRANSCRIPTION) {
                    Log.d(TAG, status + " " + detail);
                    fail(callback, errorFor(status));
                }
            }

            @Override
            public void onResultReceived(String transcript) {
                String result = transcript == null ? "" : transcript.trim();
                if (result.isEmpty()) {
                    fail(callback, ERROR_NO_MATCH);
                    return;
                }
                Log.d(TAG, result);
                if (sendToEndpoint) sendThenDeliver(callback, result);
                else call(() -> deliver(callback, result, Bundle.EMPTY));
            }
        });
    }

    static int errorFor(TranscriptionStatus status) {
        switch (status) {
            case NETWORK_ERROR:
                return ERROR_NETWORK;
            case SERVER_REJECTED:
            case SERVER_NOT_SET_UP:
            case MODEL_FAILED:
            case MODEL_NOT_LOADED:
            case TIMED_OUT:
            case FAILED:
                return ERROR_SERVER;
            case NO_AUDIO:
            case TOO_SHORT:
                return ERROR_SPEECH_TIMEOUT;
            default:
                return ERROR_NO_MATCH;
        }
    }

    private synchronized boolean claimAnswer() {
        if (answered) return false;
        answered = true;
        return true;
    }

    private void fail(Callback callback, int error) {
        if (!claimAnswer()) return;
        deinitModel();
        call(() -> callback.error(error));
    }

    private void sendThenDeliver(Callback callback, String text) {
        EndpointSender.Endpoint endpoint = EndpointRequest.target(Prefs.of(this));
        if (endpoint == null) {
            Bundle outcome = EndpointRequest.outcome(false, getString(R.string.endpoint_none_configured));
            call(() -> deliver(callback, text, outcome));
            return;
        }
        String name = Labels.endpoint(this, endpoint);
        EndpointSender.post(endpoint, name, text, (sentTo, sentText, failure) -> {
            Bundle outcome = failure == null
                    ? EndpointRequest.outcome(true, getString(R.string.endpoint_sent, name))
                    : EndpointRequest.outcome(false, name + ": " + Labels.sendFailure(this, failure));
            call(() -> deliver(callback, text, outcome));
        });
    }

    private void deliver(Callback callback, String result, Bundle outcome) throws RemoteException {
        if (!claimAnswer()) return;
        callback.endOfSpeech();
        deinitModel();
        Bundle results = new Bundle(outcome);
        ArrayList<String> resultList = new ArrayList<>();
        resultList.add(result);
        results.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, resultList);
        callback.results(results);
    }

    private void startRecording() {
        mRecorder.initVad();
        mRecorder.start();
        recognitionCancelled = false;
    }

    private void startTranscription() {
        if (recognitionCancelled) return;
        new Handler(Looper.getMainLooper()).post(this::showProcessingToast);
        mTranscriber.start();
        Log.d(TAG, "Start Transcription");
    }

    private void showProcessingToast() {
        Toast toast = new Toast(this);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.setText(R.string.processing);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            toast.addCallback(new Toast.Callback() {
                @Override
                public void onToastHidden() {
                    super.onToastHidden();
                    if (mTranscriber != null) toast.show();
                }
            });
        }
        toast.show();
    }

    @Override
    public void onDestroy() {
        deinitModel();
    }

    private void deinitModel() {
        if (mTranscriber != null) {
            mTranscriber.unloadModel();
            mTranscriber = null;
        }
    }

    private void checkRecordPermission(Callback callback) {
        int permission = ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO);
        if (permission != PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, getString(R.string.need_record_audio_permission));
            try {
                callback.error(ERROR_INSUFFICIENT_PERMISSIONS);
            } catch (RemoteException e) {
                throw new RuntimeException(e);
            }
        }
    }
}
