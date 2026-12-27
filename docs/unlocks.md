# Permanent unlocks v1

Enable **Additional Data → Permanent unlocks** to write unlocks.json during a manual or scheduled export on a normal world. The file is a
partial list. Disabling leaves the previous snapshot on disk. Use the overview
to check login and freshness.

* prayers contains Rigour, Augury, Preserve, Deadeye, Mystic Vigour and Zeal.
  These are PRAYER_*_UNLOCKED signals. Activating prayers is independent.
* travel contains the CIS fairy ring, Zeah teleport and Slepe teleport flags.
* respawn contains the raw Edgeville and Wilderness spawn unlock flags
  from 0.9.0 onwards. These readings do not identify the active respawn
  point. Missing fields in older files mean unknown.
* rewards contains potion storage, Arceuus spellbook, super antifire and two
  Fossil Island mine rewards. Unlocks.java lists the exact source of each field.
* The three groups retain raw integers. Compare 0 and 1 with the corresponding
  interface before treating them as definitive ownership. Other values are
  unknown. A flag alone cannot establish all level or usage requirements.
* auto_weed_raw follows FARMING_BLOCKWEEDS. 0 means unowned, 1 owned and off,
  2 owned and on. Unknown codes omit both auto_weed_purchased and
  auto_weed_enabled. Coverage excludes other Tithe rewards.

Reviewed 2026-12-26 against the RuneLite 1.13.10 dependency,
[game variables](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/gameval/VarbitID.java)
and [Autoweed](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/timetracking/farming/Autoweed.java).
Owner interface comparison pending. No purchase is necessary to test.
