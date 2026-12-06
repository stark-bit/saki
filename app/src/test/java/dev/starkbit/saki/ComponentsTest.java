package dev.starkbit.saki;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import dev.starkbit.saki.ui.Components;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ComponentsTest {
    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private static final String PACKAGE = "dev.starkbit.saki";

    private static final String[][] ROLES_ANDROID_STORES = {
        {"android.intent.category.LAUNCHER", "launcher icon"},
        {"android.view.InputMethod", "enabled keyboard"},
        {"android.speech.RecognitionService", "system voice input"},
        {"android.speech.action.RECOGNIZE_SPEECH", "default speech recognizer activity"},
        {"android.intent.action.ASSIST", "digital assistant"},
        {"android.appwidget.action.APPWIDGET_UPDATE", "placed widgets"},
    };
    private static final File RELEASED = new File("../config/released-components.txt");
    private static final File NEXT_RELEASE = new File("build/released-components.txt");

    private static final Map<String, String> declared = new HashMap<>();
    private static final Set<String> stored = new TreeSet<>();
    private static Document manifest;

    @BeforeClass
    public static void readManifest() throws Exception {
        manifest = parse(new File("src/main/AndroidManifest.xml"));
        for (String tag : new String[] {"activity", "activity-alias", "service", "receiver"}) {
            NodeList nodes = manifest.getElementsByTagName(tag);
            for (int i = 0; i < nodes.getLength(); i++) {
                Element component = (Element) nodes.item(i);
                String name = resolve(component.getAttributeNS(ANDROID, "name"));
                declared.put(name, tag);
                collectStored(component, name);
            }
        }
    }

    private static void collectStored(Element component, String name) {
        NodeList filters = component.getElementsByTagName("*");
        for (int i = 0; i < filters.getLength(); i++) {
            String value = ((Element) filters.item(i)).getAttributeNS(ANDROID, "name");
            for (String[] role : ROLES_ANDROID_STORES) {
                if (role[0].equals(value)) stored.add(role[0] + " " + name);
            }
        }
    }

    @Test
    public void namesTheLastReleaseStoredAreStillDeclared() throws Exception {
        List<String> missing = new ArrayList<>();
        for (String line : Files.readAllLines(RELEASED.toPath(), StandardCharsets.UTF_8)) {
            if (!line.isEmpty() && !stored.contains(line)) missing.add(describe(line));
        }
        assertTrue(
                "The last release declared these, and Android stores them in the user's settings."
                        + " Renaming one turns that setting off after an update: the keyboard can't be"
                        + " switched to, the assistant and widgets stop working. Keep the old name declared,"
                        + " as an <activity-alias> or an empty subclass with that name."
                        + " To break them on purpose, run make release, which records the new names in "
                        + RELEASED.getName() + ": " + missing,
                missing.isEmpty());
    }

    @Test
    public void listsStoredNamesForTheNextRelease() throws Exception {
        assertEquals(
                ROLES_ANDROID_STORES.length,
                stored.stream().map(s -> s.split(" ")[0]).distinct().count());
        Files.write(NEXT_RELEASE.toPath(), stored, StandardCharsets.UTF_8);
    }

    private static String describe(String line) {
        String[] parts = line.split(" ");
        for (String[] role : ROLES_ANDROID_STORES) {
            if (role[0].equals(parts[0])) return parts[1] + " (" + role[1] + ")";
        }
        return line;
    }

    @Test
    public void everyDeclaredClassExists() {
        for (Map.Entry<String, String> e : declared.entrySet()) {
            if (!e.getValue().equals("activity-alias")) assertClassExists(e.getKey(), "the manifest");
        }
        NodeList aliases = manifest.getElementsByTagName("activity-alias");
        for (int i = 0; i < aliases.getLength(); i++) {
            String target = resolve(((Element) aliases.item(i)).getAttributeNS(ANDROID, "targetActivity"));
            assertEquals("alias target " + target + " must be a declared activity", "activity", declared.get(target));
        }
    }

    @Test
    public void componentsNamesAreDeclared() throws Exception {
        int checked = 0;
        for (Field f : Components.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || f.getType() != String.class) continue;
            String name = (String) f.get(null);
            assertTrue(
                    "Components." + f.getName() + " = " + name + " is not declared in the manifest",
                    declared.containsKey(name));
            checked++;
        }
        assertTrue(checked >= 5);
    }

    @Test
    public void resourceXmlNamesAreDeclaredActivities() throws Exception {
        File[] files = new File("src/main/res/xml").listFiles((d, n) -> n.endsWith(".xml"));
        assertTrue(files != null && files.length > 0);
        for (File file : files) {
            NodeList all = parse(file).getElementsByTagName("*");
            for (int i = 0; i < all.getLength(); i++) {
                Element el = (Element) all.item(i);
                for (String attr : new String[] {"settingsActivity", "configure"}) {
                    String value = el.getAttributeNS(ANDROID, attr);
                    if (!value.isEmpty()) {
                        assertEquals(
                                file.getName() + ": " + attr + "=" + value + " must be a declared activity",
                                "activity",
                                declared.get(resolve(value)));
                    }
                }
            }
        }
    }

    private static void assertClassExists(String name, String where) {
        try {
            Class.forName(name, false, ComponentsTest.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            fail(name + " is named in " + where + " but no such class exists");
        }
    }

    private static String resolve(String name) {
        return name.startsWith(".") ? PACKAGE + name : name;
    }

    private static Document parse(File file) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder().parse(file);
    }
}
