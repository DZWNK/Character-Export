package com.dzwnk.exporter;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
        choice.addActionListener(e -> render());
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
        choice.removeAllItems();
        String[] choices;
        switch ((String) view.getSelectedItem())
        {
            case "Next steps": choices = Planner.GOALS; break;
            case "Activities": choices = Planner.TRIPS; break;
            case "Quest prep": choices = Planner.QUESTS; break;
            case "Gear": choices = Planner.BONUSES; break;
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
            latest = null;
            failed = false;
            current = false;
            updateStamp();
            filter.setText("");
            output.setText("");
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
            .append(latest.bankObserved ? "\nBank observed" : "\nBank not observed");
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

    void render()
    {
        if (updating || !isVisible()) return;
        String tab = (String) view.getSelectedItem();
        String selection = (String) choice.getSelectedItem();
        runs.setVisible(tab.equals("Activities"));
        boolean search = tab.equals("Find items") || tab.equals("Diaries") || "Quest log".equals(selection)
            || "Diary cape".equals(selection);
        filter.setVisible(search);
        units.setVisible(search || runs.isVisible());
        units.setText(search ? "Filter by name" : "Gold smelting".equals(selection) ? "Bars to smelt" : "Trips to pack");
        String report = tab.equals("Latest items") ? latestItems() : planner == null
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
