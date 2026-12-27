package com.dzwnk.exporter;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Accessed only on the ordered writer. Never merge observations from different captures. */
final class PlannerCache
{
    static final String FILE = "planner_snapshot.json";
    private static final int LIMIT = 4 * 1024 * 1024;
    private final Path directory;
    private final String player;
    private final Set<String> enabled;
    private final boolean history;
    private final Gson gson;
    private PlannerSnapshot last;
    private PlannerSnapshot baseline;

    PlannerCache(Path directory, String player, Set<String> enabled, boolean history, Gson gson)
    {
        this.directory = directory;
        this.player = player;
        this.enabled = Set.copyOf(enabled);
        this.history = history;
        this.gson = gson;
    }

    private boolean available()
    {
        return enabled.containsAll(Set.of("holdings", "bank", "inventory", "equipment"));
    }

    PlannerSnapshot accept(PlannerSnapshot observed)
    {
        if (!available() || !observed.standard) return observed;
        if (!observed.complete) return last == null ? observed : last;
        observed.changes = observed.details.changes(last, observed);
        if (baseline == null) baseline = observed;
        else observed.sinceLogin = observed.details.changes(baseline, observed);
        last = observed;
        if (history) PlannerHistory.update(directory, observed, gson);
        try
        {
            JsonObject document = new JsonObject();
            document.addProperty("version", 1);
            document.addProperty("player", player);
            document.addProperty("captured_at", observed.time.toString());
            document.add("plan", gson.toJsonTree(observed));
            SnapshotFiles.replace(directory.resolve(FILE), gson.toJson(document) + "\n");
        }
        catch (IOException | RuntimeException ex)
        {
            observed.memoryOnly = true;
        }
        return observed;
    }

    PlannerSnapshot restore()
    {
        if (!available()) return null;
        Path file = directory.resolve(FILE);
        try
        {
            if (!Files.isRegularFile(file) || Files.size(file) > LIMIT) return null;
            JsonObject document = gson.fromJson(Files.readString(file), JsonObject.class);
            if (document.get("version").getAsInt() != 1 || !player.equals(document.get("player").getAsString()))
                return null;
            Instant saved = Instant.parse(document.get("captured_at").getAsString());
            if (saved.isAfter(Instant.now())) return null;
            JsonObject data = document.getAsJsonObject("plan");
            PlannerSnapshot s = gson.fromJson(data, PlannerSnapshot.class);
            if (!s.complete || !s.standard || !data.equals(gson.toJsonTree(s))) return null;
            s.time = saved;
            // Gson reconstructs interface maps without the case-insensitive comparator.
            Map<String, PlannerSnapshot.Stock> items = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            items.putAll(s.items);
            if (items.size() != s.items.size()) return null;
            s.items = items;
            for (var stock : items.values())
                if (stock.bank < 0 || stock.bag < 0 || stock.worn < 0 || stock.total() <= 0) return null;
            for (var item : s.gear)
                if (item.bonus.length != 4 || !items.containsKey(item.name)) return null;
            if (s.diaries.contains(null) || s.quests.containsValue(null) || s.xp.containsValue(null)
                || s.levels.containsValue(null) || s.vault.containsValue(null) || s.alchemy.containsValue(null)
                || !items.keySet().containsAll(s.alchemy.keySet())) return null;
            if (!s.levels.keySet().equals(s.xp.keySet()) || !s.levels.isEmpty()
                && !s.levels.keySet().containsAll(Set.of("Herblore", "Smithing", "Prayer", "Ranged",
                    "Agility", "Construction", "Farming", "Hunter", "Mining", "Woodcutting"))) return null;
            if (!enabled.contains("character"))
            {
                s.levels.clear();
                s.xp.clear();
                s.points = 0;
            }
            if (!enabled.contains("quests")) s.quests.clear();
            if (!enabled.contains("diaries"))
            {
                s.diaries.clear();
                s.tiers = -1;
                s.lumbridgeElite = false;
            }
            if (!enabled.contains("seed_vault"))
            {
                s.vault.clear();
                s.vaultObserved = false;
            }
            if (!enabled.contains("collection_log")) s.collection = null;
            if (history) PlannerHistory.restore(directory, s, gson);
            baseline = s;
            last = s;
            return s;
        }
        catch (IOException | RuntimeException ex)
        {
            // Missing or invalid data must never break ordinary exports or imply empty possessions.
            return null;
        }
    }
}
