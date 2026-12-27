package com.dzwnk.exporter;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import static com.dzwnk.exporter.BankedXp.format;

/** Extra locations never enter the personal holdings count. Kept in memory for one complete plan. */
final class PlanInsights
{
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss").withZone(ZoneId.systemDefault());
    final Map<String, Map<String, Long>> stores = new TreeMap<>();
    final Map<String, String> slots = new TreeMap<>();
    private static final int[] TABS = {VarbitID.BANK_TAB_1, VarbitID.BANK_TAB_2, VarbitID.BANK_TAB_3,
        VarbitID.BANK_TAB_4, VarbitID.BANK_TAB_5, VarbitID.BANK_TAB_6, VarbitID.BANK_TAB_7,
        VarbitID.BANK_TAB_8, VarbitID.BANK_TAB_9};

    void add(String source, List<Map<String, Object>> rows, String unit)
    {
        Map<String, Long> stock = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (var row : rows)
        {
            long n = ((Number) row.get(unit)).longValue();
            String name = (String) row.get("name");
            if (n > 0 && name != null && !name.isBlank()) stock.merge(name, n, Long::sum);
        }
        stores.put(source, stock);
    }

    void tabs(Client client, List<Map<String, Object>> rows)
    {
        int[] bounds = new int[TABS.length];
        int end = 0;
        for (int i = 0; i < bounds.length; i++)
            bounds[i] = end += client.getVarbitValue(TABS[i]);
        for (var row : rows)
        {
            if (Boolean.TRUE.equals(row.get("placeholder"))) continue;
            int slot = (int) row.get("slot");
            int tab = 0;
            while (tab < bounds.length && slot >= bounds[tab]) tab++;
            String location = (tab == bounds.length ? "Main" : "Tab " + (tab + 1)) + " · slot " + (slot + 1);
            slots.merge((String) row.get("name"), location, (a, b) -> a + ", " + b);
        }
    }

    void tools(Map<?, ?> raw)
    {
        Map<String, Long> stored = new TreeMap<>();
        Map.of("Rake", "rake", "Seed dibber", "dibber", "Spade", "spade", "Secateurs", "secateurs",
            "Gardening trowel", "trowel", "Ultracompost", "ultracompost", "Plant cure", "plantcure",
            "Magic secateurs", "fairysecateurs", "Compost", "compost", "Supercompost", "supercompost")
            .forEach((name, key) ->
            {
                if (!(raw.get(key) instanceof Number)) return;
                long n = ((Number) raw.get(key)).longValue();
                boolean compost = key.endsWith("compost");
                Object extra = raw.get("extra" + key + (compost || key.equals("secateurs") ? "" : "s"));
                if (extra instanceof Number) n += ((Number) extra).longValue() * (compost ? 256 : 2);
                if (n > 0) stored.put(name, n);
            });
        stores.put("Tool leprechaun", stored);
    }

    void extra(Client client, CharacterStateExporterPlugin plugin)
    {
        Map<Integer, String> ids = Map.of(InventoryID.SEED_BOX, "Seed box", InventoryID.TACKLE_BOX, "Tackle box",
            InventoryID.FORESTRY_KIT, "Forestry kit", InventoryID.HUNTSMANS_KIT, "Huntsman's kit",
            InventoryID.PREPOT_DEVICE_INV, "Chugging barrel", InventoryID.POH_COSTUMES, "Costume room");
        ids.forEach((id, label) ->
        {
            ItemContainer container = client.getItemContainer(id);
            if (container != null) add(label, plugin.containerRows(CharacterStateExporterPlugin.ContainerKind.INVENTORY,
                container.getItems()), "owned_quantity");
        });
        int[] bits = {VarbitID.PLANK_SACK_PLAIN, VarbitID.PLANK_SACK_OAK, VarbitID.PLANK_SACK_TEAK,
            VarbitID.PLANK_SACK_MAHOGANY, VarbitID.PLANK_SACK_CAMPHOR, VarbitID.PLANK_SACK_IRONWOOD,
            VarbitID.PLANK_SACK_ROSEWOOD};
        String[] names = {"Plank", "Oak plank", "Teak plank", "Mahogany plank", "Camphor plank", "Ironwood plank", "Rosewood plank"};
        Map<String, Long> planks = new TreeMap<>();
        for (int i = 0; i < bits.length; i++)
        {
            long amount = client.getVarbitValue(bits[i]);
            if (amount > 0) planks.put(names[i], amount);
        }
        stores.put("Plank sack", planks);
    }

    String changes(PlannerSnapshot before, PlannerSnapshot now)
    {
        if (before == null || before.time == null || !before.complete || !before.standard || !now.complete
            || !now.standard || now.time == null || now.time.isBefore(before.time))
            return "Save two complete plans for this character to compare changes.";
        StringBuilder out = new StringBuilder("# Since ").append(TIME.format(before.time)).append("\n");
        if (!now.xp.isEmpty() && now.xp.keySet().equals(before.xp.keySet()))
        {
            long gain = now.xp.entrySet().stream().mapToLong(e -> (long) e.getValue() - before.xp.get(e.getKey())).sum();
            out.append("XP ").append(delta(gain)).append("\nQuest points ").append(delta(now.points - before.points)).append('\n');
        }
        if (before.tiers >= 0 && now.tiers >= 0) out.append("Diary tiers ").append(delta(now.tiers - before.tiers)).append('\n');
        if (before.pricedBank != null && now.pricedBank != null)
            out.append("Priced bank ").append(delta(now.pricedBank - before.pricedBank)).append(" gp\nIncludes price changes.\n");
        if (now.collection != null && before.collection != null)
        {
            var added = new TreeSet<>(now.collection);
            added.removeAll(before.collection);
            out.append("Newly seen log IDs ").append(added.size()).append("\nVisited pages only.\n");
        }
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        names.addAll(before.items.keySet());
        names.addAll(now.items.keySet());
        StringBuilder moves = new StringBuilder();
        out.append("\n# Net item changes\nBank + bag + worn\n");
        int count = 0;
        for (String name : names)
        {
            long diff = now.count(name) - before.count(name);
            if (diff != 0)
            {
                out.append(name).append(" ").append(delta(diff)).append('\n');
                count++;
            }
            else if (!before.items.get(name).locations().equals(now.items.get(name).locations()))
                moves.append(name).append("\n").append(before.items.get(name).locations()).append(" → ")
                    .append(now.items.get(name).locations()).append('\n');
        }
        if (count == 0) out.append("No net change\n");
        if (moves.length() > 0) out.append("\n# Same total, new location\n").append(moves);
        return out.toString();
    }

    private static String delta(long n)
    {
        return (n > 0 ? "+" : "") + format(n);
    }
}
