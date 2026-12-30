package com.dzwnk.exporter;

import com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import net.runelite.api.Item;

/** Client-thread state for automatic updates. No polling thread or missed-interval replay. */
final class LegacyUpdates
{
    static final List<ContainerKind> ITEMS = List.of(ContainerKind.BANK, ContainerKind.SEED_VAULT,
        ContainerKind.INVENTORY, ContainerKind.EQUIPMENT);
    private static final List<String> SOURCES = List.of("character", "quests", "diaries",
        "combat_achievements", "collection_log", "rune_pouch");
    private static final int PROGRESS_TICKS = 5;

    static final class Reading
    {
        final Item[] items;
        final String reason;
        final String at = OffsetDateTime.now().toString();

        Reading(Item[] items, String reason)
        {
            this.items = items.clone();
            this.reason = reason;
        }
    }

    private final EnumMap<ContainerKind, Reading> pending = new EnumMap<>(ContainerKind.class);
    private final EnumSet<ContainerKind> observed = EnumSet.noneOf(ContainerKind.class);
    private final Set<String> enabled = new HashSet<>();
    private final Map<String, String> dirty = new HashMap<>();
    private int progressDelay;

    Set<String> pendingItems()
    {
        if (pending.isEmpty()) return Set.of();
        Set<String> keys = new HashSet<>();
        for (ContainerKind kind : pending.keySet()) keys.add(kind.getDatasetKey());
        return Set.copyOf(keys);
    }

    void clear()
    {
        pending.clear();
        observed.clear();
        enabled.clear();
        dirty.clear();
        progressDelay = 0;
    }

    boolean active()
    {
        return !enabled.isEmpty();
    }

    // A burst needs one reading per source. Keep the latest trigger through the cooldown.
    void changed(String key, String reason)
    {
        dirty.put(key, reason);
    }

    void supersede(String key)
    {
        if (SOURCES.contains(key))
        {
            enabled.add(key);
            dirty.remove(key);
        }
    }

    void fullCapture(CharacterStateExporterConfig config)
    {
        dirty.clear();
        enabled.clear();
        for (String key : SOURCES)
        {
            if (AccountOverview.enabled(key, config)) enabled.add(key);
        }
        // due() also runs on the tick of the full capture.
        progressDelay = PROGRESS_TICKS + 1;
    }

    Map<String, String> due(CharacterStateExporterConfig config)
    {
        for (String key : SOURCES)
        {
            if (!AccountOverview.enabled(key, config))
            {
                enabled.remove(key);
                dirty.remove(key);
            }
            else if (enabled.add(key) && !"collection_log".equals(key))
            {
                dirty.putIfAbsent(key, "initial_game_tick");
            }
        }
        if (progressDelay > 0) progressDelay--;
        if (dirty.isEmpty()) return Map.of();

        // Pouch slots and scraped pages can be saved without a progress scan.
        Map<String, String> due = new HashMap<>();
        for (String key : List.of("collection_log", "rune_pouch"))
        {
            String reason = dirty.remove(key);
            if (reason != null) due.put(key, reason);
        }
        if (progressDelay == 0 && !dirty.isEmpty())
        {
            progressDelay = PROGRESS_TICKS;
            due.putAll(dirty);
            dirty.clear();
        }
        return due;
    }

    boolean needsInitialRead(ContainerKind kind, CharacterStateExporterConfig config, boolean bankOpened)
    {
        if (!kind.isEnabled(config))
        {
            pending.remove(kind);
            observed.remove(kind);
            return false;
        }
        return !observed.contains(kind) || (kind == ContainerKind.BANK && bankOpened);
    }

    void observe(ContainerKind kind, Item[] items, String reason)
    {
        if (items == null) return;
        observed.add(kind);
        pending.put(kind, new Reading(items, reason));
    }

    void supersede(ContainerKind kind)
    {
        if (ITEMS.contains(kind))
        {
            observed.add(kind);
            pending.remove(kind);
        }
    }

    // Multiple events for a container replace its pending reading until the next game tick.
    boolean flushItems(CharacterStateExporterConfig config, BiConsumer<ContainerKind, Reading> save)
    {
        if (pending.isEmpty()) return false;
        for (ContainerKind kind : ITEMS)
        {
            Reading reading = pending.remove(kind);
            if (reading != null && kind.isEnabled(config)) save.accept(kind, reading);
        }
        return true;
    }
}
