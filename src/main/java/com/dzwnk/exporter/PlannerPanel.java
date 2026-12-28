package com.dzwnk.exporter;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import static com.dzwnk.exporter.CharacterStateExporterPanel.*;

final class PlannerPanel extends JPanel
{
    private final JPanel body = new JPanel();
    private final JComboBox<String> view = new JComboBox<>(Planner.VIEWS);
    private final JComboBox<String> choice = new JComboBox<>();
    private final JTextField filter = new JTextField();
    private final JLabel stamp = new JLabel();
    private final JSpinner runs = new JSpinner(new SpinnerNumberModel(1, 1, 100000, 1));
    private final JLabel units = new JLabel();
    private final JTextPane output = new JTextPane();
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("yy-MM-dd HH:mm:ss")
        .withZone(ZoneId.systemDefault());
    private Planner planner;
    private PlannerSnapshot plan;
    private PlannerSnapshot latest;
    private boolean current;
    private boolean failed;
    private boolean updating;
    private final JButton action = createCenteredButton("Edit");
    private final JButton secondary = createCenteredButton("Cancel");
    private final JLabel message = label("", PARCHMENT);
    private Path folder;
    private long revision;
    private boolean editing, saving, removing, ready;
    private String preview;
    private Map<String, String> recipes = new TreeMap<>();
    PlanFiles files;
    Consumer<String> clipboard;
    Supplier<String> health = () -> "No export status yet.";

