/*
 * Copyright (c) 2026, DZWNK
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 */
package com.dzwnk.exporter;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(ExportPresets.GROUP)
public interface CharacterStateExporterConfig extends Config
{
    @ConfigItem(
        keyName = "exportFrequency",
        name = "Export frequency",
        description = "Auto updates the original nine files on changes. Use Export All Data for the planner and other files. Hourly schedules remember bank changes until export. Manual only waits for your request.",
        position = 0
    )
    default ExportFrequency exportFrequency()
    {
        return ExportFrequency.AUTOMATIC;
    }

    @ConfigItem(
        keyName = "exportOverview",
        name = "Account overview",
        description = "Show which files are current, missing or saved earlier. Adds refresh tips and an account_overview.json index.",
        position = 1
    )
    default boolean exportOverview()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportHoldings",
        name = "Local holdings API",
        description = "Save local holdings and keep the last complete planner snapshot per character. Open your bank to refresh the plan.",
        position = 2
    )
    default boolean exportHoldings()
    {
        return false;
    }

    @ConfigItem(
        keyName = "plannerHistory",
        name = "Planner history",
        description = "With Local holdings API, save up to 90 daily supply, XP and progress summaries per character in planner_history.json.",
        position = 3
    )
    default boolean plannerHistory()
    {
        return false;
    }

    @ConfigSection(
        name = "Character & Progress",
        description = "Choose which character details and achievements to save.",
        position = 10,
        closedByDefault = false
    )
    String PROGRESS = "progress";

    @ConfigItem(
        keyName = "exportCharacter",
        name = "Character",
        description = "Save your skill levels, XP, combat level, quest points and account type.",
        position = 0,
        section = PROGRESS
    )
    default boolean exportCharacter()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportQuests",
        name = "Quests",
        description = "Save which quests are complete, in progress or unstarted.",
        position = 1,
        section = PROGRESS
    )
    default boolean exportQuests()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportDiaries",
        name = "Diaries",
        description = "Save diary tiers and task counts. Open a diary in game to include available task names.",
        position = 2,
        section = PROGRESS
    )
    default boolean exportDiaries()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportCombatAchievements",
        name = "Combat achievements",
        description = "Save completed combat tasks and progress by tier. Some task names may need a later export.",
        position = 3,
        section = PROGRESS
    )
    default boolean exportCombatAchievements()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportCollectionLog",
        name = "Collection log",
        description = "Visit collection log pages before exporting to save the entries you have viewed.",
        position = 4,
        section = PROGRESS
    )
    default boolean exportCollectionLog()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportSlayerTask",
        name = "Slayer task",
        description = "Save your current assignment and remaining kills separately in RuneLite plugin data.",
        position = 5,
        section = PROGRESS
    )
    default boolean exportSlayerTask()
    {
        return false;
    }

    @ConfigSection(
        name = "Items & Storage",
        description = "Choose which containers to export. Open storage before exporting for current contents.",
        position = 20,
        closedByDefault = false
    )
    String STORAGE = "storage";

    @ConfigItem(
        keyName = "exportBank",
        name = "Bank",
        description = "Open your bank and let it load before exporting. Placeholders are marked so readers can exclude them.",
        position = 0,
        section = STORAGE
    )
    default boolean exportBank()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportInventory",
        name = "Inventory",
        description = "Save the items and quantities you are carrying, including slot positions.",
        position = 1,
        section = STORAGE
    )
    default boolean exportInventory()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportEquipment",
        name = "Equipment",
        description = "Save the items you are wearing and their equipment slots.",
        position = 2,
        section = STORAGE
    )
    default boolean exportEquipment()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportRunePouch",
        name = "Rune pouch",
        description = "Save the rune types and quantities RuneLite can see in your pouch.",
        position = 3,
        section = STORAGE
    )
    default boolean exportRunePouch()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportLootingBag",
        name = "Looting bag",
        description = "Open your bag to load its contents before exporting.",
        position = 4,
        section = STORAGE
    )
    default boolean exportLootingBag()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportPotionStorage",
        name = "Potion storage",
        description = "Open Potion Storage at the bank to save total doses and the selected withdrawal dose.",
        position = 5,
        section = STORAGE
    )
    default boolean exportPotionStorage()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportSeedVault",
        name = "Seed vault",
        description = "Open the seed vault before exporting to save its contents.",
        position = 6,
        section = STORAGE
    )
    default boolean exportSeedVault()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportGroupStorage",
        name = "Group storage",
        description = "Open Group Storage on a Group Ironman account. Shared items are kept separate from personal holdings.",
        position = 7,
        section = STORAGE
    )
    default boolean exportGroupStorage()
    {
        return true;
    }

    @ConfigSection(
        name = "Additional Data",
        description = "Optional account details. Each source starts off and may require an in-game visit.",
        position = 30,
        closedByDefault = false
    )
    String EXTRAS = "extras";

    @ConfigItem(
        keyName = "exportSlayerProfile",
        name = "Slayer profile",
        description = "Save Slayer points, streaks, blocks and reward settings. Your current task has a separate switch.",
        position = 0,
        section = EXTRAS
    )
    default boolean exportSlayerProfile()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportUnlocks",
        name = "Permanent unlocks",
        description = "Save selected prayer, travel, respawn and reward unlocks. This covers only the unlocks RuneLite can read.",
        position = 1,
        section = EXTRAS
    )
    default boolean exportUnlocks()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportStorageSignals",
        name = "Storage signals",
        description = "Save raw storage flags. Include extra boxes, tools and sacks in Find items during a full capture.",
        position = 2,
        section = EXTRAS
    )
    default boolean exportStorageSignals()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportFarming",
        name = "Farming observations",
        description = "Save visited patch areas, contract details and birdhouse time estimates from this login.",
        position = 3,
        section = EXTRAS
    )
    default boolean exportFarming()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportHouse",
        name = "House signals",
        description = "Save available jewellery box and portal nexus details from your house.",
        position = 4,
        section = EXTRAS
    )
    default boolean exportHouse()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportRewards",
        name = "Minigame rewards",
        description = "Save selected minigame points and permanent reward purchases.",
        position = 5,
        section = EXTRAS
    )
    default boolean exportRewards()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportBosses",
        name = "Boss counters",
        description = "Save available boss kill counts and best times. Chat history is excluded.",
        position = 6,
        section = EXTRAS
    )
    default boolean exportBosses()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportKingdom",
        name = "Kingdom observations",
        description = "Save Miscellania approval and coffer readings when available.",
        position = 7,
        section = EXTRAS
    )
    default boolean exportKingdom()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportExchange",
        name = "Exchange observations",
        description = "Save Grand Exchange offers seen after enabling this setting, including quantities and prices.",
        position = 8,
        section = EXTRAS
    )
    default boolean exportExchange()
    {
        return false;
    }

    @ConfigSection(
        name = "Privacy & diagnostics",
        description = "Enable diagnostic files when investigating export problems.",
        position = 40,
        closedByDefault = false
    )
    String TROUBLESHOOTING = "troubleshooting";

    @ConfigItem(
        keyName = "maskIdentity",
        name = "Mask name and world",
        description = "Use a login alias and world 0 in new character exports. Also mask the Slayer file header. Folder names, logs and older files remain private.",
        position = 1,
        section = TROUBLESHOOTING
    )
    default boolean maskIdentity()
    {
        return false;
    }

    @ConfigItem(
        keyName = "debugLogging",
        name = "Debug logging",
        description = "Record export events and errors in local diagnostic files immediately. Leave off during normal use and keep logs private.",
        position = 0,
        section = TROUBLESHOOTING
    )
    default boolean debugLogging()
    {
        return false;
    }
}
