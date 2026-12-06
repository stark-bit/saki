package dev.starkbit.saki.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

public final class Components {
    public static final String TEST_SCREEN = "dev.starkbit.saki.testscreen.TestScreenActivity";
    public static final String SETUP_SCREEN = "dev.starkbit.saki.setup.SetupActivity";
    public static final String SETTINGS = "dev.starkbit.saki.settings.SettingsActivity";
    public static final String DICTIONARY = "dev.starkbit.saki.dictionary.DictionaryActivity";
    public static final String BACKUP = "dev.starkbit.saki.backup.BackupActivity";
    public static final String KEYBOARD = "dev.starkbit.saki.SakiKeyboard";
    public static final String QUICK_RECORD_WIDGET = "dev.starkbit.saki.QuickRecordWidget";

    private Components() {}

    public static Intent intent(Context context, String name) {
        return new Intent().setComponent(new ComponentName(context.getPackageName(), name));
    }

    public static void open(Context context, String name) {
        context.startActivity(intent(context, name));
    }

    public static void openSetup(Context context) {
        context.startActivity(intent(context, SETUP_SCREEN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    public static String keyboardId(Context context) {
        return context.getPackageName() + "/" + KEYBOARD;
    }
}
