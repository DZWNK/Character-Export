package com.dzwnk.exporter;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.client.config.ConfigManager;

/** Presets only manage the thirteen file switches in the main sidebar. */
final class ExportPresets
{
    static final String GROUP = "characterStateExporter";
    static final String CUSTOM = "customCoreFiles";
    static final String DISMISSED = "setupDismissed";

    enum Source
    {
        CHARACTER("Character", "exportCharacter"),
        QUESTS("Quests", "exportQuests"),
        DIARIES("Diaries", "exportDiaries"),
        COMBAT_ACHIEVEMENTS("Combat achievements", "exportCombatAchievements"),
        COLLECTION_LOG("Collection log", "exportCollectionLog"),
        BANK("Bank", "exportBank"),
        INVENTORY("Inventory", "exportInventory"),
        EQUIPMENT("Equipment", "exportEquipment"),
        RUNE_POUCH("Rune pouch", "exportRunePouch"),
        LOOTING_BAG("Looting bag", "exportLootingBag"),
        POTION_STORAGE("Potion storage", "exportPotionStorage"),
        SEED_VAULT("Seed vault", "exportSeedVault"),
        GROUP_STORAGE("Group storage", "exportGroupStorage");

        final String label;
        final String key;

        Source(String label, String key)
        {
            this.label = label;
            this.key = key;
        }
    }

    enum Choice
    {
        PROGRESS("Progress only"), ITEMS("Items only"), ALL("All core files"),
        CUSTOM("Load custom"), SAVE("Save as custom"), UNDO("Undo last preset");

        final String label;

        Choice(String label)
        {
            this.label = label;
        }
    }

    interface Store
    {
        long profile();
        String read(String key);
        void write(String key, String value);
        void restoreDefaults();
    }

    private final Store store;
    private final CharacterStateExporterConfig config;
    private volatile Preview last;

    ExportPresets(ConfigManager manager, CharacterStateExporterConfig config)
    {
        this(new Store()
        {
            public long profile() { return manager.getProfile().getId(); }
            public void restoreDefaults() { manager.setDefaultConfiguration(config, true); }
            public String read(String key) { return manager.getConfiguration(GROUP, key); }
            public void write(String key, String value) { manager.setConfiguration(GROUP, key, value); }
        }, config);
    }

    ExportPresets(Store store, CharacterStateExporterConfig config)
    {
        this.store = store;
        this.config = config;
    }

    // Capture the active profile and choices before displaying confirmation.
    java.util.function.Supplier<String> prepareReset()
    {
        long profile = store.profile();
        Set<String> enabled = AccountOverview.settings(config);
        ExportFrequency frequency = config.exportFrequency();
        boolean overview = config.exportOverview();
        boolean mask = config.maskIdentity();
        boolean debug = config.debugLogging();
        boolean history = config.plannerHistory();
        return () ->
        {
            if (profile != store.profile() || !enabled.equals(AccountOverview.settings(config))
                || frequency != config.exportFrequency() || overview != config.exportOverview()
                || mask != config.maskIdentity() || history != config.plannerHistory() || debug != config.debugLogging()) return "Settings changed. Retry.";
            store.restoreDefaults();
            last = null;
            return "Defaults restored.";
        };
    }

    boolean dismissed()
    {
        return Boolean.parseBoolean(store.read(DISMISSED));
    }

    void dismiss()
    {
        if (!dismissed()) store.write(DISMISSED, "true");
    }

    private EnumSet<Source> current()
    {
        EnumSet<Source> selected = EnumSet.noneOf(Source.class);
        for (Source source : Source.values())
        {
            if (AccountOverview.enabled(source.name().toLowerCase(java.util.Locale.ROOT), config))
            {
                selected.add(source);
            }
        }
        return selected;
    }

    private static String encode(Set<Source> selected)
    {
        return selected.stream().sorted().map(Source::name).collect(Collectors.joining(",", "v1:", ""));
    }

    private static Set<Source> decode(String value)
    {
        if (value == null || !value.startsWith("v1:")) return null;
        EnumSet<Source> result = EnumSet.noneOf(Source.class);
        if (value.equals("v1:")) return result;
        try
        {
            for (String name : value.substring(3).split(",", -1)) result.add(Source.valueOf(name));
            return result;
        }
        catch (IllegalArgumentException invalid)
        {
            return null;
        }
    }

    static final class Preview
    {
        final long profile;
        final Choice choice;
        final Set<Source> before;
        final Set<Source> after;
        final String saved;

        Preview(long profile, Choice choice, Set<Source> before, Set<Source> after, String saved)
        {
            this.profile = profile;
            this.choice = choice;
            this.before = Set.copyOf(before);
            this.after = Set.copyOf(after);
            this.saved = saved;
        }
    }

    Preview preview(Choice choice)
    {
        long profile = store.profile();
        EnumSet<Source> before = current();
        String saved = store.read(CUSTOM);
        EnumSet<Source> progress = EnumSet.range(Source.CHARACTER, Source.COLLECTION_LOG);
        Set<Source> after;
        switch (choice)
        {
            case PROGRESS: after = progress; break;
            case ITEMS: after = EnumSet.complementOf(progress); break;
            case ALL: after = EnumSet.allOf(Source.class); break;
            case SAVE: after = before; break;
            case CUSTOM: after = decode(saved); break;
            case UNDO:
                Preview prior = last;
                after = prior != null && prior.profile == profile && prior.after.equals(before) ? prior.before : null;
                break;
            default: throw new IllegalArgumentException();
        }
        return after == null ? null : new Preview(profile, choice, before, after, saved);
    }

    boolean affectsHoldings(Preview preview)
    {
        return config.exportHoldings() && Stream.of(Source.BANK, Source.INVENTORY, Source.EQUIPMENT)
            .anyMatch(key -> preview.before.contains(key) != preview.after.contains(key));
    }

    // Apply the full set between ticks. Reject a stale preview after a profile or settings change.
    String apply(Preview requested)
    {
        Preview fresh = preview(requested.choice);
        if (fresh == null || fresh.profile != requested.profile || !fresh.before.equals(requested.before)
            || !fresh.after.equals(requested.after) || !java.util.Objects.equals(fresh.saved, requested.saved))
        {
            return "Settings changed. Retry.";
        }
        if (fresh.choice == Choice.SAVE)
        {
            store.write(CUSTOM, encode(fresh.before));
            return "Custom preset saved.";
        }
        if (fresh.before.equals(fresh.after)) return "Already selected.";
        EnumSet<Source> written = EnumSet.noneOf(Source.class);
        try
        {
            for (Source source : Source.values())
            {
                boolean enabled = fresh.after.contains(source);
                if (fresh.before.contains(source) == enabled) continue;
                if (store.profile() != fresh.profile) return "Profile changed. Retry.";
                written.add(source);
                store.write(source.key, Boolean.toString(enabled));
            }
        }
        catch (RuntimeException failure)
        {
            // Never restore another profile's switches when profiles change mid-apply.
            for (Source source : written)
            {
                if (store.profile() != fresh.profile) break;
                store.write(source.key, Boolean.toString(fresh.before.contains(source)));
            }
            throw failure;
        }
        last = fresh.choice == Choice.UNDO ? null : fresh;
        return fresh.choice == Choice.UNDO ? "Settings restored." : "Preset applied.";
    }
}
