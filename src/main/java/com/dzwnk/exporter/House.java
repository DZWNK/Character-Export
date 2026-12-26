package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

final class House
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("fixtures")
        .bit("jewellery_box", VarbitID.POH_JEWELLERYBOX_MULTI)
        .varp("nexus_amulets", VarPlayerID.POH_NEXUS_AMULETS)
        .group("nexus")
        .varp("teleport", VarPlayerID.POH_NEXUS_TELEPORT)
        .varp("teleport1", VarPlayerID.POH_NEXUS_TELEPORT1)
        .varp("teleport2", VarPlayerID.POH_NEXUS_TELEPORT2)
        .varp("teleport3", VarPlayerID.POH_NEXUS_TELEPORT3)
        .varp("teleport4", VarPlayerID.POH_NEXUS_TELEPORT4)
        .varp("teleport5", VarPlayerID.POH_NEXUS_TELEPORT5)
        .varp("teleport6", VarPlayerID.POH_NEXUS_TELEPORT6)
        .varp("teleport7", VarPlayerID.POH_NEXUS_TELEPORT7)
        .varp("teleport8", VarPlayerID.POH_NEXUS_TELEPORT8)
        .varp("teleport9", VarPlayerID.POH_NEXUS_TELEPORT9);

    static boolean changed(int bit, int varp)
    {
        return SIGNALS.changed(bit, varp);
    }

    static Map<String, Object> capture(Client client)
    {
        return SIGNALS.read(client);
    }
}
