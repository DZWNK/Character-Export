/*
 * Copyright (c) 2026, DZWNK
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 */
package com.dzwnk.exporter;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

@Slf4j
class CharacterStateExporterPanel extends PluginPanel
{
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("h:mm:ss a");
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("MMM d, h:mm:ss a");
    private static final int BUTTON_WIDTH = 192;
    private static final String[] DATASET_FILES = {
        "bank.json", "potion_storage.json", "character.json", "diaries.json", "quests.json",
        "inventory.json", "equipment.json", "seed_vault.json", "combat_achievements.json", "collection_log.json", "group_storage.json", "looting_bag.json", "rune_pouch.json"
    };

    static final String[] DATASET_KEYS = {
        "bank", "potion_storage", "character", "diaries", "quests",
        "inventory", "equipment", "seed_vault", "combat_achievements", "collection_log", "group_storage", "looting_bag", "rune_pouch"
    };
    private static final String[] DATASET_LABELS = {
        "Bank", "Potion Storage", "Stats", "Diaries", "Quests",
        "Inventory", "Equipment", "Seed Vault", "Combat Tasks", "Collection Log", "Group Storage", "Looting Bag", "Rune Pouch"
    };
    private static final String[] DATASET_HINTS = {
        "Log in", "Log in", "Log in", "Log in", "Log in",
        "Log in", "Log in", "Log in", "Log in", "Log in", "Log in", "Log in", "Log in"
    };
    private static final String GROUP_HINT = "Open shared Group Ironman storage at a bank before exporting.";
    private static final String[] DATASET_READY_HINTS = {
        "Open your bank and let it load before exporting.",
        "Open Potion Storage from your bank before exporting.",
        "Export to save your levels and XP.",
        "Open a diary before exporting to include available task names.",
        "Export to save your quest progress.",
        "Export to save the items you are carrying.",
        "Export to save the gear you are wearing.",
        "Open the seed vault at the Farming Guild before exporting.",
        "Export to save your combat achievement progress.",
        "Browse collection log pages in game before exporting.",
        GROUP_HINT,
        "Open your looting bag before exporting.",
        "Export to save the runes in your pouch."
    };

    private static final Set<String> PROGRESS = Set.of("character", "quests", "diaries", "combat_achievements", "collection_log");
    // Parchment, edges and ink from the sidebar scroll.
    static final Color PARCHMENT = new Color(251, 210, 148);
    static final Color CREAM = new Color(255, 241, 211);
    private static final Color AMBER = new Color(212, 159, 85);
    private static final Color INK = new Color(57, 29, 2);
    static final Color LEATHER = new Color(87, 53, 11);
    static final Color MUTED = new Color(201, 192, 177);
    static final Color SUCCESS = new Color(126, 207, 166);
    private static final Color FAILURE = new Color(255, 157, 127);

    private enum State
    {
        WAITING, PREVIOUS, OFF, INAPPLICABLE, SAVED, CHECKED, FAILED
    }

    private static final class StatusRow
    {
        final JLabel name;
        final JLabel value;
        State state = State.WAITING;

        StatusRow(JLabel name, JLabel value)
        {
            this.name = name;
            this.value = value;
        }

        void show(State next, String text, String hint)
        {
            state = next;
            value.setText(text);
            value.setForeground(next == State.FAILED ? FAILURE :
                next == State.SAVED || next == State.CHECKED ? SUCCESS : MUTED);
            value.setToolTipText(hint);
            name.setToolTipText(hint);
            ((JPanel) value.getParent()).setToolTipText(hint);
        }
    }

