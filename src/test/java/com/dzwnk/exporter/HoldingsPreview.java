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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.runelite.api.Item;

// Offline fixture generator for testing third-party readers. No game client or character files.
public final class HoldingsPreview
{
    private static final EnumSet<ContainerKind> ENABLED =
        EnumSet.of(ContainerKind.BANK, ContainerKind.INVENTORY, ContainerKind.EQUIPMENT);
    private static final Gson GSON = new Gson();
    private static final Item[] BANK = new Item[1000];
    private static final Item[] EMPTY = new Item[0];

    private static List<Map<String, Object>> rows(ContainerKind kind, Item[] items)
    {
        return CharacterStateExporterPlugin.containerRows(kind, items, id -> id % 2 == 0,
            id -> id % 2 == 0 ? id - 1 : id, id -> "Example item " + id);
    }

    private static HoldingsApi.Capture sample(HoldingsApi api, boolean open, int quantity)
    {
        return api.capture(CharacterStateExporterPlugin.PLUGIN_VERSION, Instant.now(), ENABLED, open, kind ->
        {
            switch (kind)
            {
                case BANK: return BANK;
                case INVENTORY: return new Item[]{new Item(1, quantity)};
                default: return EMPTY;
            }
        }, HoldingsPreview::rows);
    }

    public static void main(String[] args) throws IOException
    {
        Path dir = Path.of("build", "holdings-preview");
        Arrays.setAll(BANK, index -> new Item(index + 1, 1));
        HoldingsApi api = new HoldingsApi();
        sample(api, false, 1).publish(dir.resolve("unknown"), GSON);
        HoldingsApi.Capture observed = sample(api, true, 1);
        observed.publish(dir.resolve("observed"), GSON);
        AccountOverview overview = new AccountOverview();
        overview.holdings(observed.manifest);
        overview.publish(dir.resolve("observed"), GSON,
            java.util.Set.of("holdings", "character", "quests", "bank", "inventory", "equipment"), java.util.Set.of(), true, false);
        sample(api, false, 1).publish(dir.resolve("cached"), GSON);
        api.capture(CharacterStateExporterPlugin.PLUGIN_VERSION, Instant.now(),
            EnumSet.noneOf(ContainerKind.class), false, kind -> EMPTY, HoldingsPreview::rows)
            .publish(dir.resolve("disabled"), GSON);
        if (args.length == 0)
        {
            return;
        }

        // Measure capture and publication separately. Item lookups are synthetic.
        long[] capture = new long[100];
        long[] publish = new long[100];
        Path bench = dir.resolve("benchmark");
        for (int i = -20; i < capture.length; i++)
        {
            long start = System.nanoTime();
            HoldingsApi.Capture result = sample(api, true, i + 21);
            long captured = System.nanoTime();
            result.publish(bench, GSON);
            long written = System.nanoTime();
            if (i >= 0)
            {
                capture[i] = captured - start;
                publish[i] = written - captured;
            }
        }
        Arrays.sort(capture);
        Arrays.sort(publish);
        System.out.printf("1000 bank rows, inventory changes, 100 samples, %d bytes. Capture p50 %.3f ms p95 %.3f ms, publish p50 %.3f ms p95 %.3f ms%n",
            Files.size(bench.resolve("holdings.json")), capture[49] / 1e6, capture[94] / 1e6, publish[49] / 1e6, publish[94] / 1e6);
    }
}
