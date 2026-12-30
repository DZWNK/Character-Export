package com.dzwnk.exporter;

import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.FontManager;

import static com.dzwnk.exporter.CharacterStateExporterPanel.*;
import static com.dzwnk.exporter.ExportPresets.*;

/** Inline editor. Only a confirmed reset can change the export schedule. */
final class ExportSetup extends JPanel
{
    private final ExportPresets presets;
    private final Consumer<Runnable> betweenTicks;
    private final JButton toggle = createCenteredButton("Setup & presets");
    private final JPanel body = column();
    private boolean pending;

    ExportSetup(ExportPresets presets, Consumer<Runnable> betweenTicks)
    {
        this.presets = presets;
        this.betweenTicks = betweenTicks;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);
        setAlignmentX(CENTER_ALIGNMENT);
        add(Box.createVerticalStrut(5));
        add(toggle);
        add(body);
        body.setVisible(false);
        toggle.setToolTipText("Show the export guide and preview changes to core files.");
        toggle.addActionListener(e ->
        {
            if (body.isVisible())
            {
                presets.dismiss();
                close();
            }
            else home(null);
        });
    }

    @Override
    public Dimension getMaximumSize()
    {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    void accountChanged(boolean firstExport)
    {
        if (firstExport && !presets.dismissed()) home(null);
        else close();
    }

    private void close()
    {
        body.setVisible(false);
        body.removeAll();
        toggle.setText("Setup & presets");
        revalidate();
        repaint();
    }

    private void heading(String text)
    {
        JLabel title = label(text, PARCHMENT);
        title.setFont(FontManager.getRunescapeBoldFont());
        body.add(title);
    }

    private void showBody()
    {
        toggle.setText("Close setup");
        body.setVisible(true);
        revalidate();
        repaint();
    }

    private void home(String message)
    {
        body.removeAll();
        if (message != null)
        {
            body.add(label(message, CREAM));
            body.add(Box.createVerticalStrut(5));
        }
        heading("How to export");
        body.add(label("1. Choose files in settings.", MUTED));
        body.add(label("2. Want bank items?", MUTED));
        body.add(label("Open your bank and wait", MUTED));
        body.add(label("for the items to load.", MUTED));
        body.add(label("3. Click Export All Data.", MUTED));
        body.add(label("Find paths in Files & Tools.", CREAM));
        body.add(Box.createVerticalStrut(6));
        JButton choose = createCenteredButton("Choose a preset");
        choose.addActionListener(e -> choices());
        body.add(choose);
        body.add(Box.createVerticalStrut(5));
        JButton reset = createCenteredButton("Restore defaults…");
        reset.addActionListener(e -> confirmReset());
        body.add(reset);
        showBody();
    }

    private void confirmReset()
    {
        body.removeAll();
        heading("Restore this profile?");
        body.add(label(ExportFrequency.AUTOMATIC.toString(), CREAM));
        body.add(label("All 13 core files on", CREAM));
        body.add(label("API, overview, Slayer task,", MUTED));
        body.add(label("extras and debug off", MUTED));
        body.add(Box.createVerticalStrut(5));
        body.add(label("Name and world visible", CREAM));
        body.add(label("Files and custom preset", CREAM));
        body.add(label("are kept. No undo.", CREAM));
        body.add(Box.createVerticalStrut(6));
        actions("Reset", presets.prepareReset(), () -> home(null));
    }

    private void choices()
    {
        body.removeAll();
        heading("Core file presets");
        body.add(label("Preview before applying.", MUTED));
        body.add(label("Extras stay unchanged.", MUTED));
        for (Choice choice : Choice.values())
        {
            if ((choice == Choice.CUSTOM || choice == Choice.UNDO) && presets.preview(choice) == null) continue;
            JButton button = createCenteredButton(choice.label);
            button.addActionListener(e -> review(choice));
            body.add(Box.createVerticalStrut(4));
            body.add(button);
        }
        showBody();
    }

    private void review(Choice choice)
    {
        Preview preview = presets.preview(choice);
        if (preview == null)
        {
            home("Settings changed. Retry.");
            return;
        }
        body.removeAll();
        heading(choice.label);
        boolean save = choice == Choice.SAVE;
        if (save)
        {
            body.add(label(preview.saved == null ? "Save current choices?" : "Replace custom preset?", CREAM));
        }
        else if (!preview.before.equals(preview.after))
        {
            body.add(label("Changes to apply", MUTED));
            body.add(Box.createVerticalStrut(4));
        }
        boolean changed = false;
        for (Source source : Source.values())
        {
            boolean on = preview.after.contains(source);
            if (!save && on == preview.before.contains(source)) continue;
            changed = true;
            JPanel row = new JPanel(new java.awt.BorderLayout());
            row.setOpaque(false);
            row.add(label(source.label, CREAM), java.awt.BorderLayout.CENTER);
            row.add(label(on ? "On" : "Off", on ? SUCCESS : MUTED), java.awt.BorderLayout.EAST);
            body.add(row);
        }
        body.add(Box.createVerticalStrut(6));
        if (!changed) body.add(label("Already selected.", MUTED));
        if (!save && changed && presets.affectsHoldings(preview))
        {
            body.add(label("Item snapshot sources", PARCHMENT));
            body.add(label("will change too.", PARCHMENT));
            body.add(Box.createVerticalStrut(4));
        }
        actions(save ? "Save" : "Apply", changed ? () -> presets.apply(preview) : null, this::choices);
    }

    private void actions(String title, Supplier<String> operation, Runnable cancel)
    {
        JPanel actions = new JPanel(new GridLayout(1, 2, 5, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(CENTER_ALIGNMENT);
        JButton back = createCenteredButton("Back");
        back.addActionListener(e -> cancel.run());
        actions.add(back);
        if (operation != null)
        {
            JButton apply = createCenteredButton(title);
            apply.addActionListener(e ->
            {
                if (pending) return;
                pending = true;
                toggle.setEnabled(false);
                back.setEnabled(false);
                apply.setEnabled(false);
                betweenTicks.accept(() ->
                {
                    String result;
                    try
                    {
                        result = operation.get();
                    }
                    catch (RuntimeException failure)
                    {
                        result = "Check your settings.";
                    }
                    String message = result;
                    SwingUtilities.invokeLater(() ->
                    {
                        pending = false;
                        toggle.setEnabled(true);
                        if (body.isVisible()) home(message);
                    });
                });
            });
            actions.add(apply);
        }
        body.add(actions);
        showBody();
    }
}
