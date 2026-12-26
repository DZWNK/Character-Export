package com.dzwnk.exporter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

// Static gameval references keep obsolete and unrelated bits out of the export.
final class SlayerProfile
{
    private static final Map<String, Map<String, Integer>> FIELDS = new LinkedHashMap<>();
    private static final Set<Integer> WATCH = new HashSet<>();

    private static void add(String group, String field, int bit)
    {
        FIELDS.computeIfAbsent(group, ignored -> new LinkedHashMap<>()).put(field, bit);
        WATCH.add(bit);
    }

    static
    {
        WATCH.add(VarbitID.SLAYER_POINTS);
        WATCH.add(VarbitID.SLAYER_TASKS_COMPLETED);
        WATCH.add(VarbitID.SLAYER_WILDERNESS_TASKS_COMPLETED);
        // block_slots
        add("block_slots", "mortimer_1", VarbitID.SLAYER_BLOCKED_MORTIMER_1);
        add("block_slots", "mortimer_2", VarbitID.SLAYER_BLOCKED_MORTIMER_2);
        add("block_slots", "turael_1", VarbitID.SLAYER_BLOCKED_TURAEL_1);
        add("block_slots", "turael_2", VarbitID.SLAYER_BLOCKED_TURAEL_2);
        add("block_slots", "turael_3", VarbitID.SLAYER_BLOCKED_TURAEL_3);
        add("block_slots", "turael_4", VarbitID.SLAYER_BLOCKED_TURAEL_4);
        add("block_slots", "turael_5", VarbitID.SLAYER_BLOCKED_TURAEL_5);
        add("block_slots", "turael_6", VarbitID.SLAYER_BLOCKED_TURAEL_6);
        add("block_slots", "mazchna_1", VarbitID.SLAYER_BLOCKED_MAZCHNA_1);
        add("block_slots", "mazchna_2", VarbitID.SLAYER_BLOCKED_MAZCHNA_2);
        add("block_slots", "mazchna_3", VarbitID.SLAYER_BLOCKED_MAZCHNA_3);
        add("block_slots", "mazchna_4", VarbitID.SLAYER_BLOCKED_MAZCHNA_4);
        add("block_slots", "mazchna_5", VarbitID.SLAYER_BLOCKED_MAZCHNA_5);
        add("block_slots", "mazchna_6", VarbitID.SLAYER_BLOCKED_MAZCHNA_6);
        add("block_slots", "vannaka_1", VarbitID.SLAYER_BLOCKED_VANNAKA_1);
        add("block_slots", "vannaka_2", VarbitID.SLAYER_BLOCKED_VANNAKA_2);
        add("block_slots", "vannaka_3", VarbitID.SLAYER_BLOCKED_VANNAKA_3);
        add("block_slots", "vannaka_4", VarbitID.SLAYER_BLOCKED_VANNAKA_4);
        add("block_slots", "vannaka_5", VarbitID.SLAYER_BLOCKED_VANNAKA_5);
        add("block_slots", "vannaka_6", VarbitID.SLAYER_BLOCKED_VANNAKA_6);
        add("block_slots", "chaeldar_1", VarbitID.SLAYER_BLOCKED_CHAELDAR_1);
        add("block_slots", "chaeldar_2", VarbitID.SLAYER_BLOCKED_CHAELDAR_2);
        add("block_slots", "chaeldar_3", VarbitID.SLAYER_BLOCKED_CHAELDAR_3);
        add("block_slots", "chaeldar_4", VarbitID.SLAYER_BLOCKED_CHAELDAR_4);
        add("block_slots", "chaeldar_5", VarbitID.SLAYER_BLOCKED_CHAELDAR_5);
        add("block_slots", "chaeldar_6", VarbitID.SLAYER_BLOCKED_CHAELDAR_6);
        add("block_slots", "konar_1", VarbitID.SLAYER_BLOCKED_KONAR_1);
        add("block_slots", "konar_2", VarbitID.SLAYER_BLOCKED_KONAR_2);
        add("block_slots", "konar_3", VarbitID.SLAYER_BLOCKED_KONAR_3);
        add("block_slots", "konar_4", VarbitID.SLAYER_BLOCKED_KONAR_4);
        add("block_slots", "konar_5", VarbitID.SLAYER_BLOCKED_KONAR_5);
        add("block_slots", "konar_6", VarbitID.SLAYER_BLOCKED_KONAR_6);
        add("block_slots", "nieve_1", VarbitID.SLAYER_BLOCKED_NIEVE_1);
        add("block_slots", "nieve_2", VarbitID.SLAYER_BLOCKED_NIEVE_2);
        add("block_slots", "nieve_3", VarbitID.SLAYER_BLOCKED_NIEVE_3);
        add("block_slots", "nieve_4", VarbitID.SLAYER_BLOCKED_NIEVE_4);
        add("block_slots", "nieve_5", VarbitID.SLAYER_BLOCKED_NIEVE_5);
        add("block_slots", "nieve_6", VarbitID.SLAYER_BLOCKED_NIEVE_6);
        add("block_slots", "duradel_1", VarbitID.SLAYER_BLOCKED_DURADEL_1);
        add("block_slots", "duradel_2", VarbitID.SLAYER_BLOCKED_DURADEL_2);
        add("block_slots", "duradel_3", VarbitID.SLAYER_BLOCKED_DURADEL_3);
        add("block_slots", "duradel_4", VarbitID.SLAYER_BLOCKED_DURADEL_4);
        add("block_slots", "duradel_5", VarbitID.SLAYER_BLOCKED_DURADEL_5);
        add("block_slots", "duradel_6", VarbitID.SLAYER_BLOCKED_DURADEL_6);
        add("block_slots", "krystilia_1", VarbitID.SLAYER_BLOCKED_KRYSTILIA_1);
        add("block_slots", "krystilia_2", VarbitID.SLAYER_BLOCKED_KRYSTILIA_2);
        add("block_slots", "krystilia_3", VarbitID.SLAYER_BLOCKED_KRYSTILIA_3);
        add("block_slots", "krystilia_4", VarbitID.SLAYER_BLOCKED_KRYSTILIA_4);
        add("block_slots", "krystilia_5", VarbitID.SLAYER_BLOCKED_KRYSTILIA_5);
        add("block_slots", "krystilia_6", VarbitID.SLAYER_BLOCKED_KRYSTILIA_6);
        add("block_slots", "turael_diary", VarbitID.SLAYER_BLOCKED_TURAEL_DIARY);
        add("block_slots", "mazchna_diary", VarbitID.SLAYER_BLOCKED_MAZCHNA_DIARY);
        add("block_slots", "vannaka_diary", VarbitID.SLAYER_BLOCKED_VANNAKA_DIARY);
        add("block_slots", "chaeldar_diary", VarbitID.SLAYER_BLOCKED_CHAELDAR_DIARY);
        add("block_slots", "konar_diary", VarbitID.SLAYER_BLOCKED_KONAR_DIARY);
        add("block_slots", "nieve_diary", VarbitID.SLAYER_BLOCKED_NIEVE_DIARY);
        add("block_slots", "duradel_diary", VarbitID.SLAYER_BLOCKED_DURADEL_DIARY);
        add("block_slots", "krystilia_diary", VarbitID.SLAYER_BLOCKED_KRYSTILIA_DIARY);
        // extensions
        add("extensions", "weighted_longer_frost_dragons", VarbitID.SLAYER_WEIGHTED_LONGER_FROST_DRAGONS);
        add("extensions", "darkbeasts", VarbitID.SLAYER_LONGER_DARKBEASTS);
        add("extensions", "ankou", VarbitID.SLAYER_LONGER_ANKOU);
        add("extensions", "suqah", VarbitID.SLAYER_LONGER_SUQAH);
        add("extensions", "blackdragons", VarbitID.SLAYER_LONGER_BLACKDRAGONS);
        add("extensions", "metaldragons", VarbitID.SLAYER_LONGER_METALDRAGONS);
        add("extensions", "abyssaldemons", VarbitID.SLAYER_LONGER_ABYSSALDEMONS);
        add("extensions", "blackdemons", VarbitID.SLAYER_LONGER_BLACKDEMONS);
        add("extensions", "greaterdemons", VarbitID.SLAYER_LONGER_GREATERDEMONS);
        add("extensions", "bloodveld", VarbitID.SLAYER_LONGER_BLOODVELD);
        add("extensions", "aberrantspectres", VarbitID.SLAYER_LONGER_ABERRANTSPECTRES);
        add("extensions", "aviansies", VarbitID.SLAYER_LONGER_AVIANSIES);
        add("extensions", "mithrildragons", VarbitID.SLAYER_LONGER_MITHRILDRAGONS);
        add("extensions", "cavehorrors", VarbitID.SLAYER_LONGER_CAVEHORRORS);
        add("extensions", "dustdevils", VarbitID.SLAYER_LONGER_DUSTDEVILS);
        add("extensions", "skeletalwyverns", VarbitID.SLAYER_LONGER_SKELETALWYVERNS);
        add("extensions", "gargoyles", VarbitID.SLAYER_LONGER_GARGOYLES);
        add("extensions", "nechryael", VarbitID.SLAYER_LONGER_NECHRYAEL);
        add("extensions", "cavekraken", VarbitID.SLAYER_LONGER_CAVEKRAKEN);
        add("extensions", "spiritualgwd", VarbitID.SLAYER_LONGER_SPIRITUALGWD);
        add("extensions", "scabarites", VarbitID.SLAYER_LONGER_SCABARITES);
        add("extensions", "fossilwyverns", VarbitID.SLAYER_LONGER_FOSSILWYVERNS);
        add("extensions", "adamantdragons", VarbitID.SLAYER_LONGER_ADAMANTDRAGONS);
        add("extensions", "runedragons", VarbitID.SLAYER_LONGER_RUNEDRAGONS);
        add("extensions", "basilisk", VarbitID.SLAYER_LONGER_BASILISK);
        add("extensions", "vampyres", VarbitID.SLAYER_LONGER_VAMPYRES);
        add("extensions", "araxytes", VarbitID.SLAYER_LONGER_ARAXYTES);
        add("extensions", "revenants", VarbitID.SLAYER_LONGER_REVENANTS);
        add("extensions", "custodians", VarbitID.SLAYER_LONGER_CUSTODIANS);
        add("extensions", "wyrms", VarbitID.SLAYER_LONGER_WYRMS);
        add("extensions", "aquanites", VarbitID.SLAYER_LONGER_AQUANITES);
        // toggle_off
        add("toggle_off", "longerrevenants", VarbitID.SLAYER_TOGGLEOFF_LONGERREVENANTS);
        add("toggle_off", "fossilwyvernblock", VarbitID.SLAYER_TOGGLEOFF_FOSSILWYVERNBLOCK);
        add("toggle_off", "superiormobs", VarbitID.SLAYER_TOGGLEOFF_SUPERIORMOBS);
        // rewards
        add("rewards", "unlock_fossilwyvernblock", VarbitID.SLAYER_UNLOCK_FOSSILWYVERNBLOCK);
        add("rewards", "unlock_reddragons", VarbitID.SLAYER_UNLOCK_REDDRAGONS);
        add("rewards", "helm_unlocked", VarbitID.SLAYER_HELM_UNLOCKED);
        add("rewards", "ring_unlocked", VarbitID.SLAYER_RING_UNLOCKED);
        add("rewards", "ammo_unlocked", VarbitID.SLAYER_AMMO_UNLOCKED);
        add("rewards", "autokill_gargoyles", VarbitID.SLAYER_AUTOKILL_GARGOYLES);
        add("rewards", "autokill_rockslugs", VarbitID.SLAYER_AUTOKILL_ROCKSLUGS);
        add("rewards", "autokill_desertlizards", VarbitID.SLAYER_AUTOKILL_DESERTLIZARDS);
        add("rewards", "autokill_zygomites", VarbitID.SLAYER_AUTOKILL_ZYGOMITES);
        add("rewards", "unlock_mithrildragons", VarbitID.SLAYER_UNLOCK_MITHRILDRAGONS);
        add("rewards", "unlock_aviansies", VarbitID.SLAYER_UNLOCK_AVIANSIES);
        add("rewards", "unlock_notedmithrilbars", VarbitID.SLAYER_UNLOCK_NOTEDMITHRILBARS);
        add("rewards", "unlock_tzhaar", VarbitID.SLAYER_UNLOCK_TZHAAR);
        add("rewards", "unlock_bosses", VarbitID.SLAYER_UNLOCK_BOSSES);
        add("rewards", "unlock_lizardmen", VarbitID.SLAYER_UNLOCK_LIZARDMEN);
        add("rewards", "unlock_helm_black", VarbitID.SLAYER_UNLOCK_HELM_BLACK);
        add("rewards", "unlock_helm_green", VarbitID.SLAYER_UNLOCK_HELM_GREEN);
        add("rewards", "unlock_helm_red", VarbitID.SLAYER_UNLOCK_HELM_RED);
        add("rewards", "unlock_superiormobs", VarbitID.SLAYER_UNLOCK_SUPERIORMOBS);
        add("rewards", "unlock_helm_purple", VarbitID.SLAYER_UNLOCK_HELM_PURPLE);
        add("rewards", "unlock_helm_turquoise", VarbitID.SLAYER_UNLOCK_HELM_TURQUOISE);
        add("rewards", "unlock_grotesquekills", VarbitID.SLAYER_UNLOCK_GROTESQUEKILLS);
        add("rewards", "unlock_helm_hydra", VarbitID.SLAYER_UNLOCK_HELM_HYDRA);
        add("rewards", "unlock_basilisk", VarbitID.SLAYER_UNLOCK_BASILISK);
        add("rewards", "unlock_helm_twisted", VarbitID.SLAYER_UNLOCK_HELM_TWISTED);
        add("rewards", "unlock_vampyres", VarbitID.SLAYER_UNLOCK_VAMPYRES);
        add("rewards", "unlock_helm_araxyte", VarbitID.SLAYER_UNLOCK_HELM_ARAXYTE);
        add("rewards", "unlock_storage", VarbitID.SLAYER_UNLOCK_STORAGE);
        add("rewards", "unlock_wildy_extratasks", VarbitID.SLAYER_UNLOCK_WILDY_EXTRATASKS);
        add("rewards", "unlock_warped_creatures", VarbitID.SLAYER_UNLOCK_WARPED_CREATURES);
        add("rewards", "unlock_longer_gryphon", VarbitID.SLAYER_UNLOCK_LONGER_GRYPHON);
        add("rewards", "unlock_longer_frost_dragons", VarbitID.SLAYER_UNLOCK_LONGER_FROST_DRAGONS);
        add("rewards", "unlock_helm_league_6", VarbitID.SLAYER_UNLOCK_HELM_LEAGUE_6);
        add("rewards", "unlock_gryphons", VarbitID.SLAYER_UNLOCK_GRYPHONS);
        add("rewards", "unlock_aquanites", VarbitID.SLAYER_UNLOCK_AQUANITES);
        add("rewards", "unlock_helm_hooded", VarbitID.SLAYER_UNLOCK_HELM_HOODED);
    }

    static boolean changed(int bit, int varp)
    {
        return WATCH.contains(bit) || varp == VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED;
    }

    static Map<String, Object> capture(Client client)
    {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("points", client.getVarbitValue(VarbitID.SLAYER_POINTS));
        data.put("streaks", Map.of(
            "regular", client.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED),
            "wilderness", client.getVarbitValue(VarbitID.SLAYER_WILDERNESS_TASKS_COMPLETED),
            "mortimer", client.getVarpValue(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED)));
        Map<String, Object> raw = new LinkedHashMap<>();
        FIELDS.forEach((group, fields) ->
        {
            Map<String, Integer> values = new LinkedHashMap<>();
            fields.forEach((field, bit) -> values.put(field, client.getVarbitValue(bit)));
            raw.put(group, values);
        });
        data.put("raw", raw);
        return data;
    }

    private SlayerProfile() {}
}
