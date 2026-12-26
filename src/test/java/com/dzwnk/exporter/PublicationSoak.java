package com.dzwnk.exporter;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.runelite.api.Item;

import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.BANK;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.EQUIPMENT;
import static com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind.INVENTORY;

/** Repeatedly transfer an item on two fictional accounts while reading published files. */
public final class PublicationSoak
{
    private static final Gson JSON = new Gson();

    private static JsonObject read(Path dir, String name) throws Exception
    {
        return JSON.fromJson(Files.readString(dir.resolve(name)), JsonObject.class);
    }

    private static boolean check(Path dir, int account) throws Exception
    {
        if (!Files.exists(dir.resolve(AccountOverview.FILE))) return false;
        JsonObject overview = read(dir, AccountOverview.FILE);
        JsonObject row = overview.getAsJsonObject("datasets").getAsJsonObject("holdings");
        JsonObject manifest = read(dir, "manifest.json");
        JsonObject data = read(dir, "holdings.json");
        if (!row.get("capture_id").equals(manifest.get("capture_id"))
            || !manifest.get("capture_id").equals(data.get("capture_id")))
        {
            return false; // Publication in progress. Retry the full set.
        }
        if (!row.get("holdings_login_id").equals(data.get("login_id"))
            || !manifest.get("login_id").equals(data.get("login_id")))
        {
            throw new AssertionError("Mismatched login");
        }
        int total = 0;
        for (String key : Set.of("bank", "inventory", "equipment"))
        {
            JsonObject section = data.getAsJsonObject("datasets").getAsJsonObject(key);
            if (!"observed".equals(section.get("status").getAsString())) throw new AssertionError(key);
            for (JsonElement item : section.getAsJsonArray("items"))
            {
                total += item.getAsJsonObject().get("owned_quantity").getAsInt();
            }
        }
        if (total != 25 + account) throw new AssertionError("Unexpected transfer total");
        return true;
    }

    public static void main(String[] args) throws Exception
    {
        int seconds = Integer.parseInt(args[0]);
        if (seconds < 1) throw new IllegalArgumentException("Duration must be positive");
        Path root = Files.createTempDirectory(Files.createDirectories(Path.of("build", "soak")), "sample-");
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        AtomicBoolean running = new AtomicBoolean(true);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<Integer> reads = executor.submit(() -> {
            int count = 0;
            while (running.get())
            {
                for (int n = 0; n < 2; n++)
                {
                    if (check(root.resolve(Integer.toString(n)), n)) count++;
                }
                Thread.sleep(75);
            }
            return count;
        });
        executor.shutdown();
        int logins = 0;
        try
        {
            do
            {
                int account = logins % 2;
                Path dir = root.resolve(Integer.toString(account));
                AccountOverview index = new AccountOverview();
                HoldingsApi holdings = new HoldingsApi();
                for (int tick = 0; tick < 10; tick++)
                {
                    if (reads.isDone()) reads.get();
                    int step = tick;
                    HoldingsApi.Capture capture = holdings.capture(CharacterStateExporterPlugin.PLUGIN_VERSION,
                        Instant.now(), EnumSet.of(INVENTORY, EQUIPMENT, BANK), true,
                        kind -> new Item[]{new Item(882, kind == BANK ? 4 : kind == INVENTORY ? step + 1 : 20 + account - step)},
                        (kind, raw) -> CharacterStateExporterPlugin.containerRows(kind, raw, id -> false, id -> id, id -> "Arrow"));
                    capture.publish(dir, JSON);
                    index.holdings(capture.manifest);
                    index.publish(dir, JSON, Set.of("holdings"), Set.of(), true, tick == 9);
                    Thread.sleep(100);
                }
                if (!check(dir, account) || !read(dir, AccountOverview.FILE).get("login_ended").getAsBoolean())
                {
                    throw new AssertionError("Unfinished login");
                }
                if (++logins % 60 == 0) System.out.println("Completed logins " + logins);
            }
            while (logins < 2 || System.nanoTime() < end);
        }
        finally
        {
            running.set(false);
        }
        int count = reads.get(5, TimeUnit.SECONDS);
        if (count == 0) throw new AssertionError("No concurrent reads");
        System.out.println("PASS captures=" + logins * 10 + " matched_reads=" + count);
    }
}
