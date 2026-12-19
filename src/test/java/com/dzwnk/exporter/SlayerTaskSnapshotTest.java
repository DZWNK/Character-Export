package com.dzwnk.exporter;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

public class SlayerTaskSnapshotTest
{
    private int count = 62;
    private int initial = 140;
    private int target = 2;
    private int area = 1;
    private int master = 4;
    private boolean unknownArea;
    private GameState gameState = GameState.LOGGED_IN;

    @Test
    public void readsAssignmentAndLocation()
    {
        Map<String, Object> task = SlayerTaskSnapshot.capture(client(), List.of("MEMBERS"));
        assertEquals("GARGOYLES", task.get("monster"));
        assertEquals("the Slayer Tower", task.get("location"));
        assertEquals("location", task.get("scope"));
        assertEquals(140, task.get("initial"));
        assertEquals(62, task.get("remaining"));
    }

    @Test
    public void onlyConfirmsNoTaskOnMainGame()
    {
        count = 0;
        assertEquals(Map.of(), SlayerTaskSnapshot.capture(client(), List.of("MEMBERS")));
        assertNull(SlayerTaskSnapshot.capture(client(), List.of("PVP_ARENA")));
        gameState = GameState.LOGIN_SCREEN;
        assertNull(SlayerTaskSnapshot.capture(client(), List.of("MEMBERS")));
    }

    @Test
    public void doesNotGuessAnUnresolvedLocationOrStartingCount()
    {
        unknownArea = true;
        assertNull(SlayerTaskSnapshot.capture(client(), List.of("MEMBERS")));
        unknownArea = false;
        area = 0;
        initial = 0;
        master = 7;
        Map<String, Object> task = SlayerTaskSnapshot.capture(client(), List.of("MEMBERS"));
        assertEquals("wilderness", task.get("scope"));
        assertFalse(task.containsKey("initial"));
    }

    @Test
    public void resolvesBossAssignmentWithoutTreatingItAsARegularMonster()
    {
        target = 98;
        area = 0;
        Map<String, Object> task = SlayerTaskSnapshot.capture(client(), List.of("MEMBERS"));
        assertEquals("VORKATH", task.get("monster"));
        assertEquals("standard", task.get("scope"));
    }

    private Client client()
    {
        return (Client) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Client.class},
            (proxy, method, args) ->
            {
                switch (method.getName())
                {
                    case "getGameState":
                        return gameState;
                    case "getVarpValue":
                        int key = (int) args[0];
                        if (key == VarPlayerID.SLAYER_COUNT)
                        {
                            return count;
                        }
                        if (key == VarPlayerID.SLAYER_COUNT_ORIGINAL)
                        {
                            return initial;
                        }
                        return key == VarPlayerID.SLAYER_TARGET ? target : area;
                    case "getVarbitValue":
                        return (int) args[0] == VarbitID.SLAYER_MASTER ? master : 0;
                    case "getDBRowsByValue":
                        int table = (int) args[0];
                        if (table == DBTableID.SlayerArea.ID)
                        {
                            return unknownArea ? List.of() : List.of(100);
                        }
                        return table == DBTableID.SlayerTaskSublist.ID ? List.of(101) : List.of(102);
                    case "getDBTableField":
                        int row = (int) args[0];
                        Object value = row == 100 ? "the Slayer Tower"
                            : row == 101 ? 103 : row == 103 ? "VORKATH" : "GARGOYLES";
                        return new Object[] {value};
                    default:
                        throw new AssertionError(method.getName());
                }
            });
    }
}
