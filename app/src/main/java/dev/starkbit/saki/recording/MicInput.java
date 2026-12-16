package dev.starkbit.saki.recording;

import android.Manifest;
import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import androidx.annotation.RequiresPermission;

final class MicInput implements AudioInput {
    private final AudioRecord audioRecord;
    private final AudioManager audioManager;

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    MicInput(Context context, boolean bluetooth, int sampleRate, int bufferSize) {
        audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (bluetooth) {
            audioManager.startBluetoothSco();
            audioManager.setBluetoothScoOn(true);
        }
        AudioRecord.Builder builder = new AudioRecord.Builder();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setContext(context);
        audioRecord = builder.setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(new AudioFormat.Builder()
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .build())
                .setBufferSizeInBytes(bufferSize)
                .build();
        audioRecord.startRecording();
    }

    @Override
    public int read(byte[] buffer, int length) {
        return audioRecord.read(buffer, 0, length);
    }

    @Override
    public void close() {
        audioRecord.stop();
        audioRecord.release();
        audioManager.stopBluetoothSco();
        audioManager.setBluetoothScoOn(false);
    }
}
