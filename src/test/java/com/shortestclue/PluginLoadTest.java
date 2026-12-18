package com.shortestclue;

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.util.Modules;
import java.awt.Component;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.client.RuneLite;
import net.runelite.client.RuneLiteModule;
import net.runelite.client.RuntimeConfig;
import net.runelite.client.RuntimeConfigLoader;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import okhttp3.OkHttpClient;
import org.junit.Test;
import org.mockito.Mockito;

/**
 * Loads the plugin through RuneLite's own PluginManager, the way the client does, so a plugin that RuneLite
 * can't create fails here instead of only in game. Set up like RuneLite's PluginManagerTest.
 */
public class PluginLoadTest
{
	@Test
	public void loadsAlongsideTheClueScrollPlugin() throws Exception
	{
		Client client = (Client) mock(Component.class, Mockito.withSettings().extraInterfaces(Client.class));
		ConfigManager configManager = mock(ConfigManager.class);
		when(configManager.getConfig(any(Class.class))).thenAnswer(a -> mock((Class<?>) a.getArgument(0)));

		RuntimeConfigLoader configLoader = mock(RuntimeConfigLoader.class);
		when(configLoader.get()).thenReturn(mock(RuntimeConfig.class));

		OkHttpClient okHttpClient = new OkHttpClient.Builder()
			.addInterceptor(chain ->
			{
				throw new RuntimeException("no network in plugin load test");
			})
			.build();

		Injector injector = Guice.createInjector(Modules
			.override(new RuneLiteModule(okHttpClient, () -> null, configLoader, true, false, false,
				RuneLite.DEFAULT_SESSION_FILE, null, null, false, false))
			.with(binder ->
			{
				binder.bind(Client.class).toInstance(client);
				binder.bind(ConfigManager.class).toInstance(configManager);
			}));
		RuneLite.setInjector(injector);

		PluginManager pluginManager = injector.getInstance(PluginManager.class);
		// The client loads its built-in plugins first, then hub and side-loaded ones
		pluginManager.loadCorePlugins();
		assertTrue("Clue Scroll plugin did not load",
			pluginManager.getPlugins().stream().anyMatch(ClueScrollPlugin.class::isInstance));

		// loadPlugins logs and skips a plugin it can't create, so check what it returns
		List<Plugin> loaded = pluginManager.loadPlugins(List.of(ShortestCluePlugin.class), null);
		assertTrue("Shortest Clue did not load; see the 'Error instantiating plugin' log above",
			loaded.stream().anyMatch(ShortestCluePlugin.class::isInstance));
	}
}
