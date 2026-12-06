package dev.starkbit.saki.dictionary;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;
import dev.starkbit.saki.R;
import dev.starkbit.saki.prefs.DictionaryEntry;
import dev.starkbit.saki.prefs.Prefs;
import dev.starkbit.saki.ui.ThemeUtils;
import java.util.ArrayList;
import java.util.List;

public class DictionaryActivity extends AppCompatActivity {
    private Prefs prefs;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dictionary);
        ThemeUtils.setStatusBarAppearance(this);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        prefs = Prefs.of(this);
        list = findViewById(R.id.list_dictionary);
        for (DictionaryEntry entry : prefs.dictionary()) addRow(entry);
        findViewById(R.id.btn_dictionary_add).setOnClickListener(v -> addRow(new DictionaryEntry("", ""))
                .findViewById(R.id.edit_dictionary_spoken)
                .requestFocus());
    }

    private View addRow(DictionaryEntry entry) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_dictionary_entry, list, false);
        EditText spoken = row.findViewById(R.id.edit_dictionary_spoken);
        EditText written = row.findViewById(R.id.edit_dictionary_written);
        spoken.setText(entry.spoken());
        written.setText(entry.written());
        TextWatcher saveOnEdit = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                save();
            }
        };
        spoken.addTextChangedListener(saveOnEdit);
        written.addTextChangedListener(saveOnEdit);
        row.findViewById(R.id.btn_dictionary_delete).setOnClickListener(v -> {
            list.removeView(row);
            save();
        });
        list.addView(row);
        return row;
    }

    private void save() {
        List<DictionaryEntry> entries = new ArrayList<>();
        for (int i = 0; i < list.getChildCount(); i++) {
            View row = list.getChildAt(i);
            String spoken = ((EditText) row.findViewById(R.id.edit_dictionary_spoken))
                    .getText()
                    .toString();
            String written = ((EditText) row.findViewById(R.id.edit_dictionary_written))
                    .getText()
                    .toString();
            if (!spoken.isEmpty() || !written.isEmpty()) entries.add(new DictionaryEntry(spoken, written));
        }
        prefs.setDictionary(entries);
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
