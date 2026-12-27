package com.dzwnk.exporter;

import com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.runelite.api.Item;

/** Client-thread state for the nine original files. No polling thread or missed-interval replay. */
final class LegacyUpdates
{
    static final List<ContainerKind> ITEMS = List.of(ContainerKind.BANK, ContainerKind.SEED_VAULT,
        ContainerKind.INVENTORY, ContainerKind.EQUIPMENT);
    private static final List<String> PROGRESS = List.of("character", "quests", "diaries",
        "combat_achievements", "collection_log");
    private static final int PROGRESS_TICKS = 5;

    static final class Reading
    {
        final Item[] items;
        final String at = OffsetDateTime.now().toString();

        Reading(Item[] items)
        {
            this.items = items.clone();
        }
    }

    private final EnumMap<ContainerKind, Reading> pending = new EnumMap<>(ContainerKind.class);
    private final EnumSet<ContainerKind> observed = EnumSet.noneOf(ContainerKind.class);
    private final Set<String> enabled = new HashSet<>();
    private final Set<String> dirty = new HashSet<>();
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

    void changed(String key)
    {
        dirty.add(key);
    }

    void progressChanged()
    {
        changed("quests");
        changed("diaries");
        changed("combat_achievements");
    }

    void fullCapture(CharacterStateExporterConfig config)
    {
        dirty.clear();
        enabled.clear();
        for (String key : PROGRESS)
        {
            if (AccountOverview.enabled(key, config)) enabled.add(key);
        }
        // due() also runs on the tick of the full capture.
        progressDelay = PROGRESS_TICKS + 1;
    }

    Set<String> due(CharacterStateExporterConfig config)
    {
        for (String key : PROGRESS)
        {
            if (!AccountOverview.enabled(key, config))
            {
                enabled.remove(key);
                dirty.remove(key);
            }
            else if (enabled.add(key) && !"collection_log".equals(key))
            {
                changed(key);
            }
        }
        if (progressDelay > 0) progressDelay--;
        // A visited page is already known. Saving it needs no progress scan.
        if (dirty.isEmpty()) return Set.of();
        if (progressDelay > 0 || (dirty.size() == 1 && dirty.contains("collection_log")))
        {
            return dirty.remove("collection_log") ? Set.of("collection_log") : Set.of();
        }
        progressDelay = PROGRESS_TICKS;
        Set<String> due = Set.copyOf(dirty);
        dirty.clear();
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

    void observe(ContainerKind kind, Item[] items)
    {
        if (items == null) return;
        observed.add(kind);
        pending.put(kind, new Reading(items));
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
