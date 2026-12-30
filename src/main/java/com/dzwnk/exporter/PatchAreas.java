package com.dzwnk.exporter;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.gameval.VarbitID;

/** Primary map regions only. Skip ambiguous boundary regions. */
final class PatchAreas
{
    private static final Map<Integer, String> NAMES = new HashMap<>();
    private static final Map<Integer, SignalGroups> PATCHES = new HashMap<>();

    static
    {
        area(4922, "farming_guild_4922")
            .bit("tree", VarbitID.FARMING_TRANSMIT_G)
            .bit("herb", VarbitID.FARMING_TRANSMIT_E)
            .bit("bush", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_H)
            .bit("allotment_north", VarbitID.FARMING_TRANSMIT_C)
            .bit("allotment_south", VarbitID.FARMING_TRANSMIT_D)
            .bit("big_compost", VarbitID.FARMING_TRANSMIT_N)
            .bit("cactus", VarbitID.FARMING_TRANSMIT_F)
            .bit("spirit_tree", VarbitID.FARMING_TRANSMIT_A)
            .bit("fruit_tree", VarbitID.FARMING_TRANSMIT_K)
            .bit("anima", VarbitID.FARMING_TRANSMIT_M)
            .bit("celastrus", VarbitID.FARMING_TRANSMIT_L)
            .bit("redwood", VarbitID.FARMING_TRANSMIT_I);
        area(5421, "aldarin_5421")
            .bit("hops", VarbitID.FARMING_TRANSMIT_A);
        area(5423, "kastori_5423")
            .bit("calquat", VarbitID.FARMING_TRANSMIT_A)
            .bit("fruit_tree", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_C);
        area(5427, "auburnvale_5427")
            .bit("tree", VarbitID.FARMING_TRANSMIT_A)
            .bit("belladonna", VarbitID.FARMING_TRANSMIT_B);
        area(6192, "civitas_illa_fortis_6192")
            .bit("allotment_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("allotment_2", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_C)
            .bit("herb", VarbitID.FARMING_TRANSMIT_D)
            .bit("compost", VarbitID.FARMING_TRANSMIT_E);
        area(6702, "avium_savannah_6702")
            .bit("hardwood_tree", VarbitID.FARMING_TRANSMIT_A);
        area(6967, "kourend_6967")
            .bit("allotment_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("allotment_2", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_C)
            .bit("herb", VarbitID.FARMING_TRANSMIT_D)
            .bit("compost", VarbitID.FARMING_TRANSMIT_E)
            .bit("spirit_tree", VarbitID.FARMING_TRANSMIT_F);
        area(7223, "kourend_7223")
            .bit("grapes_1", VarbitID.FARMING_TRANSMIT_A1)
            .bit("grapes_2", VarbitID.FARMING_TRANSMIT_A2)
            .bit("grapes_3", VarbitID.FARMING_TRANSMIT_B1)
            .bit("grapes_4", VarbitID.FARMING_TRANSMIT_B2)
            .bit("grapes_5", VarbitID.FARMING_TRANSMIT_C1)
            .bit("grapes_6", VarbitID.FARMING_TRANSMIT_C2)
            .bit("grapes_7", VarbitID.FARMING_TRANSMIT_D1)
            .bit("grapes_8", VarbitID.FARMING_TRANSMIT_D2)
            .bit("grapes_9", VarbitID.FARMING_TRANSMIT_E1)
            .bit("grapes_10", VarbitID.FARMING_TRANSMIT_E2)
            .bit("grapes_11", VarbitID.FARMING_TRANSMIT_F1)
            .bit("grapes_12", VarbitID.FARMING_TRANSMIT_F2);
        area(9265, "lletya_9265")
            .bit("fruit_tree", VarbitID.FARMING_TRANSMIT_A);
        area(9770, "anglers_retreat_9770")
            .bit("hardwood_tree", VarbitID.FARMING_TRANSMIT_A);
        area(9777, "tree_gnome_village_9777")
            .bit("fruit_tree", VarbitID.FARMING_TRANSMIT_A);
        area(9781, "gnome_stronghold_9781")
            .bit("tree", VarbitID.FARMING_TRANSMIT_A)
            .bit("fruit_tree", VarbitID.FARMING_TRANSMIT_B);
        area(10288, "yanille_10288")
            .bit("hops", VarbitID.FARMING_TRANSMIT_A);
        area(10290, "ardougne_10290")
            .bit("bush", VarbitID.FARMING_TRANSMIT_A);
        area(10300, "etceteria_10300")
            .bit("bush", VarbitID.FARMING_TRANSMIT_A)
            .bit("spirit_tree", VarbitID.FARMING_TRANSMIT_B);
        area(10548, "ardougne_10548")
            .bit("allotment_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("allotment_2", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_C)
            .bit("herb", VarbitID.FARMING_TRANSMIT_D)
            .bit("compost", VarbitID.FARMING_TRANSMIT_E);
        area(10551, "seers_village_10551")
            .bit("hops", VarbitID.FARMING_TRANSMIT_A);
        area(11056, "tai_bwo_wannai_11056")
            .bit("calquat", VarbitID.FARMING_TRANSMIT_A);
        area(11058, "brimhaven_11058")
            .bit("fruit_tree", VarbitID.FARMING_TRANSMIT_A)
            .bit("spirit_tree", VarbitID.FARMING_TRANSMIT_B);
        area(11060, "entrana_11060")
            .bit("hops", VarbitID.FARMING_TRANSMIT_A);
        area(11321, "troll_stronghold_11321")
            .bit("herb", VarbitID.FARMING_TRANSMIT_A);
        area(11325, "weiss_11325")
            .bit("herb", VarbitID.FARMING_TRANSMIT_A);
        area(11570, "rimmington_11570")
            .bit("bush", VarbitID.FARMING_TRANSMIT_A);
        area(11573, "taverley_11573")
            .bit("tree", VarbitID.FARMING_TRANSMIT_A);
        area(11828, "falador_11828")
            .bit("tree", VarbitID.FARMING_TRANSMIT_A);
        area(12340, "draynor_manor_12340")
            .bit("belladonna", VarbitID.FARMING_TRANSMIT_A);
        area(12581, "great_conch_12581")
            .bit("coral_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("coral_2", VarbitID.FARMING_TRANSMIT_B)
            .bit("calquat", VarbitID.FARMING_TRANSMIT_C);
        area(12594, "lumbridge_12594")
            .bit("tree", VarbitID.FARMING_TRANSMIT_A);
        area(12596, "champions_guild_12596")
            .bit("bush", VarbitID.FARMING_TRANSMIT_A);
        area(12851, "lumbridge_12851")
            .bit("hops", VarbitID.FARMING_TRANSMIT_A);
        area(12854, "varrock_12854")
            .bit("tree", VarbitID.FARMING_TRANSMIT_A);
        area(13106, "al_kharid_13106")
            .bit("cactus", VarbitID.FARMING_TRANSMIT_A);
        area(13151, "prifddinas_13151")
            .bit("allotment_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("allotment_2", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_C)
            .bit("crystal_tree", VarbitID.FARMING_TRANSMIT_E)
            .bit("compost", VarbitID.FARMING_TRANSMIT_D);
        area(13622, "morytania_13622")
            .bit("mushroom", VarbitID.FARMING_TRANSMIT_A);
        area(14391, "morytania_14391")
            .bit("allotment_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("allotment_2", VarbitID.FARMING_TRANSMIT_B)
            .bit("flower", VarbitID.FARMING_TRANSMIT_C)
            .bit("herb", VarbitID.FARMING_TRANSMIT_D)
            .bit("compost", VarbitID.FARMING_TRANSMIT_E);
        area(15008, "seaweed_15008")
            .bit("seaweed_1", VarbitID.FARMING_TRANSMIT_A)
            .bit("seaweed_2", VarbitID.FARMING_TRANSMIT_B);
        area(15148, "harmony_15148")
            .bit("allotment", VarbitID.FARMING_TRANSMIT_A)
            .bit("herb", VarbitID.FARMING_TRANSMIT_B);

    }

    private static SignalGroups area(int region, String name)
    {
        SignalGroups signals = new SignalGroups().group("patches");
        NAMES.put(region, name);
        PATCHES.put(region, signals);
        return signals;
    }

    static String name(int region) { return NAMES.get(region); }
    static SignalGroups fields(int region) { return PATCHES.get(region); }
}
