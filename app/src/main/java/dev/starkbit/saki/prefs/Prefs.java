package dev.starkbit.saki.prefs;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public final class Prefs {
    public static final String ENGINE_WHISPER = "whisper";
    public static final String ENGINE_PARAKEET = "parakeet";
    public static final String DEFAULT_SERVER_URL = "https://api.openai.com/v1/audio/transcriptions";
    public static final String DEFAULT_SERVER_MODEL = "whisper-1";
    public static final String DEFAULT_ENDPOINT_BODY = "{\"text\": \"{{text}}\"}";
    public static final int DEFAULT_SILENCE_MS = 3000;

    private static final String BACKEND_TYPE = "backend_type";
    private static final String BACKEND_LOCAL = "local";
    private static final String BACKEND_SERVER = "openai";
    private static final String LOCAL_ENGINE = "local_engine";
    private static final String SERVER_URL = "openai_endpoint";
    private static final String SERVER_API_KEY = "openai_api_key";
    private static final String SERVER_MODEL = "openai_model";
    private static final String MODE_AUTO = "imeModeAuto";
    private static final String PAUSE_OTHER_AUDIO = "imePauseOtherAudio";
    private static final String TOOLBAR_EXPANDED = "imeToolbarExpanded";
    private static final String SEND_TARGET = "imeSendTarget";
    private static final String BLUETOOTH = "bluetooth";
    private static final String SILENCE_MS = "silenceDurationMs";
    private static final String QUICK_RECORD_ENDPOINT = "quickRecordEndpoint";
    private static final String ASK_FOR_STAR = "askForStar";
    private static final String STAR_VERSION_CODE = "versionCode";
    private static final String DICTIONARY = "dictionary";
    private static final int BACKUP_VERSION = 1;
    private static final Pattern ENDPOINT_KEY = Pattern.compile("endpoint[1-9][0-9]*_(name|url|headers|body|combine)");
    private static final Map<String, Class<?>> BACKED_UP = new LinkedHashMap<>();

    static {
        BACKED_UP.put(BACKEND_TYPE, String.class);
        BACKED_UP.put(LOCAL_ENGINE, String.class);
        BACKED_UP.put(SERVER_URL, String.class);
        BACKED_UP.put(SERVER_API_KEY, String.class);
        BACKED_UP.put(SERVER_MODEL, String.class);
        BACKED_UP.put(MODE_AUTO, Boolean.class);
        BACKED_UP.put(PAUSE_OTHER_AUDIO, Boolean.class);
        BACKED_UP.put(TOOLBAR_EXPANDED, Boolean.class);
        BACKED_UP.put(SEND_TARGET, Integer.class);
        BACKED_UP.put(BLUETOOTH, Boolean.class);
        BACKED_UP.put(SILENCE_MS, Integer.class);
        BACKED_UP.put(QUICK_RECORD_ENDPOINT, Integer.class);
        BACKED_UP.put(DICTIONARY, JSONArray.class);
    }

    public enum EndpointField {
        NAME("name", ""),
        URL("url", ""),
        HEADERS("headers", ""),
        BODY("body", DEFAULT_ENDPOINT_BODY);

        final String key;
        final String fallback;

        EndpointField(String key, String fallback) {
            this.key = key;
            this.fallback = fallback;
        }
    }

    private final SharedPreferences sp;

    public Prefs(SharedPreferences sp) {
        this.sp = sp;
    }

    public static Prefs of(Context context) {
        return new Prefs(PreferenceManager.getDefaultSharedPreferences(context));
    }

    public boolean useServer() {
        return BACKEND_SERVER.equals(sp.getString(BACKEND_TYPE, BACKEND_LOCAL));
    }

    public void setUseServer(boolean server) {
        putString(BACKEND_TYPE, server ? BACKEND_SERVER : BACKEND_LOCAL);
    }

    public String localEngine() {
        return sp.getString(LOCAL_ENGINE, ENGINE_WHISPER);
    }

    public void setLocal(String engine) {
        sp.edit()
                .putString(BACKEND_TYPE, BACKEND_LOCAL)
                .putString(LOCAL_ENGINE, engine)
                .apply();
    }

    public String serverUrl() {
        return sp.getString(SERVER_URL, DEFAULT_SERVER_URL);
    }

    public String serverApiKey() {
        return sp.getString(SERVER_API_KEY, "");
    }

    public String serverModel() {
        return sp.getString(SERVER_MODEL, DEFAULT_SERVER_MODEL);
    }

    public void setServer(String url, String apiKey, String model) {
        sp.edit()
                .putString(SERVER_URL, url)
                .putString(SERVER_API_KEY, apiKey)
                .putString(SERVER_MODEL, model)
                .apply();
    }

    public boolean modeAuto() {
        return sp.getBoolean(MODE_AUTO, false);
    }

    public void setModeAuto(boolean on) {
        putBoolean(MODE_AUTO, on);
    }

    public boolean pauseOtherAudio() {
        return sp.getBoolean(PAUSE_OTHER_AUDIO, false);
    }

    public void setPauseOtherAudio(boolean on) {
        putBoolean(PAUSE_OTHER_AUDIO, on);
    }

    public boolean toolbarExpanded() {
        return sp.getBoolean(TOOLBAR_EXPANDED, true);
    }

    public void setToolbarExpanded(boolean on) {
        putBoolean(TOOLBAR_EXPANDED, on);
    }

    public int sendTarget() {
        return sp.getInt(SEND_TARGET, 0);
    }

    public void setSendTarget(int endpoint) {
        putInt(SEND_TARGET, endpoint);
    }

    public boolean bluetooth() {
        return sp.getBoolean(BLUETOOTH, false);
    }

    public void setBluetooth(boolean on) {
        putBoolean(BLUETOOTH, on);
    }

    public int silenceMs() {
        return sp.getInt(SILENCE_MS, DEFAULT_SILENCE_MS);
    }

    public void setSilenceMs(int ms) {
        putInt(SILENCE_MS, ms);
    }

    public int quickRecordEndpoint() {
        return sp.getInt(QUICK_RECORD_ENDPOINT, 1);
    }

    public void setQuickRecordEndpoint(int endpoint) {
        putInt(QUICK_RECORD_ENDPOINT, endpoint);
    }

    public int widgetEndpoint(int widgetId) {
        return sp.getInt(widgetKey(widgetId), 0);
    }

    public void setWidgetEndpoint(int widgetId, int endpoint) {
        putInt(widgetKey(widgetId), endpoint);
    }

    public void forgetWidgets(int[] widgetIds) {
        SharedPreferences.Editor e = sp.edit();
        for (int id : widgetIds) e.remove(widgetKey(id));
        e.apply();
    }

    public String endpointText(int index, EndpointField field) {
        return sp.getString(endpointKey(index, field.key), field.fallback);
    }

    public void setEndpointText(int index, EndpointField field, String value) {
        putString(endpointKey(index, field.key), value);
    }

    public boolean endpointCombine(int index) {
        return sp.getBoolean(endpointKey(index, "combine"), true);
    }

    public void setEndpointCombine(int index, boolean on) {
        putBoolean(endpointKey(index, "combine"), on);
    }

    public boolean askForStar() {
        return sp.getBoolean(ASK_FOR_STAR, true);
    }

    public void setAskForStar(boolean ask) {
        putBoolean(ASK_FOR_STAR, ask);
    }

    public boolean starVersionIsOlderThan(int versionCode) {
        return sp.contains(STAR_VERSION_CODE) && sp.getInt(STAR_VERSION_CODE, 0) < versionCode;
    }

    public void setStarVersion(int versionCode) {
        putInt(STAR_VERSION_CODE, versionCode);
    }

    public List<DictionaryEntry> dictionary() {
        List<DictionaryEntry> entries = new ArrayList<>();
        try {
            JSONArray stored = new JSONArray(sp.getString(DICTIONARY, "[]"));
            for (int i = 0; i < stored.length(); i++) {
                JSONObject entry = stored.getJSONObject(i);
                entries.add(new DictionaryEntry(entry.optString("spoken"), entry.optString("written")));
            }
        } catch (JSONException e) {
            return entries;
        }
        return entries;
    }

    public void setDictionary(List<DictionaryEntry> entries) {
        JSONArray stored = new JSONArray();
        try {
            for (DictionaryEntry entry : entries) {
                stored.put(new JSONObject().put("spoken", entry.spoken()).put("written", entry.written()));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        putString(DICTIONARY, stored.toString());
    }

    public String exportSettings() {
        JSONObject settings = new JSONObject();
        try {
            for (String key : BACKED_UP.keySet()) {
                if (sp.contains(key))
                    settings.put(
                            key,
                            DICTIONARY.equals(key)
                                    ? dictionaryJson()
                                    : sp.getAll().get(key));
            }
            for (Map.Entry<String, ?> entry : sp.getAll().entrySet()) {
                if (ENDPOINT_KEY.matcher(entry.getKey()).matches()) settings.put(entry.getKey(), entry.getValue());
            }
            return new JSONObject()
                    .put("version", BACKUP_VERSION)
                    .put("settings", settings)
                    .toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public void importSettings(String backup) throws JSONException {
        JSONObject root = new JSONObject(backup);
        if (root.optInt("version") != BACKUP_VERSION) throw new JSONException("unknown version");
        JSONObject settings = root.getJSONObject("settings");
        SharedPreferences.Editor e = sp.edit();
        for (String key : sp.getAll().keySet()) {
            if (isBackedUp(key)) e.remove(key);
        }
        for (Iterator<String> keys = settings.keys(); keys.hasNext(); ) {
            String key = keys.next();
            if (!isBackedUp(key)) continue;
            Object value = settings.get(key);
            if (!expectedType(key).isInstance(value)) throw new JSONException(key + " has the wrong type");
            put(e, key, value);
        }
        e.apply();
    }

    private static void put(SharedPreferences.Editor e, String key, Object value) throws JSONException {
        if (value instanceof Boolean) {
            e.putBoolean(key, (Boolean) value);
            return;
        }
        if (value instanceof Integer) {
            e.putInt(key, (Integer) value);
            return;
        }
        if (value instanceof JSONArray) {
            e.putString(key, checkedDictionary((JSONArray) value));
            return;
        }
        e.putString(key, (String) value);
    }

    private static boolean isBackedUp(String key) {
        return BACKED_UP.containsKey(key) || ENDPOINT_KEY.matcher(key).matches();
    }

    private static Class<?> expectedType(String key) {
        if (BACKED_UP.containsKey(key)) return BACKED_UP.get(key);
        return key.endsWith("_combine") ? Boolean.class : String.class;
    }

    private JSONArray dictionaryJson() throws JSONException {
        return new JSONArray(sp.getString(DICTIONARY, "[]"));
    }

    private static String checkedDictionary(JSONArray entries) throws JSONException {
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.getJSONObject(i);
            entry.getString("spoken");
            entry.getString("written");
        }
        return entries.toString();
    }

    private static String widgetKey(int widgetId) {
        return "quickRecordWidget_" + widgetId;
    }

    private static String endpointKey(int index, String field) {
        return "endpoint" + index + "_" + field;
    }

    private void putString(String key, String value) {
        sp.edit().putString(key, value).apply();
    }

    private void putBoolean(String key, boolean value) {
        sp.edit().putBoolean(key, value).apply();
    }

    private void putInt(String key, int value) {
        sp.edit().putInt(key, value).apply();
    }
}
