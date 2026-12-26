package com.dzwnk.exporter;

import java.util.Map;
import net.runelite.api.Client;

enum OptionalDataset
{
    SLAYER_PROFILE("slayer_profile", "Use Sync Available on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportSlayerProfile(); }
        boolean changed(int bit, int varp) { return SlayerProfile.changed(bit, varp); }
        Map<String, Object> capture(Client c) { return SlayerProfile.capture(c); }
    },
    UNLOCKS("unlocks", "Use Sync Available on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportUnlocks(); }
        boolean changed(int bit, int varp) { return Unlocks.changed(bit, varp); }
        Map<String, Object> capture(Client c) { return Unlocks.capture(c); }
    },
    STORAGE_SIGNALS("storage_signals", "Use Sync Available on a normal world.")
    {
        boolean enabled(CharacterStateExporterConfig c) { return c.exportStorageSignals(); }
        boolean changed(int bit, int varp) { return StorageSignals.changed(bit, varp); }
        Map<String, Object> capture(Client c) { return StorageSignals.capture(c); }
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
    abstract boolean changed(int bit, int varp);
    abstract Map<String, Object> capture(Client client);
}
