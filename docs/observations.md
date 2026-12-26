# Additional account observations v1

Each switch defaults off. Normal worlds only. Use the matching overview row
and login ID. These files deliberately cover subsets of the account. Missing
means unknown. A fresh file can contain older client signals. The plugin
does not request server data, generate game input, retain chat or place trades.

| Key | Field reference and boundaries |
|---|---|
| house | fixtures.jewellery_box and nexus_amulets plus packed nexus teleport variables. Configuration signals only. Pool, altar, room layout, house ownership and availability are unknown. Never treat a visited house as personal property. |
| rewards | balances contains Tithe points, Giants' Foundry shop points and a Blast Furnace coffer signal. purchases includes the larger Motherlode sack and Foundry mould unlock bits. No conversion to cash, bank totals or a complete minigame ledger. |
| bosses | counters contains 67 TOTAL_*_KILLS variables including activities. Keys follow client identifiers. bests.gargboss_raw retains the unconverted fastest kill value. Other personal bests are unknown. Zero may be uninitialised. Compare with the game log before interpreting values. |
| kingdom | available requires the quest signal and valid readings. Outside the kingdom either zero makes the result unknown. signals.coffer and signals.approval retain direct values. approval_percent truncates approval × 100 / 127. in_kingdom distinguishes local readings. No daily decay estimate, worker allocation or claim prediction. |
| exchange | Only slot events received after activation this login. Each slots key is a zero-based slot. observed_at and state are always present. Non-empty rows include item_id, total_quantity, filled_quantity, price and spent, preserving 64-bit values. A later EMPTY replaces all details for that slot. Missing slots and earlier trades remain unknown. Never add offers to owned totals. |

Use Sync Available to reread variables. For exchange it republishes only
observed slots. No offer needs to be created or cancelled. The first four
files refresh at activation and relevant variable changes. The exchange
observation cache clears on disable and login end. Saved files remain local.

Reviewed 2026-12-26 against RuneLite 1.13.10,
[VarPlayerID](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/gameval/VarPlayerID.java),
[VarbitID](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/gameval/VarbitID.java),
[KingdomPlugin](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/kingdomofmiscellania/KingdomPlugin.java),
[offer events](https://static.runelite.net/runelite-api/apidocs/net/runelite/api/events/GrandExchangeOfferChanged.html)
and [Jagex client rules](https://legal.jagex.com/docs/rules/macro-and-client-features-not-permitted).
This local assessment does not indicate Hub approval. Owner comparisons pending.
