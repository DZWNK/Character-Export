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

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind;

// One instance per login. Only the serial writer mutates the observations.
final class AccountOverview
{
    static final String FILE = "account_overview.json";
    private static final Map<String, String> HINTS = new LinkedHashMap<>(Map.ofEntries(
        Map.entry("character", "Log in and use Export All Data."),
        Map.entry("quests", "Use Export All Data."),
        Map.entry("diaries", "Open each diary journal for named tasks."),
        Map.entry("combat_achievements", "Use Export All Data for the current task catalogue."),
        Map.entry("collection_log", "Visit each collection log page."),
        Map.entry("bank", "Open the bank and use Export All Data."),
        Map.entry("inventory", "Use Export All Data."),
        Map.entry("equipment", "Use Export All Data."),
        Map.entry("seed_vault", "Open the seed vault."),
        Map.entry("potion_storage", "Open Potion Storage."),
        Map.entry("group_storage", "Open group storage on a group ironman."),
        Map.entry("looting_bag", "Open the looting bag."),
        Map.entry("rune_pouch", "Use Export All Data."),
        Map.entry("slayer_task", "Use Export All Data on a normal world."),
        Map.entry("holdings", "Open the bank, wait for it to load and click Export All Data.")));

    static
    {
        for (OptionalDataset dataset : OptionalDataset.ALL)
        {
            HINTS.put(dataset.key, dataset.hint);
        }
    }

    final String loginId = UUID.randomUUID().toString();
    private final Map<String, Map<String, Object>> observations = new LinkedHashMap<>();
    private Map<String, Object> lastPublished;

    static boolean enabled(String key, CharacterStateExporterConfig config)
    {
        switch (key)
        {
            case "character": return config.exportCharacter();
            case "quests": return config.exportQuests();
            case "diaries": return config.exportDiaries();
            case "combat_achievements": return config.exportCombatAchievements();
            case "collection_log": return config.exportCollectionLog();
            case "potion_storage": return config.exportPotionStorage();
            case "rune_pouch": return config.exportRunePouch();
            case "slayer_task": return config.exportSlayerTask();
            case "holdings": return config.exportHoldings();
            default:
                for (ContainerKind kind : ContainerKind.values())
                {
                    if (kind.getDatasetKey().equals(key))
                    {
                        return kind.isEnabled(config);
                    }
                }
                for (OptionalDataset dataset : OptionalDataset.ALL)
                {
                    if (dataset.key.equals(key)) return dataset.enabled(config);
                }
                throw new IllegalArgumentException(key);
        }
    }

    static Set<String> settings(CharacterStateExporterConfig config)
    {
        Set<String> enabled = new java.util.TreeSet<>();
        for (String key : HINTS.keySet())
        {
            if (enabled(key, config))
            {
                enabled.add(key);
            }
        }
        return enabled;
    }

    void failed(String key)
    {
        observations.put(key, Map.of("status", "failed"));
    }

    boolean hasPublication(String key)
    {
        return observations.getOrDefault(key, Map.of()).containsKey("file_exported_at");
    }

    void saved(String key, Map<String, Object> payload, boolean changed, boolean written)
    {
        Map<String, Object> previous = observations.getOrDefault(key, Map.of());
        Object at = payload.get("exported_at");
        Map<String, Object> row = new LinkedHashMap<>();
        boolean partial = key.equals("collection_log") || key.equals("diaries")
            || OptionalDataset.partial(key)
            || (key.equals("combat_achievements")
                && !Boolean.TRUE.equals(((Map<?, ?>) payload.getOrDefault("catalogue", Map.of())).get("consistent")));
        row.put("status", Boolean.FALSE.equals(payload.get("available")) ? "unknown"
            : partial ? "partial" : "observed");
        row.put("last_observed", at);
        row.put("file_exported_at", written ? at : previous.get("file_exported_at"));
        row.put("last_changed", changed ? at : previous.getOrDefault("last_changed", at));
        if ("visible_bank_counter".equals(payload.get("source")))
        {
            row.put("provenance", "observed");
        }
        if (payload.containsKey("item_count"))
        {
            row.put("item_count", payload.get("item_count"));
        }
        observations.put(key, row);
    }

    void holdings(Map<String, Object> manifest)
    {
        Map<?, ?> sets = (Map<?, ?>) manifest.get("datasets");
        boolean complete = sets.values().stream().noneMatch(v -> !"observed".equals(((Map<?, ?>) v).get("status")));
        observations.put("holdings", Map.of("status", complete ? "observed" : "partial",
            "last_observed", manifest.get("captured_at"), "capture_id", manifest.get("capture_id"),
            "holdings_login_id", manifest.get("login_id")));
    }

    void markUnpaired(String key)
    {
        if (!observations.containsKey(key)) return;
        Map<String, Object> row = new LinkedHashMap<>(observations.getOrDefault(key, Map.of()));
        if (!"failed".equals(row.get("status")))
        {
            row.put("status", row.isEmpty() ? "unknown" : "partial");
        }
        row.put("changes_after_tick", true);
        observations.put(key, row);
    }

    // Called on the writer thread after publication. Never pass the mutable
    // observation maps to the Swing thread.
    Map<String, String> extraStatuses(Set<String> enabled, Set<String> pending)
    {
        Map<String, String> statuses = new LinkedHashMap<>();
        for (OptionalDataset dataset : OptionalDataset.ALL)
        {
            if (!enabled.contains(dataset.key)) continue;
            Map<String, Object> row = observations.getOrDefault(dataset.key, Map.of());
            String status = (String) row.getOrDefault("status", "unknown");
            statuses.put(dataset.key, pending.contains(dataset.key) ? "pending" : status);
        }
        return statuses;
    }

    void publish(Path dir, Gson gson, Set<String> enabled, Set<String> pending, boolean bankOpen, boolean ended) throws IOException
    {
        Map<String, Object> rows = new java.util.TreeMap<>();
        HINTS.forEach((key, hint) ->
        {
            boolean active = enabled.contains(key);
            if (!active)
            {
                observations.remove(key);
            }
            Map<String, Object> row = new LinkedHashMap<>(observations.getOrDefault(key, Map.of()));
            row.putIfAbsent("status", active ? "unknown" : "disabled");
            boolean waiting = active && pending.contains(key);
            row.put("pending", waiting);
            if ((ended || waiting || (key.equals("bank") && !bankOpen)) && "observed".equals(row.get("status")))
            {
                row.put("status", "cached");
            }
            row.put("enabled", active);
            row.put("file", key + ".json");
            row.put("location", key.equals("slayer_task") ? "plugin_data" : "account");
            row.putIfAbsent("provenance", key.equals("holdings") ? "derived" :
                key.equals("collection_log") || key.equals("diaries") || key.equals("farming") || key.equals("exchange") ? "observed" : "direct");
            row.put("refresh_hint", active ? hint : "Enable this export in Character Export settings.");
            rows.put(key, row);
        });
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("schema_version", 1);
        snapshot.put("plugin_version", CharacterStateExporterPlugin.PLUGIN_VERSION);
        snapshot.put("login_id", loginId);
        snapshot.put("login_ended", ended);
        snapshot.put("datasets", rows);
        if (!snapshot.equals(lastPublished))
        {
            Map<String, Object> document = new LinkedHashMap<>(snapshot);
            document.put("published_at", Instant.now().toString());
            SnapshotFiles.replace(dir.resolve(FILE), gson.toJson(document));
            lastPublished = snapshot;
        }
    }
}
