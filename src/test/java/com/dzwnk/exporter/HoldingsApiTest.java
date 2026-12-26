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
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.CountDownLatch;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import net.runelite.api.Item;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.BANK;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.EQUIPMENT;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.INVENTORY;
import static org.junit.Assert.*;

public class HoldingsApiTest
{
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private final Gson gson = new Gson();
    private final EnumSet<ContainerKind> enabled = EnumSet.of(BANK, INVENTORY, EQUIPMENT);
    private final HoldingsApi api = new HoldingsApi();
    private final Item[] empty = new Item[0];
    private final Item[] sword = {new Item(101, 1)};
    private final Item[] placeholder = {new Item(102, 1), new Item(20594, 1)};
    private int tick;

    private static List<Map<String, Object>> rows(ContainerKind kind, Item[] items)
    {
        return CharacterStateExporterPlugin.containerRows(kind, items, id -> id == 102,
            id -> id == 102 ? 101 : id, id -> "Test sword");
    }

    private JsonObject snapshot(boolean open, Item[] bank, Item[] inv, Item[] worn) throws IOException
    {
        Path dir = folder.getRoot().toPath();
        api.capture("test", Instant.ofEpochSecond(++tick), enabled, open,
            k -> k == BANK ? bank : k == INVENTORY ? inv : worn, HoldingsApiTest::rows).publish(dir, gson);
        JsonObject manifest = read(dir, "manifest.json");
        JsonObject capture = read(dir, "holdings.json");
        assertEquals(manifest.get("capture_id"), capture.get("capture_id"));
        assertEquals(manifest.get("login_id"), capture.get("login_id"));
        assertFalse(manifest.getAsJsonObject("datasets").getAsJsonObject("bank").has("items"));
        return capture.getAsJsonObject("datasets");
    }

    private JsonObject read(Path dir, String file) throws IOException
    {
        return gson.fromJson(Files.readString(dir.resolve(file)), JsonObject.class);
    }

    @Test
    public void movesCountOnceAndPreserveRawIdentity() throws IOException
    {
        for (JsonObject sets : List.of(snapshot(true, sword, empty, empty),
            snapshot(true, placeholder, sword, empty), snapshot(true, placeholder, empty, sword)))
        {
            int total = 0;
            for (String key : sets.keySet())
            {
                for (var item : sets.getAsJsonObject(key).getAsJsonArray("items"))
                {
                    JsonObject row = item.getAsJsonObject();
                    assertEquals(101, row.get("id").getAsInt());
                    assertEquals(1, row.get("quantity").getAsInt());
                    assertEquals(row.has("placeholder") ? 102 : 101, row.get("raw_id").getAsInt());
                    total += row.get("owned_quantity").getAsInt();
                }
            }
            assertEquals(1, total);
        }
    }

    @Test
    public void distinguishesUnavailableEmptyCachedAndDisabled() throws IOException
    {
        JsonObject unseen = snapshot(false, sword, empty, empty).getAsJsonObject("bank");
        assertEquals("unknown", unseen.get("status").getAsString());
        assertFalse(unseen.has("items"));
        assertFalse(api.needsCapture(enabled, EnumSet.of(INVENTORY, EQUIPMENT)));
        assertTrue(api.needsCapture(enabled, enabled));
        JsonObject observed = snapshot(true, empty, empty, empty).getAsJsonObject("bank");
        assertEquals(0, observed.getAsJsonArray("items").size());
        assertEquals("observed", observed.get("status").getAsString());
        JsonObject cached = snapshot(false, sword, empty, empty).getAsJsonObject("bank");
        assertEquals("cached", cached.get("status").getAsString());
        assertEquals(observed.get("last_observed"), cached.get("last_observed"));
        JsonObject reopened = snapshot(true, empty, empty, empty).getAsJsonObject("bank");
        assertNotEquals(observed.get("last_observed"), reopened.get("last_observed"));
        assertEquals(observed.get("last_changed"), reopened.get("last_changed"));
        enabled.remove(BANK);
        assertTrue(api.needsCapture(enabled, enabled));
        JsonObject disabled = snapshot(true, sword, empty, empty).getAsJsonObject("bank");
        assertEquals("disabled", disabled.get("status").getAsString());
        assertFalse(disabled.has("items"));
        enabled.add(BANK);
        assertFalse(snapshot(false, sword, empty, empty).getAsJsonObject("bank").has("items"));
    }

