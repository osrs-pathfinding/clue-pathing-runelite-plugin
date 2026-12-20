package com.shortestclue.debug;

import com.google.inject.Provides;
import com.shortestclue.ClueDestinations;
import com.shortestclue.ShortestCluePlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.ClueScrollService;
import net.runelite.client.plugins.cluescrolls.clues.ClueScroll;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapOverlay;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.ImageUtil;

/**
 * Debug tools for local Shortest Clue development: a clue picker sidebar panel
 * that forces any clue to be treated as the active one, tier-coloured world map
 * icons for the filtered clues, and map markers at the active clue's destinations.
 * Only loaded by {@code ShortestCluePluginTest}; it is not shipped to the Plugin Hub.
 */
@PluginDescriptor(
	name = "Shortest Clue Debug",
	description = "Debug views for local Shortest Clue development",
	enabledByDefault = false
)
@PluginDependency(ClueScrollPlugin.class)
public class ShortestClueDebugPlugin extends Plugin
{
	/** The sidebar icon, next to this class in the test resources: a 16x16 clue scroll with Shortest Path's marker. */
	static final String PANEL_ICON = "panel_icon.png";

	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ShortestClueDebugPlugin.class);

	@Inject private Client client;
	@Inject private ShortestClueDebugConfig config;
	@Inject private PluginManager pluginManager;
	@Inject private ClueScrollService clueService;
	@Inject private ClientToolbar clientToolbar;
	@Inject private ClientThread clientThread;
	@Inject private ItemManager itemManager;
	@Inject private WorldMapPointManager worldMapPointManager;
	@Inject private OverlayManager overlayManager;
	@Inject private WorldMapOverlay worldMapOverlay;
	@Inject private MouseManager mouseManager;

	private volatile ClueScroll fakeClue;
	private NavigationButton navButton;
	private CluePickerPanel cluePanel;
	private ClueMapOverlay clueMapOverlay;
	private volatile boolean running;

	private volatile List<CluePickerPanel.ClueEntry> visibleEntries = new ArrayList<>();

	@Provides
	ShortestClueDebugConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ShortestClueDebugConfig.class);
	}

	@Override
	protected void startUp()
	{
		this.running = true;
		installPanel();
		updateMapOverlay();
	}

	@Override
	protected void shutDown()
	{
		this.running = false;
		setFakeClue(null);
		if (this.navButton != null)
		{
			this.clientToolbar.removeNavigation(this.navButton);
			this.navButton = null;
		}
		this.cluePanel = null;
		worldMapPointManager.removeIf(FakeClueWorldMapPoint.class::isInstance);
		removeMapOverlay();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (ShortestClueDebugConfig.GROUP.equals(event.getGroup()) && "showDebugMapIcons".equals(event.getKey()))
		{
			updateMapOverlay();
		}
	}

	@Subscribe
	public void onPluginChanged(PluginChanged event)
	{
		// Shortest Clue may start after this plugin; hand it the forced clue again.
		if (event.getPlugin() instanceof ShortestCluePlugin && event.isLoaded())
		{
			((ShortestCluePlugin) event.getPlugin()).setClueOverride(this.fakeClue);
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		ClueScroll clue = this.fakeClue != null ? this.fakeClue : clueService.getClue();
		updateFakeClueMapPoints(clue);
	}

	private void installPanel()
	{
		// Resolving clue destinations reads varbits and must happen on the client
		// thread, then the Swing panel is built back on the EDT.
		this.clientThread.invoke(() ->
		{
			final List<CluePickerPanel.ClueEntry> entries = ClueDebugInfo.buildClueEntries(clueScrollPlugin(),
				clue -> ClueDestinations.forClue(clue, clueScrollPlugin()));
			SwingUtilities.invokeLater(() ->
			{
				if (!this.running || this.navButton != null)
				{
					return;
				}

				this.cluePanel = new CluePickerPanel(entries, this::setFakeClue, () -> setFakeClue(null), this::onPanelFilterChange);
				this.navButton = NavigationButton.builder()
					.icon(ImageUtil.loadImageResource(ShortestClueDebugPlugin.class, PANEL_ICON))
					.tooltip("Shortest Clue debug")
					.panel(this.cluePanel)
					.priority(100)
					.build();
				this.clientToolbar.addNavigation(this.navButton);
			});
		});
	}

	void setFakeClue(ClueScroll clue)
	{
		this.fakeClue = clue;
		pluginManager.getPlugins().stream()
			.filter(ShortestCluePlugin.class::isInstance)
			.map(ShortestCluePlugin.class::cast)
			.forEach(plugin -> plugin.setClueOverride(clue));
		if (this.cluePanel != null)
		{
			final CluePickerPanel panel = this.cluePanel;
			SwingUtilities.invokeLater(() -> panel.setFakeClue(clue));
		}
	}

	ClueScroll getFakeClue()
	{
		return this.fakeClue;
	}

	List<CluePickerPanel.ClueEntry> getVisibleEntries()
	{
		return this.visibleEntries;
	}

	private void onPanelFilterChange(List<CluePickerPanel.ClueEntry> entries)
	{
		this.visibleEntries = new ArrayList<>(entries);
	}

	private void updateMapOverlay()
	{
		if (config.showDebugMapIcons() && this.running)
		{
			if (this.clueMapOverlay == null)
			{
				this.clueMapOverlay = new ClueMapOverlay(this, client, worldMapOverlay);
				overlayManager.add(this.clueMapOverlay);
				mouseManager.registerMouseListener(this.clueMapOverlay);
			}
		}
		else
		{
			removeMapOverlay();
		}
	}

	private void removeMapOverlay()
	{
		if (this.clueMapOverlay != null)
		{
			overlayManager.remove(this.clueMapOverlay);
			mouseManager.unregisterMouseListener(this.clueMapOverlay);
			this.clueMapOverlay = null;
		}
	}

	private void updateFakeClueMapPoints(ClueScroll clue)
	{
		worldMapPointManager.removeIf(FakeClueWorldMapPoint.class::isInstance);
		if (clue == null)
		{
			return;
		}

		final Set<WorldPoint> dests;
		try
		{
			dests = ClueDestinations.forClue(clue, clueScrollPlugin());
		}
		catch (Exception e)
		{
			log.warn("Failed to resolve destinations for clue {}", clue.getClass().getSimpleName(), e);
			return;
		}
		if (dests.isEmpty())
		{
			return;
		}

		String tooltip = ClueDebugInfo.describeClue(clue, dests, clueScrollPlugin());
		for (WorldPoint dest : dests)
		{
			worldMapPointManager.add(new FakeClueWorldMapPoint(dest,
				ClueIcons.fakeClueIcon(itemManager), ClueIcons.clueScrollIcon(itemManager), tooltip));
		}
	}

	/**
	 * The built-in Clue Scroll plugin, looked up when needed: a side-loaded plugin is created
	 * before the built-in plugins' config is bound, so it can't be injected.
	 */
	private ClueScrollPlugin clueScrollPlugin()
	{
		return pluginManager.getPlugins().stream()
			.filter(ClueScrollPlugin.class::isInstance)
			.map(ClueScrollPlugin.class::cast)
			.findFirst()
			.orElseThrow(() -> new IllegalStateException("Clue Scroll plugin is not loaded"));
	}
}
