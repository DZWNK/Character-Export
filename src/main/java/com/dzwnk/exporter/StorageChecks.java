package com.dzwnk.exporter;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.api.Client;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;

/** Best-effort Check readings. Never persist messages or fold checked amounts into ownership. */
final class StorageChecks
{
    private static final Map<String, int[]> CARRIED = Map.of(
        "herb sack", new int[]{ItemID.SLAYER_HERB_SACK, ItemID.SLAYER_HERB_SACK_OPEN,
            ItemID.SLAYER_HERB_SACK_SILK, ItemID.SLAYER_HERB_SACK_SILK_OPEN},
        "gem bag", new int[]{ItemID.GEM_BAG, ItemID.GEM_BAG_OPEN, ItemID.GEM_SACK, ItemID.GEM_SACK_OPEN},
        "log basket", new int[]{ItemID.LOG_BASKET_CLOSED, ItemID.LOG_BASKET_OPEN, ItemID.FORESTRY_BASKET_CLOSED, ItemID.FORESTRY_BASKET_OPEN},
        "fish barrel", new int[]{ItemID.FISH_BARREL_CLOSED, ItemID.FISH_BARREL_OPEN, ItemID.FISH_SACK_BARREL_CLOSED, ItemID.FISH_SACK_BARREL_OPEN},
        "coal bag", new int[]{ItemID.COAL_BAG, ItemID.COAL_BAG_OPEN});
    private static final Pattern ROW = Pattern.compile(
        "(?i)(?:^|[,;\\n:]\\s*|\\band\\s+)(?:(\\d{1,5})\\s*[×x]\\s+([a-z][a-z '-]{1,45})|([a-z][a-z '-]{1,45}):\\s*(\\d{1,5}))(?=[.;,\\n]|$)");
    private static final Pattern COAL = Pattern.compile("(?i)\\b(\\d{1,3}) pieces? of coal\\b");
    private final Map<String, Map<String, Long>> readings = new TreeMap<>();
    private final Map<String, Instant> times = new TreeMap<>();
    private String listing;
    private boolean boxSeen;

    void tick(Client client)
    {
        listing = null;
        Widget box = client.getWidget(InterfaceID.Objectbox.TEXT);
        boolean visible = box != null && !box.isHidden() && box.getText() != null && !box.getText().isBlank();
        if (visible && !boxSeen) message(client, box.getText());
        listing = null;
        boxSeen = visible;
    }

    void message(Client client, String text)
    {
        if (text == null || text.length() > 4096) return;
        String line = text.replace("<br>", "\n").replaceAll("<[^>]*>", "").strip();
        String lower = line.toLowerCase(Locale.ROOT).replace("gem sack", "gem bag");
        for (var entry : CARRIED.entrySet())
        {
            if (!lower.contains(entry.getKey())) continue;
            ItemContainer bag = client.getItemContainer(InventoryID.INV);
            if (bag == null || java.util.Arrays.stream(entry.getValue()).noneMatch(bag::contains)) return;
            listing = entry.getKey();
            readings.remove(listing);
            if (lower.contains("empty") || lower.contains("emptied")) { listing = null; return; }
            int colon = line.indexOf(':');
            if (colon >= 0) line = line.substring(colon + 1).strip();
            break;
        }
        if (listing == null || line.isEmpty()) return;
        Map<String, Long> parsed = parse(line);
        if (parsed.isEmpty()) { listing = null; return; }
        readings.computeIfAbsent(listing, key -> new TreeMap<>()).putAll(parsed);
        times.put(listing, Instant.now());
    }

    static Map<String, Long> parse(String line)
    {
        Map<String, Long> items = new TreeMap<>();
        Matcher coal = COAL.matcher(line);
        if (coal.find()) items.put("Coal", Long.parseLong(coal.group(1)));
        Matcher match = ROW.matcher(line);
        while (match.find())
        {
            String item = match.group(match.group(1) == null ? 3 : 2).strip();
            long count = Long.parseLong(match.group(match.group(1) == null ? 4 : 1));
            if (count > 0) items.put(item, count);
        }
        return items;
    }

    void include(PlanInsights target)
    {
        readings.forEach((name, stock) -> target.stores.put(name + " · checked " +
            PlanInsights.TIME.format(times.get(name)), new TreeMap<>(stock)));
    }
}
