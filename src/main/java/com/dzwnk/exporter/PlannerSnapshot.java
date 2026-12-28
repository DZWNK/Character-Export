package com.dzwnk.exporter;

import com.dzwnk.exporter.CharacterStateExporterPlugin.ContainerKind;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;

/** Built once on the client thread, then handed to the writer and finally Swing. */
final class PlannerSnapshot
{
    transient Instant time;
    transient final PlanInsights details = new PlanInsights();
    transient String sinceLogin = "Save another complete plan to compare this session.";
    transient String changes = "Save two complete plans to compare changes.";
    transient final Map<String, Double> rates = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    transient final Map<String, Boolean> diaryGoals = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    Long pricedBank;
    java.util.Set<Integer> collection;
    transient boolean bagObserved;
    transient boolean wornObserved;
    transient boolean bankObserved;
    transient boolean bankClosed;
    transient boolean memoryOnly;
    final Map<String, Integer> levels = new TreeMap<>();
    final Map<String, Integer> xp = new TreeMap<>();
    final Map<String, String> quests = new TreeMap<>();
    final List<String> diaries = new ArrayList<>();
    Map<String, Stock> items = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Map<String, Long> vault = new TreeMap<>();
    final List<Gear> gear = new ArrayList<>();
    int tiers = -1;
    int points;
    boolean lumbridgeElite;
    final Map<String, Integer> alchemy = new TreeMap<>();
    boolean complete;
    boolean standard;
    boolean vaultObserved;
    transient String history = "Enable Planner history for daily trends.";
    transient String forecast = "";

    static final class Stock
    {
        long bank, bag, worn;

        long total()
        {
            return bank + bag + worn;
        }

        String locations()
        {
            return ((bank > 0 ? "Bank " + bank : "") + (bag > 0 ? "  Bag " + bag : "")
                + (worn > 0 ? "  Worn " + worn : "")).trim();
        }
    }

    static final class Gear
    {
        final String name;
        final int slot;
        final boolean both;
        final int[] bonus;

        Gear(String name, int slot, boolean both, int... bonus)
        {
            this.name = name;
            this.slot = slot;
            this.both = both;
            this.bonus = bonus;
        }
    }

    long count(String name)
    {
        Stock stock = items.get(name);
        return stock == null ? 0 : stock.total();
    }

    long doses(String name)
    {
        long total = 0;
        for (int n = 1; n <= 4; n++) total += n * count(name + "(" + n + ")");
        return total;
    }

    void load(HoldingsApi.Capture capture, ItemManager manager)
    {
        time = Instant.parse((String) capture.manifest.get("captured_at"));
        bankObserved = capture.observed.containsKey(ContainerKind.BANK);
        bagObserved = capture.observed.containsKey(ContainerKind.INVENTORY);
        wornObserved = capture.observed.containsKey(ContainerKind.EQUIPMENT);
        complete = bankObserved && bagObserved && wornObserved;
        capture.observed.forEach((kind, rows) ->
        {
            for (Map<String, Object> row : rows)
            {
                long amount = ((Number) row.get("owned_quantity")).longValue();
                if (amount <= 0) continue;
                String name = (String) row.get("name");
                int id = (int) row.get("id");
                if (name.isBlank() || name.equalsIgnoreCase("null"))
                {
                    complete = false;
                    name = "Unknown item " + id;
                }
                if (manager != null && kind == ContainerKind.BANK)
                {
                    long price = manager.getItemPrice(id);
                    if (price > 0) pricedBank = (pricedBank == null ? 0 : pricedBank) + amount * price;
                }
                if (manager != null && !items.containsKey(name))
                {
                    var composition = manager.getItemComposition(id);
                    if (composition != null && composition.isGeTradeable() && !composition.isStackable()
                        && composition.getHaPrice() > 0)
                        alchemy.put(name, composition.getHaPrice());
                    ItemStats stats = manager.getItemStats(id);
                    if (stats != null && stats.getEquipment() != null)
                    {
                        var equipment = stats.getEquipment();
                        gear.add(new Gear(name, equipment.getSlot(), equipment.isTwoHanded(),
                            equipment.getStr(), equipment.getRstr(), equipment.getAmagic(), equipment.getPrayer()));
                    }
                }
                Stock stock = items.computeIfAbsent(name, key -> new Stock());
                if (kind == ContainerKind.BANK) stock.bank += amount;
                if (kind == ContainerKind.INVENTORY) stock.bag += amount;
                if (kind == ContainerKind.EQUIPMENT) stock.worn += amount;
            }
        });
    }
}
