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
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JToggleButton;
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
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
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
    private boolean pinVisible;
    private String occupied = "";
    private String capacity = "";
    private ExportFrequency frequency = ExportFrequency.MANUAL;
    private boolean optedIn;
    private CharacterStateExporterPanel sidebar;
    private boolean distinctItems;
    private boolean mask;
    private boolean bankEnabled = true;
    private int reads;
    private int xp;
    private boolean unlocksEnabled;
    private boolean storageSignalsEnabled;
    private boolean exchangeEnabled;
    private boolean farmingEnabled;
    private int region = 12854;
    private boolean instance;
    private boolean bossesEnabled;
    private boolean houseEnabled;
    private boolean rewardsEnabled;
    private boolean kingdomEnabled;
    private boolean profileEnabled;
    private final Map<Integer, Integer> bits = new HashMap<>();
    private final Map<Integer, Integer> varps = new HashMap<>();
    private boolean pouchEnabled;
    private int pouchReads;
    private int questReads;
    private int diaryReads;
    private int combatReads;
    private int questState = 1;
    private long now = 10000;
    private boolean showOverview;
    private final CharacterStateExporterPlugin plugin = new CharacterStateExporterPlugin()
    {
        @Override long clockMillis() { return now; }

        @Override
        List<Map<String, Object>> containerRows(ContainerKind kind, Item[] raw)
        {
            return containerRows(kind, raw, id -> id == 102, id -> id == 102 ? 101 : id, id -> distinctItems ? "Sample " + id : "Test sword");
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
        Player player = stub(Player.class, (method, args) -> {
            if (method.equals("getWorldLocation"))
            {
                return new net.runelite.api.coords.WorldPoint((region >> 8) * 64, (region & 255) * 64, 0);
            }
            return method.equals("getCombatLevel") ? 76 : playerName;
        });
        Widget bank = stub(Widget.class, (method, args) -> !bankOpen);
        Widget used = stub(Widget.class, (method, args) -> method.equals("getText") ? occupied : !bankOpen);
        Widget maximum = stub(Widget.class, (method, args) -> method.equals("getText") ? capacity : !bankOpen);
        Widget pin = stub(Widget.class, (method, args) -> !pinVisible);
        set("client", stub(Client.class, (method, args) ->
        {
            switch (method)
            {
                case "getGameState": return clientState;
                case "getLocalPlayer": return player;
                case "getTopLevelWorldView": return stub(net.runelite.api.WorldView.class, (name, params) -> instance);
                case "getItemContainer": return sources.get(args[0]);
                case "getStructComposition": return null;
                case "getEnum":
                    pouchReads++;
                    return stub(net.runelite.api.EnumComposition.class, (name, params) -> 100 + (int) params[0]);
                case "runScript": return null;
                case "getIntStack": questReads++; return new int[]{questState};
                case "getVarpValue": return varps.getOrDefault(args[0], 0);
                case "getWorld": return 301;
                case "getWorldType": return java.util.EnumSet.noneOf(net.runelite.api.WorldType.class);
                case "getBoostedSkillLevel": return 1;
                case "getSkillExperience": return xp;
                case "getVarbitValue":
                    if ((int) args[0] == VarbitID.ARDOUGNE_DIARY_EASY_COMPLETE) diaryReads++;
                    if ((int) args[0] == 12863) combatReads++;
                    assertEquals("No varbit access during startup", GameState.LOGGED_IN, clientState);
                    return bits.getOrDefault(args[0], 0);
                case "getRealSkillLevel": return 1;
                case "getWidget":
                    switch ((int) args[0])
                    {
                        case InterfaceID.Objectbox.TEXT: return null;
                        case InterfaceID.Bankmain.ITEMS: return bank;
                        case InterfaceID.Bankmain.OCCUPIEDSLOTS: return used;
                        case InterfaceID.Bankmain.CAPACITY: return maximum;
                        case InterfaceID.BankpinKeypad.UNIVERSE: return pin;
                        default: throw new AssertionError(args[0]);
                    }
                default: throw new AssertionError(method);
            }
        }));
        set("config", new CharacterStateExporterConfig()
        {
            @Override public boolean maskIdentity() { return mask; }
            @Override public ExportFrequency exportFrequency() { return frequency; }
            @Override public boolean exportUnlocks() { return unlocksEnabled; }
            @Override public boolean exportStorageSignals() { return storageSignalsEnabled; }
            @Override public boolean exportExchange() { return exchangeEnabled; }
            @Override public boolean exportFarming() { return farmingEnabled; }
            @Override public boolean exportBosses() { return bossesEnabled; }
            @Override public boolean exportHouse() { return houseEnabled; }
            @Override public boolean exportRewards() { return rewardsEnabled; }
            @Override public boolean exportKingdom() { return kingdomEnabled; }
            @Override public boolean exportSlayerProfile() { return profileEnabled; }
            @Override public boolean exportOverview() { return showOverview; }
            @Override public boolean exportHoldings() { return optedIn; }
            @Override public boolean exportBank() { return bankEnabled; }
            @Override public boolean exportRunePouch() { return pouchEnabled; }
        });
        set("currentAccountName", playerName);
        set("accountOutputDir", folder.getRoot().toPath());
        set("writer", writer);
        set("writesEnabled", true);
        set("gson", gson);
        set("exportGson", gson);
        CharacterStateExporterPanel[] panel = new CharacterStateExporterPanel[1];
        SwingUtilities.invokeAndWait(() -> panel[0] = new CharacterStateExporterPanel(() -> {}));
        sidebar = panel[0];
        set("panel", sidebar);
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

    private JsonObject exportNow() throws Exception
    {
        plugin.requestExport();
        return tick();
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
    }

    private void stat(int value)
    {
        xp = value;
    }

    private JsonObject saved(String file) throws Exception
    {
        writer.submit(() -> {}).get(5, TimeUnit.SECONDS);
        return gson.fromJson(Files.readString(folder.getRoot().toPath().resolve(file)), JsonObject.class);
    }

    private int savedXp() throws Exception
    {
        return saved("character.json").getAsJsonObject("stats").getAsJsonObject("Attack").get("experience").getAsInt();
    }

    private void end(GameState state)
    {
        clientState = state;
        GameStateChanged event = new GameStateChanged();
        event.setGameState(state);
        plugin.onGameStateChanged(event);
    }

    @Test
    public void instantLogoutDrainsBlockedWriterAndLatestArrowTransfer() throws Exception
    {
        optedIn = true;
        showOverview = true;
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.Future<Boolean> blocked = writer.submit(() -> release.await(10, TimeUnit.SECONDS));
        try
        {
            Item arrows = new Item(882, 25);
            update(InventoryID.INV);
            update(InventoryID.WORN, arrows);
            stat(1);
            plugin.onGameTick(new GameTick());
            for (int i = 0; i < 25; i++)
            {
                update(InventoryID.INV, arrows);
                update(InventoryID.WORN);
                stat(100 + i);
                plugin.onGameTick(new GameTick());
                if (i != 24)
                {
                    update(InventoryID.INV);
                    update(InventoryID.WORN, arrows);
                }
            }
            plugin.requestExport();
            plugin.onGameTick(new GameTick());
            end(GameState.LOGIN_SCREEN);
            assertFalse(Files.exists(folder.getRoot().toPath().resolve("inventory.json")));
        }
        finally
        {
            release.countDown();
        }
        assertTrue(blocked.get(5, TimeUnit.SECONDS));
        assertEquals(124, savedXp());
        JsonObject snapshot = saved("holdings.json").getAsJsonObject("datasets");
        JsonObject inv = saved("inventory.json");
        assertEquals(25, inv.getAsJsonArray("items").get(0).getAsJsonObject().get("owned_quantity").getAsInt());
        assertEquals(inv.get("items"), snapshot.getAsJsonObject("inventory").get("items"));
        assertEquals(0, saved("equipment.json").get("item_count").getAsInt());
        assertEquals(saved("equipment.json").get("items"), snapshot.getAsJsonObject("equipment").get("items"));
        JsonObject overview = saved(AccountOverview.FILE);
        assertTrue(overview.get("login_ended").getAsBoolean());
        assertEquals(inv.get("login_id"), overview.get("login_id"));
        assertEquals(saved("holdings.json").get("capture_id"),
            overview.getAsJsonObject("datasets").getAsJsonObject("holdings").get("capture_id"));
    }

    private JsonObject row(String key) throws Exception
    {
        return saved(AccountOverview.FILE).getAsJsonObject("datasets").getAsJsonObject(key);
    }

    @Test
    public void overviewTracksSettingsEmptyBankIdleAndHop() throws Exception
    {
        showOverview = true;
        optedIn = true;
        exportNow();
        assertEquals("unknown", row("bank").get("status").getAsString());
        assertEquals("disabled", row("slayer_task").get("status").getAsString());
        bankOpen = true;
        update(InventoryID.BANK);
        exportNow();
        assertEquals(0, row("bank").get("item_count").getAsInt());
        assertEquals("observed", row("bank").get("status").getAsString());
        JsonObject first = saved(AccountOverview.FILE);
        tick();
        assertEquals(first, saved(AccountOverview.FILE));
        bankOpen = false;
        exportNow();
        assertEquals("cached", row("bank").get("status").getAsString());
        bankEnabled = false;
        exportNow();
        assertEquals("disabled", row("bank").get("status").getAsString());
        assertFalse(row("bank").has("item_count"));
        bankEnabled = true;
        exportNow();
        assertEquals("unknown", row("bank").get("status").getAsString());
        end(GameState.HOPPING);
        assertTrue(saved(AccountOverview.FILE).get("login_ended").getAsBoolean());
        clientState = GameState.LOGGED_IN;
        exportNow();
        assertNotEquals(first.get("login_id"), saved(AccountOverview.FILE).get("login_id"));
        assertEquals("unknown", row("bank").get("status").getAsString());
    }

    @Test
    public void failedPublicationDoesNotAdvanceOverview() throws Exception
    {
        showOverview = true;
        Path target = folder.getRoot().toPath().resolve("inventory.json");
        Files.createDirectory(target);
        update(InventoryID.INV, new Item(882, 3));
        exportNow();
        assertEquals("failed", row("inventory").get("status").getAsString());
        assertFalse(row("inventory").has("last_observed"));
        Files.delete(target);
        now += 5000;
        update(InventoryID.INV, new Item(882, 3));
        exportNow();
        assertEquals("observed", row("inventory").get("status").getAsString());
        assertEquals(saved("inventory.json").get("login_id"), saved(AccountOverview.FILE).get("login_id"));
    }

    @Test
    public void manualExportPublishesInitialProgress() throws Exception
    {
        showOverview = true;
        bits.put(VarbitID.CA_TOTAL_TASKS_COMPLETED_EASY, 7);
        exportNow();
        JsonObject index = saved(AccountOverview.FILE);
        for (String key : new String[]{"character", "quests", "diaries", "combat_achievements"})
        {
            assertNotEquals(key, "unknown", row(key).get("status").getAsString());
            assertEquals(index.get("login_id"), saved(key + ".json").get("login_id"));
        }
        assertEquals("observed", row("quests").get("status").getAsString());
        assertEquals("partial", row("diaries").get("status").getAsString());
        JsonObject combat = saved("combat_achievements.json");
        assertEquals(7, combat.getAsJsonObject("summary").get("total_tasks_completed").getAsInt());
        assertFalse(combat.getAsJsonObject("catalogue").get("consistent").getAsBoolean());
        assertEquals("partial", row("combat_achievements").get("status").getAsString());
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

    private JsonObject bankTick() throws Exception
    {
        return exportNow().getAsJsonObject("datasets").getAsJsonObject("bank");
    }

    @Test
    public void freshEmptyBankWithoutContainerNeedsStableVisibleZero() throws Exception
    {
        showOverview = optedIn = true;
        ItemContainer source = sources.remove(InventoryID.BANK);
        JsonObject before = exportNow();
        bankOpen = true;
        JsonObject loading = exportNow();
        assertNotEquals(before.get("capture_id"), loading.get("capture_id"));
        occupied = "0";
        capacity = "460";
        assertEquals("unknown", bankTick().get("status").getAsString());
        assertEquals("unknown", bankTick().get("status").getAsString());
        JsonObject bank = bankTick();
        assertEquals("observed", bank.get("status").getAsString());
        assertEquals(0, bank.getAsJsonArray("items").size());
        assertEquals(0, saved("bank.json").get("item_count").getAsInt());
        assertEquals("observed", row("bank").get("status").getAsString());
        assertEquals("observed", row("holdings").get("status").getAsString());
        assertEquals("observed", row("bank").get("provenance").getAsString());
        assertEquals("visible_bank_counter", saved("bank.json").get("source").getAsString());
        JsonObject snapshot = saved("holdings.json");
        assertEquals(snapshot, tick());
        sources.put(InventoryID.BANK, source);
        items.put(InventoryID.BANK, new Item[]{new Item(101, 1)});
        assertEquals(1, bankTick().getAsJsonArray("items").size());
        bankOpen = false;
        assertEquals("cached", bankTick().get("status").getAsString());
    }

    @Test
    public void unavailableBankCannotBeMistakenForEmpty() throws Exception
    {
        showOverview = optedIn = true;
        sources.remove(InventoryID.BANK);
        bankOpen = true;
        occupied = "0";
        capacity = "460";
        pinVisible = true;
        for (int i = 0; i < 4; i++) assertEquals("unknown", bankTick().get("status").getAsString());
        pinVisible = false;
        for (String text : new String[]{"", "0", "Loading", "460"})
        {
            capacity = text;
            occupied = text.equals("460") ? "1" : "0";
            for (int i = 0; i < 4; i++) assertEquals("unknown", bankTick().get("status").getAsString());
        }
        occupied = "0";
        exportNow();
        exportNow();
        bankOpen = false;
        exportNow();
        bankOpen = true;
        assertEquals("unknown", bankTick().get("status").getAsString());
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("bank.json")));
    }

    @Test
    public void aMissingContainerCannotEraseAnObservedBank() throws Exception
    {
        showOverview = optedIn = bankOpen = true;
        items.put(InventoryID.BANK, new Item[]{new Item(101, 7)});
        assertEquals("observed", bankTick().get("status").getAsString());
        JsonObject first = saved("bank.json");
        sources.remove(InventoryID.BANK);
        occupied = "0";
        capacity = "460";
        for (int i = 0; i < 5; i++)
        {
            JsonObject bank = bankTick();
            assertEquals("cached", bank.get("status").getAsString());
            assertEquals(7, bank.getAsJsonArray("items").get(0).getAsJsonObject().get("quantity").getAsInt());
        }
        assertEquals(first, saved("bank.json"));
        assertEquals("cached", row("bank").get("status").getAsString());
    }

    @Test
    public void hopAndAccountMismatchCannotReuseBank() throws Exception
    {
        optedIn = true;
        bankOpen = true;
        JsonObject first = exportNow();
        GameStateChanged hop = new GameStateChanged();
        hop.setGameState(GameState.HOPPING);
        plugin.onGameStateChanged(hop);
        bankOpen = false;
        JsonObject second = exportNow();
        assertNotEquals(first.get("login_id"), second.get("login_id"));
        assertEquals("unknown", second.getAsJsonObject("datasets").getAsJsonObject("bank").get("status").getAsString());
        playerName = "Other";
        bankOpen = true;
        assertEquals(second, tick());
    }

    @Test
    public void sharedStorageOnlyCountsForGroupAccounts() throws Exception
    {
        CharacterStateExporterPanel[] view = new CharacterStateExporterPanel[1];
        SwingUtilities.invokeAndWait(() ->
        {
            view[0] = new CharacterStateExporterPanel(() -> {});
            view[0].setAccount("Example", folder.getRoot().toPath());
        });
        CharacterStateExporterPanel panel = view[0];
        java.util.Set<String> enabled = java.util.Set.of("bank", "group_storage");
        for (boolean group : new boolean[]{false, true})
        {
            panel.setGroupIronman(group);
            panel.beginExport(enabled);
            panel.markExported("bank");
            panel.markUnavailable("group_storage", "Open first", "Shared storage");
            panel.finishExport();
            SwingUtilities.invokeAndWait(() ->
            {
                assertNotNull(label(panel, group ? "No data yet" : "Not applicable"));
                assertTrue(label(panel, "Manual only").getToolTipText().contains(group ? "1 of 2" : "1 of 1"));
            });
        }
    }

    private static void layoutTree(java.awt.Container root)
    {
        root.doLayout();
        for (var child : root.getComponents())
            if (child.isVisible() && child instanceof java.awt.Container) layoutTree((java.awt.Container) child);
    }

    @Test
    public void tallSidebarKeepsExpandedSectionsAtTheirNaturalHeight() throws Exception
    {
        SwingUtilities.invokeAndWait(() ->
        {
            CharacterStateExporterPanel panel = new CharacterStateExporterPanel(() -> {});
            for (String section : List.of("", "Items & Storage", "Additional Data", "Files & Tools"))
            {
                if (!section.isEmpty()) click(panel, section);
                panel.setSize(225, panel.getPreferredSize().height + 900);
                panel.doLayout();
                var menu = find(panel, javax.swing.JScrollPane.class);
                layoutTree(panel);
                for (java.awt.Component child : ((javax.swing.JPanel) menu.getViewport().getView()).getComponents())
                {
                    if (child instanceof javax.swing.JPanel && child.isVisible())
                    {
                        assertEquals(section, child.getPreferredSize().height, child.getHeight());
                    }
                }
            }
        });
    }

    @Test
    public void sidebarSeparatesOldFilesFromCurrentResultsAndResetsOnHop() throws Exception
    {
        Path dir = folder.getRoot().toPath();
        Files.writeString(dir.resolve("bank.json"), "{}");
        java.util.concurrent.atomic.AtomicInteger requests = new java.util.concurrent.atomic.AtomicInteger();
        CharacterStateExporterPanel[] view = new CharacterStateExporterPanel[1];
        SwingUtilities.invokeAndWait(() ->
        {
            view[0] = new CharacterStateExporterPanel(requests::incrementAndGet);
            click(view[0], "Export All Data");
            assertEquals(0, requests.get());
            view[0].setAccount("Example", dir);
        });
        CharacterStateExporterPanel panel = view[0];
        SwingUtilities.invokeAndWait(() ->
        {
            assertEquals(List.of("Character & Progress", "Items & Storage", "Additional Data", "Files & Tools"),
                components(panel).filter(JToggleButton.class::isInstance)
                .map(JToggleButton.class::cast).filter(JToggleButton::isSelected)
                .map(JToggleButton::getActionCommand).collect(java.util.stream.Collectors.toList()));
            click(panel, "Items & Storage");
            click(panel, "Items & Storage");
            assertTrue(label(panel, "Previous").getToolTipText().contains("File saved"));
            assertEquals(0, requests.get());
            click(panel, "Export All Data");
            assertEquals(1, requests.get());
            panel.beginExport(java.util.Set.of("bank", "inventory", "equipment"));
            panel.markUnavailable("bank", "Open first", "Open the bank");
            panel.markExported("inventory");
            panel.markChecked("equipment");
            panel.finishExport();
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertTrue(label(panel, "Previous").getToolTipText().contains("Open the bank"));
            assertTrue(label(panel, "Bank").getToolTipText().contains("Open the bank"));
            assertTrue(label(panel, "Previous = older file").isVisible());
            assertTrue(label(panel, "Manual only").getToolTipText().contains("2 of 3"));
            assertFalse(java.util.Arrays.stream(panel.getComponents()).filter(JLabel.class::isInstance)
                .map(JLabel.class::cast).anyMatch(l -> l.isVisible() && l.getText().contains("checked")));
            assertNotNull(label(panel, "Off"));
            assertNotNull(label(panel, "Saved"));
            assertNotNull(label(panel, "Checked"));
            panel.markFailed("inventory", "Locked file");
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertTrue(label(panel, "1 file failed to save").isVisible());
            assertEquals("Locked file", label(panel, "Failed").getToolTipText());
            panel.setSchedule(null);
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertNotNull(label(panel, "No export this login"));
            assertFalse(find(panel, JButton.class).isEnabled());
            panel.setSchedule("Manual only");
        });
        SwingUtilities.invokeAndWait(() -> assertTrue(find(panel, JButton.class).isEnabled()));
    }

    private static JLabel label(CharacterStateExporterPanel panel, String text)
    {
        return components(panel).filter(JLabel.class::isInstance).map(JLabel.class::cast)
            .filter(label -> text.equals(label.getText())).findFirst().orElseThrow(() -> new AssertionError(text));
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
            assertTrue(filePicker(view[0]).getParent().isVisible());
            components(view[0]).filter(c -> c instanceof JButton || c instanceof JToggleButton || c instanceof JComboBox)
                .forEach(control ->
                {
                    java.awt.Color fill = control.getBackground();
                    assertTrue(fill.getRed() > fill.getGreen() && fill.getGreen() > fill.getBlue());
                    double fg = luminance(control.getForeground());
                    double bg = luminance(fill);
                    assertTrue((Math.max(fg, bg) + 0.05) / (Math.min(fg, bg) + 0.05) >= 4.5);
                });
            JComboBox<?> picker = filePicker(view[0]);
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
            click(view[0], "Copy Item File Path");
            assertEquals(List.of(dir.toString(), manifest.toString(), dir.resolve("holdings.json").toString()), copies);
            assertEquals("manifest.json", filePicker(view[0]).getSelectedItem());
            view[0].clearAccount();
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertEquals(0, filePicker(view[0]).getItemCount());
            assertEquals(3, copies.size());
        });
    }

    private static JComboBox<?> filePicker(CharacterStateExporterPanel panel)
    {
        return components(panel).filter(c -> "exportFiles".equals(c.getName()))
            .map(JComboBox.class::cast).findFirst().orElseThrow();
    }

    private static double luminance(java.awt.Color color)
    {
        float[] rgb = color.getRGBColorComponents(null);
        double result = 0;
        double[] weights = {0.2126, 0.7152, 0.0722};
        for (int i = 0; i < rgb.length; i++)
        {
            double value = rgb[i];
            result += weights[i] * (value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4));
        }
        return result;
    }

    private static java.util.stream.Stream<java.awt.Component> components(java.awt.Container root)
    {
        return java.util.Arrays.stream(root.getComponents()).flatMap(component ->
            component instanceof javax.swing.JScrollPane
                ? java.util.stream.Stream.concat(java.util.stream.Stream.of(component),
                    components(((javax.swing.JScrollPane) component).getViewport()))
                : component instanceof javax.swing.JPanel
                ? java.util.stream.Stream.concat(java.util.stream.Stream.of(component), components((java.awt.Container) component))
                : java.util.stream.Stream.of(component));
    }

    private static <T> T find(java.awt.Container panel, Class<T> type)
    {
        return components(panel).filter(type::isInstance)
            .map(type::cast).findFirst().orElseThrow();
    }

    private static void click(CharacterStateExporterPanel panel, String text)
    {
        components(panel).filter(javax.swing.AbstractButton.class::isInstance)
            .map(javax.swing.AbstractButton.class::cast).filter(b -> text.equals(b.getActionCommand()))
            .findFirst().orElseThrow().doClick(0);
    }

    private void changed(int bit, int varp)
    {
        net.runelite.api.events.VarbitChanged event = new net.runelite.api.events.VarbitChanged();
        event.setVarbitId(bit);
        event.setVarpId(varp);
        plugin.onVarbitChanged(event);
    }

    @Test
    public void characterAndSlayerHaveSeparateReliableSources() throws Exception
    {
        showOverview = true;
        bits.put(VarbitID.IRONMAN, 1);
        assertEquals("UNRANKED_GROUP_IRONMAN", CharacterStateExporterPlugin.accountType(6));
        assertEquals("UNKNOWN", CharacterStateExporterPlugin.accountType(99));
        varps.put(VarPlayerID.QP, 155);
        stat(30);
        exportNow();
        JsonObject character = saved("character.json");
        assertEquals(155, character.get("quest_points").getAsInt());
        assertEquals(76, character.get("combat_level").getAsInt());
        assertEquals("IRONMAN", character.get("account_type").getAsString());
        assertEquals("disabled", row("slayer_profile").get("status").getAsString());
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("slayer_profile.json")));
        profileEnabled = true;
        bits.put(VarbitID.SLAYER_TASKS_COMPLETED, 31);
        bits.put(VarbitID.SLAYER_WILDERNESS_TASKS_COMPLETED, 7);
        varps.put(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED, 12);
        bits.put(VarbitID.SLAYER_BLOCKED_KONAR_DIARY, 15);
        bits.put(VarbitID.SLAYER_UNLOCK_SUPERIORMOBS, 1);
        bits.put(VarbitID.SLAYER_TOGGLEOFF_SUPERIORMOBS, 1);
        exportNow();
        JsonObject first = saved("slayer_profile.json");
        assertEquals(0, first.get("points").getAsInt());
        assertEquals(31, first.getAsJsonObject("streaks").get("regular").getAsInt());
        assertEquals(7, first.getAsJsonObject("streaks").get("wilderness").getAsInt());
        assertEquals(12, first.getAsJsonObject("streaks").get("mortimer").getAsInt());
        JsonObject raw = first.getAsJsonObject("raw");
        assertEquals(58, raw.getAsJsonObject("block_slots").size());
        assertEquals(15, raw.getAsJsonObject("block_slots").get("konar_diary").getAsInt());
        assertEquals(1, raw.getAsJsonObject("rewards").get("unlock_superiormobs").getAsInt());
        assertEquals(1, raw.getAsJsonObject("toggle_off").get("superiormobs").getAsInt());
        bits.put(VarbitID.SLAYER_POINTS, 17);
        changed(VarbitID.SLAYER_POINTS, -1);
        exportNow();
        end(GameState.HOPPING);
        assertEquals(17, saved("slayer_profile.json").get("points").getAsInt());
        clientState = GameState.LOGGED_IN;
        exportNow();
        assertNotEquals(first.get("login_id"), saved("slayer_profile.json").get("login_id"));
        profileEnabled = false;
        exportNow();
        assertEquals("disabled", row("slayer_profile").get("status").getAsString());
    }

    @Test
    public void distinguishesPurchasedFromEnabledAndUnknown() throws Exception
    {
        showOverview = true;
        exportNow();
        assertEquals("disabled", row("unlocks").get("status").getAsString());
        unlocksEnabled = true;
        bits.put(VarbitID.PRAYER_RIGOUR_UNLOCKED, 1);
        bits.put(VarbitID.FARMING_BLOCKWEEDS, 1);
        exportNow();
        JsonObject first = saved("unlocks.json");
        assertEquals(1, first.getAsJsonObject("prayers").get("rigour").getAsInt());
        assertTrue(first.get("auto_weed_purchased").getAsBoolean());
        assertFalse(first.get("auto_weed_enabled").getAsBoolean());
        bits.put(VarbitID.FARMING_BLOCKWEEDS, 2);
        changed(VarbitID.FARMING_BLOCKWEEDS, -1);
        exportNow();
        end(GameState.HOPPING);
        assertTrue(saved("unlocks.json").get("auto_weed_enabled").getAsBoolean());
        bits.put(VarbitID.FARMING_BLOCKWEEDS, 3);
        clientState = GameState.LOGGED_IN;
        exportNow();
        assertFalse(saved("unlocks.json").has("auto_weed_purchased"));
    }

    @Test
    public void presetsRespectOptionalSourcesAndDoNotReviveDisabledBank() throws Exception
    {
        Map<String, String> settings = new HashMap<>();
        settings.put("exportOverview", "true");
        settings.put("exportHoldings", "true");
        settings.put("exportUnlocks", "true");
        for (ExportPresets.Source source : ExportPresets.Source.values()) settings.put(source.key, "true");
        settings.put("exportRunePouch", "false");
        CharacterStateExporterConfig config = stub(CharacterStateExporterConfig.class, (key, args) ->
            key.equals("exportFrequency") ? ExportFrequency.MANUAL : Boolean.parseBoolean(settings.get(key)));
        set("config", config);
        ExportPresets presets = new ExportPresets(new ExportPresets.Store()
        {
            public long profile() { return 7; }
            public void restoreDefaults() { fail("Unexpected reset"); }
            public String read(String key) { return settings.get(key); }
            public void write(String key, String value) { settings.put(key, value); }
        }, config);
        bankOpen = true;
        items.put(InventoryID.BANK, new Item[]{new Item(101, 4)});
        exportNow();
        JsonObject prior = saved("bank.json");
        presets.apply(presets.preview(ExportPresets.Choice.SAVE));
        presets.apply(presets.preview(ExportPresets.Choice.PROGRESS));
        JsonObject before = saved(AccountOverview.FILE);
        tick();
        assertEquals(before, saved(AccountOverview.FILE));
        JsonObject disabled = exportNow().getAsJsonObject("datasets").getAsJsonObject("bank");
        assertEquals("disabled", disabled.get("status").getAsString());
        assertFalse(disabled.has("items"));
        assertEquals(prior, saved("bank.json"));
        assertFalse(row("bank").get("enabled").getAsBoolean());
        assertTrue(row("unlocks").get("enabled").getAsBoolean());
        assertTrue(row("character").get("enabled").getAsBoolean());
        bankOpen = false;
        presets.apply(presets.preview(ExportPresets.Choice.ITEMS));
        assertEquals("unknown", bankTick().get("status").getAsString());
        assertFalse(row("character").get("enabled").getAsBoolean());
        assertTrue(row("inventory").get("enabled").getAsBoolean());
        presets.apply(presets.preview(ExportPresets.Choice.CUSTOM));
        bankOpen = true;
        assertEquals("observed", bankTick().get("status").getAsString());
        assertTrue(row("character").get("enabled").getAsBoolean());
        assertFalse(row("rune_pouch").get("enabled").getAsBoolean());
    }

    @Test
    public void fullExportReadsPersonalItemsOnlyOnce() throws Exception
    {
        bankOpen = optedIn = true;
        items.put(InventoryID.BANK, new Item[]{new Item(101, 4), new Item(102, 1)});
        JsonObject data = exportNow().getAsJsonObject("datasets");
        assertEquals(3, reads);
        JsonObject bank = saved("bank.json");
        assertEquals(1, bank.get("item_count").getAsInt());
        assertEquals(1, bank.getAsJsonArray("items").size());
        assertEquals(data.getAsJsonObject("bank").getAsJsonArray("items").get(0), bank.getAsJsonArray("items").get(0));
        assertEquals(data.getAsJsonObject("bank").getAsJsonArray("items").get(1), bank.getAsJsonArray("placeholders").get(0));
        for (String key : List.of("inventory", "equipment"))
        {
            assertEquals(saved(key + ".json").get("items"), data.getAsJsonObject(key).get("items"));
        }
        bankOpen = false;
        assertEquals("cached", bankTick().get("status").getAsString());
        assertEquals(5, reads);
    }

    @Test
    public void additionalRawReadingsAreOptionalAndSeparate() throws Exception
    {
        showOverview = true;
        bits.put(VarbitID.EDGEVILLE_SPAWN_UNLOCKED, 1);
        bits.put(VarbitID.WILDERNESS_SPAWN_UNLOCKED, 3);
        bits.put(VarbitID.COLOSSAL_ESSENCE_POUCH, 19);
        exportNow();
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("unlocks.json")));
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("storage_signals.json")));
        unlocksEnabled = storageSignalsEnabled = true;
        exportNow();
        JsonObject respawn = saved("unlocks.json").getAsJsonObject("respawn");
        assertEquals(1, respawn.get("edgeville").getAsInt());
        assertEquals(3, respawn.get("wilderness").getAsInt());
        JsonObject pouches = saved("storage_signals.json").getAsJsonObject("essence_pouches");
        assertEquals(5, pouches.size());
        assertEquals(19, pouches.get("colossal").getAsInt());
        assertEquals(0, pouches.get("small").getAsInt());
        assertEquals("partial", row("unlocks").get("status").getAsString());
        assertFalse(saved("inventory.json").has("essence_pouches"));
    }

    @Test
    public void rawStorageSignalsAreSeparateFromOwnedTotals() throws Exception
    {
        showOverview = storageSignalsEnabled = true;
        bits.put(VarbitID.FARMING_TOOLS_ULTRACOMPOST, 5);
        exportNow();
        JsonObject storage = saved("storage_signals.json");
        assertEquals(5, storage.getAsJsonObject("leprechaun").get("ultracompost").getAsInt());
        assertFalse(storage.has("owned_quantity"));
        assertEquals("partial", row("storage_signals").get("status").getAsString());
        bits.put(VarbitID.CHARGES_TOME_OF_FIRE_QUANTITY, 32);
        changed(VarbitID.CHARGES_TOME_OF_FIRE_QUANTITY, -1);
        exportNow();
        end(GameState.LOGIN_SCREEN);
        assertEquals(32, saved("storage_signals.json").getAsJsonObject("charges")
            .get("tome_of_fire_quantity").getAsInt());
    }

    private JsonObject farmTick(int area) throws Exception
    {
        region = area;
        now += 10000L;
        exportNow();
        return saved("farming.json");
    }

    @Test
    public void farmAreasRequireSettledRegionAndResetOnHop() throws Exception
    {
        farmingEnabled = true;
        bits.put(VarbitID.FARMING_TRANSMIT_A, 11);
        assertEquals(0, farmTick(12854).getAsJsonObject("areas").size());
        JsonObject areas = farmTick(12854).getAsJsonObject("areas");
        assertEquals(11, areas.getAsJsonObject("varrock_12854").getAsJsonObject("patches").get("tree").getAsInt());
        assertEquals(1, farmTick(15008).getAsJsonObject("areas").size());
        bits.put(VarbitID.FARMING_TRANSMIT_A, 7);
        areas = farmTick(15008).getAsJsonObject("areas");
        assertEquals(7, areas.getAsJsonObject("seaweed_15008").getAsJsonObject("patches").get("seaweed_1").getAsInt());
        assertEquals(11, areas.getAsJsonObject("varrock_12854").getAsJsonObject("patches").get("tree").getAsInt());
        instance = true;
        farmTick(4922);
        assertEquals(2, farmTick(4922).getAsJsonObject("areas").size());
        end(GameState.HOPPING);
        clientState = GameState.LOGGED_IN;
        assertEquals(0, farmTick(4922).getAsJsonObject("areas").size());
    }

    @Test
    public void seededHouseEstimateIsStableAndClearsOnEmpty() throws Exception
    {
        farmingEnabled = true;
        varps.put(VarPlayerID.BIRDHOUSE_TRANSMIT_A, 27);
        varps.put(VarPlayerID.BIRDHOUSE_TRANSMIT_D, 28);
        farmTick(14650);
        JsonObject houses = farmTick(14650).getAsJsonObject("birdhouses");
        JsonObject north = houses.getAsJsonObject("meadow_north");
        assertEquals("unknown", houses.getAsJsonObject("valley_southwest").get("state").getAsString());
        assertEquals(java.time.Instant.parse(north.get("first_seen_at").getAsString()).plusSeconds(3000),
            java.time.Instant.parse(north.get("estimated_ready_at").getAsString()));
        bits.put(VarbitID.FARMGUILD_CONTRACT_COUNT, 9);
        changed(VarbitID.FARMGUILD_CONTRACT_COUNT, -1);
        JsonObject next = farmTick(14650);
        assertEquals(9, next.getAsJsonObject("contract").get("count").getAsInt());
        assertEquals(houses, next.getAsJsonObject("birdhouses"));
        varps.put(VarPlayerID.BIRDHOUSE_TRANSMIT_A, 0);
        changed(-1, VarPlayerID.BIRDHOUSE_TRANSMIT_A);
        assertFalse(farmTick(14650).getAsJsonObject("birdhouses").getAsJsonObject("meadow_north")
            .has("estimated_ready_at"));
        farmingEnabled = false;
        exportNow();
        farmingEnabled = true;
        assertEquals(0, farmTick(14650).getAsJsonObject("birdhouses").size());
    }

    @Test
    public void contractAndSeaweedPreserveUnknownAndSeparateEstimates() throws Exception
    {
        farmingEnabled = true;
        bits.put(VarbitID.FARMGUILD_CONTRACT_TYPE, 24);
        bits.put(VarbitID.FARMING_TRANSMIT_A, 4);
        bits.put(VarbitID.FARMING_TRANSMIT_B, 12);
        farmTick(15008);
        JsonObject farm = farmTick(15008);
        assertEquals("ranarr", farm.get("contract_crop_signal").getAsString());
        JsonObject plots = farm.getAsJsonObject("seaweed");
        JsonObject north = plots.getAsJsonObject("north");
        assertEquals(java.time.Instant.parse(north.get("first_seen_at").getAsString()).plusSeconds(2400),
            java.time.Instant.parse(north.get("estimated_ready_at").getAsString()));
        assertEquals("diseased", plots.getAsJsonObject("south").get("state").getAsString());
        bits.put(VarbitID.FARMGUILD_CONTRACT_COMPLETE, 1);
        bits.put(VarbitID.FARMING_TRANSMIT_A, 8);
        changed(VarbitID.FARMING_TRANSMIT_A, -1);
        farm = farmTick(15008);
        assertFalse(farm.has("contract_crop_signal"));
        north = farm.getAsJsonObject("seaweed").getAsJsonObject("north");
        assertEquals("harvestable", north.get("state").getAsString());
        assertFalse(north.has("estimated_ready_at"));
    }

    @Test
    public void rewardHouseBossAndKingdomUseIndependentSources() throws Exception
    {
        showOverview = bossesEnabled = houseEnabled = rewardsEnabled = kingdomEnabled = true;
        varps.put(VarPlayerID.POH_NEXUS_TELEPORT1, 123);
        varps.put(VarPlayerID.TOTAL_VORKATH_KILLS, 22);
        bits.put(VarbitID.MOTHERLODE_BIGGERSACK, 1);
        exportNow();
        assertEquals(22, saved("bosses.json").getAsJsonObject("counters").get("vorkath_kills").getAsInt());
        assertEquals(123, saved("house.json").getAsJsonObject("nexus").get("teleport1").getAsInt());
        assertEquals(1, saved("rewards.json").getAsJsonObject("purchases").get("bigger_sack").getAsInt());
        assertEquals("unknown", row("kingdom").get("status").getAsString());
        assertFalse(saved("kingdom.json").has("signals"));
        varps.put(VarPlayerID.MISC_QUEST, 1);
        bits.put(VarbitID.MISC_APPROVAL, 127);
        bits.put(VarbitID.MISC_COFFERS, 12345);
        changed(VarbitID.MISC_APPROVAL, -1);
        varps.put(VarPlayerID.TOTAL_VORKATH_KILLS, 23);
        changed(-1, VarPlayerID.TOTAL_VORKATH_KILLS);
        now += 10000;
        exportNow();
        assertEquals(100, saved("kingdom.json").get("approval_percent").getAsInt());
        assertEquals(23, saved("bosses.json").getAsJsonObject("counters").get("vorkath_kills").getAsInt());
        assertEquals("partial", row("kingdom").get("status").getAsString());
    }

    private void offer(int slot, net.runelite.api.GrandExchangeOfferState state)
    {
        net.runelite.api.events.GrandExchangeOfferChanged event = new net.runelite.api.events.GrandExchangeOfferChanged();
        event.setSlot(slot);
        event.setOffer(stub(net.runelite.api.GrandExchangeOffer.class, (name, args) -> {
            switch (name)
            {
                case "getState": return state;
                case "getPrice": return 3000000000L;
                case "getSpent": return 0L;
                default: return 1;
            }
        }));
        plugin.onGrandExchangeOfferChanged(event);
    }

    @Test
    public void exchangePublishesOnlyOnExplicitRequest() throws Exception
    {
        showOverview = true;
        exportNow();
        offer(5, net.runelite.api.GrandExchangeOfferState.BUYING);
        exchangeEnabled = true;
        exportNow();
        assertEquals("unknown", row("exchange").get("status").getAsString());
        offer(1, net.runelite.api.GrandExchangeOfferState.BUYING);
        offer(2, net.runelite.api.GrandExchangeOfferState.EMPTY);
        tick();
        assertFalse(saved("exchange.json").get("available").getAsBoolean());
        exportNow();
        end(GameState.HOPPING);
        JsonObject slots = saved("exchange.json").getAsJsonObject("slots");
        assertEquals(2, slots.size());
        assertEquals(3000000000L, slots.getAsJsonObject("1").get("price").getAsLong());
        assertFalse(slots.getAsJsonObject("2").has("item_id"));
        clientState = GameState.LOGGED_IN;
        exportNow();
        assertEquals(0, saved("exchange.json").getAsJsonObject("slots").size());
    }

    @Test
    public void fictionalAccountPublishesAllOptionalFilesTogether() throws Exception
    {
        profileEnabled = farmingEnabled = exchangeEnabled = storageSignalsEnabled = unlocksEnabled = true;
        bossesEnabled = rewardsEnabled = houseEnabled = kingdomEnabled = showOverview = true;
        varps.put(VarPlayerID.QP, 15);
        varps.put(VarPlayerID.MISC_QUEST, 1);
        bits.put(VarbitID.MISC_COFFERS, 40000);
        bits.put(VarbitID.MISC_APPROVAL, 100);
        bits.put(VarbitID.FARMING_BLOCKWEEDS, 2);
        bits.put(VarbitID.FARMGUILD_CONTRACT_TYPE, 48);
        bits.put(VarbitID.FARMING_TRANSMIT_A, 5);
        bits.put(VarbitID.SLAYER_POINTS, 321);
        varps.put(VarPlayerID.BIRDHOUSE_TRANSMIT_C, 9);
        farmTick(15008);
        farmTick(15008);
        offer(0, net.runelite.api.GrandExchangeOfferState.BUYING);
        farmTick(14650);
        farmTick(14650);
        JsonObject overview = saved(AccountOverview.FILE);
        for (OptionalDataset dataset : OptionalDataset.ALL)
        {
            JsonObject doc = saved(dataset.file);
            assertEquals(dataset.key, doc.get("kind").getAsString());
            assertEquals(overview.get("login_id"), doc.get("login_id"));
            assertEquals(doc.get("exported_at"), row(dataset.key).get("file_exported_at"));
            assertEquals(dataset.key, 1, doc.get("schema_version").getAsInt());
        }
        String target = System.getProperty("characterExport.sampleDir");
        if (target != null)
        {
            Path directory = Files.createDirectories(Path.of(target));
            for (String name : new String[]{"character", "quests", "diaries", "combat_achievements", "inventory", "equipment", "account_overview"})
            {
                Files.writeString(directory.resolve(name + ".json"), saved(name + ".json").toString());
            }
            for (OptionalDataset dataset : OptionalDataset.ALL)
            {
                Files.writeString(directory.resolve(dataset.file), saved(dataset.file).toString());
            }
        }
    }

    @Test
    public void mismatchedPlayerCannotOverwritePriorStatsOrStorage() throws Exception
    {
        showOverview = unlocksEnabled = true;
        exportNow();
        JsonObject character = saved("character.json");
        JsonObject inventory = saved("inventory.json");
        JsonObject unlocks = saved("unlocks.json");
        playerName = "Other";
        stat(500);
        bits.put(VarbitID.FARMING_BLOCKWEEDS, 2);
        changed(VarbitID.FARMING_BLOCKWEEDS, -1);
        update(InventoryID.INV, new Item(882, 9));
        now += 10000;
        exportNow();
        end(GameState.LOGIN_SCREEN);
        assertEquals(character, saved("character.json"));
        assertEquals(inventory, saved("inventory.json"));
        assertEquals(unlocks, saved("unlocks.json"));
    }

    void previewSettings(boolean combined, boolean extras, boolean automatic) throws Exception
    {
        distinctItems = true;
        frequency = automatic ? ExportFrequency.AUTOMATIC : ExportFrequency.MANUAL;
        profileEnabled = farmingEnabled = exchangeEnabled = storageSignalsEnabled = unlocksEnabled = extras;
        bossesEnabled = rewardsEnabled = houseEnabled = kingdomEnabled = showOverview = extras;
        optedIn = combined;
        bankOpen = true;
        Item[] bank = new Item[1000];
        java.util.Arrays.setAll(bank, index -> new Item(index + 1, 1));
        items.put(InventoryID.BANK, bank);
        tick();
        now += 600;
        tick();
        now += 600;
        exportNow();
    }

    void previewStep(String action, int i)
    {
        now += 600;
        switch (action)
        {
            case "inventory":
                itemEvent(InventoryID.INV, new Item(882, i + 1));
                break;
            case "repeatExport":
                plugin.requestExport();
                break;
            case "bankExport":
            case "bank":
                if (action.equals("bankExport")) plugin.requestExport();
                Item[] bank = items.get(InventoryID.BANK).clone();
                bank[0] = new Item(1, i + 1);
                itemEvent(InventoryID.BANK, bank);
                break;
            case "reopen":
                bankOpen = i % 2 != 0;
                break;
            case "signals":
                bits.put(VarbitID.SLAYER_POINTS, i + 1);
                changed(VarbitID.SLAYER_POINTS, -1);
                break;
            case "idle":
                break;
            default:
                throw new IllegalArgumentException(action);
        }
        plugin.onGameTick(new GameTick());
    }

    void drainPreview() throws Exception
    {
        writer.submit(() -> {}).get(10, TimeUnit.SECONDS);
    }

    @Test
    public void allOptionsStayIdleAndRetainTheLastBurst() throws Exception
    {
        previewSettings(true, true, false);
        JsonObject index = saved(AccountOverview.FILE);
        int before = reads;
        for (int i = 0; i < 100; i++) previewStep("idle", i);
        drainPreview();
        assertEquals(before, reads);
        assertEquals(index, saved(AccountOverview.FILE));
        for (int i = 0; i < 100; i++) previewStep("signals", i);
        drainPreview();
        assertEquals(0, saved("slayer_profile.json").get("points").getAsInt());
        exportNow();
        end(GameState.LOGIN_SCREEN);
        drainPreview();
        assertEquals(100, saved("slayer_profile.json").get("points").getAsInt());
        assertTrue(saved(AccountOverview.FILE).get("login_ended").getAsBoolean());
    }

    @Test
    public void extraSourceSummarySeparatesUnavailableAndResetsAcrossCharacters() throws Exception
    {
        CharacterStateExporterPanel[] view = new CharacterStateExporterPanel[1];
        Path dir = folder.getRoot().toPath();
        SwingUtilities.invokeAndWait(() -> view[0] = new CharacterStateExporterPanel(() -> {}));
        view[0].setAccount("Example", dir);
        view[0].setExtraStatuses(dir, Map.of("unlocks", "partial", "slayer_profile", "observed",
            "kingdom", "unknown", "house", "pending"));
        SwingUtilities.invokeAndWait(() -> {
            javax.swing.JLabel label = extraSummary(view[0]);
            assertTrue(label.isVisible());
            assertEquals("Sources with data: 2 of 4", label.getText());
            assertTrue(label.getToolTipText().contains("Visit Miscellania"));
            assertTrue(label.getToolTipText().contains("house · pending"));
        });
        view[0].setAccount("Other", dir.resolve("Other"));
        view[0].setExtraStatuses(dir, Map.of("house", "observed"));
        SwingUtilities.invokeAndWait(() -> assertFalse(extraSummary(view[0]).isVisible()));
    }

    private static javax.swing.JLabel extraSummary(CharacterStateExporterPanel view)
    {
        return components(view).filter(JLabel.class::isInstance).map(JLabel.class::cast)
            .filter(label -> label.getText().startsWith("Sources with data:"))
            .findFirst().orElseThrow(() -> new AssertionError("No source summary"));
    }

    private void itemEvent(int id, Item... next)
    {
        update(id, next);
        plugin.onItemContainerChanged(new ItemContainerChanged(id, sources.get(id)));
    }

    private void xpEvent(int value)
    {
        stat(value);
        plugin.onStatChanged(new StatChanged(net.runelite.api.Skill.ATTACK, value, 1, 1));
    }

    private int quantity(String file) throws Exception
    {
        return saved(file).getAsJsonArray("items").get(0).getAsJsonObject().get("quantity").getAsInt();
    }

    @Test
    public void autoReasonsFollowTheSourceThroughTheProgressDelay() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        pouchEnabled = true;
        tick();
        for (String key : List.of("character", "quests", "diaries", "combat_achievements",
            "inventory", "equipment", "rune_pouch"))
        {
            assertEquals(key, "initial_game_tick", saved(key + ".json").get("reason").getAsString());
        }

        bankOpen = true;
        update(InventoryID.BANK, new Item(101, 4));
        varps.put(VarPlayerID.QP, 12);
        questState = 2;
        changed(-1, VarPlayerID.QP);
        for (int i = 0; i < 5; i++) tick();
        assertEquals("bank_opened", saved("bank.json").get("reason").getAsString());
        assertEquals("quest_points_changed", saved("character.json").get("reason").getAsString());
        assertEquals("quest_points_changed", saved("quests.json").get("reason").getAsString());

        xpEvent(42);
        itemEvent(InventoryID.INV, new Item(101, 8));
        for (int i = 0; i < 5; i++) tick();
        assertEquals("item_container_changed", saved("inventory.json").get("reason").getAsString());
        JsonObject character = saved("character.json");
        assertEquals("stat_changed", character.get("reason").getAsString());
        assertEquals(42, savedXp());
        changed(-1, VarPlayerID.QP);
        for (int i = 0; i < 5; i++) tick();
        assertEquals("A different trigger alone must not rewrite the file", character, saved("character.json"));
    }

    @Test
    public void individualPouchRequestSupersedesAutoWithoutLosingTheNextChange() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        pouchEnabled = true;
        tick();
        bits.put(VarbitID.RUNE_POUCH_TYPE_1, 1);
        bits.put(VarbitID.RUNE_POUCH_QUANTITY_1, 19);
        changed(VarbitID.RUNE_POUCH_QUANTITY_1, -1);
        plugin.requestFile("rune_pouch");
        plugin.requestFile("rune_pouch");
        itemEvent(InventoryID.INV, new Item(101, 5));
        tick();
        assertEquals(2, pouchReads);
        assertEquals(19, quantity("rune_pouch.json"));
        assertEquals("manual_panel_single", saved("rune_pouch.json").get("reason").getAsString());
        assertEquals(5, quantity("inventory.json"));

        bits.put(VarbitID.RUNE_POUCH_QUANTITY_1, 18);
        changed(VarbitID.RUNE_POUCH_QUANTITY_1, -1);
        tick();
        assertEquals(3, pouchReads);
        assertEquals(18, quantity("rune_pouch.json"));
        assertEquals("varbit_changed", saved("rune_pouch.json").get("reason").getAsString());
    }

    @Test
    public void firstTickSingleRequestDoesNotRepeatOrDelayOtherSources() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        pouchEnabled = true;
        plugin.requestFile("rune_pouch");
        plugin.requestFile("quests");
        tick();
        assertEquals(1, pouchReads);
        assertEquals(net.runelite.api.Quest.values().length, questReads);
        assertEquals(1, diaryReads);
        assertEquals(0, savedXp());
    }

    @Test
    public void pouchChangesCoalesceAndBypassProgressDelay() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        pouchEnabled = true;
        tick();
        assertEquals(0, saved("rune_pouch.json").get("item_count").getAsInt());
        assertEquals(1, pouchReads);
        bits.put(VarbitID.RUNE_POUCH_TYPE_6, 1);
        changed(VarbitID.RUNE_POUCH_TYPE_6, -1);
        bits.put(VarbitID.RUNE_POUCH_QUANTITY_6, 20);
        changed(VarbitID.RUNE_POUCH_QUANTITY_6, -1);
        tick();
        assertEquals(2, pouchReads);
        assertEquals(20, quantity("rune_pouch.json"));
        bits.put(VarbitID.RUNE_POUCH_QUANTITY_6, 19);
        changed(VarbitID.RUNE_POUCH_QUANTITY_6, -1);
        tick();
        assertEquals(19, quantity("rune_pouch.json"));
        bits.put(VarbitID.RUNE_POUCH_TYPE_6, 0);
        changed(VarbitID.RUNE_POUCH_TYPE_6, -1);
        tick();
        assertEquals(0, saved("rune_pouch.json").get("item_count").getAsInt());
        pouchEnabled = false;
        changed(VarbitID.RUNE_POUCH_TYPE_1, -1);
        tick();
        assertEquals(4, pouchReads);
        pouchEnabled = true;
        tick();
        assertEquals(5, pouchReads);
    }

    @Test
    public void variableEventsOnlyReadAffectedSources() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        pouchEnabled = true;
        tick();
        assertTrue(questReads > 0 && diaryReads > 0 && combatReads > 0);
        questReads = diaryReads = combatReads = pouchReads = 0;
        changed(VarbitID.SLAYER_POINTS, -1);
        changed(VarbitID.RUNE_POUCH_QUANTITY_1, -1);
        for (int i = 0; i < 5; i++) tick();
        assertEquals(1, pouchReads);
        assertEquals(0, questReads + diaryReads + combatReads);
        changed(VarbitID.ATJUN_EASY_BANANA, -1);
        tick();
        assertEquals(1, diaryReads);
        changed(-1, CharacterStateExporterPlugin.COMBAT_TASK_VARPS[0]);
        for (int i = 0; i < 5; i++) tick();
        assertEquals(1, combatReads);
        assertEquals(0, questReads);
        changed(VarbitID.MINIQUESTS_COMPLETED_COUNT, -1);
        for (int i = 0; i < 5; i++) tick();
        assertTrue(questReads > 0);
        assertEquals(1, combatReads);
        assertEquals(1, diaryReads);
        assertEquals(1, pouchReads);
    }

    @Test
    public void questJournalRefreshesStartsWithoutQuestPoints() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        tick();
        JsonObject before = saved("quests.json");
        questState = 0;
        var journal = new net.runelite.api.events.WidgetLoaded();
        journal.setGroupId(InterfaceID.QUESTJOURNAL);
        plugin.onWidgetLoaded(journal);
        for (int i = 0; i < 5; i++) tick();
        assertNotEquals(before, saved("quests.json"));
        assertEquals("quest_journal", saved("quests.json").get("reason").getAsString());
        assertEquals(1, diaryReads);
        assertEquals(1, combatReads);
    }

    @Test
    public void manualAndScheduledPouchWaitForFullCapture() throws Exception
    {
        pouchEnabled = true;
        for (ExportFrequency mode : List.of(ExportFrequency.MANUAL, ExportFrequency.HOURLY))
        {
            frequency = mode;
            tick();
            changed(VarbitID.RUNE_POUCH_TYPE_1, -1);
            tick();
            assertEquals(0, pouchReads);
        }
        now += frequency.intervalMillis;
        tick();
        assertEquals(1, pouchReads);
        assertNotNull(saved("rune_pouch.json"));
    }

    @Test
    public void holdingsFailureAndRecoveryAreVisibleInOverview() throws Exception
    {
        bankOpen = optedIn = showOverview = true;
        Path manifest = folder.getRoot().toPath().resolve("manifest.json");
        Files.createDirectory(manifest);
        exportNow();
        assertEquals("failed", row("holdings").get("status").getAsString());
        Files.delete(manifest);
        exportNow();
        assertTrue(Files.isRegularFile(manifest));
        assertNotEquals("failed", row("holdings").get("status").getAsString());
    }

    @Test
    public void automaticFilesFollowEventsWithoutFullExport() throws Exception
    {
        frequency = new CharacterStateExporterConfig() {}.exportFrequency();
        assertEquals(ExportFrequency.AUTOMATIC, frequency);
        optedIn = showOverview = profileEnabled = true;
        assertNull(tick());
        assertEquals(0, savedXp());
        JsonObject oldQuests = saved("quests.json");
        assertNotNull(saved("diaries.json"));
        assertNotNull(saved("combat_achievements.json"));
        assertFalse(folder.getRoot().toPath().resolve("bank.json").toFile().exists());
        bankOpen = true;
        update(InventoryID.BANK, new Item(101, 20));
        xpEvent(1);
        questState = 2;
        varps.put(VarPlayerID.QP, 5);
        changed(-1, VarPlayerID.QP);
        itemEvent(InventoryID.INV, new Item(101, 3));
        now += 600;
        tick();
        assertFalse(row("inventory").get("pending").getAsBoolean());
        assertEquals(3, quantity("inventory.json"));
        assertEquals(20, quantity("bank.json"));
        xpEvent(99);
        itemEvent(InventoryID.INV);
        itemEvent(InventoryID.WORN, new Item(101, 3));
        bankOpen = false;
        now += 600;
        tick();
        assertEquals(0, saved("inventory.json").getAsJsonArray("items").size());
        assertEquals(3, quantity("equipment.json"));
        for (int i = 3; i <= 4; i++)
        {
            now += 600;
            tick();
        }
        assertEquals(0, savedXp());
        now += 600;
        assertNull(tick());
        assertEquals(99, savedXp());
        assertNotEquals(oldQuests, saved("quests.json"));
        assertEquals(5, saved("character.json").get("quest_points").getAsInt());
        assertEquals(20, quantity("bank.json"));
        assertEquals("cached", row("bank").get("status").getAsString());
        assertFalse(row("inventory").get("pending").getAsBoolean());
        assertEquals(0, saved("inventory.json").getAsJsonArray("items").size());
        assertEquals(3, quantity("equipment.json"));
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("slayer_profile.json")));
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("planner_snapshot.json")));
        int idleReads = reads;
        now += 3600000;
        assertNull(tick());
        assertEquals(idleReads, reads);
    }

    @Test
    public void legacyBankPreservesSlotsAndSingletonsAndSkipsUnownedRows() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        bankOpen = pouchEnabled = true;
        // Same fictional ID in two files. A bank-only reader must still count one.
        bits.put(VarbitID.RUNE_POUCH_TYPE_1, 1);
        bits.put(VarbitID.RUNE_POUCH_QUANTITY_1, 24);
        update(InventoryID.BANK, new Item(102, 1), new Item(101, 1));
        sources.put(InventoryID.SEED_VAULT, stub(ItemContainer.class, (method, args) -> items.get(InventoryID.SEED_VAULT)));
        itemEvent(InventoryID.SEED_VAULT, new Item(105, 8));
        plugin.observeCollectionEntry("Example", Map.of("tab", "Other", "items", List.of(), "total_items", 0, "obtained_count", 0));
        tick();
        assertEquals(8, quantity("seed_vault.json"));
        assertEquals(1, saved("collection_log.json").get("entries_scraped").getAsInt());
        JsonObject bank = saved("bank.json");
        assertEquals(1, bank.getAsJsonArray("items").size());
        assertEquals(1, quantity("bank.json"));
        assertEquals(1, bank.getAsJsonArray("items").get(0).getAsJsonObject().get("slot").getAsInt());
        assertEquals(0, bank.getAsJsonArray("placeholders").get(0).getAsJsonObject().get("owned_quantity").getAsInt());
        String target = System.getProperty("characterExport.sampleDir");
        if (target != null)
        {
            Path directory = Files.createDirectories(Path.of(target).resolveSibling("legacy-preview"));
            for (String key : List.of("character", "quests", "diaries", "combat_achievements", "inventory", "equipment", "bank", "seed_vault", "collection_log", "rune_pouch"))
                Files.writeString(directory.resolve(key + ".json"), saved(key + ".json").toString());
        }
        itemEvent(InventoryID.BANK, new Item(102, 1));
        now += 5000;
        tick();
        assertEquals(0, saved("bank.json").getAsJsonArray("items").size());
    }

    @Test
    public void autoKeepsRestoredCollectionHistoricalUntilNewObservation() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        Path file = folder.getRoot().toPath().resolve("collection_log.json");
        String previous = gson.toJson(Map.of("tabs", Map.of("Other", Map.of("Old", Map.of("tab", "Other")))));
        Files.writeString(file, previous);
        tick();
        assertEquals(previous, Files.readString(file));
        Map<String, Object> entry = Map.of("tab", "Other", "items", List.of());
        plugin.observeCollectionEntry("New", entry);
        now += 600;
        tick();
        JsonObject current = saved("collection_log.json");
        assertEquals(2, current.get("entries_scraped").getAsInt());
        plugin.observeCollectionEntry("New", entry);
        now += 600;
        tick();
        assertEquals(current, saved("collection_log.json"));
    }

    @Test
    public void collectionPagesDoNotDelayProgressAfterFullCapture() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        exportNow();
        for (int i = 1; i <= 5; i++)
        {
            xpEvent(i);
            plugin.observeCollectionEntry("Entry " + i, Map.of("tab", "Other", "items", List.of()));
            now += 600;
            tick();
            assertEquals(i, saved("collection_log.json").get("entries_scraped").getAsInt());
            assertEquals(i == 5 ? 5 : 0, savedXp());
        }
    }

    @Test
    public void autoWritesLatestChangeEachTickAndSkipsUnchangedItems() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        bankOpen = true;
        exportNow();
        for (int i = 1; i <= 6; i++)
        {
            itemEvent(InventoryID.BANK, new Item(101, 999));
            itemEvent(InventoryID.BANK, new Item(101, i));
            itemEvent(InventoryID.INV, new Item(101, 10 - i));
            now += 600;
            tick();
            assertEquals(i, quantity("bank.json"));
            assertEquals(10 - i, quantity("inventory.json"));
        }
        JsonObject last = saved("bank.json");
        itemEvent(InventoryID.BANK, new Item(101, 6));
        now += 600;
        tick();
        assertEquals(last, saved("bank.json"));
    }

    @Test
    public void maskHidesWorldAndNameAndChangesOnHop() throws Exception
    {
        mask = true;
        exportNow();
        JsonObject data = saved("character.json");
        String alias = data.get("account_name").getAsString();
        assertTrue(alias.startsWith("User"));
        assertFalse(data.toString().contains(playerName));
        assertEquals(0, data.get("world").getAsInt());
        assertEquals(0, data.getAsJsonArray("world_types").size());
        end(GameState.HOPPING);
        clientState = GameState.LOGGED_IN;
        exportNow();
        assertNotEquals(alias, saved("character.json").get("account_name").getAsString());
        mask = false;
        exportNow();
        assertEquals(playerName, saved("character.json").get("account_name").getAsString());
    }

    @Test
    public void autoLogoutFlushesLatestObservedItemsOnly() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        tick();
        itemEvent(InventoryID.INV, new Item(101, 4));
        itemEvent(InventoryID.INV, new Item(101, 7));
        update(InventoryID.INV);
        end(GameState.HOPPING);
        assertEquals(7, quantity("inventory.json"));
        clientState = GameState.LOGGED_IN;
        tick();
        assertEquals(0, saved("inventory.json").getAsJsonArray("items").size());
    }

    @Test
    public void autoRespectsPinDisabledSourcesAndModeSwitch() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        bankOpen = pinVisible = true;
        tick();
        itemEvent(InventoryID.BANK, new Item(101, 9));
        now += 6000;
        tick();
        Path bank = folder.getRoot().toPath().resolve("bank.json");
        assertFalse(Files.exists(bank));
        pinVisible = false;
        tick();
        assertEquals(9, quantity("bank.json"));
        itemEvent(InventoryID.BANK, new Item(101, 12));
        bankEnabled = false;
        tick();
        xpEvent(44);
        frequency = ExportFrequency.MANUAL;
        now += 6000;
        tick();
        end(GameState.LOGIN_SCREEN);
        assertEquals(9, quantity("bank.json"));
        assertEquals(0, savedXp());
    }

    @Test
    public void individualBankRequestOnOpenUsesOneReadAndKeepsThePair() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        optedIn = showOverview = bankOpen = true;
        update(InventoryID.BANK, new Item(101, 4));
        JsonObject pair = exportNow();
        bankOpen = false;
        tick();
        bankOpen = true;
        update(InventoryID.BANK, new Item(101, 7));
        plugin.requestFile("bank");
        int before = reads;
        assertEquals(pair, tick());
        assertEquals(before + 1, reads);
        assertEquals(7, quantity("bank.json"));
        assertTrue(row("holdings").get("changes_after_tick").getAsBoolean());
    }

    @Test
    public void fullExportConsumesPendingPouchChangeWithoutInvalidatingHoldings() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        optedIn = showOverview = bankOpen = pouchEnabled = true;
        tick();
        bits.put(VarbitID.RUNE_POUCH_TYPE_1, 1);
        bits.put(VarbitID.RUNE_POUCH_QUANTITY_1, 8);
        changed(VarbitID.RUNE_POUCH_TYPE_1, -1);
        plugin.requestFile("rune_pouch");
        JsonObject pair = exportNow();
        assertEquals(2, pouchReads);
        assertEquals("manual_panel", saved("rune_pouch.json").get("reason").getAsString());
        assertEquals(8, quantity("rune_pouch.json"));
        bits.put(VarbitID.RUNE_POUCH_QUANTITY_1, 7);
        changed(VarbitID.RUNE_POUCH_QUANTITY_1, -1);
        assertEquals(pair, tick());
        assertEquals(3, pouchReads);
        assertEquals(7, quantity("rune_pouch.json"));
        assertFalse(row("holdings").has("changes_after_tick"));
        assertEquals("observed", row("holdings").get("status").getAsString());
    }

    @Test
    public void autoReopenComparesBankToHoldingsEvenWithoutAContainerEvent() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        optedIn = showOverview = bankOpen = pouchEnabled = true;
        update(InventoryID.BANK, new Item(101, 4));
        JsonObject pair = exportNow();
        JsonObject manifest = saved("manifest.json");
        bankOpen = false;
        tick();
        bankOpen = true;
        update(InventoryID.BANK, new Item(101, 4));
        changed(VarbitID.RUNE_POUCH_QUANTITY_1, -1);
        tick();
        assertFalse(row("holdings").has("changes_after_tick"));
        assertEquals("observed", row("holdings").get("status").getAsString());

        bankOpen = false;
        tick();
        update(InventoryID.BANK, new Item(101, 9));
        bankOpen = true;
        assertEquals(pair, tick());
        assertEquals(manifest, saved("manifest.json"));
        assertEquals(9, quantity("bank.json"));
        assertEquals("partial", row("holdings").get("status").getAsString());
        assertTrue(row("holdings").get("changes_after_tick").getAsBoolean());

        assertNotEquals(pair, exportNow());
        assertEquals("observed", row("holdings").get("status").getAsString());
        assertFalse(row("holdings").has("changes_after_tick"));
    }

    @Test
    public void autoSourceSwitchInvalidatesThePairUntilFullCapture() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        optedIn = showOverview = bankOpen = true;
        update(InventoryID.BANK, new Item(101, 4));
        JsonObject pair = exportNow();
        bankEnabled = false;
        assertEquals(pair, tick());
        assertEquals("disabled", row("bank").get("status").getAsString());
        assertTrue(row("holdings").has("changes_after_tick"));
        bankEnabled = true;
        update(InventoryID.BANK, new Item(101, 9));
        assertEquals(pair, tick());
        assertEquals(9, quantity("bank.json"));
        assertTrue(row("holdings").get("changes_after_tick").getAsBoolean());
        exportNow();
        assertFalse(row("holdings").has("changes_after_tick"));
    }

    @Test
    public void manualCaptureSupersedesAutoQueueAndSurvivesLaterChanges() throws Exception
    {
        frequency = ExportFrequency.AUTOMATIC;
        optedIn = bankOpen = showOverview = true;
        tick();
        itemEvent(InventoryID.INV, new Item(101, 4));
        update(InventoryID.INV, new Item(101, 8));
        JsonObject pair = exportNow();
        assertNotNull(pair);
        now += 6000;
        assertEquals(pair, tick());
        assertEquals(8, quantity("inventory.json"));
        itemEvent(InventoryID.INV, new Item(101, 9));
        assertEquals(pair, tick());
        assertEquals(9, quantity("inventory.json"));
        assertTrue(row("holdings").get("changes_after_tick").getAsBoolean());
        exportNow();
        assertFalse(row("holdings").has("changes_after_tick"));
    }

    @Test
    public void explicitManualDoesNotExportOnLoginChangesOrLogout() throws Exception
    {
        assertEquals(ExportFrequency.MANUAL, frequency);
        optedIn = bankOpen = showOverview = farmingEnabled = exchangeEnabled = true;
        tick();
        itemEvent(InventoryID.BANK, new Item(101, 5));
        xpEvent(100);
        changed(-1, VarPlayerID.QP);
        offer(1, net.runelite.api.GrandExchangeOfferState.BUYING);
        now += TimeUnit.DAYS.toMillis(1);
        tick();
        end(GameState.LOGIN_SCREEN);
        drainPreview();
        assertEquals(0, reads);
        assertEquals(0, folder.getRoot().list().length);
    }

    @Test
    public void menuAndHealthRespectAccountAndFileBoundaries() throws Exception
    {
        List<String> requests = new java.util.ArrayList<>();
        CharacterStateExporterPanel[] view = new CharacterStateExporterPanel[1];
        CharacterStateExporterConfig config = new CharacterStateExporterConfig()
        {
            @Override public boolean exportBank() { return false; }
        };
        Path dir = folder.getRoot().toPath();
        SwingUtilities.invokeAndWait(() ->
        {
            view[0] = new CharacterStateExporterPanel(() -> fail("Unexpected full export"));
            view[0].installFileMenu(config, requests::add);
            view[0].setAccount("Example", dir);
            view[0].setSchedule("Manual only");
        });
        CharacterStateExporterPanel panel = view[0];
        javax.swing.JMenuItem[] inventory = new javax.swing.JMenuItem[1];
        SwingUtilities.invokeAndWait(() ->
        {
            var menu = panel.fileMenu(config, requests::add);
            int files = 0;
            for (var c : menu.getComponents())
            {
                if (!(c instanceof javax.swing.JMenuItem)) continue;
                files++;
                var item = (javax.swing.JMenuItem) c;
                if (item.getText().equals("Inventory")) inventory[0] = item;
                if (item.getText().equals("Bank") || item.getText().equals("Group storage"))
                    assertFalse(item.isEnabled());
            }
            assertEquals(13, files);
            inventory[0].doClick(0);
            assertEquals(List.of("inventory"), requests);
            panel.beginExport(Set.of("inventory", "equipment"));
            panel.markChecked("inventory");
            panel.finishExport();
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertTrue(label(panel, "Check file status").getToolTipText().contains("Equipment"));
            panel.beginExport(Set.of("inventory", "equipment"), Set.of("equipment"));
            panel.markExported("equipment");
            panel.finishExport();
        });
        SwingUtilities.invokeAndWait(() ->
        {
            assertTrue(label(panel, "Core files checked").isVisible());
            panel.setAccount("Other", dir.resolve("other"));
        });
        SwingUtilities.invokeAndWait(() ->
        {
            inventory[0].doClick(0);
            assertEquals(List.of("inventory"), requests);
            assertFalse(label(panel, "Core files checked").isVisible());
        });
    }

    @Test
    public void existingFilesGetManualRefreshHintUntilFirstRun() throws Exception
    {
        Path dir = folder.getRoot().toPath();
        Path old = Files.writeString(dir.resolve("bank.json"), "{\"plugin_version\":\"0.6.0\"}");
        sidebar.setAccount("Example", dir);
        tick();
        String hint = "Use Export All Data to refresh";
        SwingUtilities.invokeAndWait(() -> assertTrue(label(sidebar, hint).isVisible()));
        assertTrue(Files.readString(old).contains("0.6.0"));
        bankOpen = true;
        exportNow();
        SwingUtilities.invokeAndWait(() -> assertFalse(label(sidebar, hint).isVisible()));
    }

    @Test
    public void individualExportsKeepScheduleAndHoldingsIndependent() throws Exception
    {
        frequency = ExportFrequency.HOURLY;
        bankOpen = optedIn = showOverview = true;
        JsonObject capture = exportNow();
        JsonObject character = saved("character.json");
        now += 3500000;
        stat(42);
        update(InventoryID.INV, new Item(882, 4));
        plugin.requestFile("inventory");
        plugin.requestFile("inventory");
        plugin.requestFile("holdings");
        int before = reads;
        assertEquals(capture, tick());
        assertEquals(before + 1, reads);
        assertEquals(4, saved("inventory.json").getAsJsonArray("items").get(0).getAsJsonObject().get("quantity").getAsInt());
        assertEquals(character, saved("character.json"));
        assertEquals(capture.get("capture_id"), row("holdings").get("capture_id"));
        assertTrue(row("holdings").has("changes_after_tick"));
        now += 100000;
        assertNotEquals(capture, tick());
        assertEquals(42, savedXp());
    }

    @Test
    public void singleRequestCannotCrossLogoutOrEnableDisabledFile() throws Exception
    {
        bankEnabled = false;
        plugin.requestFile("bank");
        plugin.requestFile("unknown");
        tick();
        assertEquals(0, folder.getRoot().list().length);
        plugin.requestFile("character");
        end(GameState.HOPPING);
        clientState = GameState.LOGGED_IN;
        tick();
        assertEquals(0, folder.getRoot().list().length);
    }

    @Test
    public void scheduledBankRetainsFinalEventAndTimeWithoutRepublishingOnEveryChange() throws Exception
    {
        optedIn = showOverview = true;
        frequency = ExportFrequency.HOURLY;
        tick();
        bankOpen = true;
        itemEvent(InventoryID.BANK, new Item(101, 4));
        Item[] finalItems = {new Item(101, 7)};
        itemEvent(InventoryID.BANK, finalItems);
        java.time.Instant beforeClose = java.time.Instant.now();
        bankOpen = false;
        finalItems[0] = new Item(101, 99);
        itemEvent(InventoryID.BANK);
        now += frequency.intervalMillis - 1;
        assertNull(tick());
        Path dir = folder.getRoot().toPath();
        assertFalse(Files.exists(dir.resolve("bank.json")));
        now++;
        JsonObject bank = tick().getAsJsonObject("datasets").getAsJsonObject("bank");
        assertEquals("cached", bank.get("status").getAsString());
        assertEquals(7, bank.getAsJsonArray("items").get(0).getAsJsonObject().get("quantity").getAsInt());
        assertEquals(7, quantity("bank.json"));
        JsonObject file = saved("bank.json");
        assertEquals("scheduled", file.get("reason").getAsString());
        java.time.Instant changed = java.time.OffsetDateTime.parse(file.get("exported_at").getAsString()).toInstant();
        assertFalse(changed.isAfter(beforeClose));
        assertEquals(changed.toString(), bank.get("last_changed").getAsString());
        assertEquals("cached", row("bank").get("status").getAsString());
        now += frequency.intervalMillis;
        assertEquals(bank, tick().getAsJsonObject("datasets").getAsJsonObject("bank"));
        assertEquals(file, saved("bank.json"));
    }

    @Test
    public void scheduledTransferHandlesLoadingAndReopening() throws Exception
    {
        frequency = ExportFrequency.SIX_HOURS;
        bankOpen = optedIn = showOverview = true;
        update(InventoryID.BANK, new Item(101, 9));
        exportNow();
        itemEvent(InventoryID.BANK, new Item(101, 6));
        update(InventoryID.INV, new Item(101, 3));
        bankOpen = false;
        tick();
        bankOpen = true;
        ItemContainer source = sources.remove(InventoryID.BANK);
        now += frequency.intervalMillis;
        JsonObject cached = tick().getAsJsonObject("datasets").getAsJsonObject("bank");
        assertEquals("cached", cached.get("status").getAsString());
        assertEquals(6, quantity("bank.json"));
        assertEquals(3, quantity("inventory.json"));
        sources.put(InventoryID.BANK, source);
        JsonObject fresh = exportNow().getAsJsonObject("datasets").getAsJsonObject("bank");
        assertEquals("observed", fresh.get("status").getAsString());
        assertEquals(cached.get("last_changed"), fresh.get("last_changed"));
        bankOpen = false;
        now += frequency.intervalMillis;
        JsonObject closed = tick().getAsJsonObject("datasets").getAsJsonObject("bank");
        assertEquals(fresh.get("last_observed"), closed.get("last_observed"));
        assertEquals(fresh.get("last_changed"), closed.get("last_changed"));
    }

    @Test
    public void scheduledBankReadsOnOpenWithoutApiAndSkipsPin() throws Exception
    {
        frequency = ExportFrequency.THREE_HOURS;
        bankOpen = pinVisible = true;
        itemEvent(InventoryID.BANK, new Item(101, 1));
        tick();
        now += frequency.intervalMillis;
        tick();
        assertFalse(Files.exists(folder.getRoot().toPath().resolve("bank.json")));
        pinVisible = false;
        update(InventoryID.BANK, new Item(101, 8));
        tick();
        bankOpen = false;
        now += frequency.intervalMillis;
        tick();
        assertEquals(8, quantity("bank.json"));
    }

    @Test
    public void scheduledBankDropsUnpublishedReadingsOnDisableModeChangeAndHop() throws Exception
    {
        frequency = ExportFrequency.SIX_HOURS;
        optedIn = true;
        for (int reset = 0; reset < 3; reset++)
        {
            bankOpen = true;
            tick();
            itemEvent(InventoryID.BANK, new Item(101, 3));
            bankOpen = false;
            if (reset == 0) bankEnabled = false;
            if (reset == 1) frequency = ExportFrequency.MANUAL;
            if (reset == 2)
            {
                end(GameState.HOPPING);
                clientState = GameState.LOGGED_IN;
            }
            tick();
            bankEnabled = true;
            frequency = ExportFrequency.SIX_HOURS;
            tick();
            now += frequency.intervalMillis;
            JsonObject bank = tick().getAsJsonObject("datasets").getAsJsonObject("bank");
            assertEquals("unknown", bank.get("status").getAsString());
            assertFalse(Files.exists(folder.getRoot().toPath().resolve("bank.json")));
        }
    }

    @Test
    public void hourlyRunsOnceAfterFullIntervalAndManualRestartsIt() throws Exception
    {
        optedIn = showOverview = profileEnabled = true;
        frequency = ExportFrequency.HOURLY;
        tick();
        now += 3599999;
        assertNull(tick());
        now++;
        JsonObject first = tick();
        assertEquals("scheduled", saved("character.json").get("reason").getAsString());
        assertEquals("scheduled", saved("slayer_profile.json").get("reason").getAsString());
        assertEquals(first, tick());
        now += 3500000;
        stat(31);
        JsonObject manual = exportNow();
        assertNotEquals(first, manual);
        now += 100000;
        stat(32);
        assertEquals(manual, tick());
        assertEquals(31, savedXp());
        now += 3500000;
        assertNotEquals(manual, tick());
        assertEquals(32, savedXp());
        frequency = ExportFrequency.MANUAL;
        tick();
        now += 7200000;
        stat(33);
        tick();
        assertEquals(32, savedXp());
    }

    @Test
    public void newLoginDoesNotReplayMissedExports() throws Exception
    {
        optedIn = true;
        frequency = ExportFrequency.HOURLY;
        tick();
        end(GameState.HOPPING);
        now += TimeUnit.HOURS.toMillis(2);
        clientState = GameState.LOGGED_IN;
        assertNull(tick());
        now += TimeUnit.HOURS.toMillis(1);
        assertNotNull(tick());
    }

    @Test
    public void longerSchedulesAndAccountChangesStartFresh() throws Exception
    {
        ExportSchedule timer = new ExportSchedule();
        for (ExportFrequency mode : new ExportFrequency[]{ExportFrequency.THREE_HOURS, ExportFrequency.SIX_HOURS})
        {
            long interval = TimeUnit.HOURS.toMillis(mode == ExportFrequency.THREE_HOURS ? 3 : 6);
            timer.configure("One", mode, now);
            assertFalse(timer.due(now + interval - 1));
            assertTrue(timer.due(now + interval));
            timer.configure("Two", mode, now + interval);
            assertFalse(timer.due(now + interval));
        }
    }

    @Test
    public void logoutDoesNotRefreshPreviouslyPublishedData() throws Exception
    {
        showOverview = optedIn = true;
        stat(100);
        JsonObject first = exportNow();
        stat(200);
        update(InventoryID.INV, new Item(882, 10));
        tick();
        end(GameState.LOGIN_SCREEN);
        assertEquals(first, saved("holdings.json"));
        assertEquals(100, savedXp());
        assertTrue(saved(AccountOverview.FILE).get("login_ended").getAsBoolean());
    }
}
