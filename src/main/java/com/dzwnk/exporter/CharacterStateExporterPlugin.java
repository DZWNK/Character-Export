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

import com.google.common.collect.ImmutableMap;
import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.ScriptID;
import net.runelite.api.Skill;
import net.runelite.api.StructComposition;
import net.runelite.api.WorldType;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.CommandExecuted;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WidgetClosed;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Filepath;

@Slf4j
@PluginDescriptor(
    name = "Character Export",
    internalName = "character-export",
    description = "Saves stats, quests, diaries, combat achievements, bank, potion storage, inventory, equipment, and collection log as local JSON files in .runelite/character-exporter/.",
    tags = {"export", "data", "bank", "potion", "quests", "stats", "seed", "inventory", "equipment", "diary", "combat", "collection", "log"}
)
public class CharacterStateExporterPlugin extends Plugin
{
    private static final int BANK_FILLER_ID = 20594;

    static final String PLUGIN_VERSION = "0.8.0-dev";
    private static final Path RUNELITE_DIR = RuneLite.RUNELITE_DIR.toPath().toAbsolutePath().normalize();
    private static final Path BASE_OUTPUT_DIR = RUNELITE_DIR.resolve("character-exporter").normalize();
    // Initialised in startUp() from the injected Gson to satisfy plugin-hub rules.
    private Gson prettyGson;

    private static final String CHARACTER_FILE = "character.json";
    private static final String SLAYER_TASK_FILE = "slayer_task.json";
    private static final String QUESTS_FILE = "quests.json";
    private static final String DIARIES_FILE = "diaries.json";
    private static final String COMBAT_ACHIEVEMENTS_FILE = "combat_achievements.json";
    private static final String COLLECTION_LOG_FILE = "collection_log.json";
    private static final String POTION_STORAGE_FILE = "potion_storage.json";
    private static final String STATUS_FILE = "status.json";
    private static final String RECENT_EVENTS_FILE = "recent_events.json";
    private static final String EXPORTER_LOG_FILE = "exporter.log";

    private static final long CHARACTER_EXPORT_INTERVAL_MS = 1000L;
    private static final long SLAYER_TASK_EXPORT_INTERVAL_MS = TimeUnit.SECONDS.toMillis(30);
    private static final long SLAYER_TASK_HEARTBEAT_MS = TimeUnit.MINUTES.toMillis(5);
    private static final long QUEST_EXPORT_INTERVAL_MS = 5000L;
    private static final long CONTAINER_EXPORT_INTERVAL_MS = 1000L;
    private static final long INVENTORY_EXPORT_INTERVAL_MS = 5000L;
    private static final long DIARY_EXPORT_INTERVAL_MS = 5000L;
    private static final long COMBAT_ACHIEVEMENT_EXPORT_INTERVAL_MS = 5000L;
    private static final long COLLECTION_LOG_EXPORT_INTERVAL_MS = 2000L;
    private static final long OBSERVABILITY_WRITE_INTERVAL_MS = 1000L;

    // Achievement diary definitions: {name, easy_varbit, medium_varbit, hard_varbit, elite_varbit}
    // Order must match DIARY_COUNT_VARBITS and DIARY_WIDGET_TITLES
    private static final Object[][] DIARY_DEFINITIONS = {
        {
            "Ardougne",
            VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE,
            VarbitID.ARDOUGNE_DIARY_MEDIUM_COMPLETE,
            VarbitID.ARDOUGNE_DIARY_HARD_COMPLETE,
            VarbitID.ARDOUGNE_DIARY_ELITE_COMPLETE
        },
        {
            "Desert",
            VarbitID.DESERT_DIARY_EASY_COMPLETE,
            VarbitID.DESERT_DIARY_MEDIUM_COMPLETE,
            VarbitID.DESERT_DIARY_HARD_COMPLETE,
            VarbitID.DESERT_DIARY_ELITE_COMPLETE
        },
        {
            "Falador",
            VarbitID.FALADOR_DIARY_EASY_COMPLETE,
            VarbitID.FALADOR_DIARY_MEDIUM_COMPLETE,
            VarbitID.FALADOR_DIARY_HARD_COMPLETE,
            VarbitID.FALADOR_DIARY_ELITE_COMPLETE
        },
        {
            "Fremennik",
            VarbitID.FREMENNIK_DIARY_EASY_COMPLETE,
            VarbitID.FREMENNIK_DIARY_MEDIUM_COMPLETE,
            VarbitID.FREMENNIK_DIARY_HARD_COMPLETE,
            VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE
        },
        {
            "Kandarin",
            VarbitID.KANDARIN_DIARY_EASY_COMPLETE,
            VarbitID.KANDARIN_DIARY_MEDIUM_COMPLETE,
            VarbitID.KANDARIN_DIARY_HARD_COMPLETE,
            VarbitID.KANDARIN_DIARY_ELITE_COMPLETE
        },
        {
            "Karamja",
            VarbitID.ATJUN_EASY_DONE,
            VarbitID.ATJUN_MED_DONE,
            VarbitID.ATJUN_HARD_DONE,
            VarbitID.KARAMJA_DIARY_ELITE_COMPLETE
        },
        {
            "Kourend & Kebos",
            VarbitID.KOUREND_DIARY_EASY_COMPLETE,
            VarbitID.KOUREND_DIARY_MEDIUM_COMPLETE,
            VarbitID.KOUREND_DIARY_HARD_COMPLETE,
            VarbitID.KOUREND_DIARY_ELITE_COMPLETE
        },
        {
            "Lumbridge & Draynor",
            VarbitID.LUMBRIDGE_DIARY_EASY_COMPLETE,
            VarbitID.LUMBRIDGE_DIARY_MEDIUM_COMPLETE,
            VarbitID.LUMBRIDGE_DIARY_HARD_COMPLETE,
            VarbitID.LUMBRIDGE_DIARY_ELITE_COMPLETE
        },
        {
            "Morytania",
            VarbitID.MORYTANIA_DIARY_EASY_COMPLETE,
            VarbitID.MORYTANIA_DIARY_MEDIUM_COMPLETE,
            VarbitID.MORYTANIA_DIARY_HARD_COMPLETE,
            VarbitID.MORYTANIA_DIARY_ELITE_COMPLETE
        },
        {
            "Varrock",
            VarbitID.VARROCK_DIARY_EASY_COMPLETE,
            VarbitID.VARROCK_DIARY_MEDIUM_COMPLETE,
            VarbitID.VARROCK_DIARY_HARD_COMPLETE,
            VarbitID.VARROCK_DIARY_ELITE_COMPLETE
        },
        {
            "Western Provinces",
            VarbitID.WESTERN_DIARY_EASY_COMPLETE,
            VarbitID.WESTERN_DIARY_MEDIUM_COMPLETE,
            VarbitID.WESTERN_DIARY_HARD_COMPLETE,
            VarbitID.WESTERN_DIARY_ELITE_COMPLETE
        },
        {
            "Wilderness",
            VarbitID.WILDERNESS_DIARY_EASY_COMPLETE,
            VarbitID.WILDERNESS_DIARY_MEDIUM_COMPLETE,
            VarbitID.WILDERNESS_DIARY_HARD_COMPLETE,
            VarbitID.WILDERNESS_DIARY_ELITE_COMPLETE
        },
    };
    private static final String[] DIARY_TIERS = {"easy", "medium", "hard", "elite"};
    private enum DiaryContinuationKind
    {
        NONE,
        TEXT,
        REQUIREMENT
    }

    static final class DiaryWidgetLine
    {
        private final String text;
        private final boolean complete;

        private DiaryWidgetLine(String text, boolean complete)
        {
            this.text = text;
            this.complete = complete;
        }

        String getText()
        {
            return text;
        }

        boolean isComplete()
        {
            return complete;
        }
    }

    // Task count varbits per diary area/tier — order matches DIARY_DEFINITIONS
    private static final int[][] DIARY_COUNT_VARBITS = {
        {
            VarbitID.ARDOUGNE_EASY_COUNT,
            VarbitID.ARDOUGNE_MED_COUNT,
            VarbitID.ARDOUGNE_HARD_COUNT,
            VarbitID.ARDOUGNE_ELITE_COUNT
        },
        {
            VarbitID.DESERT_EASY_COUNT,
            VarbitID.DESERT_MED_COUNT,
            VarbitID.DESERT_HARD_COUNT,
            VarbitID.DESERT_ELITE_COUNT
        },
        {
            VarbitID.FALADOR_EASY_COUNT,
            VarbitID.FALADOR_MED_COUNT,
            VarbitID.FALADOR_HARD_COUNT,
            VarbitID.FALADOR_ELITE_COUNT
        },
        {
            VarbitID.FREMENNIK_EASY_COUNT,
            VarbitID.FREMENNIK_MED_COUNT,
            VarbitID.FREMENNIK_HARD_COUNT,
            VarbitID.FREMENNIK_ELITE_COUNT
        },
        {
            VarbitID.KANDARIN_EASY_COUNT,
            VarbitID.KANDARIN_MED_COUNT,
            VarbitID.KANDARIN_HARD_COUNT,
            VarbitID.KANDARIN_ELITE_COUNT
        },
        {
            VarbitID.KARAMJA_EASY_COUNT,
            VarbitID.KARAMJA_MED_COUNT,
            VarbitID.KARAMJA_HARD_COUNT,
            VarbitID.KARAMJA_ELITE_COUNT
        },
        {
            VarbitID.KOUREND_EASY_COUNT,
            VarbitID.KOUREND_MED_COUNT,
            VarbitID.KOUREND_HARD_COUNT,
            VarbitID.KOUREND_ELITE_COUNT
        },
        {
            VarbitID.LUMBRIDGE_EASY_COUNT,
            VarbitID.LUMBRIDGE_MED_COUNT,
            VarbitID.LUMBRIDGE_HARD_COUNT,
            VarbitID.LUMBRIDGE_ELITE_COUNT
        },
        {
            VarbitID.MORYTANIA_EASY_COUNT,
            VarbitID.MORYTANIA_MED_COUNT,
            VarbitID.MORYTANIA_HARD_COUNT,
            VarbitID.MORYTANIA_ELITE_COUNT
        },
        {
            VarbitID.VARROCK_EASY_COUNT,
            VarbitID.VARROCK_MED_COUNT,
            VarbitID.VARROCK_HARD_COUNT,
            VarbitID.VARROCK_ELITE_COUNT
        },
        {
            VarbitID.WESTERN_EASY_COUNT,
            VarbitID.WESTERN_MED_COUNT,
            VarbitID.WESTERN_HARD_COUNT,
            VarbitID.WESTERN_ELITE_COUNT
        },
        {
            VarbitID.WILDERNESS_EASY_COUNT,
            VarbitID.WILDERNESS_MED_COUNT,
            VarbitID.WILDERNESS_HARD_COUNT,
            VarbitID.WILDERNESS_ELITE_COUNT
        },
    };

    // Normalised title text from the diary journal widget — order matches DIARY_DEFINITIONS
    private static final String[] DIARY_WIDGET_TITLES = {
        "ARDOUGNE_AREA_TASKS",
        "DESERT_TASKS",
        "FALADOR_AREA_TASKS",
        "FREMENNIK_TASKS",
        "KANDARIN_TASKS",
        "KARAMJA_AREA_TASKS",
        "KOUREND_&_KEBOS_TASKS",
        "LUMBRIDGE_&_DRAYNOR_TASKS",
        "MORYTANIA_TASKS",
        "VARROCK_TASKS",
        "WESTERN_AREA_TASKS",
        "WILDERNESS_AREA_TASKS",
    };

    // Karamja individual task varbits (legacy per-task varbits, Easy/Medium/Hard only)
    private static final String[] KARAMJA_EASY_TASK_NAMES = {
        "Pick 5 bananas from the plantation east of the volcano",
        "Use the rope swing to reach Moss Giant Island north-west of Karamja",
        "Mine gold from the rocks on the north-west peninsula",
        "Travel to Port Sarim by boat from Musa Point",
        "Travel to Ardougne by charter ship from Musa Point",
        "Explore Cairn Island to the west of Karamja",
        "Fish at the south end of Karamja island",
        "Collect 5 seaweed from Karamja",
        "Enter the TzHaar Fight Cave",
        "Kill a Jogre in Pothole Dungeon",
    };
    private static final int[] KARAMJA_EASY_TASK_VARBITS = {
        VarbitID.ATJUN_EASY_BANANA,
        VarbitID.ATJUN_EASY_SWING,
        VarbitID.ATJUN_EASY_GOLD,
        VarbitID.ATJUN_EASY_BOAT_SARIM,
        VarbitID.ATJUN_EASY_BOAT_ARDY,
        VarbitID.ATJUN_EASY_CAIRN,
        VarbitID.ATJUN_EASY_FISHING,
        VarbitID.ATJUN_EASY_SEAWEED,
        VarbitID.ATJUN_EASY_TZHAAR,
        VarbitID.ATJUN_EASY_JOGRE,
    };

    private static final String[] KARAMJA_MEDIUM_TASK_NAMES = {
        "Claim a ticket from the Agility Arena in Brimhaven",
        "Discover the hidden wall in the dungeon below the volcano",
        "Visit the Isle of Crandor via the dungeon below the volcano",
        "Use Vigroy and Hajedy's cart service",
        "Earn 100% favour in the Tai Bwo Wannai Cleanup",
        "Cook a spider on a stick",
        "Mine a red topaz from a gem rock",
        "Cut a log from a teak tree",
        "Cut a log from a mahogany tree",
        "Catch a karambwan",
        "Exchange gems for a machete with Gabooty",
        "Use the gnome glider to travel to Karamja",
        "Grow a healthy fruit tree in the patch near Brimhaven",
        "Trap a horned graahk",
        "Chop the vines to gain access to Brimhaven Dungeon",
        "Cross the lava using stepping stones within Brimhaven Dungeon",
        "Climb the stairs within Brimhaven Dungeon",
        "Charter the Lady of the Waves from Cairn Isle to Port Khazard",
        "Charter a ship from the shipyard in the far east of Karamja",
    };
    private static final int[] KARAMJA_MEDIUM_TASK_VARBITS = {
        VarbitID.ATJUN_MED_AGILITY,
        VarbitID.ATJUN_MED_VOLCANO,
        VarbitID.ATJUN_MED_CRANDOR,
        VarbitID.ATJUN_MED_CART,
        VarbitID.ATJUN_MED_CLEANUP,
        VarbitID.ATJUN_MED_SPIDER,
        VarbitID.ATJUN_MED_TOPAZ,
        VarbitID.ATJUN_MED_TEAK,
        VarbitID.ATJUN_MED_MAHOGANY,
        VarbitID.ATJUN_MED_KARAMBWAN,
        VarbitID.ATJUN_MED_MACHETTE,
        VarbitID.ATJUN_MED_GLIDER,
        VarbitID.ATJUN_MED_FARMING,
        VarbitID.ATJUN_MED_GRAAHK,
        VarbitID.ATJUN_MED_SHILO_VINES,
        VarbitID.ATJUN_MED_SHILO_LAVA,
        VarbitID.ATJUN_MED_SHILO_STAIRS,
        VarbitID.ATJUN_MED_KHAZARD,
        VarbitID.ATJUN_MED_CHARTER,
    };

