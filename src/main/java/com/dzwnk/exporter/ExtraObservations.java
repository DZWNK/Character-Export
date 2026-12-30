package com.dzwnk.exporter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.api.events.GrandExchangeOfferChanged;

/** Mutable observations belong to one login on the client thread. */
final class ExtraObservations
{
    Farming farming = new Farming();
    private final Map<String, Object> offers = new TreeMap<>();

    void disable(OptionalDataset dataset)
    {
        if (dataset == OptionalDataset.FARMING) farming = new Farming();
        if (dataset == OptionalDataset.EXCHANGE) offers.clear();
    }

    boolean observe(GrandExchangeOfferChanged event)
    {
        GrandExchangeOffer offer = event.getOffer();
        if (offer == null || event.getSlot() < 0 || offer.getState() == null)
        {
            return false;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("observed_at", Instant.now().toString());
        row.put("state", offer.getState().name());
        if (offer.getState() != GrandExchangeOfferState.EMPTY)
        {
            row.put("item_id", offer.getItemId());
            row.put("total_quantity", offer.getTotalQuantity());
            row.put("filled_quantity", offer.getQuantitySold());
            row.put("price", offer.getPrice());
            row.put("spent", offer.getSpent());
        }
        offers.put(Integer.toString(event.getSlot()), row);
        return true;
    }

    Map<String, Object> exchange()
    {
        return Map.of("available", !offers.isEmpty(), "slots", new TreeMap<>(offers));
    }
}
