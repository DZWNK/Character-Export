package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;

enum OptionalDataset
{
    SLAYER_PROFILE("slayer_profile", "Use Sync Available on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportSlayerProfile(); }
        boolean changed(int bit, int varp, Farming farming) { return SlayerProfile.changed(bit, varp); }
        Map<String, Object> capture(Client c, Farming farming) { return SlayerProfile.capture(c); }
    },
    UNLOCKS("unlocks", "Use Sync Available on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportUnlocks(); }
        boolean changed(int bit, int varp, Farming farming) { return Unlocks.changed(bit, varp); }
        Map<String, Object> capture(Client c, Farming farming) { return Unlocks.capture(c); }
    },
    STORAGE_SIGNALS("storage_signals", "Use Sync Available on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportStorageSignals(); }
        boolean changed(int bit, int varp, Farming farming) { return StorageSignals.changed(bit, varp); }
        Map<String, Object> capture(Client c, Farming farming) { return StorageSignals.capture(c); }
    },
    FARMING("farming", "Visit a supported patch or birdhouse area and wait two ticks.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportFarming(); }
        boolean changed(int bit, int varp, Farming farming) { return farming.changed(bit, varp); }
        Map<String, Object> capture(Client c, Farming farming) { return farming.capture(c, java.time.Instant.now()); }
    };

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
    abstract boolean changed(int bit, int varp, Farming farming);
    abstract Map<String, Object> capture(Client client, Farming farming);
}
