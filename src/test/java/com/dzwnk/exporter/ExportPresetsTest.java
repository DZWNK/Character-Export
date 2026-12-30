package com.dzwnk.exporter;

import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import net.runelite.client.config.ConfigItem;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static com.dzwnk.exporter.ExportPresets.*;
import static org.junit.Assert.*;

public class ExportPresetsTest
{
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private final Map<String, String> settings = new HashMap<>();
    private long profile = 1;
    private String failOnce;
    private final Store store = new Store()
    {
        public long profile() { return profile; }
        public void restoreDefaults() { settings.keySet().removeIf(key -> key.startsWith("export") || key.equals("debugLogging")); }
        public String read(String key) { return settings.get(key); }
        public void write(String key, String value)
        {
            if (key.equals(failOnce))
            {
                failOnce = null;
                throw new IllegalStateException("Unavailable");
            }
            settings.put(key, value);
        }
    };
    private final CharacterStateExporterConfig config = (CharacterStateExporterConfig) Proxy.newProxyInstance(
        getClass().getClassLoader(), new Class<?>[]{CharacterStateExporterConfig.class},
        (proxy, method, args) -> method.getName().equals("exportFrequency") ? ExportFrequency.MANUAL :
            Boolean.parseBoolean(settings.getOrDefault(method.getName(), "true")));
    private final ExportPresets presets = new ExportPresets(store, config);

    @Test
    public void allowlistMatchesCoreFilesAndIgnoresOtherSwitches() throws Exception
    {
        Set<String> keys = new java.util.HashSet<>();
        for (Source s : Source.values())
        {
            ConfigItem item = CharacterStateExporterConfig.class.getMethod(s.key).getAnnotation(ConfigItem.class);
            assertEquals(s.key, item.keyName());
            assertEquals(s.label, item.name());
            keys.add(s.name().toLowerCase(java.util.Locale.ROOT));
        }
        assertEquals(Set.of(CharacterStateExporterPanel.DATASET_KEYS), keys);
        Preview progress = presets.preview(Choice.PROGRESS);
        assertEquals(5, progress.after.size());
        assertTrue(settings.isEmpty());
        presets.apply(progress);
        assertEquals(8, settings.size());
        assertEquals(progress.after, presets.preview(Choice.ITEMS).before);
        presets.apply(presets.preview(Choice.ITEMS));
        assertEquals(8, presets.preview(Choice.ALL).before.size());
        assertEquals(13, settings.size());
        for (Source source : Source.values()) assertTrue(settings.containsKey(source.key));
        presets.apply(presets.preview(Choice.ALL));
        assertEquals(13, presets.preview(Choice.ALL).before.size());
    }

    @Test
    public void undoAndCustomSurviveOnlyInTheirIntendedScope()
    {
        settings.put("exportBank", "false");
        Preview save = presets.preview(Choice.SAVE);
        assertNull(presets.preview(Choice.CUSTOM));
        presets.apply(save);
        presets.apply(presets.preview(Choice.PROGRESS));
        Preview undo = presets.preview(Choice.UNDO);
        assertEquals(save.before, undo.after);
        presets.apply(undo);
        assertNull(presets.preview(Choice.UNDO));
        assertEquals(save.before, presets.preview(Choice.ALL).before);
        presets.apply(presets.preview(Choice.ITEMS));
        ExportPresets restarted = new ExportPresets(store, config);
        assertNull(restarted.preview(Choice.UNDO));
        restarted.apply(restarted.preview(Choice.CUSTOM));
        assertEquals(save.before, restarted.preview(Choice.SAVE).before);
        settings.put(CUSTOM, "v1:NOT_A_SWITCH");
        assertNull(restarted.preview(Choice.CUSTOM));
        for (Source source : Source.values()) settings.put(source.key, "false");
        restarted.apply(restarted.preview(Choice.SAVE));
        assertTrue(restarted.preview(Choice.CUSTOM).after.isEmpty());
    }

    @Test
    public void resetRequiresConfirmationAndKeepsCustomChoices() throws Exception
    {
        settings.put("exportBank", "false");
        presets.apply(presets.preview(Choice.SAVE));
        presets.apply(presets.preview(Choice.PROGRESS));
        String custom = settings.get(CUSTOM);
        var stale = presets.prepareReset();
        profile++;
        assertEquals("Settings changed. Retry.", stale.get());
        profile--;
        SwingUtilities.invokeAndWait(() ->
        {
            ExportSetup view = new ExportSetup(presets, Runnable::run);
            view.accountChanged(true);
            click(view, "Restore defaults…");
            fits(view);
            click(view, "Back");
            assertFalse(config.exportBank());
            click(view, "Restore defaults…");
            click(view, "Reset");
            assertTrue(config.exportBank());
            assertEquals(custom, settings.get(CUSTOM));
            assertNull(presets.preview(Choice.UNDO));
        });
    }

