# Dataset coverage

Reviewed with RuneLite 1.13.10 on 2026-12-26. Each key maps to a JSON file
of the same name. Files replace the previous snapshot per character and
survive logout and disabling. The overview is the authority for this login.
A missing file, disabled source, pending write or unavailable interface proves
nothing about ownership. A zero count is meaningful only for a loaded source.
All rows follow the [snapshot schedule](export-schedule.md). Examples in the last column refer to offline fixtures and test cases.
No interface comparison is implied by a successful compile.

| Key and fields | Source and provenance | Prerequisite at export | Limits and retained information | Fixture |
|---|---|---|---|---|
| character skills, combat_level, account_type, quest_points | Client levels, player and variables, direct | Logged in | Unknown account codes stay unknown | characterAndSlayerHaveSeparateReliableSources |
| quests states and counts | Quest API, direct | Logged in | Three states only | questJournalRefreshesStartsWithoutQuestPoints |
| diaries areas and tiers, complete, tasks_done, tasks, task_source | Tier variables, Karamja task bits and observed journal | Open journals for names | varbits, journal_cache or unknown per tier. Cached names may predate counters | karamjaPartialProgressDoesNotCompleteMultiItemTasks and appendDiaryTaskLine tests |
| combat_achievements summary, tiers, catalogue | Direct tier counts, struct names and completion bits | Retry incomplete loads manually | tasks_completed uses client counters. named_tasks_completed and tasks_total cover loaded names. Missing, duplicate, out of range or inconsistent rows yield partial. New uncompleted tasks outside the bundled list may escape detection | manualExportPublishesInitialProgress and combatCatalogueIncludesTheLastCompletionWord |
| collection_log tabs and entries_scraped | Observed widgets | Visit each page | Retains visited pages across logins. Absent pages unknown. Unlocks do not prove current ownership | visited_pages |
| bank items, raw_id, id, quantity, owned_quantity | Direct container or observed stable empty counter | Open bank and finish loading | Closed bank is historical. Placeholders own zero, fillers excluded | freshEmptyBankWithoutContainerNeedsStableVisibleZero |
| inventory and equipment items | Direct containers | Loaded containers | Slot IDs belong to that container | instantLogoutDrainsBlockedWriterAndLatestArrowTransfer |
| group_storage items, ownership | Direct group container | Group account, open storage | Shared. Never add to personal totals | groupStorageIsOnlyReadForGroupIronmanAccounts |
| seed_vault items | Direct container | Open vault | Last observed contents only | seed_vault |
| looting_bag items | Direct container | Load bag | No inference about unseen bags | looting_bag |
| rune_pouch items, slot, id, quantity | Direct type and quantity variables, rune enum | Logged in | Up to six slots, ignores loadout presets. No proof of carried pouch | pouchChangesCoalesceAndBypassProgressDelay |
| potion_storage potions, vial_count, total_doses | Client potion enums and dose scripts | Open storage | Finished and unfinished by potion_enum_id, withdraw_item_id and unfinished. Doses do not identify vial sizes | potionStorageRowPreservesDoseCountsAndStableIdentity |
| slayer_task task | Direct assignment variables | Normal world | Plugin data directory. Empty object for no task | SlayerTaskSnapshotTest |
| slayer_profile points, streaks and raw flags | Direct variables | Opt in | See [Slayer profile](slayer-profile.md) for slot limits | characterAndSlayerHaveSeparateReliableSources |
| unlocks prayers, travel, rewards, respawn, auto_weed | Direct flags and derived Auto-weed state | Opt in | [Selected unlocks](unlocks.md) only | distinguishesPurchasedFromEnabledAndUnknown |
| storage_signals leprechaun, essence_pouches and charges | Direct allowlist in StorageSignals.java | Opt in | Raw FARMING_TOOLS fields include extensions. CHARGES quantity readings may be stale or lack an item instance. Never sum or treat zero as proof of absence | rawStorageSignalsAreSeparateFromOwnedTotals |
| farming contract, areas, birdhouses and seaweed | Observed region variables and derived estimates | Opt in, two ticks in supported areas | [Farming](farming.md) covers 37 primary regions. This login only | farmAreasRequireSettledRegionAndResetOnHop |
| house fixtures, nexus | Direct variables | Opt in | [Packed configuration only](observations.md) | rewardHouseBossAndKingdomUseIndependentSources |
| rewards balances, purchases | Direct variables | Opt in | [Selected shops only](observations.md) | rewardHouseBossAndKingdomUseIndependentSources |
| bosses counters, bests | Direct variables | Opt in | [Raw signals only](observations.md) | rewardHouseBossAndKingdomUseIndependentSources |
| kingdom signals, approval_percent | Direct variables | Opt in | [Visit kingdom and sync to confirm zeros](observations.md) | rewardHouseBossAndKingdomUseIndependentSources |
| exchange slots | Observed offer events | Opt in, slot events | [Observed slots only](observations.md) | exchangePublishesOnlyOnExplicitRequest |
| holdings datasets, owned_quantity | Derived from three enabled containers | Opt in, loaded sources | [Pair with manifest](holdings.md). Bank can be cached | HoldingsApiTest |
| account_overview datasets, login_id, login_ended | Publication records | Opt in, end marker at session end | [Read status before data](account-overview.md). Partial rows can also be historical | test_overview.py |

## Essence pouches

With **Storage signals** enabled, 0.9.0 adds optional raw readings for
small, medium, large, giant and colossal essence pouches. Check the pouches
in game and export again to compare the readings. The [field reference](signals.md)
lists the underlying client variables. No pouch identity, capacity, essence
type or ownership is inferred. A zero reading alone cannot confirm an empty
pouch. Never add these signals to bank, inventory or holdings totals.

## Explicit gaps

Costume room and STASH contents are unknown. A selected clue hidey-hole
signal cannot prove a complete inventory. No furniture, construction flag or
collection unlock is converted to an owned item. A charged item variant in a
bank does not identify a particular charge reading. No other pouch, bag or
container is inferred from inventory names. The storage toggle is independent
of bank, holdings and inventory.

Source references include the RuneLite [variables](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/gameval/VarbitID.java)
and [client API](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/Client.java).
