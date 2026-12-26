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

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

// Exercise the plugin's real event handlers, Swing sidebar and writer without starting RuneLite.
public class HoldingsIntegrationTest
{
    @Rule public TemporaryFolder folder = new TemporaryFolder();
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private final Gson gson = new Gson();
    private final Map<Integer, ItemContainer> sources = new HashMap<>();
    private final Map<Integer, Item[]> items = new HashMap<>();
    private String playerName = "Example";
    private GameState clientState = GameState.LOGGED_IN;
    private boolean bankOpen;
    private boolean optedIn;
    private boolean bankEnabled = true;
    private int reads;
    private final CharacterStateExporterPlugin plugin = new CharacterStateExporterPlugin()
    {
        @Override
        List<Map<String, Object>> containerRows(ContainerKind kind, Item[] raw)
        {
            return containerRows(kind, raw, id -> id == 102, id -> id == 102 ? 101 : id, id -> "Test sword");
        }
    };

    private static <T> T stub(Class<T> type, BiFunction<String, Object[], Object> method)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
            (proxy, action, args) -> method.apply(action.getName(), args)));
    }

    private void set(String name, Object value) throws Exception
    {
        Field field = CharacterStateExporterPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }

    @Before
    public void setup() throws Exception
    {
        Player player = stub(Player.class, (method, args) -> playerName);
        Widget bank = stub(Widget.class, (method, args) -> !bankOpen);
        set("client", stub(Client.class, (method, args) ->
        {
            switch (method)
            {
                case "getGameState": return clientState;
                case "getLocalPlayer": return player;
                case "getItemContainer": return sources.get(args[0]);
                case "getWorld": return 301;
                case "getVarbitValue":
                    assertEquals("No varbit access during startup", GameState.LOGGED_IN, clientState);
                    return 0;
                case "getRealSkillLevel": return 1;
                case "getWidget":
                    assertEquals(InterfaceID.Bankmain.ITEMS, args[0]);
                    return bank;
                default: throw new AssertionError(method);
            }
        }));
        set("config", new CharacterStateExporterConfig()
        {
            @Override public boolean exportHoldings() { return optedIn; }
            @Override public boolean exportBank() { return bankEnabled; }
            @Override public boolean exportRunePouch() { return false; }
        });
        set("currentAccountName", playerName);
        set("accountOutputDir", folder.getRoot().toPath());
        set("writer", writer);
        set("writesEnabled", true);
        set("gson", gson);
        set("prettyGson", gson);
        CharacterStateExporterPanel[] panel = new CharacterStateExporterPanel[1];
        SwingUtilities.invokeAndWait(() -> panel[0] = new CharacterStateExporterPanel(() -> {}));
        set("panel", panel[0]);
        for (int id : new int[]{InventoryID.BANK, InventoryID.INV, InventoryID.WORN})
        {
            items.put(id, new Item[0]);
            sources.put(id, stub(ItemContainer.class, (method, args) ->
            {
                assertEquals("getItems", method);
                reads++;
                return items.get(id);
            }));
        }
    }

    @After
    public void stop() throws Exception
    {
        writer.shutdown();
        assertTrue(writer.awaitTermination(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {});
    }

    private JsonObject tick() throws Exception
    {
        plugin.onGameTick(new GameTick());
        writer.submit(() -> {}).get(5, TimeUnit.SECONDS);
        Path file = folder.getRoot().toPath().resolve("holdings.json");
        return Files.exists(file) ? gson.fromJson(Files.readString(file), JsonObject.class) : null;
    }

    private void update(int id, Item... value)
    {
        items.put(id, value);
        plugin.onItemContainerChanged(new ItemContainerChanged(id, sources.get(id)));
    }

    @Test
    public void readinessWaitsForLoginBeforeReadingAccountType() throws Exception
    {
        java.lang.reflect.Method update = CharacterStateExporterPlugin.class.getDeclaredMethod("updateReadinessSnapshot");
        update.setAccessible(true);
        for (GameState state : new GameState[]{GameState.STARTING, GameState.LOGIN_SCREEN, GameState.HOPPING})
        {
            clientState = state;
            update.invoke(plugin);
        }
    }

    @Test
    public void realTickAndContainerEventsRespectVisibilitySettingsAndIdleTicks() throws Exception
    {
        assertNull(tick());
        assertEquals(0, reads);
        optedIn = true;
        ItemContainer bank = sources.remove(InventoryID.BANK);
        bankOpen = true;
        JsonObject first = tick();
        assertEquals("unknown", first.getAsJsonObject("datasets").getAsJsonObject("bank").get("status").getAsString());
        sources.put(InventoryID.BANK, bank);
        items.put(InventoryID.BANK, new Item[]{new Item(101, 1)});
        JsonObject ready = tick();
        assertNotEquals(first.get("capture_id"), ready.get("capture_id"));
        int beforeIdle = reads;
        assertEquals(ready, tick());
        assertEquals(beforeIdle, reads);
        update(InventoryID.BANK, new Item(102, 1));
        update(InventoryID.INV, new Item(101, 1));
        update(InventoryID.INV);
        update(InventoryID.WORN, new Item(101, 1));
        JsonObject sets = tick().getAsJsonObject("datasets");
        assertEquals(0, sets.getAsJsonObject("bank").getAsJsonArray("items").get(0).getAsJsonObject().get("owned_quantity").getAsInt());
        assertEquals(0, sets.getAsJsonObject("inventory").getAsJsonArray("items").size());
        assertEquals(1, sets.getAsJsonObject("equipment").getAsJsonArray("items").size());
        bankOpen = false;
        assertEquals("cached", tick().getAsJsonObject("datasets").getAsJsonObject("bank").get("status").getAsString());
        bankEnabled = false;
        JsonObject hidden = tick();
        assertFalse(hidden.getAsJsonObject("datasets").getAsJsonObject("bank").has("items"));
        optedIn = false;
        assertEquals(hidden, tick());
    }

    @Test
    public void hopAndAccountMismatchCannotReuseBank() throws Exception
    {
        optedIn = true;
        bankOpen = true;
        JsonObject first = tick();
        GameStateChanged hop = new GameStateChanged();
        hop.setGameState(GameState.HOPPING);
        plugin.onGameStateChanged(hop);
        bankOpen = false;
        JsonObject second = tick();
        assertNotEquals(first.get("login_id"), second.get("login_id"));
        assertEquals("unknown", second.getAsJsonObject("datasets").getAsJsonObject("bank").get("status").getAsString());
        playerName = "Other";
        bankOpen = true;
        assertEquals(second, tick());
    }

    @Test
    public void pathButtonsCopyOnlyAfterClickAndKeepSelectionAcrossWrites() throws Exception
    {
        Path dir = folder.getRoot().toPath();
        Files.writeString(dir.resolve("holdings.json"), "{}");
        Path manifest = Files.writeString(dir.resolve("manifest.json"), "{}");
        List<String> copies = new java.util.ArrayList<>();
        CharacterStateExporterPanel[] view = new CharacterStateExporterPanel[1];
        SwingUtilities.invokeAndWait(() ->
        {
            view[0] = new CharacterStateExporterPanel(() -> {}, copies::add);
            view[0].setAccount("Example", dir);
        });
        SwingUtilities.invokeAndWait(() ->
        {
            JComboBox<?> picker = find(view[0], JComboBox.class);
            picker.setSelectedItem(manifest.getFileName().toString());
            assertEquals(2, picker.getItemCount());
            assertTrue(copies.isEmpty());
            view[0].markExported("bank");
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertTrue(copies.isEmpty());
            click(view[0], "Copy Folder Path");
            click(view[0], "Copy File Path");
            assertEquals(List.of(dir.toString(), manifest.toString()), copies);
            view[0].clearAccount();
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertEquals(0, find(view[0], JComboBox.class).getItemCount());
            assertEquals(2, copies.size());
        });
    }

    private static <T> T find(CharacterStateExporterPanel panel, Class<T> type)
    {
        return java.util.Arrays.stream(panel.getComponents()).filter(type::isInstance)
            .map(type::cast).findFirst().orElseThrow();
    }

    private static void click(CharacterStateExporterPanel panel, String text)
    {
        java.util.Arrays.stream(panel.getComponents()).filter(JButton.class::isInstance)
            .map(JButton.class::cast).filter(b -> text.equals(b.getText())).findFirst().orElseThrow().doClick(0);
    }
}