    @Test
    public void failedApplyRestoresChangedValues()
    {
        Preview p = presets.preview(Choice.PROGRESS);
        assertTrue(presets.affectsHoldings(p));
        failOnce = "exportEquipment";
        try
        {
            presets.apply(p);
            fail("Expected a write failure");
        }
        catch (IllegalStateException expected)
        {
            assertEquals(p.before, presets.preview(Choice.ALL).before);
            assertNull(presets.preview(Choice.UNDO));
        }
    }

    @Test
    public void stalePreviewCannotOverwriteLaterEditsOrAnotherProfile()
    {
        Preview choice = presets.preview(Choice.ITEMS);
        profile++;
        presets.apply(choice);
        assertTrue(settings.isEmpty());
        profile--;
        settings.put("exportBank", "false");
        presets.apply(choice);
        assertEquals(Map.of("exportBank", "false"), settings);
        presets.apply(presets.preview(Choice.ITEMS));
        profile++;
        assertNull(presets.preview(Choice.UNDO));
        profile--;
        settings.put("exportQuests", "true");
        assertNull(presets.preview(Choice.UNDO));
    }

    private static Stream<Component> children(Container root)
    {
        return Stream.of(root.getComponents()).flatMap(c -> c instanceof Container
            ? Stream.concat(Stream.of(c), children((Container) c)) : Stream.of(c));
    }

    private static void click(Container root, String text)
    {
        children(root).filter(JButton.class::isInstance).map(JButton.class::cast)
            .filter(b -> text.equals(b.getText())).findFirst().orElseThrow().doClick(0);
    }

    private static void layout(Container root)
    {
        root.doLayout();
        for (Component c : root.getComponents())
        {
            if (!c.isVisible()) continue;
            if (c instanceof JLabel || c instanceof JButton)
            {
                assertTrue(c.toString(), c.getWidth() >= c.getPreferredSize().width || c instanceof JButton);
                assertTrue(c.toString(), c.getHeight() >= c.getPreferredSize().height);
                if (c instanceof JButton)
                {
                    JButton b = (JButton) c;
                    assertTrue(b.getText(), b.getFontMetrics(b.getFont()).stringWidth(b.getText())
                        <= b.getWidth() - b.getInsets().left - b.getInsets().right);
                }
            }
            if (c instanceof Container) layout((Container) c);
        }
    }

    private static void fits(ExportSetup setup)
    {
        setup.setSize(213, setup.getPreferredSize().height);
        layout(setup);
    }

    @Test
    public void firstRunAndPresetReviewFitNarrowSidebar() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            ExportSetup setup = new ExportSetup(presets, Runnable::run);
            setup.accountChanged(true);
            fits(setup);
            click(setup, "Choose a preset");
            fits(setup);
            click(setup, "Progress only");
            fits(setup);
            click(setup, "Back");
            click(setup, "Save as custom");
            fits(setup);
            click(setup, "Back");
            assertTrue(settings.isEmpty());
            click(setup, "Items only");
            click(setup, "Apply");
            assertEquals("false", settings.get("exportCharacter"));
        });
    }

    @Test
    public void existingFilesAndDismissalKeepGuideClosed() throws Exception
    {
        CharacterStateExporterPanel[] panel = new CharacterStateExporterPanel[1];
        Files.writeString(folder.getRoot().toPath().resolve("bank.json"), "{}");
        SwingUtilities.invokeAndWait(() ->
        {
            panel[0] = new CharacterStateExporterPanel(() -> fail("Unexpected export"));
            panel[0].installSetup(presets, Runnable::run);
            panel[0].setAccount("Example", folder.getRoot().toPath());
        });
        SwingUtilities.invokeAndWait(() ->
        {
            click(panel[0], "Setup & presets");
            click(panel[0], "Close setup");
            assertTrue(new ExportPresets(store, config).dismissed());
            panel[0].setAccount("Other", folder.getRoot().toPath().resolve("Other"));
        });
        SwingUtilities.invokeAndWait(() ->
        {
            click(panel[0], "Setup & presets");
            assertEquals(Map.of(DISMISSED, "true"), settings);
        });
    }
}