    private final Map<String, StatusRow> statusRows = new LinkedHashMap<>();
    private final Map<String, String> datasetFiles = new LinkedHashMap<>();
    private ExportSetup setup;
    private final JLabel accountLabel = label("Not logged in", MUTED);
    private final JLabel scheduleLabel = label("Manual only", MUTED);
    private final JLabel manualHint = label("Use Export All Data to refresh", PARCHMENT);
    private final JLabel summary = label("Log in to export", MUTED);
    private final JLabel extrasLabel = label("", MUTED);
    private final JLabel storageHint = label("Previous = older file", MUTED);
    private final JLabel health = label("", MUTED);
    private final JButton exportOne = createCenteredButton("Export one file…");
    private final JLabel holdingsLabel = label("", MUTED);
    private final JPanel extraRows = column();
    private Map<String, String> displayedExtras;
    private final JComboBox<String> fileDropdown;
    private boolean groupIronman;
    private boolean exporting;
    private volatile Path currentOutputDir;
    private final Consumer<String> clipboard;
    private final CardLayout navigation = new CardLayout();
    private final JPanel pages = new JPanel(navigation);
    private final JPanel exports = new JPanel();
    final PlannerPanel planner = new PlannerPanel();
    private final JButton exportButton = createCenteredButton("Export All Data");
    private final JButton copyFolder = createCenteredButton("Copy Folder Path");
    private final JButton copyHoldings = createCenteredButton("Copy Item File Path");
    private final JButton copyFile = createCenteredButton("Copy File Path");

    CharacterStateExporterPanel(Runnable exportAllAction)
    {
        this(exportAllAction, text -> Toolkit.getDefaultToolkit().getSystemClipboard()
            .setContents(new StringSelection(text), null));
    }

    CharacterStateExporterPanel(Runnable exportAllAction, Consumer<String> clipboard)
    {
        super(false);
        this.clipboard = clipboard;
        planner.clipboard = clipboard;
        planner.health = this::healthReport;
        setLayout(new BorderLayout(0, 6));
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        exports.setLayout(new BoxLayout(exports, BoxLayout.Y_AXIS));
        exports.setOpaque(false);
        JScrollPane menu = new JScrollPane(exports, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        menu.setBorder(null);
        menu.setOpaque(false);
        menu.getViewport().setOpaque(false);
        menu.getVerticalScrollBar().setUnitIncrement(24);
        pages.setOpaque(false);
        pages.add(menu, "exports");
        pages.add(planner, "planner");
        add(header, BorderLayout.NORTH);
        add(pages, BorderLayout.CENTER);
        setBorder(new EmptyBorder(10, 6, 8, 6));
        JLabel title = label("CHARACTER EXPORT", PARCHMENT);
        title.setFont(FontManager.getRunescapeBoldFont());
        header.add(title);
        header.add(accountLabel);
        copyFolder.setToolTipText("Copy the path to this character’s local export folder.");
        copyFile.setToolTipText("Copy the path to the selected JSON file.");
        header.add(Box.createVerticalStrut(8));
        exportButton.setFont(FontManager.getRunescapeBoldFont());
        exportButton.setBackground(PARCHMENT);
        exportButton.setForeground(INK);
        exportButton.setEnabled(false);
        exportButton.setToolTipText("Save enabled sources. Open the bank first to include your bank items.");
        exportButton.addActionListener(e -> exportAllAction.run());
        header.add(exportButton);
        header.add(Box.createVerticalStrut(5));
        scheduleLabel.setVisible(false);
        JButton navigate = createCenteredButton("Open planner");
        navigate.addActionListener(e ->
        {
            boolean opening = !planner.isVisible();
            navigation.show(pages, opening ? "planner" : "exports");
            title.setText(opening ? "PLANNER" : "CHARACTER EXPORT");
            String action = opening ? "Back to exports" : "Open planner";
            navigate.setText(action);
            navigate.setActionCommand(action);
            if (opening) planner.render();
        });
        header.add(navigate);
        exports.add(scheduleLabel);
        manualHint.setVisible(false);
        manualHint.setToolTipText("Manual mode waits for you. Choose Auto in Export frequency for legacy file updates.");
        exports.add(manualHint);
        exports.add(summary);
        summary.setToolTipText("Expand Character & Progress and Items & Storage for individual results.");
        holdingsLabel.setToolTipText("The item snapshot combines your enabled bank, inventory and worn gear in holdings.json.");
        holdingsLabel.setVisible(false);

        displayExtras(Map.of());

        JPanel progress = column();
        JPanel items = column();
        for (int i = 0; i < DATASET_KEYS.length; i++)
        {
            String key = DATASET_KEYS[i];
            datasetFiles.put(key, DATASET_FILES[i]);
            JPanel group = PROGRESS.contains(key) ? progress : items;
            statusRows.put(key, addRow(group, DATASET_LABELS[i], DATASET_HINTS[i], MUTED, DATASET_HINTS[i]));
        }
        storageHint.setVisible(false);
        storageHint.setToolTipText("Hover over a file to see how to refresh it. Open the relevant storage and export again.");
        items.add(storageHint);
        items.add(holdingsLabel);
        section("Character & Progress", progress);
        section("Items & Storage", items);
        section("Additional Data", extraRows);
        JPanel tools = column();
        copyFolder.addActionListener(e -> copyPath(copyFolder, currentOutputDir));
        tools.add(copyFolder);
        tools.add(Box.createVerticalStrut(5));
        copyHoldings.addActionListener(e ->
        {
            Path dir = currentOutputDir;
            if (dir != null) copyPath(copyHoldings, dir.resolve("holdings.json"));
        });
        tools.add(copyHoldings);
        tools.add(Box.createRigidArea(new Dimension(0, 10)));

        fileDropdown = new JComboBox<>();
        fileDropdown.setName("exportFiles");
        fileDropdown.setAlignmentX(CENTER_ALIGNMENT);
        fileDropdown.setBackground(LEATHER);
        fileDropdown.setForeground(PARCHMENT);
        fileDropdown.setPrototypeDisplayValue("combat_achievements.json");
        fileDropdown.addActionListener(e ->
            fileDropdown.setToolTipText((String) fileDropdown.getSelectedItem()));
        fileDropdown.setFont(UIManager.getFont("Button.font"));
        fileDropdown.setRenderer(new DefaultListCellRenderer()
        {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus)
            {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                label.setBackground(isSelected ? PARCHMENT : LEATHER);
                label.setForeground(isSelected ? INK : PARCHMENT);
                label.setHorizontalAlignment(JLabel.CENTER);
                return label;
            }
        });
        Dimension dropdownSize = new Dimension(BUTTON_WIDTH, 30);
        fileDropdown.setPreferredSize(dropdownSize);
        fileDropdown.setMinimumSize(dropdownSize);
        fileDropdown.setMaximumSize(dropdownSize);
        fileDropdown.getAccessibleContext().setAccessibleName("Export file");
        tools.add(fileDropdown);
        tools.add(Box.createRigidArea(new Dimension(0, 6)));
        copyFile.addActionListener(e ->
        {
            Path dir = currentOutputDir;
            String file = (String) fileDropdown.getSelectedItem();
            if (dir != null && file != null)
            {
                copyPath(copyFile, dir.resolve(file));
            }
        });
        tools.add(copyFile);
        tools.add(Box.createVerticalStrut(8));
        health.setVisible(false);
        tools.add(health);
        exportOne.setVisible(false);
        exportOne.setEnabled(false);
        exportOne.setToolTipText("Save one core file. Use Export All Data for the combined item snapshot.");
        exportButton.addPropertyChangeListener("enabled", event -> exportOne.setEnabled(exportButton.isEnabled()));
        tools.add(exportOne);
        section("Files & Tools", tools);
        exports.add(Box.createVerticalGlue());
        refreshFileDropdown();
    }

