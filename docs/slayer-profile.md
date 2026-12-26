# Slayer profile v1

Enable **Export Slayer profile**. On a normal world the plugin writes
`slayer_profile.json` in the character directory after login, on relevant
changes at a game tick and on Sync Available. Assignment details remain
in the separately controlled slayer_task.json in plugin data.

| Field | Client source | Meaning |
|---|---|---|
| points | SLAYER_POINTS | Current balance, including zero |
| streaks.regular | SLAYER_TASKS_COMPLETED | Regular counter |
| streaks.wilderness | SLAYER_WILDERNESS_TASKS_COMPLETED | Wilderness counter |
| streaks.mortimer | SLAYER_MORTIMER_TASKS_COMPLETED (varp) | Mortimer counter |
| raw.block_slots | SLAYER_BLOCKED_* | 58 current slot values grouped by master prefix, including eight diary slots and two Mortimer slots |
| raw.rewards | Unlock, auto-kill and recipe variables | Client values pending panel comparison |
| raw.extensions | Longer task variables | Client values pending panel comparison |
| raw.toggle_off | SLAYER_TOGGLEOFF_* | Separate switch values |

Match the login ID to the account overview. An absent file is unknown. A
zero in a raw slot is a reported value. Do not infer available slots, monster
names, purchase cost or effective toggles from these observations. Previous
global slots ending in OLD are excluded. See the exact
[field map](../src/main/java/com/dzwnk/exporter/SlayerProfile.java).

character.json now adds account_type_raw and account_type from the
[account type variable](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/Varbits.java),
combat_level when positive and quest_points from VarPlayerID.QP. Quest points
are independent of quest row counts. Unknown account codes keep their raw
number. The character level describes the player as seen by the client.

Checked 2026-12-26 against RuneLite 1.13.10 gameval constants and
[SlayerPlugin](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/slayer/SlayerPlugin.java).
See [Slayer Rewards](https://oldschool.runescape.wiki/w/Slayer_Rewards) for
the distinction between masters and toggles. Live panel comparisons pending.
