package com.dzwnk.exporter;

import java.util.Locale;
import net.runelite.api.Experience;

/** Conservative single-batch model. Reserve shared water once, highest XP first. */
final class BankedXp
{
    private final PlannerSnapshot s;
    final StringBuilder detail = new StringBuilder();
    double ready;
    double potential;
    long water;

    BankedXp(PlannerSnapshot snapshot)
    {
        s = snapshot;
        water = s.count("Vial of water");
        potion(72, 162.5, "Ranging", "Dwarf weed", "Dwarf weed", "Wine of zamorak");
        potion(63, 142.5, "Super restore", "Snapdragon", "Snapdragon", "Red spiders' eggs");
        potion(55, 125, "Super strength", "Kwuarm", "Kwuarm", "Limpwurt root");
        potion(45, 100, "Super attack", "Irit leaf", "Irit", "Eye of newt");
        potion(38, 87.5, "Prayer", "Ranarr weed", "Ranarr", "Snape grass");
        potion(26, 67.5, "Energy", "Harralander", "Harralander", "Chocolate dust");
    }

    private void potion(int level, double xp, String name, String herb, String base, String secondary)
    {
        long unf = s.count(base + " potion (unf)");
        long clean = s.count(herb);
        long total = unf + clean;
        if (total == 0) return;
        long extras = s.count(secondary);
        boolean available = s.levels.getOrDefault("Herblore", 0) >= level
            && "FINISHED".equals(s.quests.get("Druidic Ritual"));
        long batches = available ? Math.min(extras, unf + Math.min(water, clean)) : 0;
        long needed = Math.max(0, clean - water);
        water -= Math.max(0, batches - unf);
        ready += batches * xp;
        potential += total * xp;
        detail.append("\n# ").append(name).append(" · ").append(level).append("\n")
            .append(unf).append(" unf + ").append(clean).append(" clean\n")
            .append(batches).append(" now · ").append(format(batches * xp)).append(" XP\n");
        if (!available) detail.append("Check level / Druidic Ritual\n");
        if (total > extras) detail.append("Need ").append(total - extras).append(" ").append(secondary).append("\n");
        if (needed > 0) detail.append("Water short by ").append(needed).append(" for this batch\n");
    }

    double gold()
    {
        return s.count("Gold ore") * (s.count("Goldsmith gauntlets") > 0 ? 56.2 : 22.5);
    }

    static String format(double xp)
    {
        return String.format(Locale.US, xp == Math.floor(xp) ? "%,.0f" : "%,.1f", xp);
    }

    String projection(String skill, double gain)
    {
        int current = s.xp.get(skill);
        int level = Math.min(99, Experience.getLevelForXp((int) Math.min(200_000_000, current + gain)));
        return format(gain) + " XP → level " + level;
    }

    String report()
    {
        if (s.levels.isEmpty()) return "Enable Character and export again.";
        boolean bonus = s.count("Goldsmith gauntlets") > 0;
        return "# Herblore · ready now\n" + projection("Herblore", ready)
            + "\n# With missing inputs\n" + projection("Herblore", potential)
            + "\nSix recipes. Clean herbs and unfinished potions only. Assumes all unlocks for potential."
            + "\nWater reserved in order for ready batches.\n"
            + (s.quests.isEmpty() ? "Enable Quests to verify Druidic Ritual.\n" : "")
            + detail + "\n# Gold · furnace\n" + s.count("Gold ore") + " ore\n"
            + (s.levels.getOrDefault("Smithing", 0) < 40 ? "Needs 40 Smithing\n" : projection("Smithing", gold()) + "\n")
            + (bonus ? "Wear Goldsmith gauntlets for 56.2 XP each." : "22.5 XP each.");
    }
}