    void installFileMenu(CharacterStateExporterConfig config, Consumer<String> export)
    {
        exportOne.setVisible(true);
        exportOne.addActionListener(e -> fileMenu(config, export).show(exportOne, 0, exportOne.getHeight()));
    }

    JPopupMenu fileMenu(CharacterStateExporterConfig config, Consumer<String> export)
    {
        JPopupMenu menu = new JPopupMenu();
        Path account = currentOutputDir;
        for (ExportPresets.Source source : ExportPresets.Source.values())
        {
            String key = source.name().toLowerCase(java.util.Locale.ROOT);
            if (source == ExportPresets.Source.BANK) menu.addSeparator();
            JMenuItem item = new JMenuItem(source.label);
            boolean available = source != ExportPresets.Source.GROUP_STORAGE || groupIronman;
            boolean enabled = AccountOverview.enabled(key, config);
            item.setEnabled(available && enabled);
            item.setToolTipText(!available ? "Requires Group Ironman." : !enabled
                ? "Enable this file in settings first." : "Save " + datasetFiles.get(key));
            item.addActionListener(e ->
            {
                if (account != null && account.equals(currentOutputDir) && exportOne.isEnabled()) export.accept(key);
            });
            menu.add(item);
        }
        return menu;
    }

    void installSetup(ExportPresets presets, Consumer<Runnable> betweenTicks)
    {
        setup = new ExportSetup(presets, betweenTicks);
        exports.add(setup, exports.getComponentZOrder(summary) + 1);
    }

