package com.shortestclue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.cluescrolls.clues.AnagramClue;
import net.runelite.client.plugins.cluescrolls.clues.BeginnerMapClue;
import net.runelite.client.plugins.cluescrolls.clues.CipherClue;
import net.runelite.client.plugins.cluescrolls.clues.CoordinateClue;
import net.runelite.client.plugins.cluescrolls.clues.CrypticClue;
import net.runelite.client.plugins.cluescrolls.clues.EmoteClue;
import net.runelite.client.plugins.cluescrolls.clues.FairyRingClue;
import net.runelite.client.plugins.cluescrolls.clues.LocationClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.LocationsClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.MapClue;
import net.runelite.client.plugins.cluescrolls.clues.MusicClue;
import net.runelite.client.plugins.cluescrolls.clues.SkillChallengeClue;

/**
 * Every tile that RuneLite's Clue Scroll plugin reports for a clue step, read from its own clue lists.
 */
final class RuneLiteClueLocations
{
	private static final List<Class<?>> CLUE_TYPES = List.of(
		AnagramClue.class, BeginnerMapClue.class, CipherClue.class, CoordinateClue.class, CrypticClue.class,
		EmoteClue.class, FairyRingClue.class, MapClue.class, MusicClue.class, SkillChallengeClue.class);

	private RuneLiteClueLocations()
	{
	}

	static Set<WorldPoint> all()
	{
		return labelled().keySet();
	}

	/** Every reported tile, with a short description of a clue that goes there. */
	static Map<WorldPoint, String> labelled()
	{
		Map<WorldPoint, String> locations = new HashMap<>();
		for (Class<?> type : CLUE_TYPES)
		{
			for (Field field : type.getDeclaredFields())
			{
				if (Modifier.isStatic(field.getModifiers()))
				{
					field.setAccessible(true);
					try
					{
						addFrom(field.get(null), locations);
					}
					catch (IllegalAccessException e)
					{
						throw new AssertionError(e);
					}
				}
			}
		}
		return locations;
	}

	private static void addFrom(Object value, Map<WorldPoint, String> locations)
	{
		if (value instanceof Map)
		{
			((Map<?, ?>) value).values().forEach(clue -> addClue(clue, locations));
			// CoordinateClue keeps its clues keyed by their dig tile
			for (Object key : ((Map<?, ?>) value).keySet())
			{
				if (key instanceof WorldPoint)
				{
					CoordinateClue clue = CoordinateClue.forLocation((WorldPoint) key);
					locations.putIfAbsent((WorldPoint) key, clue != null ? label(clue) : "Coordinate");
				}
			}
		}
		else if (value instanceof Collection)
		{
			((Collection<?>) value).forEach(clue -> addClue(clue, locations));
		}
		else if (value != null && value.getClass().isArray() && !value.getClass().getComponentType().isPrimitive())
		{
			for (Object clue : (Object[]) value)
			{
				addClue(clue, locations);
			}
		}
		else
		{
			addClue(value, locations);
		}
	}

	private static void addClue(Object clue, Map<WorldPoint, String> locations)
	{
		try
		{
			if (clue instanceof LocationsClueScroll)
			{
				for (WorldPoint location : ((LocationsClueScroll) clue).getLocations(null))
				{
					if (location != null)
					{
						locations.putIfAbsent(location, label(clue));
					}
				}
			}
			else if (clue instanceof LocationClueScroll)
			{
				WorldPoint location = ((LocationClueScroll) clue).getLocation(null);
				if (location != null)
				{
					locations.putIfAbsent(location, label(clue));
				}
			}
		}
		catch (RuntimeException e)
		{
			// A few clues read game state through the Clue Scroll plugin to choose their tile
		}
	}

	/** The clue's type and, when it has one, the start of its text: "Cryptic: Search the crates in...". */
	private static String label(Object clue)
	{
		String type = clue.getClass().getSimpleName().replaceFirst("Clue$", "");
		String text = describe(clue);
		if (text == null)
		{
			return type;
		}
		String oneLine = text.replaceAll("\\s+", " ").trim();
		return type + ": " + (oneLine.length() > 70 ? oneLine.substring(0, 70) + "..." : oneLine);
	}

	private static String describe(Object clue)
	{
		for (String getter : new String[] {"getText", "getDirections", "getSong"})
		{
			try
			{
				Object value = clue.getClass().getMethod(getter).invoke(clue);
				if (value instanceof String)
				{
					return (String) value;
				}
			}
			catch (ReflectiveOperationException e)
			{
				// This clue type doesn't have it
			}
		}
		// AnagramClue keeps its text in a field without a getter
		for (Class<?> type = clue.getClass(); type != null; type = type.getSuperclass())
		{
			try
			{
				Field field = type.getDeclaredField("text");
				field.setAccessible(true);
				Object value = field.get(clue);
				if (value instanceof String)
				{
					return (String) value;
				}
			}
			catch (ReflectiveOperationException e)
			{
				// Not on this class
			}
		}
		return null;
	}
}
