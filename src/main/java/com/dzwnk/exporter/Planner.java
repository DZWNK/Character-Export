package com.dzwnk.exporter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.runelite.api.Experience;
import static com.dzwnk.exporter.BankedXp.format;

/** Pure queries over a full export. See docs/planner.md for assumptions and sources. */
final class Planner
{
    static final String[] VIEWS = {"Next steps", "Activities", "Banked XP", "Quest prep", "Diaries",
        "Gear", "Bank insights", "Find items", "Supplies", "History", "Changes", "My plans", "Latest items", "File health", "Private copy"};
    static final String[] GOALS = {"Song of the Elves", "Base 70s", "Max skills", "Quest log", "Diary cape", "Barrows gloves", "Fire cape"};
    static final String[] TRIPS = {"Birdhouses", "Seaweed", "Island loop", "Gold smelting"};
    static final String[] QUESTS = {"Making History", "Song of the Elves", "Cook's Assistant", "Sheep Shearer", "X Marks the Spot",
        "Priest in Peril", "Druidic Ritual", "Lumbridge errands"};
    static final String[] BONUSES = {"Melee strength", "Ranged strength", "Magic attack", "Prayer"};
    private static final List<String> ELVES = List.of("Agility", "Construction", "Farming", "Herblore",
        "Hunter", "Mining", "Smithing", "Woodcutting");
    private final PlannerSnapshot s;
    private final BankedXp xp;

    Planner(PlannerSnapshot snapshot)
    {
        s = snapshot;
        xp = new BankedXp(s);
    }

    String report(String view, String choice, String query, int runs)
    {
        if (choice == null && view.equals("Next steps")) choice = GOALS[0];
        if (!s.standard) return "Use a standard character world for planning.";
        if (view.equals("Diaries") || view.equals("Next steps") && "Diary cape".equals(choice))
            return diaries(query);
        if (view.equals("Next steps") && "Quest log".equals(choice)) return questLog(query);
        if (!s.complete)
            return "No complete plan yet. Enable bank, inventory and equipment. Open the bank and Export All Data once. See Latest items for available readings.";
        switch (view)
        {
            case "Next steps": return goals(choice);
            case "Activities": return activity(choice, runs);
            case "Banked XP": return xp.report();
            case "Quest prep": return preparation(choice);
            case "Gear": return gear(List.of(BONUSES).indexOf(choice));
            case "Bank insights": return insights();
            case "Find items": return find(query);
            case "Supplies": return s.forecast.isEmpty() ? s.history : s.forecast;
            case "History": return s.history;
            case "Changes": return "Session start".equals(choice) ? s.sinceLogin : s.changes;
            case "My plans": return "Create a custom checklist.";
            case "File health": return "Open file health in the sidebar.";
            case "Private copy": return "Select data to preview.";
            default: throw new IllegalArgumentException(view);
        }
    }

    private boolean finished(String quest)
    {
        return "FINISHED".equals(s.quests.get(quest));
    }