    private static final String[] KARAMJA_HARD_TASK_NAMES = {
        "Become the champion of the Fight Pits",
        "Kill TzTok-Jad in the TzHaar Fight Cave",
        "Eat an Oomlie wrap",
        "Craft some nature runes from essence",
        "Cook a karambwan thoroughly",
        "Kill a deathwing in the dungeon under the Kharazi Jungle",
        "Use the crossbow shortcut south of the volcano",
        "Collect 5 palm leaves",
        "Be assigned a Slayer task by Duradel in Shilo Village",
        "Kill a metal dragon in Brimhaven Dungeon",
    };
    private static final int[] KARAMJA_HARD_TASK_VARBITS = {
        VarbitID.ATJUN_HARD_FIGHTPITS,
        VarbitID.ATJUN_HARD_FIGHTCAVE,
        VarbitID.ATJUN_HARD_OOMLIE,
        VarbitID.ATJUN_HARD_NATURE,
        VarbitID.ATJUN_HARD_KARAMBWAN,
        VarbitID.ATJUN_HARD_DEATHWING,
        VarbitID.ATJUN_HARD_XBOW,
        VarbitID.ATJUN_HARD_PALM,
        VarbitID.ATJUN_HARD_DURADEL,
        VarbitID.ATJUN_HARD_DRAGON,
    };

    // Combat achievement struct param IDs
    private static final int CA_PARAM_ID = 1306;
    private static final int CA_PARAM_NAME = 1308;
    private static final int CA_PARAM_TIER = 1310;

    static final int[] COMBAT_TASK_VARPS = {
        VarPlayerID.CA_TASK_COMPLETED_0,
        VarPlayerID.CA_TASK_COMPLETED_1,
        VarPlayerID.CA_TASK_COMPLETED_2,
        VarPlayerID.CA_TASK_COMPLETED_3,
        VarPlayerID.CA_TASK_COMPLETED_4,
        VarPlayerID.CA_TASK_COMPLETED_5,
        VarPlayerID.CA_TASK_COMPLETED_6,
        VarPlayerID.CA_TASK_COMPLETED_7,
        VarPlayerID.CA_TASK_COMPLETED_8,
        VarPlayerID.CA_TASK_COMPLETED_9,
        VarPlayerID.CA_TASK_COMPLETED_10,
        VarPlayerID.CA_TASK_COMPLETED_11,
        VarPlayerID.CA_TASK_COMPLETED_12,
        VarPlayerID.CA_TASK_COMPLETED_13,
        VarPlayerID.CA_TASK_COMPLETED_14,
        VarPlayerID.CA_TASK_COMPLETED_15,
        VarPlayerID.CA_TASK_COMPLETED_16,
        VarPlayerID.CA_TASK_COMPLETED_17,
        VarPlayerID.CA_TASK_COMPLETED_18,
        VarPlayerID.CA_TASK_COMPLETED_19,
        VarPlayerID.CA_TASK_COMPLETED_20,
    };

    // Combat achievement tier names and completion varbits
    private static final String[] CA_TIER_NAMES = {"easy", "medium", "hard", "elite", "master", "grandmaster"};
    private static final int[] CA_TIER_COMPLETE_VARBITS = {12863, 12864, 12865, 12866, 12867, 12868};
    private static final int[] CA_TASK_COUNT_VARBITS = {12885, 12886, 12887, 12888, 12889, 12890};

    // osrs-reldo/task-json-store tasks/COMBAT.min.json @ dde6487e819498adc67b01bc47b191e9e69db6bf
    // Sorted for display only. Completion bits use each struct's internal task ID.
    static final int[] COMBAT_STRUCT_IDS = {
        327, 3164, 3168, 3172, 3173, 3175, 3177, 3179, 3180, 3181,
        3216, 3220, 3538, 3260, 3261, 3262, 3269, 3271, 3274, 3302,
        3314, 3600, 3317, 3346, 3419, 3421, 3422, 3425, 3427, 3493,
        3496, 3497, 3500, 834, 836, 2625, 2628, 3060, 6382, 6387,
        6408, 3539, 3165, 3166, 3167, 3174, 3176, 3178, 3186, 3188,
        3201, 3203, 3210, 3212, 3213, 3217, 3218, 3219, 3237, 3270,
        3272, 3273, 3303, 3304, 3305, 3306, 3313, 3318, 3322, 3337,
        3341, 3344, 3347, 3350, 3363, 3373, 3420, 3423, 3424, 3184,
        3494, 3499, 835, 837, 838, 917, 918, 925, 926, 1024,
        1030, 1035, 1040, 2577, 2623, 3814, 6383, 6384, 6385, 6409,
        6411, 962, 1209, 1210, 1211, 328, 380, 399, 404, 410,
        550, 3156, 3158, 3160, 3169, 3170, 3182, 3185, 3197, 3199,
        3200, 3202, 3204, 3211, 3222, 3224, 3225, 3226, 3227, 3228,
        3263, 3264, 3265, 3297, 3299, 3307, 3308, 3309, 3310, 3319,
        3321, 3323, 3338, 3342, 3348, 3349, 3351, 3353, 3358, 3360,
        3361, 3364, 3374, 3537, 3404, 3406, 3426, 3472, 3474, 3475,
        3479, 3495, 3498, 4433, 4434, 4436, 4437, 4483, 920, 921,
        924, 927, 928, 890, 919, 1025, 1028, 1031, 1036, 1037,
        1039, 1042, 1043, 2535, 2626, 2627, 2630, 6386, 6388, 6412,
        1190, 963, 1206, 1208, 366, 388, 400, 405, 443, 3157,
        3159, 3171, 3183, 3187, 3189, 3191, 3194, 3195, 3196, 3198,
        3205, 3207, 3208, 3209, 3214, 3215, 3221, 3223, 3229, 3230,
        3232, 3235, 3238, 3241, 3249, 3251, 3254, 3255, 3256, 3259,
        3266, 3267, 3275, 3287, 3293, 3298, 3300, 3301, 3311, 3316,
        3320, 3324, 3327, 3329, 3331, 3334, 3339, 3340, 3343, 3345,
        3352, 3356, 3359, 3362, 3365, 3367, 3368, 3370, 3375, 3376,
        3526, 3527, 3528, 3529, 3530, 3531, 3532, 3533, 3534, 3535,
        3377, 3401, 3402, 3403, 3405, 3407, 3408, 3413, 3411, 3432,
        3439, 3442, 3443, 3448, 3447, 3451, 3452, 3454, 3456, 3460,
        3461, 3468, 3469, 3470, 3471, 3473, 3477, 3476, 3481, 3289,
        3501, 3504, 3507, 304, 4137, 4139, 4435, 4440, 4441, 4402,
        4403, 4397, 4421, 4423, 4430, 4404, 4407, 4410, 4424, 4480,
        4484, 4478, 4487, 826, 791, 802, 813, 821, 786, 799,
        810, 808, 916, 935, 938, 943, 970, 971, 972, 974,
        1000, 1008, 1002, 1032, 1026, 1027, 1038, 1041, 3019, 4739,
        4809, 4861, 999, 4558, 4566, 6410, 1194, 1197, 1207, 1212,
        446, 602, 3190, 3192, 3193, 3206, 3231, 3233, 3236, 3239,
        3242, 3243, 3245, 3247, 3250, 3252, 3253, 3257, 3268, 3276,
        3277, 3278, 3279, 3280, 3281, 3282, 3284, 3286, 3288, 3290,
        3292, 3295, 3312, 3325, 3328, 3332, 3335, 3355, 3366, 3369,
        3371, 3390, 3384, 3380, 3385, 3386, 3382, 3387, 3391, 3388,
        3381, 3389, 3393, 3395, 3397, 3399, 3378, 3409, 3410, 3412,
        3416, 3418, 3428, 3430, 3431, 3433, 3435, 3437, 3440, 3444,
        3445, 3446, 3449, 3450, 3453, 3455, 3457, 3458, 3459, 3462,
        3466, 3464, 3486, 3502, 3505, 3508, 3509, 3511, 3521, 3536,
        922, 940, 958, 959, 967, 4138, 4140, 4141, 4142, 4143,
        4147, 4396, 4438, 4439, 4393, 4419, 4442, 4425, 4427, 4428,
        4429, 4431, 4432, 4398, 4399, 4400, 4401, 4405, 4408, 4411,
        4413, 4414, 4416, 4477, 4479, 4481, 4485, 4488, 4486, 807,
        827, 792, 803, 816, 822, 789, 800, 811, 830, 829,
        819, 818, 798, 794, 929, 933, 937, 939, 944, 973,
        1001, 1003, 1005, 1007, 1010, 1011, 1029, 1033, 4740, 4810,
        4857, 4859, 4860, 4556, 4559, 4560, 4565, 4567, 1195, 1198,
        1199, 1200, 1201, 718, 1690, 3161, 3162, 3163, 3234, 3240,
        3244, 3246, 3248, 3258, 3283, 3285, 3291, 3294, 3296, 3326,
        3330, 3333, 3336, 3354, 3357, 3372, 3379, 3383, 3392, 3394,
        3396, 3398, 3400, 3414, 3415, 3417, 3429, 3434, 3436, 3438,
        3441, 3463, 3467, 3465, 3478, 3480, 3482, 3483, 3484, 3485,
        3487, 3488, 3489, 3490, 3491, 3492, 3503, 3506, 3510, 3512,
        3513, 3514, 3515, 3516, 3517, 3518, 3519, 3520, 3522, 3523,
        3524, 3525, 931, 932, 950, 2860, 4144, 4145, 4146, 4394,
        4395, 4418, 4420, 4443, 4422, 4426, 4406, 4409, 4412, 4415,
        4417, 4489, 4482, 828, 793, 804, 817, 825, 790, 801,
        812, 795, 820, 809, 831, 930, 934, 936, 942, 945,
        1004, 1006, 1009, 1034, 4863, 4856, 4862, 4557, 4561, 4562,
        4563, 4564, 4568, 4569, 1196,
    };

    // Collection log interface and script IDs
    private static final int COLLECTION_LOG_INTERFACE_ID = 621;
    private static final int COLLECTION_LOG_ACTIVE_TAB_VARBIT = 6905;
    private static final String[] COLLECTION_LOG_TABS = {"Bosses", "Raids", "Clues", "Minigames", "Other"};
    // Script 2729 = COLLECTION_DRAW_LIST (fires when entry is selected); 2730/2731 tried as fallbacks
    private static final int[] COLLECTION_LOG_SCRIPT_IDS = {2729, 2730, 2731};
    // Candidate child IDs for the entry title widget (searched in order)
    private static final int[] COLLECTION_LOG_TITLE_CHILDREN = {19, 18, 20, 21, 22};
    // Candidate child IDs for the items container (searched in order)
    private static final int[] COLLECTION_LOG_ITEMS_CHILDREN = {36, 37, 35, 38, 34};

    // Diary journal interface ID (shared with quest journal)
    private static final int JOURNAL_INTERFACE_ID = 741;
    private static final int JOURNAL_TITLE_CHILD = 2;
    private static final int JOURNAL_TEXTLAYER_CHILD = 3;
    private static final long SHUTDOWN_TIMEOUT_SECONDS = 2L;
    private static final long EXPORTER_LOG_MAX_BYTES = 2L * 1024L * 1024L;
    private static final int MAX_RECENT_EVENTS = 200;

    @Inject
    private Client client;

    @Inject
    private ClientThread clientThread;

    @Inject
    private ItemManager itemManager;

    @Inject
    private ClientToolbar clientToolbar;

    @Inject
    private CharacterStateExporterConfig config;

    @Inject
    private Gson gson;

    private final Map<String, AtomicLong> lastExportAt = new ConcurrentHashMap<>();
    private final Map<String, String> lastStablePayloadByFile = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Object>> datasetStatus = new ConcurrentHashMap<>();
    private final Map<String, Object> readinessSnapshot = new ConcurrentHashMap<>();
    private final Set<String> warnedFailureKeys = ConcurrentHashMap.newKeySet();
    private final Deque<Map<String, Object>> recentEvents = new ArrayDeque<>();
    private final AtomicLong lastObservabilityWriteAt = new AtomicLong(0L);
    private final String sessionId = UUID.randomUUID().toString();

    // Combat achievement task cache: loaded from game cache structs at login
    private final List<CombatTask> combatTaskCache = new ArrayList<>();

    // Diary journal widget-scraped task data: area name → tier → list of {name, complete}
    private final Map<String, Map<String, List<Map<String, Object>>>> diaryWidgetCache = new ConcurrentHashMap<>();

    // Collection log accumulated data: entry name → {tab, items, counts, last_scraped}
    private final Map<String, Map<String, Object>> collectionLogCache = new ConcurrentHashMap<>();

    private final Map<String, PendingExport> pendingExports = new LinkedHashMap<>();
    private ExtraObservations observations = new ExtraObservations();
    private final EnumSet<OptionalDataset> dirtyExtras = EnumSet.noneOf(OptionalDataset.class);
    private final EnumSet<OptionalDataset> activeExtras = EnumSet.noneOf(OptionalDataset.class);
    private boolean identityDirty;
    private boolean progressDirty;
    private QuestState[] lastQuestStates;
    private Set<String> overviewPending = Set.of();
    private boolean holdingsChangedAfterTick;
    private boolean combatDirty;
    private boolean diaryDirty;
    private boolean taskDirty;
    private volatile AccountOverview overview = new AccountOverview();
    private Set<String> overviewSettings;
    private boolean overviewBankOpen;
    private boolean overviewDirty;
    private enum BankView { CLOSED, LOADING, EMPTY, LOADED }
    private BankView bankView = BankView.CLOSED;
    private int emptyBankTicks;
    private boolean bankContainerSeen;
    private HoldingsApi holdings;
    private String holdingsStatus;
    private volatile ExecutorService writer;
    private final Map<ContainerKind, Item[]> pendingContainers = new java.util.EnumMap<>(ContainerKind.class);
    private volatile boolean pendingInitialCharacterExport;
    private volatile boolean pendingPotionStorageExport;
    private volatile boolean potionStorageAvailable;
    private volatile boolean writesEnabled;
    private volatile Path accountOutputDir;
    private volatile String currentAccountName;
    private CharacterStateExporterPanel panel;
    private NavigationButton navButton;

