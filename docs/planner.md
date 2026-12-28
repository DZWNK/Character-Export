# Character planner

## Start a plan

1. Enable **Local holdings API** plus **Bank**, **Inventory** and **Equipment**. Include **Character**, **Quests** and **Diaries** for goals. **Planner history** is optional and off by default.
2. Log in on a standard world. Open the bank, wait for it to load and click **Export All Data**. Wait for **Item snapshot 3/3 saved**.
3. Click **Open planner** below **Export All Data**. The planner replaces the export menu. Choose a view, then a goal or activity. Use **Back to exports** to restore your sections and setup page. Check the saved time. Run a full export again to see changes.

## Reading the status

| Status | Meaning |
| --- | --- |
| Green · Current | All three personal item sources were observed together in the displayed full export. The timestamp identifies the reading. |
| Amber · Cached | The planner is showing the last complete plan. Close the bank, export elsewhere, hop or restart and the original timestamp stays visible. To refresh, open the bank and use **Export All Data**. |
| Red · Plan unavailable | No usable complete snapshot is available for this character and these settings. Enable all three item sources and make a full export with the bank loaded on a standard world. |

A closed bank is normal. Auto updates the individual files independently.
A personal item change in Auto can also mark the plan cached. Use **Latest items** for the most recent inventory and equipment observations from a full export this login. These readings have their own time. All combined counts, skill projections, equipment recommendations and quest checks on a cached plan stay together at the older time. A withdrawal therefore cannot appear in both the old bank and the new inventory in the same plan.

An individual file export leaves both views alone. A real publication failure shows an error and retains the prior plan. A **Session only** warning means the new plan could not be saved to disk. A restart can then only recover an older disk copy, if one exists.

## What each view covers

| View | Use | Limits |
| --- | --- | --- |
| Next steps | Check Song of the Elves, base 70s, max skills, Barrows gloves, Fire cape, quest log or diary progress | XP gaps use real levels. The quest log lists RuneLite entries including subquests and miniquests. Combat prep does not predict a kill. |
| Activities | Set trips for four existing birdhouses, two seaweed patches or both. Set bars for regular gold smelting. | Reuse tools. Choose the highest eligible single log tier covering all trips, otherwise the largest eligible stack. Use one stack of barley or hammerstone. Travel, patch timers, protective payments and initial clockworks are outside the check. |
| Banked XP | Compare immediately mixable potions with potential after missing supplies and unlocks. See gold ore and gauntlets separately. | Six recipes, clean herbs and unfinished potions. Reserve water once in descending XP order. No XP for cleaning, no boosts or level chaining. The potential column assumes every primary can be used. |
| Quest prep | Check seven quest lists and combined Lumbridge errands. | Lists start from the beginning. The Song of the Elves list covers the Ithell statue stage only. In-progress steps cannot be inferred. |
| Diaries | Filter unfinished tiers and named tasks by area or text. | Open the journal pages first. Cached names may lag. |
| Gear | Compare owned candidates for melee strength, ranged strength, magic attack or Prayer. | Maximizes a single positive bonus per slot. Checks two-handed versus weapon plus shield. RuneLite item stats may be unavailable. Does not check equip gates, sets, ammo compatibility, charges or DPS. |
| Bank insights | Check spare tools, gated XP, stacks split with the seed vault and up to five duplicate bank items by gross alchemy value. | High alchemy assumes standard spells and loose runes. Values exclude rune costs. Review items manually. |
| Find items | Search all observed names and see the first 50 matching rows. | Canonical names combine variants. Vault rows appear separately when observed. Other storage, pouches, group items and placeholders contribute nothing to personal totals. |
| Latest items | Check inventory and equipment from the latest full export this login. | With the bank closed, a cached plan shows its original bank capture time. Without a complete plan, the bank shows as unobserved. No bank quantities are added. |
| Supplies | Estimate days remaining for declining supplies. | Needs three daily samples spanning 48 hours. Net decline across up to eight samples includes transfers, restocks and normal consumption. |
| History | Compare XP, quest points, diary tiers and selected supplies with the oldest retained sample. | Only compares fields present at both endpoints. |

## Create a custom trip or goal

In **My plans**, choose **New plan…** and **Create plan**. Replace the example and choose **Save plan**. A title and any combination of requirement lines work.

```text
Example checklist
27 Gold ore
Keep Hammer
Gear Fire cape
Level 70 Smithing
Quest Making History
Diary Karamja easy
```

Use the names shown by the export. Choose a trip count to see shortages.
Numbers consume items per trip. Keep and Gear reserve one each by name.
The trip limit measures personal stock only. Gear checks ownership.
Review goals separately for levels, quest states and diary tiers.
History can estimate time to a level from three daily samples spanning
at least 48 hours. Estimates assume the same pace. Diary goal details
may need a fresh capture after restart.