    private String state(String quest)
    {
        return s.quests.getOrDefault(quest, "UNKNOWN").toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private String goals(String goal)
    {
        if (goal.equals("Barrows gloves")) return gloves();
        if (goal.equals("Fire cape")) return fireCape();
        boolean elves = goal.equals(GOALS[0]);
        if (elves && finished(goal)) return "# Goal reached\nSong of the Elves complete.";
        if (s.levels.isEmpty()) return "Enable Character and export again.";
        int target = goal.equals("Max skills") ? 99 : 70;
        int threshold = Experience.getXpForLevel(target);
        List<String> skills = new ArrayList<>(elves ? ELVES : s.levels.keySet());
        int total = skills.size();
        skills.removeIf(name -> s.levels.getOrDefault(name, 0) >= target);
        skills.sort(Comparator.comparingInt(name -> s.xp.getOrDefault(name, 0)));
        StringBuilder out = new StringBuilder("# ").append(total - skills.size()).append(" / ").append(total)
            .append(" skills at ").append(target).append("\n");
        if (elves)
        {
            for (String quest : List.of("Making History", "Mourning's End Part II"))
                out.append(quest).append("\n").append(state(quest)).append("\n");
            if (s.quests.isEmpty()) out.append("Enable Quests to check gates.\n");
        }
        out.append("\n# Next actions\n");
        if (elves && !finished("Making History") && !s.quests.isEmpty()) out.append("See Quest prep for Making History.\n");
        if (skills.contains("Herblore") && xp.ready > 0)
            out.append("Mix potions for ").append(format(xp.ready)).append(" XP. See Banked XP.\n");
        if (skills.contains("Smithing") && s.levels.get("Smithing") >= 40 && xp.gold() > 0)
        {
            long ore = Math.min(s.count("Gold ore"), (long) Math.ceil((threshold - s.xp.get("Smithing"))
                / (s.count("Goldsmith gauntlets") > 0 ? 56.2 : 22.5)));
            out.append("Smelt ").append(ore).append(" gold ore. See Activities.\n");
        }
        if (skills.contains("Hunter") && finished("Bone Voyage")) out.append("Check birdhouse supplies in Activities.\n");
        if (skills.isEmpty()) out.append(elves ? "Check quest gates and combat preparation." : "Goal reached.");
        else out.append("Nearest level target · ").append(skills.get(skills.size() - 1)).append("\n");
        out.append("\n# Largest XP gaps\n");
        for (String skill : skills)
        {
            int gap = threshold - s.xp.get(skill);
            out.append(skill).append(" ").append(s.levels.get(skill)).append(" / ").append(target)
                .append("\n").append(format(gap)).append(" XP left\n");
            double gain = skill.equals("Herblore") ? xp.ready : skill.equals("Smithing")
                && s.levels.get(skill) >= 40 ? xp.gold() : 0;
            if (gain > 0) out.append(format(Math.max(0, gap - gain))).append(" after batches\n");
        }
        return out.toString();
    }

    private String gloves()
    {
        if (s.count("Barrows gloves") > 0) return "# Owned\n" + s.items.get("Barrows gloves").locations();
        StringBuilder out = new StringBuilder("# Recipe for Disaster\n");
        if (!finished("Recipe for Disaster"))
        {
            if (s.levels.isEmpty()) out.append("Enable Character for quest points.\n");
            else out.append(Math.max(0, 175 - s.points)).append(" QP to final fight\n");
            for (String name : List.of("Desert Treasure I", "Horror from the Deep"))
                if (!finished(name)) out.append(name).append(" · ").append(state(name)).append("\n");
            if (s.quests.isEmpty()) out.append("Enable Quests and export again.\n");
            s.quests.forEach((name, status) ->
            {
                if (name.startsWith("Recipe for Disaster - ") && !finished(name))
                    out.append(name.substring("Recipe for Disaster - ".length())).append(" · ").append(state(name)).append("\n");
            });
        }
        else out.append("Quest finished.\n");
        int price = s.lumbridgeElite ? 104000 : 130000;
        out.append("\n# Chest purchase\nLumbridge Castle cellar after quest.\n")
            .append(format(price)).append(" coins · ").append(format(Math.max(0, price - s.count("Coins")))).append(" short");
        if (s.tiers < 0) out.append("\nElite discount unknown. Budget uses full price.");
        return out.toString();
    }

    private String fireCape()
    {
        if (s.count("Fire cape") > 0) return "# Owned\n" + s.items.get("Fire cape").locations();
        if (s.levels.isEmpty()) return "Enable Character for combat levels.";
        return "# Fight Cave prep\nRanged " + s.levels.get("Ranged") + " · Prayer " + s.levels.get("Prayer")
            + "\n" + (s.levels.get("Prayer") >= 43 ? "Protection prayer levels met." : "Aim for 43 Prayer for all three protections.")
            + "\n\n# Observed doses\nPrayer potion · " + s.doses("Prayer potion")
            + "\nSuper restore · " + s.doses("Super restore") + "\nRanging potion · " + s.doses("Ranging potion")
            + "\n\nCompare Ranged and Prayer in Gear. Check weapon, ammo, healing and Jad switches. Supplies depend on your strategy.";
    }

    private String questLog(String filter)
    {
        if (s.quests.isEmpty()) return "Enable Quests and export again.";
        StringBuilder out = new StringBuilder("# Unfinished entries\n");
        if (!s.levels.isEmpty()) out.append(s.points).append(" quest points\n");
        for (String status : List.of("IN_PROGRESS", "NOT_STARTED"))
        {
            out.append("\n# ").append(status.equals("IN_PROGRESS") ? "In progress" : "To start").append("\n");
            s.quests.forEach((name, value) ->
            {
                if (value.equals(status) && matches(name, filter)) out.append(name).append('\n');
            });
        }
        return out.append("Includes subquests and miniquests.").toString();
    }

    private String diaries(String filter)
    {
        if (s.tiers < 0) return "Enable Diaries and export again.";
        StringBuilder out = new StringBuilder("# ").append(s.tiers).append(" tiers complete\n")
            .append("Open diary pages and export for named tasks. Journal readings can lag.\n\n");
        for (String line : s.diaries) if (matches(line, filter)) out.append(line).append('\n');
        return out.toString();
    }

    private final class ListCheck
    {
        final StringBuilder out = new StringBuilder();
        boolean ready = true;
        long covered = Long.MAX_VALUE;

        void gate(boolean pass, String need)
        {
            if (!pass)
            {
                ready = false;
                out.append("Need ").append(need).append("\n");
            }
        }

        void item(String name, int quantity, int runs)
        {
            long owned = s.count(name);
            long need = (long) quantity * Math.max(1, runs);
            if (runs > 0) covered = Math.min(covered, owned / quantity);
            out.append("\n# ").append(name).append(" × ").append(need).append("\n");
            if (owned > 0) out.append(s.items.get(name).locations()).append("\n");
            gate(owned >= need, (need - owned) + " more");
        }
    }

    private String activity(String name, int runs)
    {
        ListCheck list = new ListCheck();
        if (name.equals("Gold smelting"))
        {
            list.gate(s.levels.getOrDefault("Smithing", 0) >= 40, "40 Smithing");
            list.item("Gold ore", 1, runs);
            if (s.count("Goldsmith gauntlets") > 0) list.item("Goldsmith gauntlets", 1, 0);
            list.out.append("One ore per bar at a regular furnace. Wear gauntlets for bonus XP.");
        }
        else
        {
            list.gate(finished("Bone Voyage"), "Bone Voyage · " + state("Bone Voyage"));
            if (!name.equals("Seaweed"))
            {
                int[] levels = {5, 15, 25, 35, 45, 50, 60, 75, 90};
                String[] logs = {"Logs", "Oak logs", "Willow logs", "Teak logs", "Maple logs",
                    "Mahogany logs", "Yew logs", "Magic logs", "Redwood logs"};
                int selected = 0;
                boolean covered = false;
                for (int i = 0; i < logs.length; i++)
                {
                    if (s.levels.getOrDefault("Crafting", 0) < levels[i]
                        || s.levels.getOrDefault("Hunter", 0) < Math.max(5, levels[i] - 1)) break;
                    long count = s.count(logs[i]);
                    if (count >= 4L * runs)
                    {
                        selected = i;
                        covered = true;
                    }
                    else if (!covered && count >= s.count(logs[selected])) selected = i;
                }
                list.gate(s.levels.getOrDefault("Hunter", 0) >= 5 && s.levels.getOrDefault("Crafting", 0) >= 5,
                    "5 Hunter and Crafting");
                list.out.append("Rebuild four existing houses. Reuse clockworks. Use one bait type.\n");
                list.item("Hammer", 1, 0);
                list.item("Chisel", 1, 0);
                list.item(logs[selected], 4, runs);
                String bait = s.count("Hammerstone seed") > s.count("Barley seed") ? "Hammerstone seed" : "Barley seed";
                list.item(bait, 40, runs);
                list.out.append("Checks barley or hammerstone only.\n");
            }
            if (!name.equals("Birdhouses"))
            {
                list.gate(s.levels.getOrDefault("Farming", 0) >= 23, "23 Farming");
                list.item("Seed dibber", 1, 0);
                list.item("Seaweed spore", 2, runs);
                list.item("Ultracompost", 2, runs);
                list.out.append("Two patches. Assumes underwater access and loose compost buckets.\n");
            }
        }
        return (list.ready ? "# Checklist covered" : "# Check requirements") + "\n"
            + list.covered + (name.equals("Gold smelting") ? " bars" : " trips") + " of consumables\n"
            + "Travel and timers excluded.\n" + list.out;
    }

    private String preparation(String quest)
    {
        if (quest.equals("Lumbridge errands"))
        {
            StringBuilder combined = new StringBuilder("# Lumbridge errands\n");
            for (String local : List.of("Cook's Assistant", "Sheep Shearer", "X Marks the Spot"))
                if (!finished(local)) combined.append("\n# ").append(local).append("\n").append(preparation(local)).append("\n");
            return combined.length() == "# Lumbridge errands\n".length() ? "# Finished\nAll three quests complete." : combined.toString();
        }
        if (finished(quest)) return "# Finished\n" + quest;
        ListCheck list = new ListCheck();
        list.out.append(state(quest)).append(" · full starting list. Check steps already done.\n");
        switch (quest)
        {
            case "Druidic Ritual":
                for (String meat : List.of("Raw bear meat", "Raw beef", "Raw chicken", "Raw rat meat"))
                    list.item(meat, 1, 0);
                list.out.append(finished("Priest in Peril") ? "Buy the meats from Rufus in Canifis."
                    : "Collect from bears, cows, chickens and giant rats.");
                list.out.append(" Dip each in the Cauldron of Thunder.");
                break;
            case "Priest in Peril":
                list.item("Bucket", 1, 0);
                long pure = s.count("Pure essence");
                long rune = s.count("Rune essence");
                list.out.append("\n# 50 unnoted essence\n").append(pure).append(" pure + ").append(rune).append(" rune\n");
                list.gate(pure + rune >= 50, Math.max(0, 50 - pure - rune) + " more essence");
                list.out.append("Split into trips. After Rune Mysteries, bring a pickaxe to Aubury in Varrock. Bring combat gear and leave a free slot.");
                break;
            case "Making History":
                for (String gate : List.of("Priest in Peril", "The Restless Ghost"))
                    list.gate(finished(gate), gate + " · " + state(gate));
                list.item("Spade", 1, 0);
                list.item("Sapphire amulet", 1, 0);
                list.out.append("24 Crafting · gold bar, sapphire and amulet mould at furnace. String with wool.\n");
                if (s.count("Morytania legs 2") + s.count("Morytania legs 3") + s.count("Morytania legs 4") == 0)
                {
                    list.item("Ghostspeak amulet", 1, 0);
                    list.out.append("Reclaim from Father Urhney.\n");
                }
                else list.out.append("Bring Morytania legs 2+ for ghosts.\n");
                if (!finished("Ghosts Ahoy"))
                {
                    list.item("Ecto-token", 2, 0);
                    list.out.append("Port entry unless Ghosts Ahoy complete. Worship at Ectofuntus with bonemeal and slime.\n");
                }
                break;
            case "Song of the Elves":
                list.out.append("Ithell statue stage only. See Next steps for level and quest gates.\n");
                list.item("Spade", 1, 0);
                list.item("Hammer", 1, 0);
                list.item("Saw", 1, 0);
                list.item("Limestone brick", 8, 0);
                list.out.append("Buy loose bricks from the Keldagrim Stonemason.");
                break;
            case "Cook's Assistant":
                list.item("Egg", 1, 0);
                list.item("Bucket of milk", 1, 0);
                list.item("Pot of flour", 1, 0);
                list.out.append("Lumbridge farms · chicken pen, dairy cow with bucket, then grain at the mill with an empty pot.");
                break;
            case "Sheep Shearer":
                list.item("Ball of wool", 20, 0);
                list.out.append("Shear sheep near Fred and spin at Lumbridge Castle.");
                break;
            case "X Marks the Spot":
                list.item("Spade", 1, 0);
                list.out.append("Bring a normal spade to Veos in Lumbridge.");
                break;
        }
        return list.out.toString();
    }

    private String gear(int index)
    {
        Map<Integer, PlannerSnapshot.Gear> best = new TreeMap<>();
        PlannerSnapshot.Gear two = null;
        for (var item : s.gear)
        {
            if (item.bonus[index] <= 0) continue;
            if (item.both)
            {
                if (two == null || two.bonus[index] < item.bonus[index]) two = item;
            }
            else best.merge(item.slot, item, (a, b) -> a.bonus[index] >= b.bonus[index] ? a : b);
        }
        int pair = best.entrySet().stream().filter(e -> e.getKey() == 3 || e.getKey() == 5)
            .mapToInt(e -> e.getValue().bonus[index]).sum();
        if (two != null && two.bonus[index] > pair)
        {
            best.remove(5);
            best.put(3, two);
        }
        if (best.isEmpty()) return "No positive bonuses found. Item stats may be unavailable.";
        String[] slots = {"Head", "Cape", "Neck", "Weapon", "Body", "Shield", "", "Legs", "", "Hands", "Feet", "", "Ring", "Ammo"};
        StringBuilder out = new StringBuilder("# Bonus candidates\nCheck equip requirements, ammo, charges and sets separately. Single stat only.\n");
        int total = 0;
        for (var item : best.values())
        {
            total += item.bonus[index];
            out.append("\n# ").append(item.slot >= 0 && item.slot < slots.length ? slots[item.slot] : "Slot " + item.slot)
                .append(" +").append(item.bonus[index]).append("\n").append(item.name)
                .append("\n").append(s.items.get(item.name).locations()).append("\n");
        }
        return "# Potential +" + total + "\n" + out;
    }

    private String insights()
    {
        StringBuilder out = new StringBuilder("# Processing options\n");
        if (xp.potential > xp.ready) out.append(format(xp.potential - xp.ready)).append(" potion XP gated. Check Banked XP.\n");
        if (xp.gold() > 0) out.append(format(xp.gold())).append(" gold XP at 40 Smithing.\n");
        if (s.count("Ultracompost") < 2) out.append("Under two loose ultracompost buckets.\n");
        out.append("\n# Spare tools\nReview before freeing space.\n");
        for (String tool : List.of("Hammer", "Saw", "Chisel", "Seed dibber", "Rake", "Spade", "Glassblowing pipe"))
            if (s.count(tool) > 1) out.append(tool).append(" × ").append(s.count(tool)).append("\n");
        out.append("\n# High alchemy review\n");
        if (s.levels.getOrDefault("Magic", 0) < 55) out.append("Requires 55 Magic.\n");
        else
        {
            long casts = Math.min(s.count("Nature rune"), s.count("Fire rune") / 5);
            out.append(casts).append(" casts from loose runes. Standard spellbook. Gross GP per spare, excluding runes. Check reserves first.\n");
            s.alchemy.entrySet().stream().filter(entry -> s.items.get(entry.getKey()).bank > 1)
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
                .forEach(entry -> out.append(entry.getKey()).append(" · ").append(format(entry.getValue())).append(" gp\n"));
        }
        out.append("\n# Seeds in two stores\n");
        if (!s.vaultObserved) out.append("Open Seed Vault and include it in a full export.");
        s.vault.forEach((name, count) ->
        {
            if (s.count(name) > 0) out.append(name).append(" · ").append(s.count(name)).append(" + ").append(count).append(" in vault\n");
        });
        return out.toString();
    }

    private static boolean matches(String name, String query)
    {
        return name.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT));
    }

    private String find(String query)
    {
        StringBuilder out = new StringBuilder();
        int matches = 0;
        for (var item : s.items.entrySet())
        {
            String name = item.getKey();
            var stock = item.getValue();
            if (matches(name, query) && ++matches <= 50)
                out.append("# ").append(name).append(" × ").append(stock.total()).append("\n")
                    .append(stock.locations()).append("\n")
                    .append(s.details.slots.containsKey(name) ? s.details.slots.get(name) + "\n" : "");
        }
        for (var seed : s.vault.entrySet())
        {
            if (matches(seed.getKey(), query) && ++matches <= 50)
                out.append("# ").append(seed.getKey()).append("\nVault ").append(seed.getValue()).append("\n");
        }
        for (var source : s.details.stores.entrySet())
        {
            for (var item : source.getValue().entrySet())
            {
                if (matches(item.getKey(), query) && ++matches <= 50)
                    out.append("# ").append(item.getKey()).append("\n").append(source.getKey())
                        .append(" ").append(item.getValue()).append("\n");
            }
        }
        if (matches > 50) out.insert(0, "First 50 of " + matches + " rows. Narrow your search.\n");
        if (out.length() == 0) out.append("No matching observed items.\n");
        return out.append("\n# Coverage\nBank, bag and worn")
            .append(s.vaultObserved ? ", vault" : "")
            .append(s.details.stores.isEmpty() ? "" : ", " + String.join(", ", s.details.stores.keySet()))
            .append(". Other stores unknown. Extra locations are separate from personal totals.").toString();
    }
}
