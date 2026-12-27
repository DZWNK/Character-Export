package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;

enum OptionalDataset
{
    SLAYER_PROFILE("slayer_profile", "Use Export All Data on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportSlayerProfile(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return SlayerProfile.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return SlayerProfile.capture(c); }
    },
    UNLOCKS("unlocks", "Export on a normal world. Respawn unlocks do not identify your active spawn point.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportUnlocks(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return Unlocks.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return Unlocks.capture(c); }
    },
    STORAGE_SIGNALS("storage_signals", "Check your tools or essence pouches, then export. Raw readings may be older.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportStorageSignals(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return StorageSignals.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return StorageSignals.capture(c); }
    },
    FARMING("farming", "Visit a supported patch or birdhouse area and wait two ticks.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportFarming(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return observations.farming.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return observations.farming.capture(c, java.time.Instant.now()); }
    },
    BOSSES("bosses", "Use Export All Data on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportBosses(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return Bosses.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return Bosses.capture(c); }
    },
    HOUSE("house", "Use Export All Data on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportHouse(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return House.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return House.capture(c); }
    },
    REWARDS("rewards", "Use Export All Data on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportRewards(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return Rewards.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return Rewards.capture(c); }
    },
    KINGDOM("kingdom", "Visit Miscellania and use Export All Data.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportKingdom(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return Kingdom.changed(bit, varp); }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return Kingdom.capture(c); }
    },
    EXCHANGE("exchange", "Wait for a Grand Exchange slot update.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportExchange(); }
        boolean changed(int bit, int varp, ExtraObservations observations) { return false; }
        Map<String, Object> capture(Client c, ExtraObservations observations) { return observations.exchange(); }
    };

    static boolean partial(String key)
    {
        for (OptionalDataset dataset : ALL)
        {
            if (dataset.key.equals(key)) return dataset != SLAYER_PROFILE;
        }
        return false;
    }

    static final OptionalDataset[] ALL = values();
    final String key;
    final String file;
    final String hint;

    OptionalDataset(String key, String hint)
    {
        this.key = key;
        this.file = key + ".json";
        this.hint = hint;
    }

    abstract boolean enabled(CharacterStateExporterConfig config);
    abstract boolean changed(int bit, int varp, ExtraObservations observations);
    abstract Map<String, Object> capture(Client client, ExtraObservations observations);
}