    @Test
    public void queuedCaptureSurvivesChangesAndDoesNotLeakAcrossLogins() throws IOException
    {
        Path first = folder.newFolder("A").toPath();
        Path second = folder.newFolder("B").toPath();
        HoldingsApi.Capture queued = api.capture("test", Instant.EPOCH, enabled, true,
            k -> k == BANK ? sword : empty, HoldingsApiTest::rows);
        sword[0] = new Item(777, 5);
        api.changed();
        assertTrue(api.needsCapture(enabled, enabled));
        api.capture("test", Instant.now(), enabled, true, k -> sword, HoldingsApiTest::rows);
        new HoldingsApi().capture("test", Instant.now(), enabled, false, k -> empty,
            HoldingsApiTest::rows).publish(second, gson);
        queued.publish(first, gson);
        JsonObject a = read(first, "holdings.json");
        JsonObject b = read(second, "holdings.json");
        assertNotEquals(a.get("login_id"), b.get("login_id"));
        assertFalse(b.getAsJsonObject("datasets").getAsJsonObject("bank").has("items"));
        assertEquals(101, a.getAsJsonObject("datasets").getAsJsonObject("bank")
            .getAsJsonArray("items").get(0).getAsJsonObject().get("id").getAsInt());
    }

    @Test
    public void sidebarReportsPublicationAndRecovery()
    {
        HoldingsApi.Capture first = api.capture("test", Instant.EPOCH, enabled, false, k -> empty, HoldingsApiTest::rows);
        api.published(first);
        assertEquals("Holdings: open bank", api.status());
        api.failed();
        assertEquals("Holdings: retrying write", api.status());
        assertFalse(api.needsCapture(enabled, enabled));
        api.published(api.capture("test", Instant.now(), enabled, true, k -> empty, HoldingsApiTest::rows));
        assertEquals("Holdings: 3/3 observed", api.status());
        assertFalse(api.needsCapture(enabled, enabled));
    }

    @Test
    public void lateContainerTriggersOnceWithoutAnEvent()
    {
        api.capture("test", Instant.EPOCH, enabled, true, k -> k == BANK ? null : empty, HoldingsApiTest::rows);
        assertFalse(api.needsCapture(enabled, EnumSet.of(INVENTORY, EQUIPMENT)));
        assertTrue(api.needsCapture(enabled, enabled));
        api.capture("test", Instant.EPOCH, enabled, true, k -> empty, HoldingsApiTest::rows);
        assertFalse(api.needsCapture(enabled, enabled));
        assertTrue(api.needsCapture(enabled, EnumSet.of(BANK, INVENTORY)));
    }

    @Test
    public void failedPublicationSchedulesRetryEvenWithoutNewEvents()
    {
        java.util.concurrent.atomic.AtomicLong clock = new java.util.concurrent.atomic.AtomicLong(100);
        HoldingsApi retry = new HoldingsApi(clock::get);
        retry.capture("test", Instant.EPOCH, enabled, true, k -> empty, HoldingsApiTest::rows);
        retry.failed();
        clock.addAndGet(4999);
        assertFalse(retry.needsCapture(enabled, enabled));
        clock.incrementAndGet();
        assertTrue(retry.needsCapture(enabled, enabled));
    }

    @Test
    public void slowWriterRetainsOnlyLatestSnapshotAndHandlesArrivalDuringWrite()
    {
        List<Runnable> queue = new ArrayList<>();
        List<HoldingsApi.Capture> results = new ArrayList<>();
        HoldingsApi.Capture next = api.capture("test", Instant.EPOCH, enabled, true, k -> empty, HoldingsApiTest::rows);
        HoldingsApi.Capture latest = null;
        for (int i = 0; i < 100; i++)
        {
            latest = api.capture("test", Instant.ofEpochSecond(i), enabled, true, k -> sword, HoldingsApiTest::rows);
            api.enqueue(latest, queue::add, current ->
            {
                results.add(current);
                api.enqueue(next, queue::add, results::add);
            });
        }
        assertEquals(1, queue.size());
        queue.remove(0).run();
        assertEquals(1, queue.size());
        queue.remove(0).run();
        assertEquals(List.of(latest, next), results);
    }

    @Test
    public void concurrentReaderSeesWholeDocuments() throws Exception
    {
        Path file = folder.newFile("data.json").toPath();
        String a = gson.toJson(Map.of("text", "a".repeat(8192)));
        String b = gson.toJson(Map.of("text", "b".repeat(32768)));
        SnapshotFiles.replace(file, a);
        CountDownLatch start = new CountDownLatch(1);
        FutureTask<Void> reader = new FutureTask<>(() ->
        {
            start.countDown();
            for (int i = 0; i < 200; i++)
            {
                String data = Files.readString(file);
                assertTrue(data.equals(a) || data.equals(b));
            }
            return null;
        });
        new Thread(reader).start();
        start.await();
        for (int i = 0; i < 80; i++)
        {
            SnapshotFiles.replace(file, i % 2 == 0 ? b : a);
        }
        reader.get();
    }

    @Test
    public void failedMoveCleansStagingFile() throws IOException
    {
        Path target = folder.newFolder("occupied").toPath();
        Files.writeString(target.resolve("previous"), "intact");
        assertThrows(IOException.class, () -> SnapshotFiles.replace(target, "{}"));
        assertEquals("intact", Files.readString(target.resolve("previous")));
        assertArrayEquals(new String[]{"occupied"}, folder.getRoot().list());
    }
}
