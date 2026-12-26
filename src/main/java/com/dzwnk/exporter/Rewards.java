package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

final class Rewards
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("balances")
        .bit("tithe", VarbitID.HOSIDIUS_TITHE_REWARDPOINTS)
        .varp("giants_foundry", VarPlayerID.GIANTS_FOUNDRY_REWARD_SHOP_POINTS)
        .bit("blast_furnace", VarbitID.BLAST_FURNACE_COINSINCOFFER)
        .group("purchases")
        .bit("bigger_sack", VarbitID.MOTHERLODE_BIGGERSACK)
        .bit("ricasso_7", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_RICASSO_7)
        .bit("ricasso_8", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_RICASSO_8)
        .bit("ricasso_9", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_RICASSO_9)
        .bit("ricasso_10", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_RICASSO_10)
        .bit("ricasso_11", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_RICASSO_11)
        .bit("blade_7", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_BLADE_7)
        .bit("blade_8", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_BLADE_8)
        .bit("blade_9", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_BLADE_9)
        .bit("blade_10", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_BLADE_10)
        .bit("blade_11", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_BLADE_11)
        .bit("tip_7", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_TIP_7)
        .bit("tip_8", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_TIP_8)
        .bit("tip_9", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_TIP_9)
        .bit("tip_10", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_TIP_10)
        .bit("tip_11", VarbitID.GIANTS_FOUNDRY_UNLOCKED_MOULD_TIP_11);

    static boolean changed(int bit, int varp)
    {
        return SIGNALS.changed(bit, varp);
    }

    static Map<String, Object> capture(Client client)
    {
        return SIGNALS.read(client);
    }
}
