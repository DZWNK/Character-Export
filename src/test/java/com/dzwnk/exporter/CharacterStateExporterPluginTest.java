package com.dzwnk.exporter;

import com.google.inject.Injector;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.UUID;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.events.GameStateChanged;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.externalplugins.ExternalPluginManager;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;

// Only the development jar includes this entry point. No character or authentication data in the probe.
public class CharacterStateExporterPluginTest
{
    private static final String ACCOUNT_PANEL = "net.runelite.client.plugins.jagexauth.JagexAuthPanel";

    // Only check visibility. Do not inspect text, account names or login controls.
    private static boolean accountPanelVisible(Component component)
    {
        if (!component.isShowing())
        {
            return false;
        }
        if (component.getClass().getName().equals(ACCOUNT_PANEL))
        {
            return true;
        }
        if (component instanceof Container)
        {
            for (Component child : ((Container) component).getComponents())
            {
                if (accountPanelVisible(child))
                {
                    return true;
                }
            }
        }
        return false;
    }

    private static synchronized void signal(String event)
    {
        try
        {
            Files.writeString(Path.of("probe.log"), Instant.now() + " " + event + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        catch (IOException e)
        {
            throw new IllegalStateException("Cannot write developer status", e);
        }
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged event)
    {
        signal("STATE " + event.getGameState());
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception
    {
        String run = System.getProperty("character.export.run");
        if (run != null)
        {
            Path root = Path.of("").toAbsolutePath().getParent().getParent();
            if (!root.resolve("home/.runelite").equals(RuneLite.RUNELITE_DIR.toPath().toAbsolutePath().normalize())
                || !Path.of("").toAbsolutePath().getFileName().toString().equals(UUID.fromString(run).toString()))
            {
                throw new IllegalStateException("Developer home does not match the run folder");
            }
            signal("START " + run + " " + CharacterStateExporterPlugin.PLUGIN_VERSION);
        }
        ExternalPluginManager.loadBuiltin(CharacterStateExporterPlugin.class);
        RuneLite.main(args);
        if (run == null)
        {
            return;
        }
        Injector injector = RuneLite.getInjector();
        PluginManager manager = injector.getInstance(PluginManager.class);
        boolean active = manager.getPlugins().stream()
            .anyMatch(p -> p instanceof CharacterStateExporterPlugin && manager.isPluginActive(p));
        signal(active ? "ACTIVE" : "INACTIVE");
        SwingUtilities.invokeLater(() ->
        {
            // The built-in Jagex Accounts tab is registered under the panel class name.
            injector.getInstance(ClientToolbar.class).openPanel(NavigationButton.builder().id(ACCOUNT_PANEL).build());
            SwingUtilities.invokeLater(() ->
            {
                for (Frame frame : Frame.getFrames())
                {
                    if (accountPanelVisible(frame))
                    {
                        signal("ACCOUNT_PANEL_VISIBLE");
                        return;
                    }
                }
                signal("ACCOUNT_PANEL_MANUAL");
            });
        });
        injector.getInstance(EventBus.class).register(new CharacterStateExporterPluginTest());
        injector.getInstance(ClientThread.class).invokeLater(() ->
        {
            Client client = injector.getInstance(Client.class);
            if (client.isClientThread())
            {
                signal("CLIENT_THREAD");
                signal("STATE " + client.getGameState());
            }
        });
    }
}
