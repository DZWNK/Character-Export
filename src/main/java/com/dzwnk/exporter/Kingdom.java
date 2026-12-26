package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

final class Kingdom
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("signals")
        .bit("approval", VarbitID.MISC_APPROVAL)
        .bit("coffer", VarbitID.MISC_COFFERS);

    static boolean changed(int bit, int varp)
    {
        return SIGNALS.changed(bit, varp) || varp == VarPlayerID.MISC_QUEST;
    }

    static Map<String, Object> capture(Client client)
    {
        int favour = client.getVarbitValue(VarbitID.MISC_APPROVAL);
        int coins = client.getVarbitValue(VarbitID.MISC_COFFERS);
        if (client.getVarpValue(VarPlayerID.MISC_QUEST) <= 0 || favour < 0 || favour > 127 || coins < 0)
        {
            return Map.of("available", false);
        }
        net.runelite.api.Player player = client.getLocalPlayer();
        net.runelite.api.coords.WorldPoint point = player == null ? null : player.getWorldLocation();
        boolean local = point != null && (point.getRegionID() == 10044 || point.getRegionID() == 10300)
            && client.getTopLevelWorldView() != null && !client.getTopLevelWorldView().isInstance();
        if (!local && (favour == 0 || coins == 0))
        {
            return Map.of("available", false);
        }
        Map<String, Object> data = SIGNALS.read(client);
        data.put("available", true);
        data.put("approval_percent", favour * 100 / 127);
        data.put("in_kingdom", local);
        return data;
    }
}
