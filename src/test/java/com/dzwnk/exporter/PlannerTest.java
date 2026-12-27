package com.dzwnk.exporter;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import net.runelite.api.Experience;
import net.runelite.api.Skill;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class PlannerTest
{
    @Rule public TemporaryFolder directory = new TemporaryFolder();
    private final PlannerSnapshot s = new PlannerSnapshot();

    public PlannerTest()
    {
        s.standard = s.complete = true;
        s.time = Instant.parse("2026-01-01T00:00:00Z");
        for (Skill skill : Skill.values())
        {
            s.levels.put(skill.getName(), 70);
            s.xp.put(skill.getName(), Experience.getXpForLevel(70));
        }
        s.quests.put("Druidic Ritual", "FINISHED");
        s.quests.put("Bone Voyage", "FINISHED");
    }

    private void bank(String item, long n)
    {
        s.items.computeIfAbsent(item, key -> new PlannerSnapshot.Stock()).bank = n;
    }

    private String view(String tab, String choice)
    {
        return new Planner(s).report(tab, choice, "", 1);
    }

    @Test public void customCostsAndToolsReserveStockWithoutCountingSharedItems()
    {
        bank("Teak logs", 21);
        s.details.stores.put("Group", java.util.Map.of("Hammer", 99L));
        CustomPlan plan = new CustomPlan("Houses\n3 Teak logs\n1 teak logs\nKeep Hammer\nQuest Bone Voyage\nLevel 71 Hunter");
        assertTrue(plan.report(s, 6).contains("0 trips"));
        bank("Hammer", 1);
        s.rates.put("Hunter", 5000d);
        String result = plan.report(s, 6);
        assertTrue(result, result.contains("5 trips") && result.contains("need 3") && result.contains("Complete"));
        assertTrue(result.contains("XP/day"));
        assertThrows(IllegalArgumentException.class, () -> new CustomPlan("Name\n-3 Ore"));
        assertThrows(IllegalArgumentException.class, () -> new CustomPlan("Name\nLevel 100 Hunter"));
    }

    @Test public void privateCopiesUseAnAllowlistAndFreshAliases()
    {
        PlanFiles files = new PlanFiles(new Gson(), Runnable::run);
        bank("Private item", 2);
        String first = files.preview(s, "Skills");
        assertFalse(first.contains("Private item") || first.contains("Bone Voyage") || first.contains("world"));
        assertNotEquals(first, files.preview(s, "Skills"));
        assertTrue(files.preview(s, "Item totals").contains("Private item"));
        assertNull(files.preview(s, "unknown"));
        s.complete = false;
        assertNull(files.preview(s, "Skills"));
    }

    @Test public void changesSeparateMovesFromGainsAndRejectIncompleteSnapshots()
    {
        bank("Sword", 1);
        PlannerSnapshot next = new PlannerSnapshot();
        next.complete = next.standard = true;
        next.time = s.time.plusSeconds(60);
        next.items.computeIfAbsent("Sword", k -> new PlannerSnapshot.Stock()).worn = 1;
        next.items.computeIfAbsent("Coins", k -> new PlannerSnapshot.Stock()).bag = 20;
        String report = next.details.changes(s, next);
        assertTrue(report, report.contains("Coins +20") && report.contains("Bank 1 → Worn 1"));
        assertFalse(report.contains("Sword +"));
        next.complete = false;
        assertFalse(next.details.changes(s, next).contains("Coins"));
    }

    @Test public void storageCheckFormatsAndToolsStaySeparate()
    {
        assertEquals(Long.valueOf(9), StorageChecks.parse("9 x Grimy ranarr weed").get("Grimy ranarr weed"));
        assertEquals(Long.valueOf(3), StorageChecks.parse("Sapphires: 3").get("Sapphires"));
        assertTrue(StorageChecks.parse("Nothing relevant").isEmpty());
        s.details.tools(java.util.Map.of("rake", 1, "extrarakes", 2));
        assertTrue(new Planner(s).report("Find items", null, "rake", 1).contains("Tool leprechaun 5"));
        assertEquals(0, s.count("Rake"));
    }

    @Test public void sharesWaterAndRespectsLocksAndUnfinishedPotions()
    {
        bank("Vial of water", 3);
        bank("Snapdragon", 5);
        bank("Red spiders' eggs", 2);
        bank("Ranarr weed", 10);
        bank("Ranarr potion (unf)", 2);
        bank("Snape grass", 15);
        bank("Dwarf weed", 1);
        bank("Wine of zamorak", 1);
        BankedXp model = new BankedXp(s);
        assertEquals(2 * 142.5 + 3 * 87.5, model.ready, 0.01);
        assertEquals(5 * 142.5 + 12 * 87.5 + 162.5, model.potential, 0.01);
        assertEquals(0, model.water);
        s.quests.clear();
        assertEquals(0, new BankedXp(s).ready, 0);
        assertTrue(view("Banked XP", null).contains("Enable Quests"));
    }

    @Test public void goalsAccountForOwnedBonusAndOnlyNeededOre()
    {
        bank("Gold ore", 1570);
        s.levels.put("Smithing", 69);
        s.xp.put("Smithing", Experience.getXpForLevel(70) - 112);
        assertTrue(view("Next steps", "Song of the Elves").contains("Smelt 5 gold ore"));
        bank("Goldsmith gauntlets", 1);
        assertTrue(view("Next steps", "Song of the Elves").contains("Smelt 2 gold ore"));
        assertEquals(88234, new BankedXp(s).gold(), 0.01);
        s.levels.put("Smithing", 39);
        assertFalse(view("Next steps", "Base 70s").contains("Smelt"));
        assertTrue(view("Banked XP", null).contains("Needs 40"));
    }

    @Test public void toolsAreReusableAndUnitsAreExplicit()
    {
        for (String tool : List.of("Hammer", "Chisel", "Seed dibber")) bank(tool, 1);
        bank("Barley seed", 120);
        bank("Yew logs", 12);
        bank("Magic logs", 99);
        bank("Ultracompost", 2);
        bank("Seaweed spore", 6);
        String report = new Planner(s).report("Activities", "Island loop", "", 3);
        assertTrue(report.contains("Yew logs × 12"));
        assertTrue(report.contains("Hammer × 1"));
        assertTrue(report.contains("Need 4 more"));
        assertFalse(report.contains("Checklist covered"));
        bank("Ultracompost", 6);
        assertTrue(new Planner(s).report("Activities", "Island loop", "", 3).contains("Checklist covered"));
        s.quests.clear();
        assertFalse(view("Activities", "Birdhouses").contains("Checklist covered"));
    }

    @Test public void gearChoosesBetweenTwoHandsAndPair()
    {
        for (String name : List.of("Sword", "Shield", "Bow")) bank(name, 1);
        s.gear.add(new PlannerSnapshot.Gear("Sword", 3, false, 6, 0));
        s.gear.add(new PlannerSnapshot.Gear("Shield", 5, false, 4, 1));
        s.gear.add(new PlannerSnapshot.Gear("Bow", 3, true, 9, 5));
        String melee = view("Gear", "Melee strength");
        assertTrue(melee.contains("Potential +10"));
        assertFalse(melee.contains("Bow"));
        String ranged = view("Gear", "Ranged strength");
        assertTrue(ranged.contains("Bow"));
        assertFalse(ranged.contains("Shield"));
    }

    @Test public void handlesMissingInputsWithoutFalseAvailability()
    {
        s.complete = false;
        for (String tab : Planner.VIEWS)
            if (!tab.equals("Diaries")) assertTrue(view(tab, null).contains("No complete plan yet"));
        s.complete = true;
        s.quests.clear();
        s.xp.clear();
        s.levels.clear();
        for (String goal : Planner.GOALS) assertFalse(view("Next steps", goal).isBlank());
        for (String quest : Planner.QUESTS) assertTrue(view("Quest prep", quest).contains("unknown"));
        s.standard = false;
        assertTrue(view("History", null).contains("standard"));
    }

    @Test public void questAndSupplyVariants()
    {
        s.points = 155;
        s.lumbridgeElite = true;
        bank("Coins", 100000);
        bank("Prayer potion(2)", 2);
        bank("Prayer potion(4)", 1);
        assertTrue(view("Next steps", "Barrows gloves").contains("4,000 short"));
        assertTrue(view("Next steps", "Barrows gloves").contains("20 QP"));
        assertTrue(view("Next steps", "Fire cape").contains("Prayer potion · 8"));
        assertTrue(view("Quest prep", "Making History").contains("Ecto-token"));
        s.quests.put("Ghosts Ahoy", "FINISHED");
        assertFalse(view("Quest prep", "Making History").contains("Ecto-token"));
        s.quests.put("Making History", "FINISHED");
        assertTrue(view("Quest prep", "Making History").contains("Finished"));
    }

    @Test public void searchFiltersBeforeLimitingAndDoesNotMixVaultStock()
    {
        for (int i = 0; i < 900; i++) bank("Item " + i, 1);
        bank("Yew seed", 3);
        s.vault.put("Yew seed", 5L);
        Planner planner = new Planner(s);
        assertTrue(planner.report("Find items", null, "", 1).contains("First 50 of 902"));
        String result = planner.report("Find items", null, "YEW", 1);
        assertTrue(result.contains("Yew seed × 3"));
        assertTrue(result.contains("Vault 5"));
        assertFalse(result.contains("× 8"));
    }

    @Test public void groupedErrandsSkipCompletedQuestsAndAllowMixedEssence()
    {
        s.quests.put("Sheep Shearer", "FINISHED");
        String errands = view("Quest prep", "Lumbridge errands");
        assertFalse(errands.contains("Ball of wool"));
        assertTrue(errands.contains("Egg"));
        bank("Pure essence", 20);
        bank("Rune essence", 30);
        assertFalse(view("Quest prep", "Priest in Peril").contains("more essence"));
    }

    private static final Set<String> SOURCES = Set.of("bank", "inventory", "equipment", "holdings",
        "seed_vault", "quests", "diaries", "character");

    private PlannerCache cache(String name, Set<String> sources, boolean history)
    {
        return new PlannerCache(directory.getRoot().toPath(), name, sources, history, new Gson());
    }

    @Test public void firstSessionWithoutAnOlderFileUsesFirstCompleteExport()
    {
        PlannerCache cache = cache("A", SOURCES, false);
        bank("Gold ore", 23);
        cache.accept(s);
        cache.accept(partial());
        PlannerSnapshot next = new PlannerSnapshot();
        next.time = s.time.plusSeconds(60);
        next.complete = next.standard = true;
        assertTrue(cache.accept(next).sinceLogin.contains("Gold ore -23"));
    }

    @Test public void cacheRestartsWithoutHistoryAndPreservesCompletePlan()
    {
        bank("Gold ore", 23);
        bank("Sword", 1);
        s.gear.add(new PlannerSnapshot.Gear("Sword", 3, false, 7, 0, 0, 1));
        s.vault.put("Yew seed", 2L);
        s.vaultObserved = true;
        s.tiers = 5;
        s.diaries.add("Falador easy");
        cache("A", SOURCES, false).accept(s);
        PlannerCache restart = cache("A", SOURCES, false);
        PlannerSnapshot stored = restart.restore();
        assertNotNull(stored);
        assertEquals(23, stored.count("gold ORE"));
        assertEquals(s.time, stored.time);
        assertEquals(s.quests, stored.quests);
        assertEquals(s.diaries, stored.diaries);
        assertEquals(s.xp, stored.xp);
        assertEquals(s.vault, stored.vault);
        assertTrue(new Planner(stored).report("Gear", "Melee strength", "", 1).contains("Sword"));
        assertSame(stored, restart.accept(partial()));
        assertNull(cache("Other", SOURCES, false).restore());
        assertNull(cache("A", Set.of("holdings", "inventory", "equipment"), false).restore());
        PlannerSnapshot limited = cache("A", Set.of("holdings", "inventory", "equipment", "bank"), false).restore();
        assertTrue(limited.quests.isEmpty() && limited.diaries.isEmpty() && limited.xp.isEmpty() && limited.vault.isEmpty());
        assertEquals(-1, limited.tiers);
        assertFalse(limited.vaultObserved);
    }

    private PlannerSnapshot partial()
    {
        PlannerSnapshot reading = new PlannerSnapshot();
        reading.standard = true;
        reading.time = s.time.plusSeconds(60);
        return reading;
    }

    @Test public void partialCaptureNeverRecordsHistoryOrRewritesCache() throws Exception
    {
        Path dir = directory.getRoot().toPath();
        PlannerCache first = cache("A", SOURCES, true);
        PlannerSnapshot incomplete = partial();
        assertSame(incomplete, first.accept(incomplete));
        assertFalse(Files.exists(dir.resolve(PlannerCache.FILE)));
        first.accept(s);
        String history = Files.readString(dir.resolve(PlannerHistory.FILE));
        String saved = Files.readString(dir.resolve(PlannerCache.FILE));
        PlannerCache next = cache("A", SOURCES, true);
        assertTrue(next.restore().history.contains("1 daily"));
        next.accept(incomplete);
        assertEquals(history, Files.readString(dir.resolve(PlannerHistory.FILE)));
        assertEquals(saved, Files.readString(dir.resolve(PlannerCache.FILE)));
        assertFalse(cache("A", SOURCES, false).restore().history.contains("1 daily"));
    }

    @Test public void malformedCacheAndFailedWritesAreSafe() throws Exception
    {
        Path file = directory.getRoot().toPath().resolve(PlannerCache.FILE);
        for (String content : List.of("{", "null", "{}", "{\"version\":2}"))
        {
            Files.writeString(file, content);
            assertNull(cache("A", SOURCES, true).restore());
        }
        Files.delete(file);
        Files.createDirectory(file);
        PlannerCache cache = cache("A", SOURCES, false);
        cache.accept(s);
        assertTrue(s.memoryOnly);
        assertSame(s, cache.accept(partial()));
    }

    @Test public void historyUsesDailySnapshotsSkipsIncompleteAndProtectsUnknownVersions() throws Exception
    {
        Path path = directory.getRoot().toPath();
        Path file = path.resolve(PlannerHistory.FILE);
        Gson gson = new Gson();
        s.complete = false;
        PlannerHistory.update(path, s, gson);
        assertFalse(Files.exists(file));
        s.complete = true;
        bank("Gold ore", 150);
        PlannerHistory.update(path, s, gson);
        bank("Gold ore", 100);
        PlannerHistory.update(path, s, gson);
        assertTrue(s.history.contains("1 daily"));
        for (int i = 1; i <= 2; i++)
        {
            bank("Gold ore", 100 - i * 10);
            s.time = s.time.plusSeconds(86400);
            PlannerHistory.update(path, s, gson);
        }
        assertTrue(s.forecast, s.forecast.contains("8.0 days at 10.00/day"));
        assertTrue(s.history.contains("Gold ore -20"));
        String other = "{\"version\":2,\"days\":[]}";
        Files.writeString(file, other);
        PlannerHistory.update(path, s, gson);
        assertEquals(other, Files.readString(file));
        assertTrue(s.history.contains("unavailable"));
    }
}
