package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;

final class Bosses
{
    private static final SignalGroups SIGNALS = new SignalGroups()
        .group("counters")
        .varp("armadyl_kills", VarPlayerID.TOTAL_ARMADYL_KILLS)
        .varp("bandos_kills", VarPlayerID.TOTAL_BANDOS_KILLS)
        .varp("saradomin_kills", VarPlayerID.TOTAL_SARADOMIN_KILLS)
        .varp("zamorak_kills", VarPlayerID.TOTAL_ZAMORAK_KILLS)
        .varp("prime_kills", VarPlayerID.TOTAL_PRIME_KILLS)
        .varp("rex_kills", VarPlayerID.TOTAL_REX_KILLS)
        .varp("supreme_kills", VarPlayerID.TOTAL_SUPREME_KILLS)
        .varp("callisto_kills", VarPlayerID.TOTAL_CALLISTO_KILLS)
        .varp("venenatis_kills", VarPlayerID.TOTAL_VENENATIS_KILLS)
        .varp("vetion_kills", VarPlayerID.TOTAL_VETION_KILLS)
        .varp("chaosele_kills", VarPlayerID.TOTAL_CHAOSELE_KILLS)
        .varp("kbd_kills", VarPlayerID.TOTAL_KBD_KILLS)
        .varp("mole_kills", VarPlayerID.TOTAL_MOLE_KILLS)
        .varp("kalphite_kills", VarPlayerID.TOTAL_KALPHITE_KILLS)
        .varp("corp_kills", VarPlayerID.TOTAL_CORP_KILLS)
        .varp("snakeboss_kills", VarPlayerID.TOTAL_SNAKEBOSS_KILLS)
        .varp("chaosfanatic_kills", VarPlayerID.TOTAL_CHAOSFANATIC_KILLS)
        .varp("scorpia_kills", VarPlayerID.TOTAL_SCORPIA_KILLS)
        .varp("crazyarchaeologist_kills", VarPlayerID.TOTAL_CRAZYARCHAEOLOGIST_KILLS)
        .varp("jad_kills", VarPlayerID.TOTAL_JAD_KILLS)
        .varp("kraken_boss_kills", VarPlayerID.TOTAL_KRAKEN_BOSS_KILLS)
        .varp("thermy_kills", VarPlayerID.TOTAL_THERMY_KILLS)
        .varp("cerberus_kills", VarPlayerID.TOTAL_CERBERUS_KILLS)
        .varp("abyssalsire_kills", VarPlayerID.TOTAL_ABYSSALSIRE_KILLS)
        .varp("cata_boss_kills", VarPlayerID.TOTAL_CATA_BOSS_KILLS)
        .varp("wintertodt_kills", VarPlayerID.TOTAL_WINTERTODT_KILLS)
        .varp("hillgiant_boss_kills", VarPlayerID.TOTAL_HILLGIANT_BOSS_KILLS)
        .varp("zuk_kills", VarPlayerID.TOTAL_ZUK_KILLS)
        .varp("derangedarchaeologist_kills", VarPlayerID.TOTAL_DERANGEDARCHAEOLOGIST_KILLS)
        .varp("gargboss_kills", VarPlayerID.TOTAL_GARGBOSS_KILLS)
        .varp("vorkath_kills", VarPlayerID.TOTAL_VORKATH_KILLS)
        .varp("bryophyta_kills", VarPlayerID.TOTAL_BRYOPHYTA_KILLS)
        .varp("hydraboss_kills", VarPlayerID.TOTAL_HYDRABOSS_KILLS)
        .varp("hespori_kills", VarPlayerID.TOTAL_HESPORI_KILLS)
        .varp("mimic_kills", VarPlayerID.TOTAL_MIMIC_KILLS)
        .varp("sarachnis_kills", VarPlayerID.TOTAL_SARACHNIS_KILLS)
        .varp("zalcano_kills", VarPlayerID.TOTAL_ZALCANO_KILLS)
        .varp("nightmare_kills", VarPlayerID.TOTAL_NIGHTMARE_KILLS)
        .varp("nightmare_challenge_kills", VarPlayerID.TOTAL_NIGHTMARE_CHALLENGE_KILLS)
        .varp("tempoross_kills", VarPlayerID.TOTAL_TEMPOROSS_KILLS)
        .varp("nex_kills", VarPlayerID.TOTAL_NEX_KILLS)
        .varp("gotr_kills", VarPlayerID.TOTAL_GOTR_KILLS)
        .varp("muspah_kills", VarPlayerID.TOTAL_MUSPAH_KILLS)
        .varp("artio_kills", VarPlayerID.TOTAL_ARTIO_KILLS)
        .varp("spindel_kills", VarPlayerID.TOTAL_SPINDEL_KILLS)
        .varp("calvarion_kills", VarPlayerID.TOTAL_CALVARION_KILLS)
        .varp("duke_sucellus_kills", VarPlayerID.TOTAL_DUKE_SUCELLUS_KILLS)
        .varp("leviathan_kills", VarPlayerID.TOTAL_LEVIATHAN_KILLS)
        .varp("whisperer_kills", VarPlayerID.TOTAL_WHISPERER_KILLS)
        .varp("vardorvis_kills", VarPlayerID.TOTAL_VARDORVIS_KILLS)
        .varp("vardorvis_awakened_kills", VarPlayerID.TOTAL_VARDORVIS_AWAKENED_KILLS)
        .varp("whisperer_awakened_kills", VarPlayerID.TOTAL_WHISPERER_AWAKENED_KILLS)
        .varp("leviathan_awakened_kills", VarPlayerID.TOTAL_LEVIATHAN_AWAKENED_KILLS)
        .varp("duke_sucellus_awakened_kills", VarPlayerID.TOTAL_DUKE_SUCELLUS_AWAKENED_KILLS)
        .varp("rat_boss_kills", VarPlayerID.TOTAL_RAT_BOSS_KILLS)
        .varp("sol_kills", VarPlayerID.TOTAL_SOL_KILLS)
        .varp("araxxor_kills", VarPlayerID.TOTAL_ARAXXOR_KILLS)
        .varp("amoxliatl_kills", VarPlayerID.TOTAL_AMOXLIATL_KILLS)
        .varp("huey_kills", VarPlayerID.TOTAL_HUEY_KILLS)
        .varp("royal_titan_kills", VarPlayerID.TOTAL_ROYAL_TITAN_KILLS)
        .varp("yama_kills", VarPlayerID.TOTAL_YAMA_KILLS)
        .varp("gemstone_crab_kills", VarPlayerID.TOTAL_GEMSTONE_CRAB_KILLS)
        .varp("gryphon_boss_kills", VarPlayerID.TOTAL_GRYPHON_BOSS_KILLS)
        .varp("cowboss_kills", VarPlayerID.TOTAL_COWBOSS_KILLS)
        .varp("cowboss_hardmode_kills", VarPlayerID.TOTAL_COWBOSS_HARDMODE_KILLS)
        .varp("maggot_king_kills", VarPlayerID.TOTAL_MAGGOT_KING_KILLS)
        .varp("mad_angel_kills", VarPlayerID.TOTAL_MAD_ANGEL_KILLS)
        .group("bests")
        .bit("gargboss_raw", VarbitID.GARGBOSS_FASTESTKILL);

    static boolean changed(int bit, int varp)
    {
        return SIGNALS.changed(bit, varp);
    }

    static Map<String, Object> capture(Client client)
    {
        return SIGNALS.read(client);
    }
}
