package com.dzwnk.exporter;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import net.runelite.api.Experience;
import static com.dzwnk.exporter.BankedXp.format;

/** User recipes reserve a tool once and consume supplies per trip. */
final class CustomPlan
{
    static final String EXAMPLE = "Gold trip\n27 Gold ore\nKeep Goldsmith gauntlets\nLevel 70 Smithing";
    static final String GUIDE = "# One line per requirement\nFirst line · plan name\n27 Gold ore\nKeep Hammer\nGear Fire cape\nLevel 70 Smithing\nQuest Making History\nDiary Karamja easy\n\nUse exact item names. Gear checks ownership. Levels and quests are goals, not automatic unlock checks.";
    final String title;
    final Map<String, Long> costs = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Map<String, String> tools = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Map<String, Integer> levels = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Map<String, String> goals = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    CustomPlan(String recipe)
    {
        String[] lines = recipe.strip().split("\\R");
        title = lines[0].strip();
        if (title.length() > 32 || title.isEmpty() || title.startsWith("<") || title.startsWith("#")
            || title.equals("New plan…") || lines.length < 2 || lines.length > 41 || recipe.length() > 2400)
            throw new IllegalArgumentException("Name your plan (1–32 characters) and add 1–40 lines.");
        for (int i = 1; i < lines.length; i++)
        {
            String line = lines[i].strip();
            if (line.isEmpty()) continue;
            String[] words = line.split("\\s+", 2);
            String error = "Check line " + (i + 1) + ". See examples below.";
            if (words.length != 2 || line.length() > 100) throw new IllegalArgumentException(error);
            String key = words[0].toLowerCase(java.util.Locale.ROOT);
            String value = words[1];
            switch (key)
            {
                case "keep": case "gear": tools.put(value, key); break;
                case "quest": case "diary": goals.put(value, key); break;
                case "level":
                    String[] target = value.split("\\s+", 2);
                    if (target.length != 2 || !target[0].matches("[1-9][0-9]?")) throw new IllegalArgumentException(error);
                    levels.put(target[1], Integer.valueOf(target[0]));
                    break;
                default:
                    if (!key.matches("[1-9][0-9]{0,8}")) throw new IllegalArgumentException(error);
                    costs.merge(value, Long.valueOf(key), Long::sum);
            }
        }
    }

    String report(PlannerSnapshot s, int trips)
    {
        if (s == null || !s.complete || !s.standard) return "Open your bank and export a complete plan first.";
        StringBuilder out = new StringBuilder();
        long capacity = Long.MAX_VALUE;
        String limit = "";
        for (var entry : tools.entrySet())
        {
            String name = entry.getKey();
            var stock = s.items.get(name);
            boolean have = stock != null && stock.total() > 0;
            if (!have) { capacity = 0; limit = name; }
            out.append(have ? "✓ " : "Need ").append(name).append("\n");
            if (have) out.append(stock.locations()).append("\n");
        }
        for (var entry : costs.entrySet())
        {
            String name = entry.getKey();
            long owned = Math.max(0, s.count(name) - (tools.containsKey(name) ? 1 : 0));
            long perTrip = entry.getValue();
            if (owned / perTrip < capacity) { capacity = owned / perTrip; limit = name; }
            long needed = perTrip * trips;
            out.append("\n# ").append(name).append("\n").append(owned).append(" of ").append(needed)
                .append(owned < needed ? " · need " + (needed - owned) : " · ready").append('\n');
        }
        if (capacity != Long.MAX_VALUE)
            out.insert(0, "# " + format(capacity) + " trips by stock\nLimited by " + limit + "\n\n");
        goals.forEach((name, kind) ->
        {
            Boolean done = kind.equals("quest") ? s.quests.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name))
                .map(e -> "FINISHED".equals(e.getValue())).findFirst().orElse(null) : s.diaryGoals.get(name);
            out.append("\n# ").append(name).append(done == null ? "\nUnknown · check name or refresh\n" : done ? "\nComplete\n" : "\nUnfinished\n");
        });
        levels.forEach((name, level) ->
        {
            out.append("\n# ").append(name).append(" ").append(level).append("\n");
            Integer current = s.xp.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name))
                .map(Map.Entry::getValue).findFirst().orElse(null);
            if (current == null) { out.append("Unknown skill or missing XP\n"); return; }
            long gap = Math.max(0, Experience.getXpForLevel(level) - current);
            if (gap == 0) { out.append("Reached\n"); return; }
            out.append(format(gap)).append(" XP left\n");
            BankedXp banked = new BankedXp(s);
            if (name.equalsIgnoreCase("Herblore")) out.append(format(banked.ready)).append(" mixable XP\n");
            if (name.equalsIgnoreCase("Smithing") && s.levels.getOrDefault("Smithing", 0) >= 40)
                out.append(format(banked.gold())).append(" gold ore XP\n");
            Double rate = s.rates.get(name);
            if (rate != null && rate > 0 && s.time != null)
                out.append("At ").append(format(Math.round(rate))).append(" XP/day\n~")
                    .append(LocalDate.ofInstant(s.time, java.time.ZoneId.systemDefault()).plusDays((long) Math.ceil(gap / rate))).append('\n');
            else out.append("No sustained XP trend yet.\n");
        });
        return out + "\nBank, bag and worn only. Gear checks ownership. Trip counts assume the listed recipe.";
    }
}
