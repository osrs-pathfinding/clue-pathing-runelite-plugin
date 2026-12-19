package com.shortestclue;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.clues.ClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.CrypticClue;
import net.runelite.client.plugins.cluescrolls.clues.FaloTheBardClue;
import net.runelite.client.plugins.cluescrolls.clues.LocationsClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.SkillChallengeClue;
import net.runelite.client.ui.overlay.components.PanelComponent;
import org.junit.Test;

public class ClueDestinationsTest
{
	private static ClueScroll clueAt(WorldPoint location)
	{
		return CrypticClue.builder().text("test clue").location(location).build();
	}

	@Test
	public void unmappedLocationIsUsedAsIs()
	{
		WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);
		assertEquals(Set.of(lumbridge), ClueDestinations.forClue(clueAt(lumbridge), null));
	}

	@Test
	public void clueWithoutLocationHasNoDestinations()
	{
		ClueScroll clue = CrypticClue.builder().text("test clue").build();
		assertTrue(ClueDestinations.forClue(clue, null).isEmpty());
	}

	@Test
	public void everyRemapIsApplied()
	{
		for (Map.Entry<WorldPoint, WorldPoint> remap : ClueDestinations.REMAPPED_DESTINATIONS.entrySet())
		{
			assertEquals("remap of " + remap.getKey(),
				Set.of(remap.getValue()), ClueDestinations.forClue(clueAt(remap.getKey()), null));
		}
	}

	@Test
	public void remapsDoNotChain()
	{
		// forClue applies a single lookup, so a remap target must not itself be remapped.
		for (WorldPoint target : ClueDestinations.REMAPPED_DESTINATIONS.values())
		{
			assertFalse("remap target " + target + " is itself remapped",
				ClueDestinations.REMAPPED_DESTINATIONS.containsKey(target));
		}
	}

	@Test
	public void remapsChangeTheTile()
	{
		for (Map.Entry<WorldPoint, WorldPoint> remap : ClueDestinations.REMAPPED_DESTINATIONS.entrySet())
		{
			assertNotEquals("remap of " + remap.getKey() + " does nothing", remap.getKey(), remap.getValue());
		}
	}

	@Test
	public void remapsAreForTilesRuneLiteStillReports()
	{
		// When RuneLite fixes a clue's tile upstream, our remap stops applying and should be removed
		Set<WorldPoint> reported = RuneLiteClueLocations.all();
		for (WorldPoint from : ClueDestinations.REMAPPED_DESTINATIONS.keySet())
		{
			assertTrue("no RuneLite clue reports " + from + "; is the remap still needed?", reported.contains(from));
		}
	}

	@Test
	public void wildernessOnlyTargetsAreClueDestinations()
	{
		Set<WorldPoint> destinations = new HashSet<>(RuneLiteClueLocations.all());
		destinations.addAll(ClueDestinations.REMAPPED_DESTINATIONS.values());
		for (WorldPoint target : ClueDestinations.WILDERNESS_REQUIRED_TARGETS)
		{
			assertTrue("no clue goes to wilderness-only target " + target, destinations.contains(target));
		}
	}

	@Test
	public void multiLocationClueGivesEveryRemappedLocation()
	{
		WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);
		WorldPoint heckelFunch = new WorldPoint(2490, 3488, 0);
		ClueScroll clue = new MultiLocationClue(lumbridge, heckelFunch, null);
		assertEquals(Set.of(lumbridge, new WorldPoint(2490, 3488, 1)), ClueDestinations.forClue(clue, null));
	}

	@Test
	public void faloTheBardGoesToFalo()
	{
		for (FaloTheBardClue clue : allClues(FaloTheBardClue.class))
		{
			assertTrue(ClueDestinations.forClue(clue, null).contains(ClueDestinations.FALO_THE_BARD_LOCATION));
		}
	}

	@Test
	public void skillChallengeGoesToItsNpc()
	{
		List<SkillChallengeClue> clues = allClues(SkillChallengeClue.class);
		assertFalse(clues.isEmpty());
		for (SkillChallengeClue clue : clues)
		{
			WorldPoint expected = "Sherlock".equals(clue.getNpcs(null)[0])
				? ClueDestinations.SHERLOCK_LOCATION
				: ClueDestinations.CHARLIE_THE_TRAMP_LOCATION;
			assertTrue(clue.getChallenge(), ClueDestinations.forClue(clue, null).contains(expected));
		}
	}

	@Test
	public void wildernessIsRequiredOnlyForListedTargets()
	{
		WorldPoint lumbridge = new WorldPoint(3222, 3218, 0);
		WorldPoint abyssCentre = new WorldPoint(3039, 4834, 0);
		assertFalse(ClueDestinations.requiresWilderness(Set.of(lumbridge)));
		assertTrue(ClueDestinations.requiresWilderness(Set.of(abyssCentre)));
		assertTrue(ClueDestinations.requiresWilderness(Set.of(lumbridge, abyssCentre)));
	}

	@Test
	public void wildernessCheckSeesRemappedDestinations()
	{
		// Iban's temple is remapped to plane 1, which is the tile listed as wilderness-only.
		Set<WorldPoint> dests = ClueDestinations.forClue(clueAt(new WorldPoint(2011, 4712, 0)), null);
		assertTrue(ClueDestinations.requiresWilderness(dests));
	}

	@SuppressWarnings("unchecked")
	private static <T> List<T> allClues(Class<T> type)
	{
		try
		{
			Field field = type.getDeclaredField("CLUES");
			field.setAccessible(true);
			return (List<T>) field.get(null);
		}
		catch (ReflectiveOperationException e)
		{
			throw new AssertionError(e);
		}
	}

	private static class MultiLocationClue extends ClueScroll implements LocationsClueScroll
	{
		private final WorldPoint[] locations;

		MultiLocationClue(WorldPoint... locations)
		{
			this.locations = locations;
		}

		@Override
		public WorldPoint[] getLocations(ClueScrollPlugin plugin)
		{
			return this.locations;
		}

		@Override
		public void reset()
		{
		}

		@Override
		public void makeOverlayHint(PanelComponent panelComponent, ClueScrollPlugin plugin)
		{
		}

		@Override
		public void makeWorldOverlayHint(Graphics2D graphics, ClueScrollPlugin plugin)
		{
		}
	}
}
