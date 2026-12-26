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

@ConfigGroup("characterStateExporter")
public interface CharacterStateExporterConfig extends Config
{
    @ConfigItem(
        keyName = "exportFrequency",
        name = "Export frequency",
        description = "Manual only by default. Export All Data runs now and restarts the selected interval.",
        position = -1
    )
    default ExportFrequency exportFrequency()
    {
        return ExportFrequency.MANUAL;
    }

    @ConfigItem(
        keyName = "exportCharacter",
        name = "Export character",
        description = "Write character stats and account details"
    )
    default boolean exportCharacter()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportSlayerTask",
        name = "Export Slayer task",
        description = "Write the current Slayer assignment and remaining count to a local file"
    )
    default boolean exportSlayerTask()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportQuests",
        name = "Export quests",
        description = "Write quest state snapshot"
    )
    default boolean exportQuests()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportDiaries",
        name = "Export diaries",
        description = "Write achievement diary completion state"
    )
    default boolean exportDiaries()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportCombatAchievements",
        name = "Export combat achievements",
        description = "Write combat achievement tier and task completion state"
    )
    default boolean exportCombatAchievements()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportBank",
        name = "Export bank",
        description = "Write bank snapshot"
    )
    default boolean exportBank()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportPotionStorage",
        name = "Export potion storage",
        description = "Write potion storage snapshot"
    )
    default boolean exportPotionStorage()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportSeedVault",
        name = "Export seed vault",
        description = "Write seed vault snapshot"
    )
    default boolean exportSeedVault()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportInventory",
        name = "Export inventory",
        description = "Write carried-inventory snapshot"
    )
    default boolean exportInventory()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportGroupStorage",
        name = "Export group storage",
        description = "Write shared group storage on a Group Ironman account"
    )
    default boolean exportGroupStorage()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportEquipment",
        name = "Export equipment",
        description = "Write worn-equipment snapshot"
    )
    default boolean exportEquipment()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportCollectionLog",
        name = "Export collection log",
        description = "Write collection log entries as you browse each page in-game"
    )
    default boolean exportCollectionLog()
    {
        return true;
    }

    @ConfigItem(
        keyName = "debugLogging",
        name = "Debug logging",
        description = "Write detailed export trigger and result logs to exporter.log, status.json, and recent_events.json in the output folder. Takes effect immediately — no restart needed."
    )
    default boolean debugLogging()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportRunePouch",
        name = "Export rune pouch",
        description = "Write rune pouch contents when available"
    )
    default boolean exportRunePouch()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportLootingBag",
        name = "Export looting bag",
        description = "Write looting bag contents when available"
    )
    default boolean exportLootingBag()
    {
        return true;
    }

    @ConfigItem(
        keyName = "exportHoldings",
        name = "Local holdings API",
        description = "Write holdings.json and manifest.json locally for enabled bank, inventory and equipment exports"
    )
    default boolean exportHoldings()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportOverview",
        name = "Account overview",
        description = "Write account_overview.json with local file availability, login identity and refresh hints"
    )
    default boolean exportOverview()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportSlayerProfile",
        name = "Export Slayer profile",
        description = "Save Slayer points, streaks and raw master block and reward fields to slayer_profile.json"
    )
    default boolean exportSlayerProfile()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportUnlocks",
        name = "Export permanent unlocks",
        description = "Save prayer, travel and reward unlock signals separately from active settings."
    )
    default boolean exportUnlocks()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportStorageSignals",
        name = "Export storage signals",
        description = "Save raw tool leprechaun and item charge readings without adding them to owned totals."
    )
    default boolean exportStorageSignals()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportFarming",
        name = "Export farming observations",
        description = "Record visited patch areas, contract signals and estimated birdhouse times this login."
    )
    default boolean exportFarming()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportBosses",
        name = "Export boss counters",
        description = "Save client boss counters and available best-time signals. No chat history."
    )
    default boolean exportBosses()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportHouse",
        name = "Export house signals",
        description = "Save raw jewellery box and portal nexus configuration signals."
    )
    default boolean exportHouse()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportRewards",
        name = "Export minigame rewards",
        description = "Save selected point balances and permanent reward signals."
    )
    default boolean exportRewards()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportKingdom",
        name = "Export kingdom observations",
        description = "Save Miscellania coffer and approval signals when available."
    )
    default boolean exportKingdom()
    {
        return false;
    }

    @ConfigItem(
        keyName = "exportExchange",
        name = "Export exchange observations",
        description = "Save only Grand Exchange slots observed after enabling, including item IDs, quantities and prices."
    )
    default boolean exportExchange()
    {
        return false;
    }
}
