package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

final class StorageSignals
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("leprechaun")
        .bit("rake", VarbitID.FARMING_TOOLS_RAKE)
        .bit("dibber", VarbitID.FARMING_TOOLS_DIBBER)
        .bit("spade", VarbitID.FARMING_TOOLS_SPADE)
        .bit("secateurs", VarbitID.FARMING_TOOLS_SECATEURS)
        .bit("wateringcan", VarbitID.FARMING_TOOLS_WATERINGCAN)
        .bit("trowel", VarbitID.FARMING_TOOLS_TROWEL)
        .bit("buckets", VarbitID.FARMING_TOOLS_BUCKETS)
        .bit("compost", VarbitID.FARMING_TOOLS_COMPOST)
        .bit("supercompost", VarbitID.FARMING_TOOLS_SUPERCOMPOST)
        .bit("fairysecateurs", VarbitID.FARMING_TOOLS_FAIRYSECATEURS)
        .bit("extrabuckets", VarbitID.FARMING_TOOLS_EXTRABUCKETS)
        .bit("ultracompost", VarbitID.FARMING_TOOLS_ULTRACOMPOST)
        .bit("extra2buckets", VarbitID.FARMING_TOOLS_EXTRA2BUCKETS)
        .bit("extracompost", VarbitID.FARMING_TOOLS_EXTRACOMPOST)
        .bit("extrasupercompost", VarbitID.FARMING_TOOLS_EXTRASUPERCOMPOST)
        .bit("plantcure", VarbitID.FARMING_TOOLS_PLANTCURE)
        .bit("bottomless_bucket_type", VarbitID.FARMING_TOOLS_BOTTOMLESS_BUCKET_TYPE)
        .bit("bottomless_bucket_quantity", VarbitID.FARMING_TOOLS_BOTTOMLESS_BUCKET_QUANTITY)
        .bit("extrarakes", VarbitID.FARMING_TOOLS_EXTRARAKES)
        .bit("extradibbers", VarbitID.FARMING_TOOLS_EXTRADIBBERS)
        .bit("extrasecateurs", VarbitID.FARMING_TOOLS_EXTRASECATEURS)
        .bit("extratrowels", VarbitID.FARMING_TOOLS_EXTRATROWELS)
        .bit("extraspades", VarbitID.FARMING_TOOLS_EXTRASPADES)
        .group("essence_pouches")
        .bit("small", VarbitID.SMALL_ESSENCE_POUCH)
        .bit("medium", VarbitID.MEDIUM_ESSENCE_POUCH)
        .bit("large", VarbitID.LARGE_ESSENCE_POUCH)
        .bit("giant", VarbitID.GIANT_ESSENCE_POUCH)
        .bit("colossal", VarbitID.COLOSSAL_ESSENCE_POUCH)
        .group("charges")
        .bit("trident_of_the_seas_quantity", VarbitID.CHARGES_TRIDENT_OF_THE_SEAS_QUANTITY)
        .bit("dizanas_quiver_quantity", VarbitID.CHARGES_DIZANAS_QUIVER_QUANTITY)
        .bit("serpentine_helm_quantity", VarbitID.CHARGES_SERPENTINE_HELM_QUANTITY)
        .bit("toxic_staff_of_the_dead_quantity", VarbitID.CHARGES_TOXIC_STAFF_OF_THE_DEAD_QUANTITY)
        .bit("bow_of_faerdhinen_quantity", VarbitID.CHARGES_BOW_OF_FAERDHINEN_QUANTITY)
        .bit("blade_of_saeldor_quantity", VarbitID.CHARGES_BLADE_OF_SAELDOR_QUANTITY)
        .bit("arclight_quantity", VarbitID.CHARGES_ARCLIGHT_QUANTITY)
        .bit("wilderness_weapon_quantity", VarbitID.CHARGES_WILDERNESS_WEAPON_QUANTITY)
        .bit("bonecrusher_quantity", VarbitID.CHARGES_BONECRUSHER_QUANTITY)
        .bit("ash_sanctifier_quantity", VarbitID.CHARGES_ASH_SANCTIFIER_QUANTITY)
        .bit("circlet_of_water_quantity", VarbitID.CHARGES_CIRCLET_OF_WATER_QUANTITY)
        .bit("bryophytas_staff_quantity", VarbitID.CHARGES_BRYOPHYTAS_STAFF_QUANTITY)
        .bit("crystal_armour_quantity", VarbitID.CHARGES_CRYSTAL_ARMOUR_QUANTITY)
        .bit("sanguinesti_staff_quantity", VarbitID.CHARGES_SANGUINESTI_STAFF_QUANTITY)
        .bit("ring_of_suffering_quantity", VarbitID.CHARGES_RING_OF_SUFFERING_QUANTITY)
        .bit("xerics_talisman_quantity", VarbitID.CHARGES_XERICS_TALISMAN_QUANTITY)
        .bit("venator_bow_quantity", VarbitID.CHARGES_VENATOR_BOW_QUANTITY)
        .bit("toxic_blowpipe_quantity", VarbitID.CHARGES_TOXIC_BLOWPIPE_QUANTITY)
        .bit("crystal_tools_quantity", VarbitID.CHARGES_CRYSTAL_TOOLS_QUANTITY)
        .bit("blood_fury_quantity", VarbitID.CHARGES_BLOOD_FURY_QUANTITY)
        .bit("tome_of_water_quantity", VarbitID.CHARGES_TOME_OF_WATER_QUANTITY)
        .bit("tome_of_fire_quantity", VarbitID.CHARGES_TOME_OF_FIRE_QUANTITY)
        .bit("ring_of_shadows_quantity", VarbitID.CHARGES_RING_OF_SHADOWS_QUANTITY)
        .bit("warped_sceptre_quantity", VarbitID.CHARGES_WARPED_SCEPTRE_QUANTITY)
        .bit("tumekens_shadow_quantity", VarbitID.CHARGES_TUMEKENS_SHADOW_QUANTITY)
        .bit("echo_boots_quantity", VarbitID.CHARGES_ECHO_BOOTS_QUANTITY)
        .bit("soul_bearer_quantity", VarbitID.CHARGES_SOUL_BEARER_QUANTITY)
        .bit("tonalztics_of_ralos_quantity", VarbitID.CHARGES_TONALZTICS_OF_RALOS_QUANTITY)
        .bit("bracelet_of_ethereum_quantity", VarbitID.CHARGES_BRACELET_OF_ETHEREUM_QUANTITY)
        .bit("celestial_ring_quantity", VarbitID.CHARGES_CELESTIAL_RING_QUANTITY)
        .bit("trident_of_the_seas_e_quantity", VarbitID.CHARGES_TRIDENT_OF_THE_SEAS_E_QUANTITY)
        .bit("tome_of_earth_quantity", VarbitID.CHARGES_TOME_OF_EARTH_QUANTITY)
        .bit("crystal_weak_quantity", VarbitID.CHARGES_CRYSTAL_WEAK_QUANTITY)
        .bit("alchemists_amulet_quantity", VarbitID.CHARGES_ALCHEMISTS_AMULET_QUANTITY)
        .bit("giantsoul_amulet_quantity", VarbitID.CHARGES_GIANTSOUL_AMULET_QUANTITY)
        .bit("pendant_of_ates_quantity", VarbitID.CHARGES_PENDANT_OF_ATES_QUANTITY)
        .bit("archivists_folio_quantity", VarbitID.CHARGES_ARCHIVISTS_FOLIO_QUANTITY)
        .bit("obligator_quantity", VarbitID.CHARGES_OBLIGATOR_QUANTITY)
        .bit("zoryas_tome_quantity", VarbitID.CHARGES_ZORYAS_TOME_QUANTITY)
        .bit("eye_of_ayak_quantity", VarbitID.CHARGES_EYE_OF_AYAK_QUANTITY)
        .bit("sailors_amulet_quantity", VarbitID.CHARGES_SAILORS_AMULET_QUANTITY)
        .bit("horn_of_plenty_quantity", VarbitID.CHARGES_HORN_OF_PLENTY_QUANTITY)
        .bit("cowbell_amulet_quantity", VarbitID.CHARGES_COWBELL_AMULET_QUANTITY);

    static boolean changed(int bit, int varp)
    {
        return SIGNALS.contains(bit);
    }

    static Map<String, Object> capture(Client client)
    {
        return SIGNALS.read(client);
    }
}
