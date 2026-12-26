package com.dzwnk.exporter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.util.Text;

final class SlayerTaskSnapshot
{
    private static final int BOSSES = 98;
    private static final int KRYSTILIA = 7;
    private static final Set<String> SEPARATE_WORLD_TYPES = Set.of(
        "BETA_WORLD", "DEADMAN", "FRESH_START_WORLD", "NOSAVE_MODE", "PVP_ARENA",
        "QUEST_SPEEDRUNNING", "SEASONAL", "TOURNAMENT_WORLD"
    );

    /**
     * Returns null when a reliable observation is unavailable. An empty map is a
     * confirmed absence of an active assignment.
     */
    static Map<String, Object> capture(Client client, List<String> worldTypes)
    {
        if (client.getGameState() != GameState.LOGGED_IN
            || !standardWorld(worldTypes))
        {
            return null;
        }

        int remaining = client.getVarpValue(VarPlayerID.SLAYER_COUNT);
        if (remaining <= 0)
        {
            return remaining == 0 ? Map.of() : null;
        }

        String monster = taskName(client);
        int area = client.getVarpValue(VarPlayerID.SLAYER_AREA);
        String location = area > 0 ? lookupName(client, DBTableID.SlayerArea.ID, DBTableID.SlayerArea.COL_AREA_ID,
            area, DBTableID.SlayerArea.COL_AREA_NAME_IN_HELPER) : "";
        if (monster.isEmpty() || (area > 0 && location.isEmpty()))
        {
            return null;
        }

        int master = client.getVarbitValue(VarbitID.SLAYER_MASTER);
        String scope = master == KRYSTILIA ? "wilderness" : location.isEmpty() ? "standard" : "location";
        int initial = initialAmount(client);
        Map<String, Object> task = new LinkedHashMap<>();
        task.put("monster", monster);
        task.put("location", location);
        task.put("scope", scope);
        task.put("master_id", master);
        task.put("remaining", remaining);
        if (initial >= remaining)
        {
            task.put("initial", initial);
        }
        return task;
    }

    // Use the same assignment tables as the built-in Slayer plugin.
    static boolean standardWorld(List<String> worlds)
    {
        return worlds.stream().noneMatch(SEPARATE_WORLD_TYPES::contains);
    }

    private static String taskName(Client client)
    {
        int target = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
        if (target != BOSSES)
        {
            return lookupName(client, DBTableID.SlayerTask.ID, DBTableID.SlayerTask.COL_ID,
                target, DBTableID.SlayerTask.COL_NAME_UPPERCASE);
        }

        int boss = client.getVarbitValue(VarbitID.SLAYER_TARGET_BOSSID);
        List<Integer> rows = client.getDBRowsByValue(
            DBTableID.SlayerTaskSublist.ID, DBTableID.SlayerTaskSublist.COL_TASK_SUBTABLE_ID, 0, boss);
        if (rows.isEmpty())
        {
            return "";
        }
        Object[] task = client.getDBTableField(rows.get(0), DBTableID.SlayerTaskSublist.COL_TASK, 0);
        return task.length > 0 && task[0] instanceof Integer
            ? tableName(client, (Integer) task[0], DBTableID.SlayerTask.COL_NAME_UPPERCASE) : "";
    }

    private static String lookupName(Client client, int table, int keyColumn, int key, int nameColumn)
    {
        List<Integer> rows = client.getDBRowsByValue(table, keyColumn, 0, key);
        return rows.isEmpty() ? "" : tableName(client, rows.get(0), nameColumn);
    }

    private static String tableName(Client client, int row, int column)
    {
        Object[] value = client.getDBTableField(row, column, 0);
        return value.length > 0 && value[0] instanceof String
            ? Text.removeTags((String) value[0]).replace('\u00a0', ' ').trim().replaceAll("\\s+", " ") : "";
    }

    private static int initialAmount(Client client)
    {
        int amount = client.getVarpValue(VarPlayerID.SLAYER_COUNT_ORIGINAL);
        if (client.getVarbitValue(VarbitID.SLAYER_MODIFIER_ID) == 2)
        {
            int modifier = client.getVarbitValue(VarbitID.SLAYER_MODIFIER_VALUE);
            amount += client.getVarbitValue(VarbitID.SLAYER_MODIFIER_NEGATIVE) == 1 ? -modifier : modifier;
        }
        return amount;
    }

    private SlayerTaskSnapshot()
    {
    }
}