    PlannerPanel()
    {
        setLayout(new BorderLayout(0, 8));
        setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);
        add(body, BorderLayout.NORTH);
        updateStamp();
        stamp.setHorizontalAlignment(JLabel.CENTER);
        units.setForeground(CREAM);
        control(stamp, 22, "Snapshot time");
        view.setBackground(LEATHER);
        choice.setBackground(LEATHER);
        view.setForeground(CREAM);
        choice.setForeground(CREAM);
        control(view, 27, "Planner view");
        body.add(Box.createVerticalStrut(4));
        control(choice, 27, "Plan");
        control(units, 20, "Batch size");
        control(runs, 26, "Number of trips or bars");
        control(filter, 27, "Search by name");
        control(action, 26, "Plan action");
        control(secondary, 26, "Secondary action");
        control(message, 24, "Feedback");
        action.setActionCommand(null);
        secondary.setActionCommand(null);
        action.addActionListener(e -> act());
        secondary.addActionListener(e -> cancelOrRemove());
        output.setEditable(false);
        output.setBackground(new Color(37, 32, 28));
        output.setMargin(new java.awt.Insets(9, 10, 10, 10));
        output.getAccessibleContext().setAccessibleName("Plan details");
        JScrollPane scroll = new JScrollPane(output, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getAccessibleContext().setAccessibleName("Plan results");
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, BorderLayout.CENTER);
        view.addActionListener(e -> options());
        choice.addActionListener(e ->
        {
            if (updating) return;
            removing = false;
            message.setVisible(false);
            render();
        });
        runs.addChangeListener(e -> render());
        filter.setToolTipText("Filter results by name");
        filter.getDocument().addDocumentListener(new DocumentListener()
        {
            public void insertUpdate(DocumentEvent e) { render(); }
            public void removeUpdate(DocumentEvent e) { render(); }
            public void changedUpdate(DocumentEvent e) { render(); }
        });
        options();
    }

    private void control(JComponent component, int height, String name)
    {
        component.setAlignmentX(CENTER_ALIGNMENT);
        component.getAccessibleContext().setAccessibleName(name);
        component.setPreferredSize(new Dimension(192, height));
        component.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        body.add(component);
    }

    private void options()
    {
        updating = true;
        removing = false;
        message.setVisible(false);
        choice.removeAllItems();
        String[] choices;
        switch ((String) view.getSelectedItem())
        {
            case "Next steps": choices = Planner.GOALS; break;
            case "Activities": choices = Planner.TRIPS; break;
            case "Quest prep": choices = Planner.QUESTS; break;
            case "Changes": choices = new String[]{"Last export", "Session start"}; break;
            case "Gear": choices = Planner.BONUSES; break;
            case "Private copy": choices = PlanFiles.COPIES; break;
            case "My plans":
                var names = new java.util.ArrayList<>(recipes.keySet());
                names.add("New plan…");
                choices = names.toArray(new String[0]);
                break;
            default: choices = new String[0];
        }
        for (String value : choices) choice.addItem(value);
        choice.setVisible(choices.length > 0);
        filter.setText("");
        updating = false;
        render();
    }

    void clear()
    {
        SwingUtilities.invokeLater(() ->
        {
            planner = null;
            plan = null;
            preview = null;
            if ("Private copy".equals(view.getSelectedItem())) action.setEnabled(false);
            latest = null;
            failed = false;
            current = false;
            updateStamp();
            filter.setText("");
            if (!editing) output.setText("");
            render();
        });
    }

    void showSnapshot(PlannerSnapshot snapshot, PlannerSnapshot observation, boolean fresh)
    {
        plan = snapshot;
        failed = false;
        latest = observation;
        current = fresh;
        planner = new Planner(snapshot);
        updateStamp();
        render();
    }

    void publicationFailed()
    {
        current = false;
        failed = true;
        updateStamp();
        render();
    }

    void markCached()
    {
        SwingUtilities.invokeLater(() ->
        {
            current = false;
            updateStamp();
        });
    }

    private void updateStamp()
    {
        if (plan == null || !plan.complete || !plan.standard)
        {
            stamp.setText("Plan unavailable");
            stamp.setForeground(new Color(255, 151, 133));
            stamp.setToolTipText("Export with all three item sources and the bank open to create a plan.");
            return;
        }
        stamp.setForeground(current ? new Color(146, 224, 153) : PARCHMENT);
        stamp.setText((current ? "Current" : "Cached") + " · " + CLOCK.format(plan.time));
        stamp.setToolTipText(current ? "All three item sources were observed at this export."
            : "All plan totals use the last complete export. Open the bank and export to refresh.");
    }

    private String latestItems()
    {
        if (latest == null) return "Use Export All Data to read available items this login.";
        StringBuilder out = new StringBuilder("# Last full export\n").append(CLOCK.format(latest.time))
            .append("\n");
        if (latest.bankObserved) out.append("Bank observed");
        else if (latest.bankClosed && plan != null && plan.complete && plan.standard)
        {
            out.append("Bank closed — using cached data")
                .append("\nBank in plan from ").append(CLOCK.format(plan.time));
        }
        else out.append("Bank not observed");
        appendItems(out, "Inventory", latest.bagObserved, stock -> stock.bag);
        appendItems(out, "Equipment", latest.wornObserved, stock -> stock.worn);
        return out.toString();
    }

    private void appendItems(StringBuilder out, String name, boolean observed,
        java.util.function.ToLongFunction<PlannerSnapshot.Stock> count)
    {
        out.append("\n\n# ").append(name).append("\n");
        if (!observed)
        {
            out.append("Not observed");
            return;
        }
        int start = out.length();
        latest.items.forEach((item, stock) ->
        {
            long amount = count.applyAsLong(stock);
            if (amount > 0) out.append(item).append(" × ").append(amount).append('\n');
        });
        if (out.length() == start) out.append("Empty");
    }

    void refreshHealth()
    {
        if (isVisible() && "File health".equals(view.getSelectedItem()) && output.getVisibleRect().y == 0) render();
    }

    void account(Path directory)
    {
        long ticket = ++revision;
        folder = directory;
        recipes = new TreeMap<>();
        ready = saving = false;
        editor(false);
        options();
        if (directory == null || files == null) return;
        files.read(directory, data ->
        {
            if (ticket != revision || data == null) return;
            recipes = data;
            ready = true;
            if ("My plans".equals(view.getSelectedItem())) options();
        });
    }

    private void feedback(String value)
    {
        message.setText(value);
        message.setToolTipText(value);
        message.setVisible(true);
    }

    private void editor(boolean open)
    {
        editing = open;
        view.setEnabled(!open && !saving);
        choice.setEnabled(!open && !saving);
        output.setEditable(open);
        output.setForeground(CREAM);
        output.setCaretColor(CREAM);
        message.setVisible(false);
        if (open)
        {
            action.setText("Save plan");
            secondary.setText("Cancel");
            secondary.setVisible(true);
            runs.setVisible(false);
            units.setVisible(false);
            output.setText(recipes.getOrDefault((String) choice.getSelectedItem(), CustomPlan.EXAMPLE));
            output.setCaretPosition(0);
            output.requestFocusInWindow();
        }
    }

    private void act()
    {
        if (saving) return;
        if ("File health".equals(view.getSelectedItem())) { render(); return; }
        if ("Private copy".equals(view.getSelectedItem()))
        {
            if (preview == null || clipboard == null) return;
            try { clipboard.accept(preview); feedback("Copied locally"); }
            catch (RuntimeException ex) { feedback("Clipboard unavailable"); }
            return;
        }
        if (!ready) return;
        removing = false;
        if (!editing) { editor(true); return; }
        try
        {
            String draft = output.getText().strip();
            CustomPlan parsed = new CustomPlan(draft);
            String prior = (String) choice.getSelectedItem();
            if (!parsed.title.equals(prior) && recipes.containsKey(parsed.title))
            {
                feedback("Name already used");
                return;
            }
            Map<String, String> next = new TreeMap<>(recipes);
            next.remove(prior);
            next.put(parsed.title, draft);
            save(next, parsed.title);
        }
        catch (IllegalArgumentException ex) { feedback(ex.getMessage()); }
    }

    private void cancelOrRemove()
    {
        if (editing) { editor(false); render(); return; }
        if (!removing) { removing = true; secondary.setText("Confirm delete"); return; }
        Map<String, String> next = new TreeMap<>(recipes);
        next.remove((String) choice.getSelectedItem());
        save(next, null);
    }

    private void save(Map<String, String> next, String name)
    {
        if (next.size() > 32) { feedback("32 plans maximum"); return; }
        long ticket = revision;
        saving = true;
        action.setEnabled(false);
        secondary.setEnabled(false);
        view.setEnabled(false);
        choice.setEnabled(false);
        output.setEditable(false);
        files.save(folder, next, ok ->
        {
            if (ticket != revision) return;
            saving = false;
            action.setEnabled(true);
            secondary.setEnabled(true);
            if (ok)
            {
                recipes = next;
                editor(false);
                options();
                if (name != null) choice.setSelectedItem(name);
                feedback(name == null ? "Deleted" : "Saved locally");
            }
            else
            {
                output.setEditable(editing);
                view.setEnabled(!editing);
                choice.setEnabled(!editing);
                feedback("Save failed · retry");
            }
        });
    }

    void render()
    {
        if (updating || !isVisible() || editing) return;
        String tab = (String) view.getSelectedItem();
        String selection = (String) choice.getSelectedItem();
        boolean custom = tab.equals("My plans");
        boolean copy = tab.equals("Private copy");
        boolean existing = recipes.containsKey(selection == null ? "" : selection);
        action.setVisible(custom || copy || tab.equals("File health"));
        action.setText(tab.equals("File health") ? "Refresh status" : copy ? "Copy preview" : existing ? "Edit plan" : "Create plan");
        action.setEnabled(!saving && (tab.equals("File health") || copy || ready));
        secondary.setVisible(custom && existing);
        secondary.setEnabled(!saving);
        secondary.setText(removing ? "Confirm delete" : "Delete plan");
        runs.setVisible(tab.equals("Activities") || custom && existing);
        boolean search = tab.equals("Find items") || tab.equals("Diaries") || "Quest log".equals(selection)
            || "Diary cape".equals(selection);
        filter.setVisible(search);
        units.setVisible(search || runs.isVisible());
        units.setText(search ? "Filter by name" : "Gold smelting".equals(selection) ? "Bars to smelt" : "Trips to pack");
        preview = copy && files != null && selection != null ? files.preview(plan, selection) : null;
        if (copy) action.setEnabled(preview != null);
        String report = tab.equals("File health") ? health.get()
            : copy ? preview == null ? "No complete data for this selection. Enable the source and export with the bank open."
                : "# Review before copying\nOnly the JSON below is copied. No name, location or world. Rare items or stats may identify you.\n\n" + preview
            : custom ? !ready ? "Log in to load your plans. If unavailable, check custom_plans.json."
                : !existing ? CustomPlan.GUIDE : new CustomPlan(recipes.get(selection)).report(plan, (int) runs.getValue())
            : tab.equals("Latest items") ? latestItems() : planner == null
            ? "# Get started\nEnable Local holdings API in settings. Include bank, inventory and equipment.\n\nOpen the bank and click Export All Data. Include Character, Quests and Diaries for goal tracking."
            : planner.report(tab, selection, filter.getText(), (int) runs.getValue());
        if (failed) report = "# Item export failed\nCheck folder access and retry. Showing earlier data where available.\n\n" + report;
        if (plan != null && plan.memoryOnly)
            report = "# Session only\nCould not save this plan to disk.\n\n" + report;
        output.setText("");
        var doc = output.getStyledDocument();
        SimpleAttributeSet normal = new SimpleAttributeSet();
        StyleConstants.setForeground(normal, CREAM);
        SimpleAttributeSet heading = new SimpleAttributeSet();
        StyleConstants.setForeground(heading, PARCHMENT);
        StyleConstants.setBold(heading, true);
        try
        {
            for (String line : report.split("\n"))
            {
                boolean title = line.startsWith("# ");
                doc.insertString(doc.getLength(), (title ? line.substring(2) : line) + "\n", title ? heading : normal);
            }
        }
        catch (BadLocationException ex)
        {
            throw new IllegalStateException(ex);
        }
        SimpleAttributeSet spacing = new SimpleAttributeSet();
        StyleConstants.setSpaceBelow(spacing, 3f);
        doc.setParagraphAttributes(0, doc.getLength(), spacing, false);
        output.setCaretPosition(0);
        revalidate();
        repaint();
    }
}
