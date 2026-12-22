package com.shortestclue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.ClueScrollService;
import net.runelite.client.plugins.cluescrolls.clues.ClueScroll;

@PluginDescriptor(
	name = "Shortest Clue",
	description = "Integrates with Shortest Path to find and display the shortest path to your current clue scroll location.",
	tags = {"clue", "path"}
)
@PluginDependency(ClueScrollPlugin.class)
public class ShortestCluePlugin extends Plugin
{
	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ShortestCluePlugin.class);

	@Inject
	private Client client;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private ClueScrollService clueService;

	@Inject
	private ShortestClueConfig config;

	@Inject
	private ShortestPathClient shortestPath;

	/** A clue forced by the local debug plugin; null outside development. */
	private volatile ClueScroll clueOverride;

	private Set<WorldPoint> currentDests;

	private List<Set<Integer>> currentRequiredItems = List.of();

	/** The last clue whose destinations failed to resolve, so the failure is logged once, not every tick. */
	private ClueScroll lastFailedClue;

	@Provides
	ShortestClueConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ShortestClueConfig.class);
	}

	public ShortestCluePlugin() {
		super();
		this.currentDests = new HashSet<>();
	}

	/**
	 * Treats {@code clue} as the active clue instead of the one the clue scroll
	 * plugin reports. Used by the local debug plugin; pass null to stop.
	 */
	public void setClueOverride(ClueScroll clue)
	{
		this.clueOverride = clue;
	}

	@Override
	protected void shutDown()
	{
		clearPathIfOurs();
	}

	@Subscribe
	public void onGameTick(final GameTick event)
	{
		ClueScroll clue = this.clueOverride != null ? this.clueOverride : clueService.getClue();
		if (clue == null)
		{
			if (config.clearPathOnClueLost())
			{
				clearPathIfOurs();
			}
			return;
		}

		final Set<WorldPoint> newDests;
		try
		{
			newDests = ClueDestinations.forClue(clue, clueScrollPlugin());
			this.lastFailedClue = null;
		}
		catch (Exception e)
		{
			if (clue != this.lastFailedClue)
			{
				this.lastFailedClue = clue;
				log.warn("Failed to resolve clue destinations for {}", clue.getClass().getSimpleName(), e);
			}
			// The path on screen belongs to an earlier clue
			clearPathIfOurs();
			return;
		}

		if (newDests.isEmpty())
		{
			// A clue with no known location doesn't keep the last clue's path up
			clearPathIfOurs();
			return;
		}

		List<Set<Integer>> requiredItems = requiredItems(clue);
		if (!newDests.equals(this.currentDests) || !requiredItems.equals(this.currentRequiredItems))
		{
			pathTo(newDests, requiredItems);
		}
	}

	private List<Set<Integer>> requiredItems(ClueScroll clue)
	{
		List<Set<Integer>> items = new ArrayList<>();
		// A digging dog following the player does the spade's job
		if (config.requireItems() && clue.isRequiresSpade() && !DiggingDogs.canDig(client.getFollower()))
		{
			// Any spade can dig, including the Eastfloor spade from the 2023 Easter event
			items.add(Set.of(ItemID.SPADE, ItemID.EASTER23_SPADE));
		}
		return items;
	}

	private void clearPathIfOurs()
	{
		if (this.currentDests.isEmpty())
		{
			return;
		}
		this.currentDests.clear();
		shortestPath.clearPath();
	}

	private void pathTo(Set<WorldPoint> targets, List<Set<Integer>> requiredItems)
	{
		if (client.getLocalPlayer() == null || targets == null || targets.isEmpty())
		{
			return;
		}

		this.currentDests = new HashSet<>(targets);
		this.currentRequiredItems = List.copyOf(requiredItems);
		shortestPath.requestPath(client.getLocalPlayer().getWorldLocation(), targets, requiredItems,
			ClueDestinations.requiresWilderness(targets));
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
