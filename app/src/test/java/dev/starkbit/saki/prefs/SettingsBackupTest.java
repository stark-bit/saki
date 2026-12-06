package dev.starkbit.saki.prefs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

public class SettingsBackupTest {
    private final FakeSharedPreferences fromSp = new FakeSharedPreferences();
    private final Prefs from = new Prefs(fromSp);
    private final FakeSharedPreferences toSp = new FakeSharedPreferences();
    private final Prefs to = new Prefs(toSp);

    @Test
    public void everySettingSurvivesTheRoundTrip() throws JSONException {
        from.setServer("https://example.org/v1", "key \"1\"", "m");
        from.setModeAuto(true);
        from.setPauseOtherAudio(true);
        from.setToolbarExpanded(false);
        from.setSendTarget(2);
        from.setBluetooth(true);
        from.setSilenceMs(1500);
        from.setQuickRecordEndpoint(2);
        from.setEndpointText(2, Prefs.EndpointField.HEADERS, "Authorization: Bearer x");
        from.setEndpointCombine(1, false);
        from.setDictionary(Arrays.asList(new DictionaryEntry("dash", "-"), new DictionaryEntry("one ", "1")));

        to.importSettings(from.exportSettings());

        assertEquals(fromSp.getAll(), toSp.getAll());
    }

    @Test
    public void importReplacesSettingsButKeepsWidgetsAndTheStarPrompt() throws JSONException {
        to.setBluetooth(true);
        to.setEndpointText(1, Prefs.EndpointField.URL, "https://old");
        to.setWidgetEndpoint(7, 2);
        to.setAskForStar(false);

        to.importSettings(from.exportSettings());

        assertFalse(to.bluetooth());
        assertEquals("", to.endpointText(1, Prefs.EndpointField.URL));
        assertEquals(2, to.widgetEndpoint(7));
        assertFalse(to.askForStar());
    }

    @Test
    public void exportLeavesOutWidgetsAndTheStarPrompt() throws JSONException {
        from.setWidgetEndpoint(7, 2);
        from.setAskForStar(false);
        from.setStarVersion(5);
        JSONObject settings = new JSONObject(from.exportSettings()).getJSONObject("settings");
        assertEquals(0, settings.length());
    }

    @Test
    public void theDictionaryIsExportedAsAList() throws JSONException {
        from.setDictionary(Collections.singletonList(new DictionaryEntry("dash", "-")));
        JSONObject settings = new JSONObject(from.exportSettings()).getJSONObject("settings");
        assertEquals("-", settings.getJSONArray("dictionary").getJSONObject(0).getString("written"));
    }

    @Test
    public void aBadFileChangesNothing() {
        to.setBluetooth(true);
        for (String bad : new String[] {
            "not json",
            "{\"settings\": {}}",
            "{\"version\": 2, \"settings\": {}}",
            "{\"version\": 1}",
            "{\"version\": 1, \"settings\": {\"bluetooth\": \"yes\"}}",
            "{\"version\": 1, \"settings\": {\"silenceDurationMs\": 1.5}}",
            "{\"version\": 1, \"settings\": {\"endpoint1_combine\": \"no\"}}",
            "{\"version\": 1, \"settings\": {\"dictionary\": [{\"spoken\": \"a\"}]}}",
        }) {
            assertThrows(bad, JSONException.class, () -> to.importSettings(bad));
            assertTrue(bad, to.bluetooth());
        }
    }

    @Test
    public void unknownKeysAreIgnored() throws JSONException {
        to.importSettings("{\"version\": 1, \"settings\": {\"askForStar\": false, \"later\": 1, \"bluetooth\": true}}");
        assertTrue(to.askForStar());
        assertTrue(to.bluetooth());
        assertFalse(toSp.contains("later"));
    }
}
