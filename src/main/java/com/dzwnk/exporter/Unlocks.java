package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

final class Unlocks
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("prayers")
        .bit("rigour", VarbitID.PRAYER_RIGOUR_UNLOCKED)
        .bit("augury", VarbitID.PRAYER_AUGURY_UNLOCKED)
        .bit("preserve", VarbitID.PRAYER_PRESERVE_UNLOCKED)
        .bit("deadeye", VarbitID.PRAYER_DEADEYE_UNLOCKED)
        .bit("mystic_vigour", VarbitID.PRAYER_MYSTIC_VIGOUR_UNLOCKED)
        .bit("zeal", VarbitID.PRAYER_ZEAL_UNLOCKED)
        .group("travel")
        .bit("cis", VarbitID.ZEAH_FAIRYRING_CIS_UNLOCKED)
        .bit("zeah", VarbitID.ZEAH_TELEPORT_UNLOCKED)
        .bit("slepe", VarbitID.SLEPE_TELEPORT_UNLOCKED)
        .group("respawn")
        .bit("edgeville", VarbitID.EDGEVILLE_SPAWN_UNLOCKED)
        .bit("wilderness", VarbitID.WILDERNESS_SPAWN_UNLOCKED)
        .group("rewards")
        .bit("potion_storage", VarbitID.MM_POTION_STORAGE_UNLOCKED)
        .bit("arceuus_spellbook", VarbitID.ARCEUUS_SPELLBOOK_UNLOCKED)
        .bit("super_antifire", VarbitID.SUPER_ANTIFIRE_UNLOCKED)
        .bit("fertile_soil", VarbitID.FOSSIL_MINE_UNLOCKED_ULTRAFERTILESOIL)
        .bit("more_water", VarbitID.FOSSIL_MINE_UNLOCKED_MOREWATER);

    static boolean changed(int bit, int varp)
    {
        return bit == VarbitID.FARMING_BLOCKWEEDS || SIGNALS.contains(bit);
    }

    static Map<String, Object> capture(Client client)
    {
        Map<String, Object> data = SIGNALS.read(client);
        int weeds = client.getVarbitValue(VarbitID.FARMING_BLOCKWEEDS);
        data.put("auto_weed_raw", weeds);
        if (weeds >= 0 && weeds <= 2)
        {
            data.put("auto_weed_purchased", weeds != 0);
            data.put("auto_weed_enabled", weeds == 2);
        }
        return data;
    }
}
