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

import com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind;
import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.runelite.api.Item;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.BANK;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.EQUIPMENT;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.INVENTORY;

// One instance per login. Only the detached Capture crosses to the writer thread.
final class HoldingsApi
{
    private final String loginId = UUID.randomUUID().toString();
    private final Map<ContainerKind, Observation> previous = new EnumMap<>(ContainerKind.class);
    private EnumSet<ContainerKind> capturedSources = EnumSet.noneOf(ContainerKind.class);
    private final LongSupplier nanoTime;
    private volatile Supplier<String> status;

    HoldingsApi()
    {
        this(System::nanoTime);
    }

    HoldingsApi(LongSupplier nanoTime)
    {
        this.nanoTime = nanoTime;
        saving();
    }

    void saving()
    {
        status = () -> "Saving item snapshot…";
    }

    String status()
    {
        return status.get();
    }

    void failed()
    {
        status = () -> "Item snapshot failed";
    }

    void published(Capture capture)
    {
        // The client polls each tick. Only a complete save expires, never a warning.
        String summary = capture.summary;
        if (capture.complete)
        {
            long savedAt = nanoTime.getAsLong();
            status = () -> nanoTime.getAsLong() - savedAt < TimeUnit.SECONDS.toNanos(4) ? summary : null;
        }
        else
        {
            status = () -> summary;
        }
    }

    private static final class Observation
    {
        final Item[] raw;
        final List<Map<String, Object>> rows;
        final Instant changed;
        final Instant observed;

        Observation(Item[] items, List<Map<String, Object>> rows, Instant changed, Instant observed)
        {
            this.raw = items.clone();
            this.rows = rows;
            this.changed = changed;
            this.observed = observed;
        }
    }

    // Compare independent reads with the last full capture, never with a live container.
    boolean differs(ContainerKind kind, Item[] items)
    {
        if (!capturedSources.contains(kind)) return false;
        Observation last = previous.get(kind);
        return last == null || !Arrays.equals(last.raw, items);
    }

    boolean sourcesChanged(Set<String> enabled)
    {
        return capturedSources.contains(BANK) != enabled.contains(BANK.getDatasetKey())
            || capturedSources.contains(INVENTORY) != enabled.contains(INVENTORY.getDatasetKey())
            || capturedSources.contains(EQUIPMENT) != enabled.contains(EQUIPMENT.getDatasetKey());
    }

    // A prior bank reading may populate cached holdings, never a current observation.
    void rememberBank(Item[] items, List<Map<String, Object>> rows, Instant changed, Instant seen)
    {
        previous.put(BANK, new Observation(items, rows, changed, seen));
    }

    Capture capture(String version, Instant now, EnumSet<ContainerKind> settings, boolean visible,
        Function<ContainerKind, Item[]> read, BiFunction<ContainerKind, Item[], List<Map<String, Object>>> convert)
    {
        Map<String, Object> sections = new LinkedHashMap<>();
        Map<String, Object> index = new LinkedHashMap<>();
        EnumSet<ContainerKind> observed = EnumSet.noneOf(ContainerKind.class);
        Map<ContainerKind, Observation> next = new EnumMap<>(ContainerKind.class);
        for (ContainerKind kind : EnumSet.of(BANK, INVENTORY, EQUIPMENT))
        {
            boolean active = settings.contains(kind);
            Item[] items = active && (kind != BANK || visible) ? read.apply(kind) : null;
            Observation last = active ? previous.get(kind) : null;
            if (items != null)
            {
                observed.add(kind);
                boolean same = last != null && Arrays.equals(last.raw, items);
                last = new Observation(items, same ? last.rows : convert.apply(kind, items),
                    same ? last.changed : now, now);
            }

            Map<String, Object> section = new LinkedHashMap<>();
            String status = !active ? "disabled" : items != null ? "observed" : last != null ? "cached" : "unknown";
            section.put("status", status);
            if (last != null)
            {
                next.put(kind, last);
                section.put("last_observed", last.observed.toString());
                section.put("last_changed", last.changed.toString());
            }
            if (kind == BANK && active && items == null)
            {
                section.put("refresh_hint", "Open your bank, wait for it to load and click Export All Data.");
            }
            index.put(kind.getDatasetKey(), new LinkedHashMap<>(section));
            if (last != null)
            {
                section.put("items", last.rows);
            }
            sections.put(kind.getDatasetKey(), section);
        }
        capturedSources = settings.clone();
        previous.clear();
        previous.putAll(next);
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("schema_version", 1);
        header.put("plugin_version", version);
        header.put("login_id", loginId);
        header.put("capture_id", UUID.randomUUID().toString());
        header.put("captured_at", now.toString());
        String summary = "Item snapshot: " + observed.size() + "/" + settings.size() + " saved";
        if (settings.isEmpty())
        {
            summary = "Item exports off";
        }
        else if (settings.contains(BANK) && !visible)
        {
            summary = previous.containsKey(BANK) ? "Bank cached" : "Bank not observed";
        }
        else if (settings.contains(BANK) && !observed.contains(BANK))
        {
            summary = "Bank loading. Export again.";
        }
        return new Capture(header, index, sections, summary, !settings.isEmpty() && observed.equals(settings));
    }

    static final class Capture
    {
        private final String summary;
        private final boolean complete;
        final Map<String, Object> manifest;
        private final Map<String, Object> holdings;

        private Capture(Map<String, Object> header, Map<String, Object> index, Map<String, Object> sections,
            String summary, boolean complete)
        {
            this.summary = summary;
            this.complete = complete;
            manifest = new LinkedHashMap<>(header);
            manifest.put("file", "holdings.json");
            manifest.put("datasets", index);
            holdings = new LinkedHashMap<>(header);
            holdings.put("datasets", sections);
        }

        void publish(Path dir, Gson gson) throws IOException
        {
            SnapshotFiles.replace(dir.resolve("holdings.json"), gson.toJson(holdings) + "\n");
            SnapshotFiles.replace(dir.resolve("manifest.json"), gson.toJson(manifest) + "\n");
        }
    }
}
