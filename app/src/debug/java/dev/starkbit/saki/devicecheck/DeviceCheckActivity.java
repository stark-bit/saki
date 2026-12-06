package dev.starkbit.saki.devicecheck;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import dev.starkbit.saki.R;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;
import org.json.JSONObject;

public class DeviceCheckActivity extends Activity {
    private static final String STATE_FILE = "device_check_state.json";
    private static final String TAG = "DeviceCheckActivity";

    private int doneCount;
    private EditText field;
    private TextView done;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_device_check);
        field = findViewById(R.id.check_field);
        done = findViewById(R.id.check_done_count);
        done.setText(getString(R.string.device_check_done, doneCount));
        field.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_DONE) return false;
            doneCount++;
            done.setText(getString(R.string.device_check_done, doneCount));
            saveState();
            return true;
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                saveState();
            }
        });
        field.requestFocus();
        saveState();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        doneCount = 0;
        done.setText(getString(R.string.device_check_done, doneCount));
        field.setText("");
        field.requestFocus();
        saveState();
    }

    private void saveState() {
        File state = new File(getFilesDir(), STATE_FILE);
        File partial = new File(getFilesDir(), STATE_FILE + ".partial");
        try (FileOutputStream out = new FileOutputStream(partial)) {
            String json = new JSONObject()
                    .put("text", field.getText().toString())
                    .put("enter", doneCount)
                    .toString();
            out.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            Log.e(TAG, "Could not save the field state", e);
            return;
        }
        if (!partial.renameTo(state)) Log.e(TAG, "Could not replace " + state);
    }
}
