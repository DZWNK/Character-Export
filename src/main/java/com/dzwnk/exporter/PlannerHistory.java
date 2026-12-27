package com.dzwnk.exporter;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Writer-thread daily samples, isolated by the existing character directory. */
final class PlannerHistory
{
    static final String FILE = "planner_history.json";
    private static final List<String> TRACK = List.of("Ultracompost", "Seaweed spore", "Barley seed",
        "Gold ore", "Teak plank", "Cannonball", "Vial of water", "Snape grass", "Nature rune", "Coins");

    private int version;
    private List<Day> days;

    private static final class Day
    {
        long timestamp;
        Map<String, Long> stock;
        Map<String, Integer> xp;
        Integer questPoints;
        int tiers;

        LocalDate date()
        {
            return Instant.ofEpochSecond(timestamp).atZone(ZoneOffset.UTC).toLocalDate();
        }
    }

    static void update(Path directory, PlannerSnapshot s, Gson gson)
    {
        access(directory, s, gson, true);
    }

    static void restore(Path directory, PlannerSnapshot s, Gson gson)
    {
        access(directory, s, gson, false);
    }

    private static void access(Path directory, PlannerSnapshot s, Gson gson, boolean record)
    {
        if (!s.complete || !s.standard) return;
        try
        {
            Path file = directory.resolve(FILE);
            PlannerHistory log;
            if (Files.notExists(file))
            {
                if (!record)
                {
                    s.history = "No daily samples yet. Export with the bank open to record one.";
                    return;
                }
                log = new PlannerHistory();
                log.version = 1;
                log.days = new ArrayList<>();
            }
            else
            {
                if (Files.size(file) > 512_000) throw new IOException();
                log = gson.fromJson(Files.readString(file), PlannerHistory.class);
                if (log.version != 1 || log.days.size() > 90) throw new IOException();
            }
            if (!record)
            {
                log.describe(s);
                return;
            }
            log.sample(s);
            SnapshotFiles.replace(file, gson.toJson(log) + "\n");
        }
        catch (IOException | RuntimeException ex)
        {
            s.history = "History unavailable. Check planner_history.json and folder permissions.";
            s.forecast = "";
        }
    }

    private void sample(PlannerSnapshot s) throws IOException
    {
        Day now = new Day();
        now.timestamp = s.time.getEpochSecond();
        now.stock = new TreeMap<>();
        for (String item : TRACK) now.stock.put(item, s.count(item));
        now.stock.put("Prayer doses", s.doses("Prayer potion"));
        now.stock.put("Restore doses", s.doses("Super restore"));
        now.xp = s.xp;
        now.questPoints = s.xp.isEmpty() ? null : s.points;
        now.tiers = s.tiers;
        Day previous = null;
        for (Day day : days)
        {
            if (day.timestamp > now.timestamp || day.stock == null || day.xp == null
                || previous != null && !day.date().isAfter(previous.date())) throw new IOException();
            previous = day;
        }
        if (previous != null && previous.date().equals(now.date())) days.remove(days.size() - 1);
        days.add(now);
        if (days.size() > 90) days.remove(0);
        describe(s);
    }

    private void describe(PlannerSnapshot s)
    {
        Day now = days.get(days.size() - 1);
        Day first = days.get(0);
        StringBuilder changes = new StringBuilder(days.size() + " daily samples\nSince " + first.date() + "\n");
        if (!s.xp.isEmpty() && first.questPoints != null && now.questPoints != null)
            changes.append("Quest points ").append(signed(now.questPoints - first.questPoints)).append('\n');
        if (s.tiers >= 0 && first.tiers >= 0 && now.tiers >= 0)
            changes.append("Diary tiers ").append(signed(now.tiers - first.tiers)).append('\n');
        if (!s.xp.isEmpty()) now.xp.forEach((skill, value) ->
        {
            int delta = value - first.xp.getOrDefault(skill, value);
            if (delta != 0) changes.append(skill).append(" ").append(signed(delta)).append(" XP\n");
        });
        for (String item : now.stock.keySet())
        {
            long diff = now.stock.get(item) - first.stock.getOrDefault(item, now.stock.get(item));
            if (diff != 0) changes.append(item).append(" ").append(signed(diff)).append('\n');
        }
        s.history = changes.toString();
        if (days.size() < 3 || now.timestamp - first.timestamp < 2 * 86400)
        {
            s.forecast = "Need 3 daily samples spanning at least 48 hours.";
            return;
        }
        Day start = days.get(Math.max(0, days.size() - 8));
        double elapsed = (now.timestamp - start.timestamp) / 86400.0;
        if (elapsed <= 0) return;
        if (!s.xp.isEmpty()) now.xp.forEach((skill, value) ->
        {
            int gain = value - start.xp.getOrDefault(skill, value);
            if (gain > 0) s.rates.put(skill, gain / elapsed);
        });
        StringBuilder estimates = new StringBuilder("Net change since " + start.date() + "\n");
        for (String item : now.stock.keySet())
        {
            long left = now.stock.get(item);
            long loss = start.stock.getOrDefault(item, left) - left;
            if (loss > 0)
                estimates.append(String.format(Locale.ROOT, "%s · %d left\n~%.1f days at %.2f/day\n", item, left,
                    elapsed * left / loss, loss / elapsed));
        }
        s.forecast = estimates.append("Only declining supplies shown. Transfers and restocks affect estimates.").toString();
    }

    private static String signed(long n)
    {
        return n > 0 ? "+" + n : Long.toString(n);
    }
}