Edit a saved plan or press **Delete plan** and **Confirm delete**.
The account's **custom_plans.json** holds up to 32 plans, with a
32-character title and up to 40 requirement lines per plan. Each plan
is limited to 2,400 characters and the file to 512,000 bytes.

## Inspect the data

* **Find items** includes bank tabs and slots from the capture. Enable relevant storage sources before exporting. Shared storage, potion doses and other extra stores stay separate. **Storage signals** can add loaded containers, planks and manually checked bags. Check a carried bag before exporting. Supported game messages are best effort and can be incomplete. Check times identify prior readings. These extra locations and tab details stay in memory. A missing reading gives no evidence that a container is empty.
* **Changes** compares complete personal snapshots. Last export uses the previous complete reading. Session start uses the restored reading when available or the first complete one this session. Check the baseline time. Moves with unchanged totals appear separately. Bank estimates include price changes and exclude unpriced value. Newly seen collection IDs only cover visited pages. The comparison cannot establish a trade, drop or purchase.
* **File health** shows local status and troubleshooting. **Refresh status** redraws it. It cannot confirm another application imported a file.
* **Private copy** builds a preview of a single selected category with a random alias. Check the contents and click **Copy preview** to put only that JSON on the clipboard. The preview omits name, location and world. Rare items and skill combinations could still identify someone. Nothing is sent.

## Local data

The planner uses the [holdings capture](holdings.md) directly after successful publication. It never sums standalone files into those counts. Planning does not require Account overview. With the Local holdings API enabled, the planner atomically replaces **planner_snapshot.json** in the character directory after a complete standard-world capture. It contains the character name, timestamp, item locations and counts, bonus and alchemy data, estimated bank value, available collection IDs, and available progress and seed vault readings. It is private planner state. The public API keeps its existing file format and session rules.

The planner restores this file on login with the same character and enabled item sources. Disabled progress sources stay hidden. Logging out or switching characters clears the active plan. An absent, incompatible or unreadable snapshot requires a new complete export. Older builds did not write this file. To clear it, disable the API, close the client and remove the character's planner_snapshot.json. Daily history is independent.

With history enabled, complete standard-world captures update **planner_history.json** in the character directory. Version 1 stores a timestamp, skill XP, quest points, diary tier count and selected resource counts including potion doses. The last capture per UTC day replaces that day's sample. Up to 90 sampled days are kept. The displayed capture time uses the computer clock. Disabling history stops new samples and retains the file. To remove history, disable recording, close the client and remove only that character's planner_history.json. Other export files are independent.

## Mechanics reviewed 2026-12-27

- [Song of the Elves](https://oldschool.runescape.wiki/w/Song_of_the_Elves), [Making History](https://oldschool.runescape.wiki/w/Making_History), [limestone bricks](https://oldschool.runescape.wiki/w/Limestone_brick) and [sapphire amulet](https://oldschool.runescape.wiki/w/Sapphire_amulet).
- [Recipe for Disaster](https://oldschool.runescape.wiki/w/Recipe_for_Disaster/Quick_guide), [Barrows gloves](https://oldschool.runescape.wiki/w/Barrows_gloves), [Fight Cave strategy](https://oldschool.runescape.wiki/w/TzHaar_Fight_Cave/Strategies) and [protection prayers](https://oldschool.runescape.wiki/w/Protect_from_Melee).
- [Bird house trapping](https://oldschool.runescape.wiki/w/Bird_house_trapping), [giant seaweed](https://oldschool.runescape.wiki/w/Giant_seaweed), [gold ore](https://oldschool.runescape.wiki/w/Gold_ore) and [High Level Alchemy](https://oldschool.runescape.wiki/w/High_Level_Alchemy).
- [Energy](https://oldschool.runescape.wiki/w/Energy_potion), [Prayer](https://oldschool.runescape.wiki/w/Prayer_potion), [super attack](https://oldschool.runescape.wiki/w/Super_attack), [super strength](https://oldschool.runescape.wiki/w/Super_strength), [super restore](https://oldschool.runescape.wiki/w/Super_restore) and [ranging](https://oldschool.runescape.wiki/w/Ranging_potion).
- [Cook's Assistant](https://oldschool.runescape.wiki/w/Cook%27s_Assistant), [Sheep Shearer](https://oldschool.runescape.wiki/w/Sheep_Shearer), [X Marks the Spot](https://oldschool.runescape.wiki/w/X_Marks_the_Spot), [Priest in Peril](https://oldschool.runescape.wiki/w/Priest_in_Peril) and [Druidic Ritual](https://oldschool.runescape.wiki/w/Druidic_Ritual).
