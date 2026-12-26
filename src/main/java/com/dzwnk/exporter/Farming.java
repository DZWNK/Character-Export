package com.dzwnk.exporter;

import java.util.Map;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Set;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

final class Farming
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("contract")
        .bit("discussed", VarbitID.FARMGUILD_CONTRACT_DISCUSSED)
        .bit("complete", VarbitID.FARMGUILD_CONTRACT_COMPLETE)
        .bit("level", VarbitID.FARMGUILD_CONTRACT_LEVEL)
        .bit("type", VarbitID.FARMGUILD_CONTRACT_TYPE)
        .bit("count", VarbitID.FARMGUILD_CONTRACT_COUNT);

    private static final String[] CROPS = {
        "unknown",
        "redberries", "cadavaberries", "dwellberries", "jangerberries", "whiteberries", "poison_ivy",
        "oak", "willow", "maple", "yew", "magic", "apple",
        "banana", "orange", "curry", "pineapple", "papaya", "palm",
        "dragonfruit", "guam", "marrentill", "tarromin", "harralander", "ranarr",
        "toadflax", "irit", "avantoe", "kwuarm", "snapdragon", "cadantine",
        "lantadyme", "dwarf_weed", "torstol", "marigold", "rosemary", "nasturtium",
        "woad", "limpwurt", "white_lily", "potato", "onion", "cabbage",
        "tomato", "sweetcorn", "strawberry", "watermelon", "snape_grass", "cactus",
        "potato_cactus", "redwood", "celastrus"
    };
    private static final Set<Integer> ISLAND = Set.of(14650, 14651, 14652, 14906, 14907, 15162, 15163);
    private static final Map<String, Integer> HOUSES = Map.of(
        "meadow_north", VarPlayerID.BIRDHOUSE_TRANSMIT_A,
        "meadow_south", VarPlayerID.BIRDHOUSE_TRANSMIT_B,
        "valley_northeast", VarPlayerID.BIRDHOUSE_TRANSMIT_C,
        "valley_southwest", VarPlayerID.BIRDHOUSE_TRANSMIT_D);

    private final Map<String, Object> areas = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> houses = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> seaweed = new LinkedHashMap<>();
    private int region = -1;
    private boolean settled;

    void leavingRegion()
    {
        region = -1;
        settled = false;
    }

    boolean changed(int bit, int varp)
    {
        SignalGroups local = PatchAreas.fields(region);
        return SIGNALS.contains(bit) || varp == VarPlayerID.FARMGUILD_CONTRACT
            || (settled && ((local != null && local.contains(bit))
                || (ISLAND.contains(region) && HOUSES.containsValue(varp))));
    }

    private static int currentRegion(Client client)
    {
        Player player = client.getLocalPlayer();
        WorldPoint point = player == null ? null : player.getWorldLocation();
        return point == null || point.getPlane() != 0 || client.getTopLevelWorldView() == null
            || client.getTopLevelWorldView().isInstance() ? -1 : point.getRegionID();
    }

    // Only a game tick may advance the load guard. Manual sync cannot bypass it.
    boolean advance(Client client)
    {
        int next = currentRegion(client);
        if (region != next)
        {
            region = next;
            settled = false;
            return false;
        }
        if (settled || region < 0)
        {
            return false;
        }
        settled = true;
        return PatchAreas.fields(region) != null || ISLAND.contains(region);
    }

    Map<String, Object> capture(Client client, Instant now)
    {
        Map<String, Object> data = SIGNALS.read(client);
        data.put("contract_raw", client.getVarpValue(VarPlayerID.FARMGUILD_CONTRACT));
        int type = client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_TYPE);
        if (client.getVarbitValue(VarbitID.FARMGUILD_CONTRACT_COMPLETE) == 0 && type > 0 && type < CROPS.length)
        {
            data.put("contract_crop_signal", CROPS[type]);
        }
        if (settled && currentRegion(client) == region)
        {
            SignalGroups local = PatchAreas.fields(region);
            if (local != null)
            {
                Map<String, Object> reading = local.read(client);
                reading.put("observed_at", now.toString());
                areas.put(PatchAreas.name(region), reading);
            }
            if (region == 15008)
            {
                observeSeaweed("north", client.getVarbitValue(VarbitID.FARMING_TRANSMIT_A), now);
                observeSeaweed("south", client.getVarbitValue(VarbitID.FARMING_TRANSMIT_B), now);
            }
            if (ISLAND.contains(region))
            {
                HOUSES.forEach((key, id) -> observeHouse(key, client.getVarpValue(id), now));
            }
        }
        data.put("areas", new LinkedHashMap<>(areas));
        data.put("seaweed", new LinkedHashMap<>(seaweed));
        data.put("birdhouses", new LinkedHashMap<>(houses));
        return data;
    }

    private void observeSeaweed(String key, int value, Instant now)
    {
        Map<String, Object> previous = seaweed.get(key);
        if (previous != null && Integer.valueOf(value).equals(previous.get("raw")))
        {
            return;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("raw", value);
        row.put("first_seen_at", now.toString());
        String state = value < 0 || value > 16 ? "unknown" : value < 4 ? "unplanted"
            : value < 8 ? "growing" : value < 11 ? "harvestable" : value < 14 ? "diseased" : "dead";
        row.put("state", state);
        if ("growing".equals(state))
        {
            // The ten-minute cycle phase and future disease are unknown.
            row.put("estimated_ready_at", now.plusSeconds((8 - value) * 600L).toString());
        }
        seaweed.put(key, row);
    }

    private void observeHouse(String key, int value, Instant now)
    {
        Map<String, Object> previous = houses.get(key);
        if (previous != null && Integer.valueOf(value).equals(previous.get("raw")))
        {
            return;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("raw", value);
        row.put("first_seen_at", now.toString());
        String state = value < 0 || value > 27 ? "unknown"
            : value == 0 ? "empty" : value % 3 == 0 ? "seeded" : "built";
        row.put("state", state);
        if ("seeded".equals(state))
        {
            row.put("estimated_ready_at", now.plusSeconds(50 * 60).toString());
        }
        houses.put(key, row);
    }
}