    @Provides
    CharacterStateExporterConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(CharacterStateExporterConfig.class);
    }

    @Override
    protected void startUp()
    {
        prettyGson = gson.newBuilder()
            .disableHtmlEscaping()
            .setPrettyPrinting()
            .create();

        writer = Executors.newSingleThreadExecutor(
            new ThreadFactoryBuilder()
                .setDaemon(true)
                .setNameFormat("character-state-exporter-%d")
                .build()
        );
        writesEnabled = initializeBaseOutputDirectory();

        panel = new CharacterStateExporterPanel(this::manualExportAll);
        navButton = NavigationButton.builder()
            .tooltip("Character Export")
            .icon(createSidebarIcon())
            .priority(10)
            .panel(panel)
            .build();
        clientToolbar.addNavigation(navButton);

        debug("startup", "export toggles character={} quests={} diaries={} combatAchievements={} bank={} potionStorage={} seedVault={} inventory={} equipment={}",
            config.exportCharacter(), config.exportQuests(), config.exportDiaries(), config.exportCombatAchievements(),
            config.exportBank(), config.exportPotionStorage(), config.exportSeedVault(), config.exportInventory(), config.exportEquipment());

        if (writesEnabled && config.debugLogging())
        {
            submitWriter(this::resetExporterLogSync);
        }

        recordEvent("startup", "plugin_started", ImmutableMap.of(
            "writes_enabled", writesEnabled
        ));

        clientThread.invokeLater(() ->
        {
            if (client.getGameState() == GameState.LOGGED_IN)
            {
                resolveAccount();
                pendingInitialCharacterExport = true;
            }

            updateReadinessSnapshot();
            requestObservabilityWrite(true);
        });
    }

    @Override
    protected void shutDown()
    {
        holdings = null;
        holdingsStatus = null;
        finishLogin();
        clientToolbar.removeNavigation(navButton);
        debug("shutdown", "plugin shutting down");
        recordEvent("shutdown", "plugin_stopped", ImmutableMap.of());
        requestObservabilityWrite(true);

        ExecutorService active = writer;
        writer = null;
        if (active == null)
        {
            return;
        }

        active.shutdown();
        try
        {
            if (!active.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            {
                log.warn("Character State Exporter writer did not drain within {}s; finishing pending writes asynchronously",
                    SHUTDOWN_TIMEOUT_SECONDS);
            }
        }
        catch (InterruptedException ex)
        {
            log.warn("Character State Exporter writer shutdown was interrupted", ex);
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        GameState gameState = event.getGameState();
        observations.farming.leavingRegion();
        if (gameState == GameState.LOGIN_SCREEN || gameState == GameState.HOPPING
            || gameState == GameState.CONNECTION_LOST)
        {
            holdings = null;
            showHoldingsStatus(null);
            finishLogin();
            pendingPotionStorageExport = false;
            potionStorageAvailable = false;
        }
        debug("game_state", "GameStateChanged -> {}", gameState);
        recordEvent("game_state", "game_state_changed", ImmutableMap.of("game_state", gameState.name()));

        if (gameState == GameState.LOGGED_IN)
        {
            resolveAccount();
            pendingInitialCharacterExport = true;
        }
        else if (gameState == GameState.LOGIN_SCREEN)
        {
            accountOutputDir = null;
            currentAccountName = null;
            combatTaskCache.clear();
            diaryWidgetCache.clear();
            collectionLogCache.clear();
            pendingPotionStorageExport = false;
            potionStorageAvailable = false;
            panel.clearAccount();
            lastStablePayloadByFile.clear();
        }

        updateReadinessSnapshot();
        requestObservabilityWrite(true);
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        if (!pendingPotionStorageExport)
        {
            return;
        }

        pendingPotionStorageExport = false;
        exportPotionStorageSnapshot("potion_storage_changed");
    }

    @Subscribe
    public void onGameTick(GameTick event)
    {
        try
        {
            processTick();
        }
        finally
        {
            if (client.getGameState() == GameState.LOGGED_IN && currentAccountName != null)
            {
                publishOverview(false);
            }
        }
    }

    private boolean samePlayer()
    {
        Player player = client.getLocalPlayer();
        return currentAccountName != null && player != null && player.getName() != null
            && currentAccountName.equals(sanitizeFileName(player.getName().trim()));
    }

    private void duringLogin(Runnable action)
    {
        AccountOverview login = overview;
        clientThread.invokeLater(() ->
        {
            if (login == overview && client.getGameState() == GameState.LOGGED_IN && samePlayer())
            {
                action.run();
            }
        });
    }

    private void processTick()
    {
        updateReadinessSnapshot();

        if (client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        if (currentAccountName == null)
        {
            resolveAccount();
        }

        if (currentAccountName == null || accountOutputDir == null)
        {
            return;
        }

        if (!samePlayer())
        {
            holdings = null;
            bankView = BankView.CLOSED;
            emptyBankTicks = 0;
            showHoldingsStatus(null);
            return;
        }

        if (!pendingInitialCharacterExport)
        {
            if (progressDirty)
            {
                progressDirty = false;
                exportQuestSnapshot("varbit_changed", QUEST_EXPORT_INTERVAL_MS);
            }
            if (diaryDirty)
            {
                diaryDirty = false;
                exportDiarySnapshot("varbit_changed", DIARY_EXPORT_INTERVAL_MS);
            }
            if (combatDirty)
            {
                combatDirty = false;
                exportCombatAchievementSnapshot("varbit_changed", COMBAT_ACHIEVEMENT_EXPORT_INTERVAL_MS);
            }
            if (taskDirty)
            {
                taskDirty = false;
                exportSlayerTaskSnapshot(0L);
            }
        }
        flushExports(false);
        flushContainers(false);
        observeBankView();
        captureHoldings();
        if (!pendingInitialCharacterExport)
        {
            if (identityDirty)
            {
                identityDirty = false;
                exportCharacterSnapshot("identity_changed", CHARACTER_EXPORT_INTERVAL_MS);
            }
            captureExtras("game_tick", false);
        }
        if (pouchDirty && !pendingInitialCharacterExport)
        {
            exportRunePouch("game_tick");
        }

        if (!pendingInitialCharacterExport)
        {
            exportSlayerTaskSnapshot(SLAYER_TASK_EXPORT_INTERVAL_MS);
            return;
        }
        if (client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        if (!isCharacterStateReady())
        {
            debug("character", "Waiting for character state to become ready on game tick");
            return;
        }

        // LOGGED_IN can precede a usable player name. Keep initial progress
        // pending until the same ready tick that publishes this character.
        pendingInitialCharacterExport = false;
        progressDirty = false;
        diaryDirty = false;
        combatDirty = false;
        taskDirty = false;
        updateReadinessSnapshot();
        identityDirty = false;
        exportCharacterSnapshot("initial_game_tick");
        captureExtras("initial_game_tick", true);
        if (collectionLogCache.isEmpty())
        {
            restoreCollectionLogCache();
        }
        exportQuestSnapshot("initial_game_tick");
        exportDiarySnapshot("initial_game_tick");
        exportCombatAchievementSnapshot("initial_game_tick");
        if (config.exportOverview())
        {
            exportContainerSnapshot(ContainerKind.INVENTORY, "initial_game_tick", 0L);
            exportContainerSnapshot(ContainerKind.EQUIPMENT, "initial_game_tick", 0L);
        }
        exportRunePouch("initial_game_tick");
        exportSlayerTaskSnapshot(0L);
        requestObservabilityWrite(false);
    }

    @Subscribe
    public void onStatChanged(StatChanged event)
    {
        if (client.getGameState() != GameState.LOGGED_IN || !samePlayer()) return;
        updateReadinessSnapshot();
        debug("stat_changed", "StatChanged skill={} real={} boosted={} xp={}",
            event.getSkill(), event.getLevel(), event.getBoostedLevel(), event.getXp());
        exportCharacterSnapshot("stat_changed", CHARACTER_EXPORT_INTERVAL_MS);
    }

    private static final Set<Integer> DIARY_BITS = diaryBits();

    private static Set<Integer> diaryBits()
    {
        Set<Integer> bits = new java.util.HashSet<>();
        for (Object[] area : DIARY_DEFINITIONS)
        {
            for (int i = 1; i <= DIARY_TIERS.length; i++)
            {
                bits.add((int) area[i]);
            }
        }
        for (int[] counts : DIARY_COUNT_VARBITS)
        {
            for (int bit : counts) bits.add(bit);
        }
        for (int bit : KARAMJA_EASY_TASK_VARBITS) bits.add(bit);
        for (int bit : KARAMJA_MEDIUM_TASK_VARBITS) bits.add(bit);
        for (int bit : KARAMJA_HARD_TASK_VARBITS) bits.add(bit);
        return bits;
    }

    private static boolean contains(int[] ids, int id)
    {
        for (int candidate : ids)
        {
            if (candidate == id) return true;
        }
        return false;
    }

    @Subscribe
    public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged event)
    {
        if (!config.exportExchange() || !activeExtras.contains(OptionalDataset.EXCHANGE)
            || client.getGameState() != GameState.LOGGED_IN || accountOutputDir == null
            || !SlayerTaskSnapshot.standardWorld(worldTypes()))
        {
            return;
        }
        Player player = client.getLocalPlayer();
        if (player == null || player.getName() == null
            || !sanitizeFileName(player.getName().trim()).equals(currentAccountName))
        {
            return;
        }
        if (observations.observe(event))
        {
            // Preserve the last slot update even when logout precedes the next tick.
            scheduleExtra(OptionalDataset.EXCHANGE, "offer_changed", false);
        }
    }

    @Subscribe
    public void onVarbitChanged(VarbitChanged event)
    {
        int bit = event.getVarbitId();
        for (int i = 0; i < RUNE_TYPES.length; i++)
        {
            if (bit == RUNE_TYPES[i] || bit == RUNE_AMOUNTS[i])
            {
                pouchDirty = true;
                break;
            }
        }
        // A packet burst can include hundreds of related changes. Read the final
        // client state once at the game tick, even inside the disk write interval.
        progressDirty = true;
        int varp = event.getVarpId();
        identityDirty |= varp == VarPlayerID.QP || bit == VarbitID.IRONMAN;
        for (OptionalDataset dataset : OptionalDataset.ALL)
        {
            if (activeExtras.contains(dataset) && dataset.changed(bit, varp, observations))
            {
                dirtyExtras.add(dataset);
            }
        }
        combatDirty |= contains(COMBAT_TASK_VARPS, varp) || contains(CA_TIER_COMPLETE_VARBITS, bit)
            || contains(CA_TASK_COUNT_VARBITS, bit);
        diaryDirty |= DIARY_BITS.contains(bit);
        taskDirty |= varp == VarPlayerID.SLAYER_COUNT || varp == VarPlayerID.SLAYER_TARGET
            || varp == VarPlayerID.SLAYER_AREA || varp == VarPlayerID.SLAYER_COUNT_ORIGINAL
            || bit == VarbitID.SLAYER_MASTER || bit == VarbitID.SLAYER_TARGET_BOSSID
            || bit == VarbitID.SLAYER_MODIFIER_ID || bit == VarbitID.SLAYER_MODIFIER_VALUE
            || bit == VarbitID.SLAYER_MODIFIER_NEGATIVE;
    }

    @Subscribe
    public void onWidgetLoaded(WidgetLoaded event)
    {
        int groupId = event.getGroupId();
        if (groupId == JOURNAL_INTERFACE_ID)
        {
            duringLogin(this::scrapeDiaryJournal);
        }
        else if (groupId == COLLECTION_LOG_INTERFACE_ID)
        {
            // Fires when the collection log interface first opens; scrape whatever entry is visible
            duringLogin(this::scrapeCollectionLogPage);
        }
    }

    @Subscribe
    public void onWidgetClosed(WidgetClosed event)
    {
        if (event.getGroupId() == InterfaceID.BANKMAIN && event.isUnload())
        {
            emptyBankTicks = 0;
            if (pendingPotionStorageExport)
            {
                pendingPotionStorageExport = false;
                exportPotionStorageSnapshot("potion_storage_closed");
            }
            potionStorageAvailable = false;
            updateReadinessSnapshot();
        }
    }

    @Subscribe
    public void onScriptPostFired(ScriptPostFired event)
    {
        int scriptId = event.getScriptId();
        if (scriptId == ScriptID.POTIONSTORE_BUILD || scriptId == ScriptID.POTIONSTORE_DOSE_CHANGE)
        {
            debug("potion_storage", "Potion Storage script fired id={}", scriptId);
            potionStorageAvailable = true;
            pendingPotionStorageExport = true;
            return;
        }

        for (int id : COLLECTION_LOG_SCRIPT_IDS)
        {
            if (scriptId == id)
            {
                duringLogin(this::scrapeCollectionLogPage);
                return;
            }
        }
    }

    @Subscribe
    public void onCommandExecuted(CommandExecuted event)
    {
        String command = event.getCommand();
        if (command == null || !command.equalsIgnoreCase("charexport")
            || client.getGameState() != GameState.LOGGED_IN || !samePlayer())
        {
            return;
        }

        String[] arguments = event.getArguments();
        String target = arguments.length > 0 ? arguments[0].toLowerCase() : "all";
        debug("manual_command", "Received ::charexport target={}", target);
        recordEvent("manual_command", "manual_command", ImmutableMap.of("target", target));

        ContainerKind kind = ContainerKind.fromCommand(target);
        if (kind != null)
        {
            exportContainerSnapshot(kind, "manual_command");
            return;
        }

        switch (target)
        {
            case "character":
                exportCharacterSnapshot("manual_command");
                return;
            case "quests":
                duringLogin(() -> exportQuestSnapshot("manual_command"));
                return;
            case "diaries":
                duringLogin(() -> exportDiarySnapshot("manual_command"));
                return;
            case "combat":
            case "combat_achievements":
                duringLogin(() -> exportCombatAchievementSnapshot("manual_command"));
                return;
            case "log":
            case "collection_log":
            case "collectionlog":
                duringLogin(() -> writeCollectionLogSnapshot("manual_command"));
                return;
            case "potions":
            case "potionstore":
            case "potion_storage":
                exportPotionStorageSnapshot("manual_command");
                return;
            case "all":
                captureExtras("manual_command", true);
                exportCharacterSnapshot("manual_command");
                for (ContainerKind containerKind : ContainerKind.values())
                {
                    exportContainerSnapshot(containerKind, "manual_command");
                }
                duringLogin(() ->
                {
                    exportQuestSnapshot("manual_command");
                    exportDiarySnapshot("manual_command");
                    exportCombatAchievementSnapshot("manual_command");
                    exportPotionStorageSnapshot("manual_command");
                    writeCollectionLogSnapshot("manual_command");
                });
                return;
            default:
                debug("manual_command", "Unknown ::charexport target={}", target);
        }
    }

    @Subscribe
    public void onItemContainerChanged(ItemContainerChanged event)
    {
        if (client.getGameState() != GameState.LOGGED_IN || !samePlayer()) return;
        ItemContainer changedContainer = event.getItemContainer();
        if (changedContainer == null)
        {
            debug("container_changed", "ItemContainerChanged with null container");
            updateDatasetStatus("container", "skipped", "null_container", null);
            requestObservabilityWrite(false);
            return;
        }

        for (ContainerKind kind : ContainerKind.values())
        {
            if (!kind.isEnabled(config) || (kind == ContainerKind.GROUP_STORAGE && !isGroupIronmanAccount()))
            {
                continue;
            }

            ItemContainer liveContainer = client.getItemContainer(kind.getInventoryId());
            if (liveContainer != null && changedContainer == liveContainer)
            {
                if (holdings != null && (kind == ContainerKind.BANK || kind == ContainerKind.INVENTORY || kind == ContainerKind.EQUIPMENT))
                {
                    holdings.changed();
                    holdingsChangedAfterTick = true;
                }
                debug("container_changed", "Matched {} container", kind.getDatasetKey());
                exportContainerSnapshot(kind, "item_container_changed", kind.getMinimumIntervalMs());
                return;
            }
        }
    }

    private void showHoldingsStatus(String status)
    {
        if (!java.util.Objects.equals(status, holdingsStatus))
        {
            holdingsStatus = status;
            panel.setHoldingsStatus(status);
        }
    }

    private boolean visibleWidget(int id)
    {
        Widget widget = client.getWidget(id);
        return widget != null && !widget.isHidden();
    }

    private boolean bankVisible()
    {
        return visibleWidget(InterfaceID.Bankmain.ITEMS) && !visibleWidget(InterfaceID.BankpinKeypad.UNIVERSE);
    }

    private String bankCounter(int id)
    {
        Widget widget = client.getWidget(id);
        if (widget == null || widget.isHidden())
        {
            return "";
        }
        String text = widget.getText();
        return text == null ? "" : stripWidgetTags(text).trim();
    }

    // A fresh login can have no bank container until the first deposit.
    // A missing container alone is never evidence of an empty bank.
    private boolean visibleEmptyBank()
    {
        return !bankContainerSeen && "0".equals(bankCounter(InterfaceID.Bankmain.OCCUPIEDSLOTS))
            && bankCounter(InterfaceID.Bankmain.CAPACITY).matches("[1-9][0-9]*");
    }

    private void observeBankView()
    {
        BankView next = BankView.CLOSED;
        if (config.exportBank() && bankVisible())
        {
            if (client.getItemContainer(InventoryID.BANK) != null)
            {
                next = BankView.LOADED;
            }
            else if (visibleEmptyBank())
            {
                emptyBankTicks = Math.min(3, emptyBankTicks + 1);
                next = emptyBankTicks == 3 ? BankView.EMPTY : BankView.LOADING;
            }
            else
            {
                emptyBankTicks = 0;
                next = BankView.LOADING;
            }
        }
        if (next == BankView.CLOSED || next == BankView.LOADED)
        {
            emptyBankTicks = 0;
        }
        if (next == bankView)
        {
            return;
        }
        BankView previous = bankView;
        bankView = next;
        if (holdings != null)
        {
            holdings.changed();
        }
        if (next == BankView.EMPTY)
        {
            writeContainer(ContainerKind.BANK, "empty_bank_counter", new Item[0]);
        }
        else if (next == BankView.LOADED && (!bankContainerSeen || previous == BankView.EMPTY))
        {
            exportContainerSnapshot(ContainerKind.BANK, "bank_opened", 0L);
        }
    }

    private void captureHoldings()
    {
        Path dir = accountOutputDir;
        if (!config.exportHoldings() || !writesEnabled || dir == null)
        {
            holdings = null;
            showHoldingsStatus(null);
            return;
        }
        if (holdings == null)
        {
            holdings = new HoldingsApi();
        }
        HoldingsApi api = holdings;
        showHoldingsStatus(api.status());
        EnumSet<ContainerKind> enabled = EnumSet.of(ContainerKind.BANK, ContainerKind.INVENTORY, ContainerKind.EQUIPMENT);
        enabled.removeIf(kind -> !kind.isEnabled(config));
        boolean visible = enabled.contains(ContainerKind.BANK) && bankView != BankView.CLOSED;
        // Presence checks are cheap. Only copy item arrays on a change or an explicit sync.
        Map<ContainerKind, ItemContainer> sources = new EnumMap<>(ContainerKind.class);
        for (ContainerKind kind : enabled)
        {
            if (kind == ContainerKind.BANK && !visible)
            {
                continue;
            }
            ItemContainer source = client.getItemContainer(kind.getInventoryId());
            if (source != null)
            {
                sources.put(kind, source);
            }
        }
        EnumSet<ContainerKind> available = EnumSet.noneOf(ContainerKind.class);
        available.addAll(sources.keySet());
        boolean empty = visible && bankView == BankView.EMPTY;
        if (empty)
        {
            available.add(ContainerKind.BANK);
        }
        if (!api.needsCapture(enabled, available))
        {
            return;
        }
        HoldingsApi.Capture capture = api.capture(PLUGIN_VERSION, Instant.now(), enabled, visible,
            kind -> kind == ContainerKind.BANK && empty ? new Item[0] :
                sources.containsKey(kind) ? sources.get(kind).getItems() : null, this::containerRows);
        AccountOverview index = overview;
        overviewDirty = true;
        holdingsChangedAfterTick = false;
        api.enqueue(capture, this::submitWriter, latest ->
        {
            try
            {
                latest.publish(dir, gson);
                api.published(latest);
                index.holdings(latest.manifest);
                warnedFailureKeys.remove("write:holdings");
            }
            catch (IOException | RuntimeException ex)
            {
                index.failed("holdings");
                api.failed();
                warnOnce("write:holdings", "Failed publishing local holdings snapshot", ex);
            }
        });
    }

    private void resolveAccount()
    {
        Player player = client.getLocalPlayer();
        if (player == null || player.getName() == null || player.getName().trim().isEmpty())
        {
            return;
        }

        String name = sanitizeFileName(player.getName().trim());
        if (name.equals(currentAccountName))
        {
            return;
        }

        if (currentAccountName != null)
        {
            finishLogin();
            diaryWidgetCache.clear();
            collectionLogCache.clear();
            combatTaskCache.clear();
        }
        holdings = null;
        pendingContainers.clear();
        accountOutputDir = null;
        currentAccountName = null;
        Path dir = BASE_OUTPUT_DIR.resolve(name).normalize();

        if (!dir.startsWith(BASE_OUTPUT_DIR))
        {
            log.warn("Character State Exporter: account directory escapes base dir: {}", dir);
            return;
        }

        try
        {
            Files.createDirectories(dir);
        }
        catch (IOException ex)
        {
            log.warn("Character State Exporter: could not create account directory {}", dir, ex);
            return;
        }

        currentAccountName = name;
        accountOutputDir = dir;
        panel.setAccount(player.getName().trim(), dir);
        panel.restoreFromDisk(dir);
        debug("account", "Resolved account directory for {}", name);
    }

    private static String sanitizeFileName(String name)
    {
        return name.replaceAll("[^a-zA-Z0-9_\\- ]", "_");
    }

    private void exportCharacterSnapshot(String reason)
    {
        exportCharacterSnapshot(reason, 0L);
    }

    private void exportCharacterSnapshot(String reason, long minimumIntervalMs)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        GameState gameState = client.getGameState();
        if (!config.exportCharacter() || gameState != GameState.LOGGED_IN)
        {
            debug("character", "Skipped character export reason={} enabled={} gameState={}",
                reason, config.exportCharacter(), gameState);
            updateDatasetStatus("character", "skipped", "not_logged_in_or_disabled", ImmutableMap.of(
                "reason", reason,
                "enabled", config.exportCharacter(),
                "game_state", gameState.name()
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable("character", "Not ready", "Stats are only available while logged in.");
            }
            requestObservabilityWrite(false);
            return;
        }

        if (!isCharacterStateReady())
        {
            debug("character", "Skipped character export reason={} because character state is not ready", reason);
            pendingInitialCharacterExport = true;
            updateReadinessSnapshot();
            updateDatasetStatus("character", "waiting", "character_state_not_ready", ImmutableMap.of(
                "reason", reason
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable("character", "Not ready", "Stats are not ready yet. Try again in a moment.");
            }
            requestObservabilityWrite(false);
            return;
        }

        Map<String, Object> payload = basePayload(reason);
        Player player = client.getLocalPlayer();
        payload.put("account_name", player != null ? player.getName() : null);
        payload.put("world", client.getWorld());
        payload.put("game_state", gameState.name());
        payload.put("world_types", worldTypes());
        payload.put("stats", buildStats());
        int account = client.getVarbitValue(VarbitID.IRONMAN);
        payload.put("account_type_raw", account);
        payload.put("account_type", accountType(account));
        if (player != null && player.getCombatLevel() > 0)
        {
            payload.put("combat_level", player.getCombatLevel());
        }
        payload.put("quest_points", client.getVarpValue(VarPlayerID.QP));

        debug("character", "Prepared character export reason={} world={}", reason, client.getWorld());
        updateDatasetStatus("character", "prepared", "ready_to_write", ImmutableMap.of(
            "reason", reason,
            "world", client.getWorld()
        ));
        scheduleExport("character", CHARACTER_FILE, payload, minimumIntervalMs);
    }

    private void captureExtras(String reason, boolean force)
    {
        if (accountOutputDir == null || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        for (OptionalDataset dataset : OptionalDataset.ALL)
        {
            if (!dataset.enabled(config))
            {
                if (activeExtras.remove(dataset))
                {
                    observations.disable(dataset);
                }
                dirtyExtras.remove(dataset);
                pendingExports.remove(dataset.file);
                continue;
            }
            if (dataset == OptionalDataset.FARMING && reason.endsWith("game_tick")
                && SlayerTaskSnapshot.standardWorld(worldTypes()) && observations.farming.advance(client))
            {
                dirtyExtras.add(dataset);
            }
            boolean first = activeExtras.add(dataset);
            if (!dirtyExtras.remove(dataset) && !first && !force)
            {
                continue;
            }
            if (!SlayerTaskSnapshot.standardWorld(worldTypes()))
            {
                continue;
            }
            scheduleExtra(dataset, reason, first || force);
        }
    }

    private void scheduleExtra(OptionalDataset dataset, String reason, boolean immediate)
    {
        Map<String, Object> data = dataset.capture(client, observations);
        if (data == null) return;
        Map<String, Object> payload = basePayload(reason);
        payload.put("schema_version", 1);
        payload.put("kind", dataset.key);
        payload.putAll(data);
        scheduleExport(dataset.key, dataset.file, payload, immediate ? 0L : CONTAINER_EXPORT_INTERVAL_MS);
    }

    private void exportSlayerTaskSnapshot(long minimumIntervalMs)
    {
        String name = currentAccountName;
        if (!config.exportSlayerTask() || name == null || client.getGameState() != GameState.LOGGED_IN
            || !acquireExportSlot(SLAYER_TASK_FILE, minimumIntervalMs))
        {
            return;
        }
        Player player = client.getLocalPlayer();
        if (player == null || player.getName() == null || !name.equals(sanitizeFileName(player.getName().trim())))
        {
            return;
        }
        List<String> worlds = worldTypes();
        Map<String, Object> task = SlayerTaskSnapshot.capture(client, worlds);
        if (task == null)
        {
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("kind", "slayer_task");
        payload.put("login_id", overview.loginId);
        payload.put("schema_version", 1);
        payload.put("plugin_version", PLUGIN_VERSION);
        payload.put("account_name", player.getName().trim());
        payload.put("world_types", worlds);
        payload.put("task", task);
        String stable = stableJson(payload);
        payload.put("exported_at", OffsetDateTime.now().toString());
        String json = serializePayload(SLAYER_TASK_FILE, payload);
        if (stable == null || json == null)
        {
            return;
        }
        AccountOverview index = overview;
        overviewDirty = true;
        submitWriter(() -> writeSlayerTask(name, stable, json, minimumIntervalMs == 0L, index, payload));
    }

    private void writeSlayerTask(String account, String stable, String json, boolean force, AccountOverview index, Map<String, Object> payload)
    {
        String key = SLAYER_TASK_FILE + ":" + account;
        try
        {
            Filepath folder = getPluginDirectory().joinSegment(account);
            folder.createDirectories();
            Filepath target = folder.joinSegment(SLAYER_TASK_FILE);
            boolean changed = !stable.equals(lastStablePayloadByFile.get(key));
            if (!force && !changed && index.hasPublication("slayer_task") && target.exists()
                && System.currentTimeMillis() - target.getLastModifiedTime().toMillis() < SLAYER_TASK_HEARTBEAT_MS)
            {
                return;
            }

            Filepath pending = folder.createTempFile(".slayer-task-", ".tmp");
            try
            {
                pending.write(json + System.lineSeparator());
                try
                {
                    pending.moveTo(target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                }
                catch (AtomicMoveNotSupportedException ex)
                {
                    pending.moveTo(target, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            finally
            {
                pending.deleteIfExists();
            }
            index.saved("slayer_task", payload, changed, true);
            lastStablePayloadByFile.put(key, stable);
            warnedFailureKeys.remove("write:" + SLAYER_TASK_FILE);
        }
        catch (IOException | IllegalArgumentException ex)
        {
            index.failed("slayer_task");
            warnOnce("write:" + SLAYER_TASK_FILE, "Failed writing Slayer task export", ex);
        }
    }

    private void exportQuestSnapshot(String reason)
    {
        exportQuestSnapshot(reason, 0L);
    }

    private void exportQuestSnapshot(String reason, long minimumIntervalMs)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        GameState gameState = client.getGameState();
        if (!config.exportQuests() || gameState != GameState.LOGGED_IN)
        {
            debug("quests", "Skipped quest export reason={} enabled={} gameState={}",
                reason, config.exportQuests(), gameState);
            updateDatasetStatus("quests", "skipped", "not_logged_in_or_disabled", ImmutableMap.of(
                "reason", reason,
                "enabled", config.exportQuests(),
                "game_state", gameState.name()
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable("quests", "Not ready", "Quests are only available while logged in.");
            }
            requestObservabilityWrite(false);
            return;
        }

        Quest[] all = Quest.values();
        QuestState[] states = new QuestState[all.length];
        for (int i = 0; i < all.length; i++)
        {
            states[i] = all[i].getState(client);
        }
        if (minimumIntervalMs > 0 && Arrays.equals(lastQuestStates, states))
        {
            return;
        }
        lastQuestStates = states;
        List<Map<String, Object>> quests = new ArrayList<>();
        int finished = 0;
        int inProgress = 0;
        int notStarted = 0;

        for (int i = 0; i < all.length; i++)
        {
            Quest quest = all[i];
            QuestState state = states[i];
            if (state == QuestState.FINISHED)
            {
                finished++;
            }
            else if (state == QuestState.IN_PROGRESS)
            {
                inProgress++;
            }
            else
            {
                notStarted++;
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", quest.getId());
            row.put("name", quest.getName());
            row.put("state", state.name());
            quests.add(row);
        }

        Map<String, Object> payload = basePayload(reason);
        payload.put("summary", ImmutableMap.of(
            "finished", finished,
            "in_progress", inProgress,
            "not_started", notStarted
        ));
        payload.put("quests", quests);

        debug("quests", "Prepared quest export reason={} finished={} inProgress={} notStarted={}",
            reason, finished, inProgress, notStarted);
        updateDatasetStatus("quests", "prepared", "ready_to_write", ImmutableMap.of(
            "reason", reason,
            "finished", finished,
            "in_progress", inProgress,
            "not_started", notStarted
        ));
        scheduleExport("quests", QUESTS_FILE, payload, minimumIntervalMs);
    }

    private void exportDiarySnapshot(String reason)
    {
        exportDiarySnapshot(reason, 0L);
    }

    private void exportDiarySnapshot(String reason, long minimumIntervalMs)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        GameState gameState = client.getGameState();
        if (!config.exportDiaries() || gameState != GameState.LOGGED_IN)
        {
            debug("diaries", "Skipped diary export reason={} enabled={} gameState={}",
                reason, config.exportDiaries(), gameState);
            updateDatasetStatus("diaries", "skipped", "not_logged_in_or_disabled", ImmutableMap.of(
                "reason", reason, "enabled", config.exportDiaries(), "game_state", gameState.name()
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable("diaries", "Not ready", "Diaries are only available while logged in.");
            }
            requestObservabilityWrite(false);
            return;
        }

        Map<String, Object> diaries = new LinkedHashMap<>();
        int tiersComplete = 0;
        int tiersPossible = 0;

        for (int areaIdx = 0; areaIdx < DIARY_DEFINITIONS.length; areaIdx++)
        {
            Object[] area = DIARY_DEFINITIONS[areaIdx];
            String areaName = (String) area[0];
            boolean isKaramja = "Karamja".equals(areaName);
            Map<String, Object> tierMap = new LinkedHashMap<>();

            // Widget-scraped named task data for this area (if available)
            Map<String, List<Map<String, Object>>> widgetAreaData = diaryWidgetCache.get(areaName);

            for (int t = 0; t < DIARY_TIERS.length; t++)
            {
                String tierName = DIARY_TIERS[t];
                int completionVarbit = (int) area[t + 1];
                boolean tierComplete = client.getVarbitValue(completionVarbit) == 1;
                int tasksDone = client.getVarbitValue(DIARY_COUNT_VARBITS[areaIdx][t]);

                List<Map<String, Object>> karamjaTasks = null;
                if (isKaramja && t < 3)
                {
                    // The legacy Karamja varbits are already 1 while a tier is in progress,
                    // so work out completion from the individual tasks instead
                    karamjaTasks = buildKaramjaTaskList(t);
                    tasksDone = (int) karamjaTasks.stream().filter(task -> Boolean.TRUE.equals(task.get("complete"))).count();
                    tierComplete = tasksDone == karamjaTasks.size();
                }

                Map<String, Object> tierData = new LinkedHashMap<>();
                tierData.put("complete", tierComplete);
                tierData.put("tasks_done", tasksDone);

                // Add named tasks if available
                if (karamjaTasks != null)
                {
                    // Karamja Easy/Medium/Hard have individual per-task varbits
                    tierData.put("tasks", karamjaTasks);
                    tierData.put("task_source", "varbits");
                }
                else if (widgetAreaData != null && widgetAreaData.containsKey(tierName))
                {
                    // Widget-scraped when player opened the diary journal
                    tierData.put("tasks", widgetAreaData.get(tierName));
                    tierData.put("task_source", "journal_cache");
                }

                tierData.putIfAbsent("task_source", "unknown");
                tierMap.put(tierName, tierData);
                tiersPossible++;
                if (tierComplete)
                {
                    tiersComplete++;
                }
            }
            diaries.put(areaName, tierMap);
        }

        Map<String, Object> payload = basePayload(reason);
        payload.put("summary", ImmutableMap.of(
            "tiers_complete", tiersComplete,
            "tiers_possible", tiersPossible,
            "note", "tasks_done counts are always available; named task lists require opening the diary journal in-game"
        ));
        payload.put("diaries", diaries);

        debug("diaries", "Prepared diary export reason={} tiersComplete={}/{}", reason, tiersComplete, tiersPossible);
        updateDatasetStatus("diaries", "prepared", "ready_to_write", ImmutableMap.of(
            "reason", reason, "tiers_complete", tiersComplete, "tiers_possible", tiersPossible
        ));
        scheduleExport("diaries", DIARIES_FILE, payload, minimumIntervalMs);
    }

    static boolean karamjaTaskComplete(int bit, int value)
    {
        int required = bit == VarbitID.ATJUN_EASY_BANANA || bit == VarbitID.ATJUN_EASY_SEAWEED
            || bit == VarbitID.ATJUN_HARD_PALM ? 5 : 1;
        return value >= required;
    }

    private List<Map<String, Object>> buildKaramjaTaskList(int tier)
    {
        String[] names;
        int[] varbits;
        if (tier == 0)
        {
            names = KARAMJA_EASY_TASK_NAMES;
            varbits = KARAMJA_EASY_TASK_VARBITS;
        }
        else if (tier == 1)
        {
            names = KARAMJA_MEDIUM_TASK_NAMES;
            varbits = KARAMJA_MEDIUM_TASK_VARBITS;
        }
        else
        {
            names = KARAMJA_HARD_TASK_NAMES;
            varbits = KARAMJA_HARD_TASK_VARBITS;
        }

        List<Map<String, Object>> tasks = new ArrayList<>();
        for (int i = 0; i < names.length; i++)
        {
            // Bananas, seaweed and palm leaves count up to 5
            boolean complete = karamjaTaskComplete(varbits[i], client.getVarbitValue(varbits[i]));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", names[i]);
            row.put("complete", complete);
            tasks.add(row);
        }
        return tasks;
    }

    private void exportCombatAchievementSnapshot(String reason)
    {
        exportCombatAchievementSnapshot(reason, 0L);
    }

    private void exportCombatAchievementSnapshot(String reason, long minimumIntervalMs)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        GameState gameState = client.getGameState();
        if (!config.exportCombatAchievements() || gameState != GameState.LOGGED_IN)
        {
            debug("combat_achievements", "Skipped combat achievement export reason={} enabled={} gameState={}",
                reason, config.exportCombatAchievements(), gameState);
            updateDatasetStatus("combat_achievements", "skipped", "not_logged_in_or_disabled", ImmutableMap.of(
                "reason", reason, "enabled", config.exportCombatAchievements(), "game_state", gameState.name()
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable("combat_achievements", "Not ready", "Combat achievements are only available while logged in.");
            }
            requestObservabilityWrite(false);
            return;
        }

        // Ensure task cache is loaded (may not be if plugin was hot-loaded mid-session)
        if (combatTaskCache.isEmpty() || (manualPanelRequest && combatTaskCache.size() != COMBAT_STRUCT_IDS.length))
        {
            loadCombatTaskCache();
        }

        // Build per-tier task lists
        Map<String, List<Map<String, Object>>> tierTaskLists = new LinkedHashMap<>();
        for (String tier : CA_TIER_NAMES)
        {
            tierTaskLists.put(tier, new ArrayList<>());
        }

        for (CombatTask task : combatTaskCache)
        {
            if (task.tier < 1 || task.tier > CA_TIER_NAMES.length)
            {
                continue;
            }
            String tierName = CA_TIER_NAMES[task.tier - 1];

            int varpIndex = task.id / 32;
            boolean complete = false;
            if (task.id >= 0 && varpIndex < COMBAT_TASK_VARPS.length)
            {
                int varpValue = client.getVarpValue(COMBAT_TASK_VARPS[varpIndex]);
                complete = isCombatTaskComplete(task.id, varpValue);
            }

            Map<String, Object> taskRow = new LinkedHashMap<>();
            taskRow.put("id", task.id);
            taskRow.put("name", task.name);
            taskRow.put("complete", complete);
            tierTaskLists.get(tierName).add(taskRow);
        }

        Map<String, Object> tiers = new LinkedHashMap<>();
        int totalTasksDone = 0;
        int totalTiersComplete = 0;
        boolean countsMatch = true;

        for (int i = 0; i < CA_TIER_NAMES.length; i++)
        {
            String tierName = CA_TIER_NAMES[i];
            boolean tierComplete = client.getVarbitValue(CA_TIER_COMPLETE_VARBITS[i]) == 1;
            List<Map<String, Object>> tasks = tierTaskLists.get(tierName);

            int tierTasksDone = 0;
            for (Map<String, Object> t : tasks)
            {
                if (Boolean.TRUE.equals(t.get("complete")))
                {
                    tierTasksDone++;
                }
            }
            int reported = client.getVarbitValue(CA_TASK_COUNT_VARBITS[i]);
            countsMatch &= reported == tierTasksDone;
            totalTasksDone += reported;

            Map<String, Object> tier = new LinkedHashMap<>();
            tier.put("complete", tierComplete);
            tier.put("tasks_completed", reported);
            tier.put("named_tasks_completed", tierTasksDone);
            tier.put("tasks_total", tasks.size());
            tier.put("tasks", tasks);
            tiers.put(tierName, tier);

            if (tierComplete)
            {
                totalTiersComplete++;
            }
        }

        boolean namedDataAvailable = !combatTaskCache.isEmpty();

        Map<String, Object> payload = basePayload(reason);
        payload.put("summary", ImmutableMap.of(
            "total_tasks_completed", totalTasksDone,
            "total_tiers_completed", totalTiersComplete,
            "named_data_available", namedDataAvailable
        ));
        payload.put("catalogue", ImmutableMap.of(
            "expected", COMBAT_STRUCT_IDS.length,
            "loaded", combatTaskCache.size(),
            "counts_match", countsMatch,
            "consistent", countsMatch && combatTaskCache.size() == COMBAT_STRUCT_IDS.length
        ));
        payload.put("tiers", tiers);

        debug("combat_achievements", "Prepared combat achievement export reason={} tasks={} tiersComplete={} named={}",
            reason, totalTasksDone, totalTiersComplete, namedDataAvailable);
        updateDatasetStatus("combat_achievements", "prepared", "ready_to_write", ImmutableMap.of(
            "reason", reason, "total_tasks_completed", totalTasksDone, "total_tiers_completed", totalTiersComplete
        ));
        scheduleExport("combat_achievements", COMBAT_ACHIEVEMENTS_FILE, payload, minimumIntervalMs);
    }

    static boolean isCombatTaskComplete(int taskId, int varpValue)
    {
        return (varpValue & (1 << (taskId % 32))) != 0;
    }

    private void loadCombatTaskCache()
    {
        combatTaskCache.clear();
        Set<Integer> seen = new java.util.HashSet<>();
        for (int sortId = 0; sortId < COMBAT_STRUCT_IDS.length; sortId++)
        {
            int structId = COMBAT_STRUCT_IDS[sortId];
            StructComposition struct = client.getStructComposition(structId);
            if (struct == null)
            {
                continue;
            }
            String name = struct.getStringValue(CA_PARAM_NAME);
            if (name == null || name.isEmpty())
            {
                continue;
            }
            int id = struct.getIntValue(CA_PARAM_ID);
            int tier = struct.getIntValue(CA_PARAM_TIER);
            if (tier < 1 || tier > CA_TIER_NAMES.length || id < 0
                || id / 32 >= COMBAT_TASK_VARPS.length || !seen.add(id))
            {
                continue;
            }
            combatTaskCache.add(new CombatTask(id, name, tier));
        }
        debug("combat", "Loaded {} / {} combat tasks from game cache", seen.size(), COMBAT_STRUCT_IDS.length);
    }

    private void scrapeDiaryJournal()
    {
        if (client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        Widget titleWidget = client.getWidget(JOURNAL_INTERFACE_ID, JOURNAL_TITLE_CHILD);
        if (titleWidget == null)
        {
            return;
        }

        String titleNorm = stripWidgetTags(titleWidget.getText()).trim().toUpperCase().replace(' ', '_');
        if (!titleNorm.startsWith("ACHIEVEMENT_DIARY"))
        {
            return;
        }

        Widget textLayer = client.getWidget(JOURNAL_INTERFACE_ID, JOURNAL_TEXTLAYER_CHILD);
        if (textLayer == null)
        {
            return;
        }

        Widget[] children = textLayer.getStaticChildren();
        if (children == null || children.length == 0)
        {
            children = textLayer.getDynamicChildren();
        }
        if (children == null || children.length == 0)
        {
            return;
        }

        // Identify which area this page is for from the first text child
        String areaName = null;
        for (Widget child : children)
        {
            String text = child.getText();
            if (text == null || text.isEmpty())
            {
                continue;
            }
            String norm = stripWidgetTags(text).trim().toUpperCase().replace(' ', '_');
            for (int i = 0; i < DIARY_WIDGET_TITLES.length; i++)
            {
                if (DIARY_WIDGET_TITLES[i].equals(norm))
                {
                    areaName = (String) DIARY_DEFINITIONS[i][0];
                    break;
                }
            }
            if (areaName != null)
            {
                break;
            }
        }

        if (areaName == null)
        {
            return;
        }

        // Parse task lines grouped by tier header
        Map<String, List<Map<String, Object>>> tierTasks = new LinkedHashMap<>();
        for (String tier : DIARY_TIERS)
        {
            tierTasks.put(tier, new ArrayList<>());
        }

        String currentTier = null;
        boolean foundAreaTitle = false;

        for (Widget child : children)
        {
            String raw = child.getText();
            if (raw == null || raw.isEmpty())
            {
                continue;
            }

            for (DiaryWidgetLine line : splitDiaryWidgetLines(raw))
            {
                String clean = line.getText();
                if (clean.isEmpty())
                {
                    continue;
                }

                // Skip the area title line
                String norm = clean.toUpperCase().replace(' ', '_');
                boolean isAreaTitle = false;
                for (String title : DIARY_WIDGET_TITLES)
                {
                    if (title.equals(norm))
                    {
                        isAreaTitle = true;
                        foundAreaTitle = true;
                        break;
                    }
                }
                if (isAreaTitle)
                {
                    continue;
                }

                if (!foundAreaTitle)
                {
                    continue;
                }

                // Check for tier header
                String upperClean = clean.toUpperCase();
                if (upperClean.startsWith("EASY"))
                {
                    currentTier = "easy";
                    continue;
                }
                else if (upperClean.startsWith("MEDIUM"))
                {
                    currentTier = "medium";
                    continue;
                }
                else if (upperClean.startsWith("HARD"))
                {
                    currentTier = "hard";
                    continue;
                }
                else if (upperClean.startsWith("ELITE"))
                {
                    currentTier = "elite";
                    continue;
                }

                if (currentTier != null)
                {
                    appendDiaryTaskLine(tierTasks.get(currentTier), clean, line.isComplete());
                }
            }
        }

        // Only store tiers that have at least one task
        Map<String, List<Map<String, Object>>> filtered = new LinkedHashMap<>();
        for (Map.Entry<String, List<Map<String, Object>>> entry : tierTasks.entrySet())
        {
            if (!entry.getValue().isEmpty())
            {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }

        if (!filtered.isEmpty())
        {
            diaryWidgetCache.put(areaName, filtered);
            debug("diaries", "Scraped diary journal for {} — {} tiers with tasks", areaName, filtered.size());
            exportDiarySnapshot("diary_journal_scraped", DIARY_EXPORT_INTERVAL_MS);
        }
    }

    static void appendDiaryTaskLine(List<Map<String, Object>> tasks, String clean, boolean complete)
    {
        if (shouldSkipDiaryTaskLine(clean))
        {
            return;
        }

        DiaryContinuationKind continuationKind = classifyDiaryContinuation(tasks, clean);
        if (continuationKind != DiaryContinuationKind.NONE)
        {
            Map<String, Object> previousTask = tasks.get(tasks.size() - 1);
            String previousName = String.valueOf(previousTask.get("name"));
            previousTask.put("name", joinDiaryTaskText(previousName, clean));
            if (continuationKind == DiaryContinuationKind.TEXT && complete)
            {
                previousTask.put("complete", true);
            }
            return;
        }

        Map<String, Object> task = new LinkedHashMap<>();
        task.put("name", clean);
        task.put("complete", complete);
        tasks.add(task);
    }

    private static boolean shouldSkipDiaryTaskLine(String clean)
    {
        String normalized = clean.trim().toLowerCase();
        return normalized.startsWith("if i ever lose my ");
    }

    private static DiaryContinuationKind classifyDiaryContinuation(List<Map<String, Object>> tasks, String clean)
    {
        if (tasks.isEmpty() || clean.isEmpty())
        {
            return DiaryContinuationKind.NONE;
        }

        if (clean.startsWith("("))
        {
            return DiaryContinuationKind.REQUIREMENT;
        }

        char first = clean.charAt(0);
        if (Character.isLowerCase(first) || isInlinePunctuation(first))
        {
            return DiaryContinuationKind.TEXT;
        }

        String previousName = String.valueOf(tasks.get(tasks.size() - 1).get("name"));
        if (!endsDiarySentence(previousName))
        {
            return DiaryContinuationKind.TEXT;
        }

        return DiaryContinuationKind.NONE;
    }

    private static String joinDiaryTaskText(String previous, String continuation)
    {
        if (previous.isEmpty())
        {
            return continuation;
        }

        if (continuation.isEmpty())
        {
            return previous;
        }

        if (isInlinePunctuation(continuation.charAt(0)))
        {
            return previous + continuation;
        }

        return previous + " " + continuation;
    }

    private static boolean endsDiarySentence(String text)
    {
        if (text == null || text.isEmpty())
        {
            return false;
        }

        char last = text.charAt(text.length() - 1);
        return last == '.' || last == '!' || last == '?' || last == ')';
    }

    private static boolean isInlinePunctuation(char c)
    {
        return c == '.' || c == ',' || c == ';' || c == ':' || c == ')' || c == ']' || c == '}';
    }

    static List<DiaryWidgetLine> splitDiaryWidgetLines(String raw)
    {
        if (raw == null || raw.isEmpty())
        {
            return List.of();
        }

        String normalized = raw.replace('\r', '\n');

        List<DiaryWidgetLine> lines = new ArrayList<>();
        for (String part : normalized.split("(?i)<br\\s*/?>"))
        {
            String clean = stripWidgetTags(part).trim();
            if (!clean.isEmpty())
            {
                lines.add(new DiaryWidgetLine(clean, part.toLowerCase().contains("<str>")));
            }
        }
        return lines;
    }

    private void scrapeCollectionLogPage()
    {
        if (!config.exportCollectionLog() || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }

        // Resolve the entry title from the first candidate child that yields non-empty text.
        // We try the widget's own text first, then its static children, then its dynamic children.
        String entryName = null;
        int foundTitleChild = -1;
        for (int childId : COLLECTION_LOG_TITLE_CHILDREN)
        {
            Widget w = client.getWidget(COLLECTION_LOG_INTERFACE_ID, childId);
            if (w == null)
            {
                continue;
            }

            // Direct text on the widget
            String text = w.getText();
            if (text != null && !text.trim().isEmpty())
            {
                entryName = stripWidgetTags(text).trim();
                foundTitleChild = childId;
                break;
            }

            // Static children
            Widget[] statics = w.getStaticChildren();
            if (statics != null)
            {
                for (Widget child : statics)
                {
                    text = child.getText();
                    if (text != null && !text.trim().isEmpty())
                    {
                        entryName = stripWidgetTags(text).trim();
                        foundTitleChild = childId;
                        break;
                    }
                }
            }
            if (entryName != null)
            {
                break;
            }

            // Dynamic children
            Widget[] dynamics = w.getDynamicChildren();
            if (dynamics != null)
            {
                for (Widget child : dynamics)
                {
                    text = child.getText();
                    if (text != null && !text.trim().isEmpty())
                    {
                        entryName = stripWidgetTags(text).trim();
                        foundTitleChild = childId;
                        break;
                    }
                }
            }
            if (entryName != null)
            {
                break;
            }
        }

        if (entryName == null || entryName.isEmpty())
        {
            recordEvent("collection_log", "collection_log_title_not_found", ImmutableMap.of(
                "note", "interface may not be open or title child IDs need updating",
                "children_tried", Arrays.toString(COLLECTION_LOG_TITLE_CHILDREN)
            ));
            return;
        }

        recordEvent("collection_log", "collection_log_title_found", ImmutableMap.of(
            "entry", entryName, "title_child", foundTitleChild
        ));

        // Determine the active tab from varbit
        int tabIndex = client.getVarbitValue(COLLECTION_LOG_ACTIVE_TAB_VARBIT);
        String tabName = (tabIndex >= 0 && tabIndex < COLLECTION_LOG_TABS.length)
            ? COLLECTION_LOG_TABS[tabIndex] : "Other";

        // Find the items container — the first candidate child that has dynamic children with item IDs
        List<Map<String, Object>> items = null;
        int foundItemsChild = -1;
        for (int childId : COLLECTION_LOG_ITEMS_CHILDREN)
        {
            Widget w = client.getWidget(COLLECTION_LOG_INTERFACE_ID, childId);
            if (w == null)
            {
                continue;
            }
            Widget[] dynamics = w.getDynamicChildren();
            if (dynamics == null || dynamics.length == 0)
            {
                continue;
            }
            List<Map<String, Object>> candidates = extractCollectionLogItems(dynamics);
            if (!candidates.isEmpty())
            {
                items = candidates;
                foundItemsChild = childId;
                break;
            }
            debug("collection_log", "scrapeCollectionLogPage: child {} has {} dynamic children but 0 item widgets",
                childId, dynamics.length);
        }

        if (items == null || items.isEmpty())
        {
            recordEvent("collection_log", "collection_log_items_not_found", ImmutableMap.of(
                "entry", entryName,
                "note", "no item widgets found — items child IDs may need updating",
                "children_tried", Arrays.toString(COLLECTION_LOG_ITEMS_CHILDREN)
            ));
            return;
        }

        int obtainedCount = 0;
        for (Map<String, Object> row : items)
        {
            if (Boolean.TRUE.equals(row.get("obtained")))
            {
                obtainedCount++;
            }
        }

        recordEvent("collection_log", "collection_log_page_scraped", ImmutableMap.of(
            "entry", entryName, "tab", tabName,
            "obtained", obtainedCount, "total", items.size(), "items_child", foundItemsChild
        ));

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("tab", tabName);
        entry.put("obtained_count", obtainedCount);
        entry.put("total_items", items.size());
        entry.put("items", items);
        entry.put("last_scraped", OffsetDateTime.now().toString());
        collectionLogCache.put(entryName, entry);

        writeCollectionLogSnapshot("collection_log_scraped");
    }

    private List<Map<String, Object>> extractCollectionLogItems(Widget[] widgets)
    {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Widget w : widgets)
        {
            int itemId = w.getItemId();
            if (itemId <= 0)
            {
                continue;
            }
            int canonicalId = itemManager.canonicalize(itemId);
            // opacity 0 = fully visible = obtained; any other value = greyed out = not obtained
            boolean obtained = w.getOpacity() == 0;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", canonicalId);
            row.put("name", safeItemName(canonicalId));
            row.put("obtained", obtained);
            items.add(row);
        }
        return items;
    }

    private void writeCollectionLogSnapshot(String reason)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        GameState gameState = client.getGameState();
        if (!config.exportCollectionLog() || gameState != GameState.LOGGED_IN)
        {
            if (manualPanelRequest)
            {
                panel.markUnavailable("collection_log", "Not ready", "Collection log is only available while logged in.");
            }
            return;
        }

        if (collectionLogCache.isEmpty())
        {
            // Nothing scraped yet — don't write an empty file or consume the throttle slot
            if (manualPanelRequest)
            {
                panel.markUnavailable("collection_log", "Open log", "Open the Collection Log in-game and click each entry to capture it.");
            }
            return;
        }

        // Organise entries by tab
        Map<String, Map<String, Object>> tabs = new LinkedHashMap<>();
        for (String tab : COLLECTION_LOG_TABS)
        {
            tabs.put(tab, new LinkedHashMap<>());
        }
        for (Map.Entry<String, Map<String, Object>> e : collectionLogCache.entrySet())
        {
            String entryName = e.getKey();
            Map<String, Object> data = e.getValue();
            String tab = (String) data.getOrDefault("tab", "Other");
            Map<String, Object> tabMap = tabs.get(tab);
            if (tabMap == null)
            {
                tabMap = tabs.computeIfAbsent("Other", k -> new LinkedHashMap<>());
            }
            tabMap.put(entryName, data);
        }

        Map<String, Object> payload = basePayload(reason);
        payload.put("entries_scraped", collectionLogCache.size());
        payload.put("coverage", "visited_pages");
        payload.put("note", "Open each collection log page in-game to capture it. Data accumulates across sessions.");
        payload.put("tabs", tabs);

        debug("collection_log", "Writing collection log snapshot reason={} entries={}", reason, collectionLogCache.size());
        scheduleExport("collection_log", COLLECTION_LOG_FILE, payload, COLLECTION_LOG_EXPORT_INTERVAL_MS);
    }

    private void restoreCollectionLogCache()
    {
        Path dir = accountOutputDir;
        if (dir == null)
        {
            return;
        }

        Path file = dir.resolve(COLLECTION_LOG_FILE);
        if (!Files.isRegularFile(file))
        {
            return;
        }

        try
        {
            String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            @SuppressWarnings("unchecked")
            Map<String, Object> saved = gson.fromJson(content, Map.class);
            if (saved == null)
            {
                return;
            }

            Object tabsObj = saved.get("tabs");
            if (!(tabsObj instanceof Map))
            {
                return;
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> savedTabs = (Map<String, Object>) tabsObj;
            int restored = 0;
            for (Map.Entry<String, Object> tabEntry : savedTabs.entrySet())
            {
                if (!(tabEntry.getValue() instanceof Map))
                {
                    continue;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> entries = (Map<String, Object>) tabEntry.getValue();
                for (Map.Entry<String, Object> entry : entries.entrySet())
                {
                    if (entry.getValue() instanceof Map)
                    {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> entryData = (Map<String, Object>) entry.getValue();
                        collectionLogCache.put(entry.getKey(), entryData);
                        restored++;
                    }
                }
            }
            debug("collection_log", "Restored {} collection log entries from disk", restored);
        }
        catch (Exception ex)
        {
            debug("collection_log", "Could not restore collection log cache from disk: {}", ex.toString());
        }
    }

    private static String stripWidgetTags(String text)
    {
        if (text == null)
        {
            return "";
        }
        return text.replaceAll("<[^>]+>", "");
    }

    private void exportContainerSnapshot(ContainerKind kind, String reason)
    {
        exportContainerSnapshot(kind, reason, CONTAINER_EXPORT_INTERVAL_MS);
    }

    private void exportContainerSnapshot(ContainerKind kind, String reason, long minimumIntervalMs)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        GameState gameState = client.getGameState();
        if (!kind.isEnabled(config))
        {
            updateDatasetStatus(kind.getDatasetKey(), "skipped", "disabled", ImmutableMap.of("reason", reason));
            if (manualPanelRequest)
            {
                panel.markUnavailable(kind.getDatasetKey(), "Disabled", "This dataset is disabled in plugin settings.");
            }
            requestObservabilityWrite(false);
            return;
        }

        if (gameState != GameState.LOGGED_IN)
        {
            debug(kind.getDatasetKey(), "Skipped {} export reason={} because gameState={}",
                kind.getDatasetKey(), reason, gameState);
            updateDatasetStatus(kind.getDatasetKey(), "skipped", "not_logged_in", ImmutableMap.of(
                "reason", reason,
                "game_state", gameState.name()
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable(kind.getDatasetKey(), "Not ready", "This data is only available while logged in.");
            }
            requestObservabilityWrite(false);
            return;
        }

        if (kind == ContainerKind.BANK && manualPanelRequest)
        {
            if (!bankVisible())
            {
                panel.markUnavailable("bank", "Open first", containerUnavailableMessage(kind));
                return;
            }
        }

        if (kind == ContainerKind.GROUP_STORAGE && !isGroupIronmanAccount())
        {
            updateDatasetStatus(kind.getDatasetKey(), "skipped", "not_group_ironman", ImmutableMap.of("reason", reason));
            if (manualPanelRequest)
            {
                panel.markUnavailable(kind.getDatasetKey(), "Unavailable", "Group storage is only available to Group Ironman accounts.");
            }
            requestObservabilityWrite(false);
            return;
        }

        ItemContainer container = client.getItemContainer(kind.getInventoryId());
        if (container == null)
        {
            if (kind == ContainerKind.BANK && manualPanelRequest
                && bankView == BankView.EMPTY && visibleEmptyBank())
            {
                writeContainer(kind, reason, new Item[0]);
                return;
            }
            debug(kind.getDatasetKey(), "Skipped {} export reason={} because container {} is unavailable",
                kind.getDatasetKey(), reason, kind.getInventoryId());
            updateDatasetStatus(kind.getDatasetKey(), "waiting", "container_unavailable", ImmutableMap.of(
                "reason", reason,
                "inventory_id", kind.getInventoryId()
            ));
            if (manualPanelRequest)
            {
                panel.markUnavailable(kind.getDatasetKey(), "Open first", containerUnavailableMessage(kind));
            }
            requestObservabilityWrite(false);
            return;
        }

        // Keep the latest observed contents even if the client clears the container on logout.
        if (kind == ContainerKind.BANK)
        {
            bankContainerSeen = true;
        }
        Item[] snapshot = container.getItems();
        if (!acquireExportSlot(kind.getFileName(), minimumIntervalMs))
        {
            pendingContainers.put(kind, snapshot.clone());
            return;
        }
        pendingContainers.remove(kind);
        writeContainer(kind, reason, snapshot);
    }

    private void flushContainers(boolean sessionEnd)
    {
        pendingContainers.entrySet().removeIf(entry ->
        {
            ContainerKind kind = entry.getKey();
            if (!kind.isEnabled(config))
            {
                return true;
            }
            if (!sessionEnd && !acquireExportSlot(kind.getFileName(), kind.getMinimumIntervalMs()))
            {
                return false;
            }
            writeContainer(kind, sessionEnd ? "session_end" : "trailing_change", entry.getValue());
            return true;
        });
    }

    List<Map<String, Object>> containerRows(ContainerKind kind, Item[] containerItems)
    {
        return containerRows(kind, containerItems,
            id -> itemManager.getItemComposition(id).getPlaceholderTemplateId() != -1,
            itemManager::canonicalize, this::safeItemName);
    }

    static List<Map<String, Object>> containerRows(ContainerKind kind, Item[] containerItems,
        IntPredicate isPlaceholder, IntUnaryOperator canonicalize, IntFunction<String> name)
    {
        List<Map<String, Object>> items = new ArrayList<>();
        for (int slot = 0; slot < containerItems.length; slot++)
        {
            Item item = containerItems[slot];
            if (item == null || item.getId() <= 0 || item.getQuantity() <= 0)
            {
                continue;
            }

            if (item.getId() == BANK_FILLER_ID)
            {
                continue;
            }
            // Bank placeholders sit in the container with quantity 1 under their own placeholder id.
            // canonicalize() turns them into the real item, so record that they are placeholders first.
            boolean placeholder = kind == ContainerKind.BANK
                && isPlaceholder.test(item.getId());

            int canonicalId = canonicalize.applyAsInt(item.getId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("slot", slot);
            row.put("id", canonicalId);
            row.put("raw_id", item.getId());
            row.put("quantity", item.getQuantity());
            row.put("owned_quantity", placeholder ? 0 : item.getQuantity());
            row.put("name", name.apply(canonicalId));
            if (placeholder)
            {
                row.put("placeholder", true);
            }
            items.add(row);
        }

        return items;
    }

    private void writeContainer(ContainerKind kind, String reason, Item[] containerItems)
    {
        List<Map<String, Object>> items = containerRows(kind, containerItems);
        Map<String, Object> payload = basePayload(reason);
        payload.put("kind", kind.getDatasetKey());
        payload.put("ownership", kind == ContainerKind.GROUP_STORAGE ? "shared" : "personal");
        if (kind == ContainerKind.BANK && bankView == BankView.EMPTY && !bankContainerSeen)
        {
            payload.put("source", "visible_bank_counter");
        }
        payload.put("item_count", items.size());
        payload.put("items", items);

        debug(kind.getDatasetKey(), "Prepared {} export reason={} itemCount={}",
            kind.getDatasetKey(), reason, items.size());
        updateDatasetStatus(kind.getDatasetKey(), "prepared", "ready_to_write", ImmutableMap.of(
            "reason", reason,
            "inventory_id", kind.getInventoryId(),
            "item_count", items.size()
        ));
        writeJson(kind.getDatasetKey(), kind.getFileName(), payload);
    }

    private boolean pouchDirty = true;
    private static final int[] RUNE_TYPES = {
        VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_TYPE_3,
        VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6
    };
    private static final int[] RUNE_AMOUNTS = {
        VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2, VarbitID.RUNE_POUCH_QUANTITY_3,
        VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5, VarbitID.RUNE_POUCH_QUANTITY_6
    };

    private void exportRunePouch(String reason)
    {
        if (!config.exportRunePouch() || client.getGameState() != GameState.LOGGED_IN || currentAccountName == null)
        {
            if (isManualPanelReason(reason))
            {
                panel.markUnavailable("rune_pouch", "Unavailable", "Enable rune pouch export and log in.");
            }
            return;
        }
        pouchDirty = false;
        EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 0; i < RUNE_TYPES.length; i++)
        {
            int type = client.getVarbitValue(RUNE_TYPES[i]);
            int quantity = client.getVarbitValue(RUNE_AMOUNTS[i]);
            if (type > 0 && quantity > 0)
            {
                int id = runes.getIntValue(type);
                if (id > 0)
                {
                    items.add(ImmutableMap.of("slot", i, "id", id, "quantity", quantity, "name", safeItemName(id)));
                }
            }
        }
        Map<String, Object> payload = basePayload(reason);
        payload.put("kind", "rune_pouch");
        payload.put("items", items);
        payload.put("item_count", items.size());
        writeJson("rune_pouch", "rune_pouch.json", payload);
    }

    private void exportPotionStorageSnapshot(String reason)
    {
        boolean manualPanelRequest = isManualPanelReason(reason);
        if (!config.exportPotionStorage())
        {
            debug("potion_storage", "Skipped Potion Storage export reason={} because the dataset is disabled", reason);
            updateDatasetStatus("potion_storage", "skipped", "disabled", ImmutableMap.of("reason", reason));
            if (manualPanelRequest)
            {
                panel.markUnavailable("potion_storage", "Disabled", "This dataset is disabled in plugin settings.");
            }
            requestObservabilityWrite(false);
            return;
        }

        if (client.getGameState() != GameState.LOGGED_IN)
        {
            debug("potion_storage", "Skipped Potion Storage export reason={} because gameState={}",
                reason, client.getGameState());
            updateDatasetStatus("potion_storage", "skipped", "not_logged_in", ImmutableMap.of("reason", reason));
            if (manualPanelRequest)
            {
                panel.markUnavailable("potion_storage", "Not ready", "This data is only available while logged in.");
            }
            requestObservabilityWrite(false);
            return;
        }

        if (!potionStorageAvailable)
        {
            debug("potion_storage", "Skipped Potion Storage export reason={} because storage is unavailable", reason);
            updateDatasetStatus("potion_storage", "waiting", "storage_unavailable", ImmutableMap.of("reason", reason));
            if (manualPanelRequest)
            {
                panel.markUnavailable("potion_storage", "Open first", "Open Potion Storage from your bank first to refresh this file.");
            }
            requestObservabilityWrite(false);
            return;
        }

        List<Map<String, Object>> potions = new ArrayList<>();
        int totalDoses = 0;
        EnumComposition finishedPotions = client.getEnum(EnumID.POTIONSTORE_POTIONS);
        EnumComposition unfinishedPotions = client.getEnum(EnumID.POTIONSTORE_UNFINISHED_POTIONS);
        EnumComposition[] potionGroups = {finishedPotions, unfinishedPotions};
        for (int groupIndex = 0; groupIndex < potionGroups.length; groupIndex++)
        {
            EnumComposition potionGroup = potionGroups[groupIndex];
            boolean unfinished = groupIndex == 1;
            for (int potionEnumId : potionGroup.getIntVals())
            {
                EnumComposition potion = client.getEnum(potionEnumId);
                client.runScript(ScriptID.POTIONSTORE_DOSES, potionEnumId);
                int doses = client.getIntStack()[0];
                client.runScript(ScriptID.POTIONSTORE_WITHDRAW_DOSES, potionEnumId);
                int withdrawDoses = client.getIntStack()[0];
                if (doses <= 0 || withdrawDoses <= 0)
                {
                    continue;
                }

                int withdrawItemId = potion.getIntValue(withdrawDoses);
                int fourDoseItemId = potion.getIntValue(4);
                int itemId = fourDoseItemId > 0 ? fourDoseItemId : withdrawItemId;
                potions.add(buildPotionStorageRow(
                    potionEnumId,
                    itemId,
                    safeItemName(itemId),
                    doses,
                    withdrawDoses,
                    withdrawItemId,
                    unfinished
                ));
                totalDoses += doses;
            }
        }

        Map<String, Object> payload = basePayload(reason);
        payload.put("kind", "potion_storage");
        payload.put("potion_count", potions.size());
        payload.put("total_doses", totalDoses);
        payload.put("vial_count", client.getVarpValue(VarPlayerID.POTIONSTORE_VIALS));
        payload.put("potions", potions);
        debug("potion_storage", "Prepared Potion Storage export reason={} potionCount={} totalDoses={}",
            reason, potions.size(), totalDoses);
        updateDatasetStatus("potion_storage", "prepared", "ready_to_write", ImmutableMap.of(
            "reason", reason,
            "potion_count", potions.size(),
            "total_doses", totalDoses
        ));
        scheduleExport("potion_storage", POTION_STORAGE_FILE, payload, manualPanelRequest ? 0L : CONTAINER_EXPORT_INTERVAL_MS);
    }

    static Map<String, Object> buildPotionStorageRow(
        int potionEnumId,
        int itemId,
        String name,
        int doses,
        int withdrawDoses,
        int withdrawItemId,
        boolean unfinished)
    {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("potion_enum_id", potionEnumId);
        row.put("id", itemId);
        row.put("name", name);
        row.put("doses", doses);
        row.put("withdraw_doses", withdrawDoses);
        row.put("withdraw_item_id", withdrawItemId);
        row.put("unfinished", unfinished);
        return row;
    }

    // RuneLite Varbits.ACCOUNT_TYPE. The legacy AccountType enum omits unranked groups.
    static String accountType(int value)
    {
        switch (value)
        {
            case 0: return "NORMAL";
            case 1: return "IRONMAN";
            case 2: return "ULTIMATE_IRONMAN";
            case 3: return "HARDCORE_IRONMAN";
            case 4: return "GROUP_IRONMAN";
            case 5: return "HARDCORE_GROUP_IRONMAN";
            case 6: return "UNRANKED_GROUP_IRONMAN";
            default: return "UNKNOWN";
        }
    }

    private boolean isGroupIronmanAccount()
    {
        // ClientThread can run during STARTING, before the varp array exists.
        if (client.getGameState() != GameState.LOGGED_IN)
        {
            return false;
        }
        int accountType = client.getVarbitValue(VarbitID.IRONMAN);
        // 4 = group, 5 = hardcore group, 6 = unranked group Ironman.
        return accountType == 4 || accountType == 5 || accountType == 6;
    }

    private Map<String, Object> buildStats()
    {
        Map<String, Object> stats = new LinkedHashMap<>();
        for (Skill skill : Skill.values())
        {
            if (!isTrackedSkill(skill))
            {
                continue;
            }

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("real_level", client.getRealSkillLevel(skill));
            row.put("boosted_level", client.getBoostedSkillLevel(skill));
            row.put("experience", client.getSkillExperience(skill));
            stats.put(skill.getName(), row);
        }
        return stats;
    }

    private boolean isCharacterStateReady()
    {
        Player player = client.getLocalPlayer();
        if (player == null || player.getName() == null || player.getName().trim().isEmpty())
        {
            return false;
        }

        for (Skill skill : Skill.values())
        {
            if (!isTrackedSkill(skill))
            {
                continue;
            }

            if (client.getRealSkillLevel(skill) > 0)
            {
                return true;
            }
        }

        return false;
    }

    private static boolean isTrackedSkill(Skill skill)
    {
        return !"OVERALL".equals(skill.name());
    }

    private List<String> worldTypes()
    {
        List<String> worldTypes = new ArrayList<>();
        for (WorldType worldType : client.getWorldType())
        {
            worldTypes.add(worldType.name());
        }
        return worldTypes;
    }

    private String safeItemName(int canonicalId)
    {
        try
        {
            ItemComposition composition = itemManager.getItemComposition(canonicalId);
            if (composition == null)
            {
                return "";
            }

            String name = composition.getName();
            return name != null ? name : "";
        }
        catch (RuntimeException ex)
        {
            debug("item_lookup", "Failed to resolve item name for id={} error={}", canonicalId, ex.toString());
            return "";
        }
    }

    // Capture on the client thread. Delayed writes never read live game state.
    private static final class PendingExport
    {
        final String key;
        final Map<String, Object> payload;
        final long interval;

        PendingExport(String key, Map<String, Object> payload, long interval)
        {
            this.key = key;
            this.payload = payload;
            this.interval = interval;
        }
    }

    private void scheduleExport(String key, String file, Map<String, Object> payload, long interval)
    {
        if (accountOutputDir == null)
        {
            return;
        }
        if (!acquireExportSlot(file, interval))
        {
            pendingExports.put(file, new PendingExport(key, payload, interval));
            return;
        }
        pendingExports.remove(file);
        writeJson(key, file, payload);
    }

    private void flushExports(boolean ending)
    {
        pendingExports.entrySet().removeIf(entry ->
        {
            PendingExport pending = entry.getValue();
            if (!AccountOverview.enabled(pending.key, config))
            {
                return true;
            }
            if (!ending && !acquireExportSlot(entry.getKey(), pending.interval))
            {
                return false;
            }
            writeJson(pending.key, entry.getKey(), pending.payload);
            return true;
        });
    }

    // Queue the index after this tick's data writes. Capture the login and
    // directory here so a slow writer cannot redirect them to the next player.
    private void publishOverview(boolean ending)
    {
        Path dir = accountOutputDir;
        if (dir == null || !writesEnabled || !config.exportOverview())
        {
            if (dir != null && overviewSettings != null) panel.setExtraStatuses(dir, Map.of());
            overviewSettings = null;
            return;
        }
        AccountOverview index = overview;
        Set<String> enabled = AccountOverview.settings(config);
        boolean visible = !ending && (bankView == BankView.LOADED || bankView == BankView.EMPTY);
        Set<String> pending = new java.util.TreeSet<>();
        pendingContainers.keySet().forEach(kind -> pending.add(kind.getDatasetKey()));
        pendingExports.values().forEach(value -> pending.add(value.key));
        if (!ending && pending.equals(overviewPending) && enabled.equals(overviewSettings) && visible == overviewBankOpen && !overviewDirty
            && (index.retryAt == 0 || clockMillis() < index.retryAt))
        {
            return;
        }
        // Never reread client variables during logout. Preserve the last complete
        // observation and flag signals received after that capture.
        Set<String> unpaired = new java.util.HashSet<>();
        if (ending)
        {
            if (holdingsChangedAfterTick) unpaired.add("holdings");
            if (identityDirty) unpaired.add("character");
            if (combatDirty) unpaired.add("combat_achievements");
            if (diaryDirty) unpaired.add("diaries");
            if (taskDirty) unpaired.add("slayer_task");
            for (OptionalDataset dataset : dirtyExtras) unpaired.add(dataset.key);
            unpaired.retainAll(enabled);
        }
        overviewPending = pending;
        overviewSettings = enabled;
        overviewBankOpen = visible;
        overviewDirty = false;
        submitWriter(() ->
        {
            try
            {
                unpaired.forEach(index::markUnpaired);
                boolean first = !Files.exists(dir.resolve(AccountOverview.FILE));
                index.publish(dir, gson, enabled, pending, visible, ending);
                if (!ending && index == overview && config.exportOverview())
                {
                    if (first) panel.overviewAvailable();
                    panel.setExtraStatuses(dir, index.extraStatuses(enabled, pending));
                }
                warnedFailureKeys.remove("write:overview");
            }
            catch (IOException | RuntimeException ex)
            {
                index.retryAt = clockMillis() + 5000;
                warnOnce("write:overview", "Failed writing account overview", ex);
            }
        });
    }

    private void finishLogin()
    {
        flushExports(true);
        flushContainers(true);
        if (accountOutputDir != null && overviewSettings != null)
        {
            panel.setExtraStatuses(accountOutputDir, Map.of());
        }
        if (overviewSettings != null || overviewDirty)
        {
            publishOverview(true);
        }
        overviewSettings = null;
        overviewDirty = false;
        overview = new AccountOverview();
        lastExportAt.clear();
        progressDirty = false;
        observations = new ExtraObservations();
        activeExtras.clear();
        dirtyExtras.clear();
        identityDirty = false;
        lastQuestStates = null;
        overviewPending = Set.of();
        combatDirty = false;
        diaryDirty = false;
        holdingsChangedAfterTick = false;
        bankView = BankView.CLOSED;
        emptyBankTicks = 0;
        bankContainerSeen = false;
        taskDirty = false;
        pendingInitialCharacterExport = false;
        pendingPotionStorageExport = false;
        potionStorageAvailable = false;
        pouchDirty = true;
    }

    long clockMillis()
    {
        return System.currentTimeMillis();
    }

    private boolean acquireExportSlot(String key, long minimumIntervalMs)
    {
        if (minimumIntervalMs <= 0L)
        {
            lastExportAt.computeIfAbsent(key, ignored -> new AtomicLong()).set(clockMillis());
            return true;
        }

        AtomicLong lastRun = lastExportAt.computeIfAbsent(key, ignored -> new AtomicLong(0L));
        long now = clockMillis();
        long previous = lastRun.get();
        if (now - previous < minimumIntervalMs)
        {
            return false;
        }

        lastRun.set(now);
        return true;
    }

    private void writeJson(String datasetKey, String fileName, Map<String, Object> payload)
    {
        Path outputDir = accountOutputDir;
        if (!writesEnabled || outputDir == null)
        {
            updateDatasetStatus(datasetKey, "error", "writes_disabled", ImmutableMap.of("file", fileName));
            requestObservabilityWrite(false);
            return;
        }

        Path outputPath = outputDir.resolve(fileName);
        boolean manualRequest = isManualPanelRequest(payload);
        AccountOverview index = overview;
        overviewDirty = true;
        submitWriter(() ->
        {
            try
            {
                String stableJson = stableJson(payload);
                if (stableJson == null)
                {
                    throw new IOException("Unable to serialize " + fileName);
                }
                String previousStable = lastStablePayloadByFile.get(outputPath.toString());
                if (stableJson.equals(previousStable) && index.hasPublication(datasetKey) && Files.isRegularFile(outputPath))
                {
                    if (manualRequest)
                    {
                        index.saved(datasetKey, payload, false, false);
                    }
                    debug("writer", "Skipped write for {} because stable payload is unchanged", outputPath);
                    updateDatasetStatus(datasetKey, "unchanged", "stable_payload_unchanged", ImmutableMap.of(
                        "file", fileName
                    ));
                    if (manualRequest && index == overview)
                    {
                        panel.markChecked(datasetKey);
                    }
                    requestObservabilityWrite(false);
                    return;
                }

                String json = serializePayload(fileName, payload);
                if (json == null)
                {
                    throw new IOException("Unable to serialize " + fileName);
                }
                writeTextFileSync(outputPath, json + System.lineSeparator());
                index.saved(datasetKey, payload, true, true);
                lastStablePayloadByFile.put(outputPath.toString(), stableJson);
                warnedFailureKeys.remove("write:" + fileName);

                debug("writer", "Wrote export file {}", outputPath);
                updateDatasetStatus(datasetKey, "success", "write_complete", ImmutableMap.of(
                    "file", fileName
                ));
                recordEvent("writer", "write_complete", ImmutableMap.of(
                    "file", fileName
                ));
                if (index == overview)
                {
                    panel.markExported(datasetKey);
                }
                requestObservabilityWrite(false);
            }
            catch (IOException | RuntimeException ex)
            {
                index.failed(datasetKey);
                updateDatasetStatus(datasetKey, "error", "write_failed", ImmutableMap.of(
                    "file", fileName,
                    "error", ex.toString()
                ));
                recordEvent("writer", "write_failed", ImmutableMap.of(
                    "file", fileName,
                    "error", ex.toString()
                ));
                if (manualRequest && index == overview)
                {
                    panel.markFailed(datasetKey, ex.toString());
                }
                requestObservabilityWrite(false);
                warnOnce("write:" + fileName, "Failed writing export file " + outputPath, ex);
            }
        });
    }

    private static boolean isManualPanelRequest(Map<String, Object> payload)
    {
        Object reason = payload.get("reason");
        return reason instanceof String && isManualPanelReason((String) reason);
    }

    private static boolean isManualPanelReason(String reason)
    {
        return reason != null && reason.startsWith("manual_panel");
    }

    private void manualExportAll()
    {
        panel.beginManualSync();
        // Collection log can only be updated by physically clicking entries in-game;
        // skip it from the sync so the row display is left untouched.
        panel.skipDatasetInSync("collection_log");
        AccountOverview login = overview;
        clientThread.invokeLater(() ->
        {
            if (login != overview || client.getGameState() != GameState.LOGGED_IN || !samePlayer()) return;
            if (holdings != null)
            {
                holdings.changed();
            }
            exportCharacterSnapshot("manual_panel");
            captureExtras("manual_panel", true);
            exportSlayerTaskSnapshot(0L);
            exportRunePouch("manual_panel");
            for (ContainerKind containerKind : ContainerKind.values())
            {
                exportContainerSnapshot(containerKind, "manual_panel", 0L);
            }
            exportPotionStorageSnapshot("manual_panel");
            exportQuestSnapshot("manual_panel");
            exportDiarySnapshot("manual_panel");
            exportCombatAchievementSnapshot("manual_panel");
        });
    }

    private static String containerUnavailableMessage(ContainerKind kind)
    {
        switch (kind)
        {
            case BANK:
                return "Open your bank first to refresh this file.";
            case SEED_VAULT:
                return "Open your seed vault first to refresh this file.";
            case GROUP_STORAGE:
                return "Open your group storage first to refresh this file.";
            case INVENTORY:
                return "Inventory data is not available yet. Try again in a moment.";
            case EQUIPMENT:
                return "Equipment data is not available yet. Try again in a moment.";
            default:
                return "This data is not available right now.";
        }
    }

    private void updateDatasetStatus(String dataset, String state, String reason, Map<String, Object> details)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("dataset", dataset);
        payload.put("plugin_version", PLUGIN_VERSION);
        payload.put("session_id", sessionId);
        payload.put("state", state);
        payload.put("reason", reason);
        payload.put("updated_at", OffsetDateTime.now().toString());
        if (details != null && !details.isEmpty())
        {
            payload.put("details", details);
        }
        datasetStatus.put(dataset, payload);
    }

    private void recordEvent(String area, String type, Map<String, Object> details)
    {
        if (!config.debugLogging())
        {
            return;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timestamp", OffsetDateTime.now().toString());
        payload.put("plugin_version", PLUGIN_VERSION);
        payload.put("session_id", sessionId);
        payload.put("area", area);
        payload.put("type", type);
        if (details != null && !details.isEmpty())
        {
            payload.put("details", details);
        }

        synchronized (recentEvents)
        {
            recentEvents.addLast(payload);
            while (recentEvents.size() > MAX_RECENT_EVENTS)
            {
                recentEvents.removeFirst();
            }
        }

        if (!writesEnabled)
        {
            return;
        }

        String serialized = serializePayload("event:" + type, payload);
        if (serialized == null)
        {
            return;
        }

        submitWriter(() -> appendExporterLogSync(serialized));
    }

    private void resetExporterLogSync()
    {
        Path outputPath = BASE_OUTPUT_DIR.resolve(EXPORTER_LOG_FILE);
        try
        {
            writeTextFileSync(outputPath, "");
            warnedFailureKeys.remove("log:" + EXPORTER_LOG_FILE);
        }
        catch (IOException ex)
        {
            warnOnce("log:" + EXPORTER_LOG_FILE, "Failed resetting exporter log " + outputPath, ex);
        }
    }

    private void appendExporterLogSync(String serializedLine)
    {
        Path outputPath = BASE_OUTPUT_DIR.resolve(EXPORTER_LOG_FILE);
        try
        {
            Files.createDirectories(outputPath.getParent());
            if (Files.exists(outputPath) && Files.size(outputPath) >= EXPORTER_LOG_MAX_BYTES)
            {
                Files.write(
                    outputPath,
                    new byte[0],
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE
                );
            }

            Files.write(
                outputPath,
                (serializedLine + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND,
                StandardOpenOption.WRITE
            );
            warnedFailureKeys.remove("log:" + EXPORTER_LOG_FILE);
        }
        catch (IOException ex)
        {
            warnOnce("log:" + EXPORTER_LOG_FILE, "Failed writing exporter log " + outputPath, ex);
        }
    }

    private void requestObservabilityWrite(boolean force)
    {
        if (!writesEnabled || !config.debugLogging())
        {
            return;
        }

        long now = System.currentTimeMillis();
        if (!force && !acquireObservabilitySlot(now))
        {
            return;
        }
        if (force)
        {
            lastObservabilityWriteAt.set(now);
        }

        Map<String, Object> statusPayload = new LinkedHashMap<>();
        statusPayload.put("updated_at", OffsetDateTime.now().toString());
        statusPayload.put("plugin_version", PLUGIN_VERSION);
        statusPayload.put("session_id", sessionId);
        statusPayload.put("game_state", readinessSnapshot.get("game_state"));
        statusPayload.put("readiness", new LinkedHashMap<>(readinessSnapshot));
        statusPayload.put("datasets", new LinkedHashMap<>(datasetStatus));

        List<Map<String, Object>> eventsPayload;
        synchronized (recentEvents)
        {
            eventsPayload = new ArrayList<>(recentEvents);
        }

        Map<String, Object> eventsFile = new LinkedHashMap<>();
        eventsFile.put("updated_at", OffsetDateTime.now().toString());
        eventsFile.put("plugin_version", PLUGIN_VERSION);
        eventsFile.put("session_id", sessionId);
        eventsFile.put("events", eventsPayload);

        String statusJson = serializePayload(STATUS_FILE, statusPayload);
        String eventsJson = serializePayload(RECENT_EVENTS_FILE, eventsFile);
        if (statusJson == null || eventsJson == null)
        {
            return;
        }

        submitWriter(() ->
        {
            writeAuxJsonSync(STATUS_FILE, statusJson);
            writeAuxJsonSync(RECENT_EVENTS_FILE, eventsJson);
        });
    }

    private boolean acquireObservabilitySlot(long now)
    {
        long previous = lastObservabilityWriteAt.get();
        if (now - previous < OBSERVABILITY_WRITE_INTERVAL_MS)
        {
            return false;
        }

        return lastObservabilityWriteAt.compareAndSet(previous, now);
    }

    private void writeAuxJsonSync(String fileName, String json)
    {
        Path outputPath = BASE_OUTPUT_DIR.resolve(fileName);
        try
        {
            writeTextFileSync(outputPath, json + System.lineSeparator());
            warnedFailureKeys.remove("aux:" + fileName);
        }
        catch (IOException ex)
        {
            warnOnce("aux:" + fileName, "Failed writing observability file " + outputPath, ex);
        }
    }

    private void writeTextFileSync(Path outputPath, String content) throws IOException
    {
        SnapshotFiles.replace(outputPath, content);
    }

    private void submitWriter(Runnable task)
    {
        ExecutorService active = writer;
        if (active == null || active.isShutdown())
        {
            return;
        }

        try
        {
            active.submit(task);
        }
        catch (RuntimeException ex)
        {
            log.debug("Dropped writer task during shutdown: {}", ex.toString());
        }
    }

    private void updateReadinessSnapshot()
    {
        Player player = client.getLocalPlayer();
        readinessSnapshot.put("updated_at", OffsetDateTime.now().toString());
        readinessSnapshot.put("plugin_version", PLUGIN_VERSION);
        readinessSnapshot.put("session_id", sessionId);
        readinessSnapshot.put("writes_enabled", writesEnabled);
        readinessSnapshot.put("pending_initial_character_export", pendingInitialCharacterExport);
        readinessSnapshot.put("local_player_present", player != null);
        readinessSnapshot.put("character_state_ready", isCharacterStateReady());
        readinessSnapshot.put("bank_container_present", client.getItemContainer(InventoryID.BANK) != null);
        readinessSnapshot.put("potion_storage_available", potionStorageAvailable);
        readinessSnapshot.put("seed_vault_container_present", client.getItemContainer(InventoryID.SEED_VAULT) != null);
        readinessSnapshot.put("group_storage_container_present", isGroupIronmanAccount() && client.getItemContainer(ContainerKind.GROUP_STORAGE.getInventoryId()) != null);
        readinessSnapshot.put("inventory_container_present", client.getItemContainer(InventoryID.INV) != null);
        readinessSnapshot.put("equipment_container_present", client.getItemContainer(InventoryID.WORN) != null);
        readinessSnapshot.put("world", client.getWorld());
        readinessSnapshot.put("game_state", client.getGameState().name());
    }

    private Map<String, Object> basePayload(String reason)
    {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("exported_at", OffsetDateTime.now().toString());
        payload.put("plugin_version", PLUGIN_VERSION);
        payload.put("session_id", sessionId);
        payload.put("login_id", overview.loginId);
        payload.put("reason", reason);
        return payload;
    }

    private String serializePayload(String context, Object payload)
    {
        try
        {
            return prettyGson.toJson(payload);
        }
        catch (RuntimeException ex)
        {
            warnOnce("serialize:" + context, "Failed serializing payload for " + context, ex);
            return null;
        }
    }

    private String stableJson(Map<String, Object> payload)
    {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : payload.entrySet())
        {
            String key = entry.getKey();
            if ("exported_at".equals(key) || "reason".equals(key))
            {
                continue;
            }
            copy.put(key, entry.getValue());
        }
        return serializePayload("stable_payload", copy);
    }

    private boolean initializeBaseOutputDirectory()
    {
        if (!BASE_OUTPUT_DIR.startsWith(RUNELITE_DIR))
        {
            log.warn("Character State Exporter output directory escapes RuneLite dir: {}", BASE_OUTPUT_DIR);
            return false;
        }

        try
        {
            Files.createDirectories(BASE_OUTPUT_DIR);
            return true;
        }
        catch (IOException ex)
        {
            log.warn("Character State Exporter could not create output directory {}", BASE_OUTPUT_DIR, ex);
            return false;
        }
    }

    private void warnOnce(String key, String message, Exception ex)
    {
        if (warnedFailureKeys.add(key))
        {
            log.warn(message, ex);
        }
        else
        {
            log.debug("{}: {}", message, ex.toString());
        }
    }

    private void debug(String area, String message, Object... args)
    {
        if (!config.debugLogging())
        {
            return;
        }

        log.debug("[" + area + "] " + message, args);
    }

    private static BufferedImage createSidebarIcon()
    {
        BufferedImage resourceIcon = loadSidebarIconResource();
        if (resourceIcon != null)
        {
            return resourceIcon;
        }

        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        Color outline = new Color(78, 58, 34);
        Color parchment = new Color(191, 168, 122);
        Color parchmentShadow = new Color(150, 127, 86);
        Color accent = new Color(109, 42, 30);

        g.setColor(outline);
        g.fillRoundRect(2, 1, 11, 14, 3, 3);

        g.setColor(parchment);
        g.fillRoundRect(3, 2, 9, 12, 2, 2);

        g.setColor(parchmentShadow);
        g.fillPolygon(new int[]{9, 12, 12}, new int[]{2, 2, 5}, 3);

        g.setColor(outline);
        g.drawLine(8, 2, 12, 2);
        g.drawLine(12, 2, 12, 5);

        g.setColor(new Color(121, 93, 58));
        g.drawLine(5, 6, 10, 6);
        g.drawLine(5, 8, 9, 8);

        g.setColor(accent);
        g.fillRect(7, 8, 2, 3);
        g.fillPolygon(new int[]{5, 8, 11}, new int[]{10, 13, 10}, 3);

        g.dispose();
        return image;
    }

    private static BufferedImage loadSidebarIconResource()
    {
        try (InputStream stream = CharacterStateExporterPlugin.class.getResourceAsStream("sidebar_icon.png"))
        {
            if (stream == null)
            {
                return null;
            }

            BufferedImage source = ImageIO.read(stream);
            if (source == null)
            {
                return null;
            }

            BufferedImage scaled = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(source, 0, 0, 16, 16, null);
            g.dispose();
            return scaled;
        }
        catch (IOException ex)
        {
            return null;
        }
    }

    private static final class CombatTask
    {
        final int id;
        final String name;
        final int tier; // 1 = Easy, 2 = Medium, 3 = Hard, 4 = Elite, 5 = Master, 6 = Grandmaster

        CombatTask(int id, String name, int tier)
        {
            this.id = id;
            this.name = name;
            this.tier = tier;
        }
    }

    enum ContainerKind
    {
        BANK("bank", "bank.json", InventoryID.BANK, CONTAINER_EXPORT_INTERVAL_MS),
        SEED_VAULT("seed_vault", "seed_vault.json", InventoryID.SEED_VAULT, CONTAINER_EXPORT_INTERVAL_MS),
        LOOTING_BAG("looting_bag", "looting_bag.json", InventoryID.LOOTING_BAG, CONTAINER_EXPORT_INTERVAL_MS),
        GROUP_STORAGE("group_storage", "group_storage.json", InventoryID.INV_GROUP_TEMP, CONTAINER_EXPORT_INTERVAL_MS),
        INVENTORY("inventory", "inventory.json", InventoryID.INV, INVENTORY_EXPORT_INTERVAL_MS),
        EQUIPMENT("equipment", "equipment.json", InventoryID.WORN, CONTAINER_EXPORT_INTERVAL_MS);

        private final String datasetKey;
        private final String fileName;
        private final int inventoryId;
        private final long minimumIntervalMs;

        ContainerKind(String datasetKey, String fileName, int inventoryId, long minimumIntervalMs)
        {
            this.datasetKey = datasetKey;
            this.fileName = fileName;
            this.inventoryId = inventoryId;
            this.minimumIntervalMs = minimumIntervalMs;
        }

        String getDatasetKey()
        {
            return datasetKey;
        }

        String getFileName()
        {
            return fileName;
        }

        int getInventoryId()
        {
            return inventoryId;
        }

        long getMinimumIntervalMs()
        {
            return minimumIntervalMs;
        }

        boolean isEnabled(CharacterStateExporterConfig config)
        {
            switch (this)
            {
                case BANK:
                    return config.exportBank();
                case SEED_VAULT:
                    return config.exportSeedVault();
                case LOOTING_BAG:
                    return config.exportLootingBag();
                case GROUP_STORAGE:
                    return config.exportGroupStorage();
                case INVENTORY:
                    return config.exportInventory();
                case EQUIPMENT:
                    return config.exportEquipment();
                default:
                    return false;
            }
        }

        static ContainerKind fromCommand(String command)
        {
            switch (command)
            {
                case "bank":
                    return BANK;
                case "seedvault":
                case "seed_vault":
                case "seeds":
                    return SEED_VAULT;
                case "inventory":
                case "inv":
                    return INVENTORY;
                case "looting_bag":
                    return LOOTING_BAG;
                case "groupstorage":
                case "group_storage":
                    return GROUP_STORAGE;
                case "equipment":
                case "gear":
                    return EQUIPMENT;
                default:
                    return null;
            }
        }
    }
}
