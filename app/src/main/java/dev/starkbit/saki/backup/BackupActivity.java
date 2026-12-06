package dev.starkbit.saki.backup;

import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import dev.starkbit.saki.R;
import dev.starkbit.saki.prefs.Prefs;
import dev.starkbit.saki.ui.ThemeUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONException;

public class BackupActivity extends AppCompatActivity {
    private static final int MAX_FILE_BYTES = 1 << 20;
    private static final String[] IMPORT_TYPES = {"application/json", "text/plain", "application/octet-stream"};

    private Prefs prefs;
    private final ActivityResultLauncher<String> exportFile =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri != null) export(uri);
            });
    private final ActivityResultLauncher<String[]> importFile =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) importFrom(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup);
        ThemeUtils.setStatusBarAppearance(this);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        prefs = Prefs.of(this);
        findViewById(R.id.btn_backup_export)
                .setOnClickListener(v -> exportFile.launch(getString(R.string.backup_file_name)));
        findViewById(R.id.btn_backup_import).setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.backup_import_confirm_title)
                .setMessage(R.string.backup_import_confirm_message)
                .setPositiveButton(R.string.backup_import_choose, (d, w) -> importFile.launch(IMPORT_TYPES))
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    }

    private void export(Uri uri) {
        try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("no output stream");
            out.write(prefs.exportSettings().getBytes(StandardCharsets.UTF_8));
            toast(R.string.backup_exported);
        } catch (IOException e) {
            toast(R.string.backup_export_failed);
        }
    }

    private void importFrom(Uri uri) {
        try {
            prefs.importSettings(read(uri));
            setResult(RESULT_OK);
            toast(R.string.backup_imported);
        } catch (IOException e) {
            toast(R.string.backup_import_unreadable);
        } catch (JSONException e) {
            toast(R.string.backup_import_invalid);
        }
    }

    private String read(Uri uri) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("no input stream");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                bytes.write(buffer, 0, n);
                if (bytes.size() > MAX_FILE_BYTES) throw new IOException("too large");
            }
            return bytes.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void toast(int message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
