package com.dzwnk.exporter;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/** A bounded local notebook. File work runs on the plugin's existing ordered writer. */
final class PlanFiles
{
    static final String FILE = "custom_plans.json";
    static final String[] COPIES = {"Skills", "Quest states", "Diary totals", "Item totals", "Progress summary"};
    private final Gson gson;
    private final Consumer<Runnable> writer;

    PlanFiles(Gson gson, Consumer<Runnable> writer)
    {
        this.gson = gson;
        this.writer = writer;
    }

    void read(Path folder, Consumer<Map<String, String>> callback)
    {
        writer.accept(() ->
        {
            Map<String, String> data = new TreeMap<>();
            try
            {
                Path file = folder.resolve(FILE);
                if (!Files.notExists(file))
                {
                    if (!Files.isRegularFile(file) || Files.size(file) > 512000) throw new IOException();
                    JsonObject doc = gson.fromJson(Files.readString(file), JsonObject.class);
                    if (doc.size() > 32) throw new IOException();
                    for (var entry : doc.entrySet())
                    {
                        String recipe = entry.getValue().getAsString();
                        if (!new CustomPlan(recipe).title.equals(entry.getKey())) throw new IOException();
                        data.put(entry.getKey(), recipe);
                    }
                }
                SwingUtilities.invokeLater(() -> callback.accept(data));
            }
            catch (IOException | RuntimeException ex)
            {
                SwingUtilities.invokeLater(() -> callback.accept(null));
            }
        });
    }

    void save(Path folder, Map<String, String> data, Consumer<Boolean> callback)
    {
        Map<String, String> copy = new TreeMap<>(data);
        writer.accept(() ->
        {
            try
            {
                String content = gson.toJson(copy);
                if (copy.size() > 32 || content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 512000)
                    throw new IOException();
                SnapshotFiles.replace(folder.resolve(FILE), content);
                SwingUtilities.invokeLater(() -> callback.accept(true));
            }
            catch (IOException | RuntimeException ex)
            {
                SwingUtilities.invokeLater(() -> callback.accept(false));
            }
        });
    }

    // Construct a fresh allowlist. Never serialize a source document or a player name here.
    String preview(PlannerSnapshot s, String category)
    {
        if (s == null || !s.complete || !s.standard) return null;
        Map<String, Object> data = new TreeMap<>();
        switch (category)
        {
            case "Skills": if (!s.levels.isEmpty()) data.put("levels", s.levels); break;
            case "Quest states": if (!s.quests.isEmpty()) data.put("quests", s.quests); break;
            case "Diary totals": if (s.tiers >= 0) data.put("complete_tiers", s.tiers); break;
            case "Item totals":
                Map<String, Long> totals = new TreeMap<>();
                s.items.forEach((name, stock) -> totals.put(name, stock.total()));
                data.put("items", totals);
                break;
            case "Progress summary":
                if (!s.xp.isEmpty())
                {
                    data.put("total_level", s.levels.values().stream().mapToInt(Integer::intValue).sum());
                    data.put("quest_points", s.points);
                }
                if (s.tiers >= 0) data.put("complete_tiers", s.tiers);
                break;
            default: return null;
        }
        if (data.isEmpty()) return null;
        data.put("alias", UUID.randomUUID().toString());
        data.put("format", "character-export-share-v1");
        return gson.toJson(data);
    }
}