    static JLabel label(String title, Color color)
    {
        JLabel label = new JLabel(title);
        label.setForeground(color);
        label.setAlignmentX(CENTER_ALIGNMENT);
        return label;
    }

    static JPanel column()
    {
        // Keep rows at their natural height even in a maximized RuneLite window.
        JPanel panel = new JPanel()
        {
            @Override
            public Dimension getMaximumSize()
            {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        panel.setBorder(new EmptyBorder(5, 4, 5, 4));
        panel.setAlignmentX(CENTER_ALIGNMENT);
        return panel;
    }

    private static StatusRow addRow(JPanel group, String title, String text, Color color, String hint)
    {
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(4, 1, 4, 1));
        row.setToolTipText(hint);
        JLabel name = label(title, Color.WHITE);
        name.setToolTipText(hint);
        row.add(name, BorderLayout.CENTER);
        JLabel value = label(text, color);
        value.setToolTipText(hint);
        row.add(value, BorderLayout.EAST);
        group.add(row);
        return new StatusRow(name, value);
    }

    private void section(String title, JPanel body)
    {
        exports.add(Box.createVerticalStrut(6));
        JToggleButton toggle = new JToggleButton("−  " + title, true);
        toggle.setActionCommand(title);
        toggle.setFont(FontManager.getRunescapeBoldFont());
        toggle.setForeground(CREAM);
        toggle.setBackground(LEATHER);
        toggle.setToolTipText("Show or hide " + title + ". Export settings stay the same.");
        toggle.setHorizontalAlignment(JButton.LEFT);
        toggle.setAlignmentX(CENTER_ALIGNMENT);
        toggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        toggle.setPreferredSize(new Dimension(BUTTON_WIDTH, 30));
        toggle.getAccessibleContext().setAccessibleName(title);
        toggle.addItemListener(e ->
        {
            body.setVisible(toggle.isSelected());
            toggle.setText((toggle.isSelected() ? "−  " : "+  ") + title);
            revalidate();
            repaint();
        });
        exports.add(toggle);
        exports.add(body);
    }

    static JButton createCenteredButton(String text)
    {
        JButton button = new JButton(text);
        button.setActionCommand(text);
        button.setBackground(AMBER);
        button.setForeground(INK);
        button.setAlignmentX(CENTER_ALIGNMENT);
        Dimension size = new Dimension(BUTTON_WIDTH, 30);
        button.setPreferredSize(size);
        button.setMinimumSize(size);
        button.setMaximumSize(size);
        return button;
    }

    void setAccount(String playerName, Path outputDir)
    {
        currentOutputDir = outputDir;
        SwingUtilities.invokeLater(() ->
        {
            if (!java.util.Objects.equals(currentOutputDir, outputDir)) return;
            accountLabel.setText(playerName);
            accountLabel.setToolTipText(outputDir == null ? null : outputDir.toString());
            exportButton.setEnabled(outputDir != null);
            scheduleLabel.setVisible(false);
            manualHint.setVisible(false);
            holdingsLabel.setVisible(false);
            planner.account(outputDir);
            resetRows(outputDir);
            refreshFileDropdown();
            if (setup != null) setup.accountChanged(outputDir != null && fileDropdown.getItemCount() == 0);
        });
    }

    void clearAccount()
    {
        setAccount("Not logged in", null);
    }

    private String healthReport()
    {
        if (currentOutputDir == null) return "Log in to check this character.";
        StringBuilder report = new StringBuilder("# Last results\n").append(scheduleLabel.getText()).append("\n");
        for (var entry : statusRows.entrySet())
        {
            StatusRow row = entry.getValue();
            report.append("\n# ").append(row.name.getText()).append(" · ").append(row.value.getText()).append('\n');
            String hint = row.value.getToolTipText();
            if (hint != null) report.append(hint).append('\n');
            report.append(datasetFiles.get(entry.getKey())).append('\n');
        }
        if (displayedExtras != null)
            for (OptionalDataset dataset : OptionalDataset.ALL)
                if (displayedExtras.containsKey(dataset.key))
                    report.append("\n# ").append(dataset.key.replace('_', ' ')).append('\n')
                        .append(displayedExtras.get(dataset.key)).append(" · ").append(dataset.hint).append('\n');
        return report.append("\nSaved times describe local files. A reader may still need to refresh.").toString();
    }

    private void resetRows(Path dir)
    {
        exporting = false;
        health.setVisible(false);
        displayExtras(Map.of());
        for (int i = 0; i < DATASET_KEYS.length; i++)
        {
            if (dir == null) statusRows.get(DATASET_KEYS[i]).show(State.WAITING, "Log in", "Log in to export");
            else showPreviousOrHint(DATASET_KEYS[i], "No data yet", DATASET_READY_HINTS[i]);
        }
        updateStorageHint();
        scheduleLabel.setToolTipText(null);
        summary.setVisible(true);
        summary.setForeground(MUTED);
        summary.setText(dir == null ? "Log in to export" : "No export this login");
    }

    void setGroupIronman(boolean applicable)
    {
        SwingUtilities.invokeLater(() ->
        {
            groupIronman = applicable;
            StatusRow row = statusRows.get("group_storage");
            if (row.state == State.OFF) return;
            if (!applicable || row.state == State.INAPPLICABLE)
            {
                showPreviousOrHint("group_storage", "No data yet", GROUP_HINT);
                if (!exporting) updateStorageHint();
            }
        });
    }

    private void showPreviousOrHint(String key, String fallback, String hint)
    {
        StatusRow row = statusRows.get(key);
        if ("group_storage".equals(key) && !groupIronman)
        {
            row.show(State.INAPPLICABLE, "Not applicable", "Shared storage is only available to Group Ironman accounts.");
            return;
        }
        Path dir = currentOutputDir;
        if (dir != null)
        {
            Path file = dir.resolve(datasetFiles.get(key));
            if (Files.isRegularFile(file))
            {
                try
                {
                    Instant saved = Files.getLastModifiedTime(file).toInstant();
                    row.show(State.PREVIOUS, "Previous", formatStatusTooltip(saved, "File saved") + " · " + hint);
                    return;
                }
                catch (IOException ignored)
                {
                    // The file can disappear between the directory check and the timestamp read.
                }
            }
        }
        row.show(State.WAITING, fallback, hint);
    }

    void setSchedule(String text)
    {
        SwingUtilities.invokeLater(() ->
        {
            scheduleLabel.setVisible(text != null);
            manualHint.setVisible("Manual only".equals(text) && fileDropdown.getItemCount() > 0);
            scheduleLabel.setText(text == null ? "" : text);
            if (text == null)
            {
                resetRows(currentOutputDir);
                exportButton.setEnabled(false);
            }
            else if (currentOutputDir != null && !exporting) exportButton.setEnabled(true);
        });
    }

    void setHoldingsStatus(String status)
    {
        SwingUtilities.invokeLater(() ->
        {
            holdingsLabel.setText(status == null ? "" : status);
            holdingsLabel.setVisible(status != null);
            if (!exporting) refreshFileDropdown();
        });
    }

    void setExtraStatuses(Path dir, Map<String, String> statuses)
    {
        SwingUtilities.invokeLater(() ->
        {
            if (dir.equals(currentOutputDir)) displayExtras(statuses);
        });
    }

    private void displayExtras(Map<String, String> statuses)
    {
        if (statuses.equals(displayedExtras)) return;
        displayedExtras = statuses;
        planner.refreshHealth();
        extrasLabel.setVisible(!statuses.isEmpty());
        extraRows.removeAll();
        extraRows.add(extrasLabel);
        if (statuses.isEmpty())
        {
            JLabel empty = label("No optional results yet", MUTED);
            empty.setToolTipText("Enable Account overview and any optional sources you want, then export.");
            extraRows.add(empty);
        }
        int observed = 0;
        StringBuilder text = new StringBuilder("<html>Optional account sources<br>");
        for (OptionalDataset dataset : OptionalDataset.ALL)
        {
            String status = statuses.get(dataset.key);
            if (status == null) continue;
            if ("observed".equals(status) || "partial".equals(status)) observed++;
            Color color = "failed".equals(status) ? FAILURE : "observed".equals(status) ? SUCCESS : MUTED;
            String name = dataset.key.replace('_', ' ');
            addRow(extraRows, Character.toUpperCase(name.charAt(0)) + name.substring(1),
                Character.toUpperCase(status.charAt(0)) + status.substring(1), color,
                "partial".equals(status) ? "Only some details were observed. " + dataset.hint : dataset.hint);
            text.append("<br>").append(dataset.key.replace('_', ' ')).append(" · ").append(status);
            if ("unknown".equals(status)) text.append("<br>").append(dataset.hint);
        }
        extraRows.revalidate();
        extraRows.repaint();
        extrasLabel.setText("Sources with data: " + observed + " of " + statuses.size());
        extrasLabel.setForeground(statuses.containsValue("failed") ? Color.ORANGE : ColorScheme.LIGHT_GRAY_COLOR);
        extrasLabel.setToolTipText(text.append("<br><br>Partial sources have limited coverage.</html>").toString());
    }

    void beginExport(Set<String> enabled)
    {
        beginExport(enabled, null);
    }

    void beginExport(Set<String> enabled, Set<String> requested)
    {
        SwingUtilities.invokeLater(() ->
        {
            exporting = true;
            health.setVisible(false);
            storageHint.setVisible(false);
            summary.setVisible(true);
            summary.setText("Exporting…");
            summary.setForeground(PARCHMENT);
            exportButton.setEnabled(false);
            for (int i = 0; i < DATASET_KEYS.length; i++)
            {
                String key = DATASET_KEYS[i];
                StatusRow row = statusRows.get(key);
                if (!enabled.contains(key)) row.show(State.OFF, "Off", "Disabled in Character Export settings");
                else if (requested == null || requested.contains(key) || row.state == State.OFF)
                    showPreviousOrHint(key, "No data yet", DATASET_READY_HINTS[i]);
            }
        });
    }

    void finishExport()
    {
        SwingUtilities.invokeLater(() ->
        {
            exporting = false;
            exportButton.setEnabled(currentOutputDir != null);
            refreshFileDropdown();
            updateSummary();
        });
    }

    private void updateStorageHint()
    {
        storageHint.setVisible(statusRows.entrySet().stream()
            .anyMatch(row -> !PROGRESS.contains(row.getKey()) && row.getValue().state == State.PREVIOUS));
    }

    private void updateSummary()
    {
        updateStorageHint();
        StringBuilder attention = new StringBuilder();
        int checked = 0;
        int failed = 0;
        int enabled = 0;
        for (StatusRow row : statusRows.values())
        {
            if (row.state == State.OFF || row.state == State.INAPPLICABLE) continue;
            enabled++;
            if (row.state == State.CHECKED || row.state == State.SAVED) checked++;
            if (row.state == State.FAILED) failed++;
            if (row.state != State.SAVED && row.state != State.CHECKED)
            {
                attention.append("<br>").append(row.name.getText()).append(" · ").append(row.value.getText());
            }
        }
        health.setVisible(currentOutputDir != null);
        health.setText(enabled == 0 ? "Core exports off" : failed > 0 ? "File save failed" :
            checked == enabled ? "Core files checked" : "Check file status");
        health.setForeground(failed > 0 ? FAILURE : enabled > 0 && checked == enabled ? SUCCESS : PARCHMENT);
        health.setToolTipText(attention.length() == 0 ? "Last results this login. Optional files are separate." :
            "<html>Last core results this login" + attention + "<br>Hover over each row for help.</html>");
        planner.refreshHealth();
        scheduleLabel.setToolTipText(enabled == 0 ? "No core exports enabled." :
            "<html>" + checked + " of " + enabled + " enabled core files saved or checked.<br>"
            + "Includes Character &amp; Progress and Items &amp; Storage.<br>"
            + "Older or unavailable files are listed below.</html>");
        // Keep routine counts out of the header. Only surface problems that need attention.
        summary.setVisible(failed > 0);
        if (failed == 0)
        {
            summary.setText("");
            return;
        }
        summary.setForeground(FAILURE);
        summary.setText(failed == 1 ? "1 file failed to save" : failed + " files failed to save");
    }

    void markExported(String key)
    {
        markSuccess(key, State.SAVED, "Saved");
    }

    void markChecked(String key)
    {
        markSuccess(key, State.CHECKED, "Checked");
    }

    private void markSuccess(String key, State state, String text)
    {
        Instant now = Instant.now();
        SwingUtilities.invokeLater(() ->
        {
            StatusRow row = statusRows.get(key);
            if (row != null)
            {
                row.show(state, text, formatStatusTooltip(now, text));
                if (!exporting) updateSummary();
            }
            if (!exporting) refreshFileDropdown();
        });
    }

    void markUnavailable(String key, String detail, String hint)
    {
        SwingUtilities.invokeLater(() ->
        {
            StatusRow row = statusRows.get(key);
            if (row == null || row.state == State.OFF) return;
            String status = "Open first".equals(detail) || "Open log".equals(detail) ? "No data yet" : detail;
            showPreviousOrHint(key, status, hint);
            if (!exporting) updateSummary();
        });
    }

    void markFailed(String key, String hint)
    {
        SwingUtilities.invokeLater(() ->
        {
            StatusRow row = statusRows.get(key);
            if (row != null) row.show(State.FAILED, "Failed", hint);
            if (!exporting) updateSummary();
        });
    }

    static String formatStatusTime(Instant instant)
    {
        ZonedDateTime localTime = instant.atZone(ZoneId.systemDefault());
        return localTime.toLocalTime().format(TIME_FMT);
    }

    static String formatStatusTooltip(Instant instant, String prefix)
    {
        ZonedDateTime localTime = instant.atZone(ZoneId.systemDefault());
        return prefix + " " + localTime.format(DATE_TIME_FMT);
    }

    void overviewAvailable()
    {
        SwingUtilities.invokeLater(() ->
        {
            if (!exporting) refreshFileDropdown();
        });
    }

    private void refreshFileDropdown()
    {
        Path dir = currentOutputDir;
        copyFolder.setEnabled(dir != null);
        java.util.List<String> files = new java.util.ArrayList<>();
        if (dir != null)
        {
            for (String name : DATASET_FILES)
            {
                if (Files.isRegularFile(dir.resolve(name)))
                {
                    files.add(name);
                }
            }
            for (OptionalDataset dataset : OptionalDataset.ALL)
            {
                if (Files.isRegularFile(dir.resolve(dataset.file)))
                {
                    files.add(dataset.file);
                }
            }
            for (String name : new String[]{"holdings.json", "manifest.json", AccountOverview.FILE})
            {
                if (Files.isRegularFile(dir.resolve(name)))
                {
                    files.add(name);
                }
            }
        }
        // A file update must never change the selection or dismiss an open menu.
        boolean unchanged = files.size() == fileDropdown.getItemCount();
        for (int i = 0; unchanged && i < files.size(); i++)
        {
            unchanged = files.get(i).equals(fileDropdown.getItemAt(i));
        }
        if (!unchanged)
        {
            Object selected = fileDropdown.getSelectedItem();
            fileDropdown.setModel(new javax.swing.DefaultComboBoxModel<>(files.toArray(new String[0])));
            if (files.contains(selected))
            {
                fileDropdown.setSelectedItem(selected);
            }
        }
        fileDropdown.setEnabled(!files.isEmpty());
        copyFile.setEnabled(!files.isEmpty());
        boolean hasHoldings = files.contains("holdings.json");
        copyHoldings.setEnabled(hasHoldings);
        copyHoldings.setToolTipText(hasHoldings
            ? "Copy the path to holdings.json for bank, inventory and worn gear. Check the saved time before using it."
            : "Enable Local holdings API, open your bank and click Export All Data.");
    }

    private void copyPath(JButton button, Path path)
    {
        String original = button.getActionCommand();
        try
        {
            if (path == null || !Files.exists(path))
            {
                button.setText("Unavailable");
            }
            else
            {
                clipboard.accept(path.toString());
                button.setText("Path copied");
            }
        }
        catch (IllegalStateException | UnsupportedOperationException | SecurityException ex)
        {
            button.setText("Copy failed");
            log.debug("Clipboard unavailable", ex);
        }
        Timer old = (Timer) button.getClientProperty("feedback");
        if (old != null)
        {
            old.stop();
        }
        Timer timer = new Timer(1500, e -> button.setText(original));
        timer.setRepeats(false);
        button.putClientProperty("feedback", timer);
        timer.start();
    }
}
