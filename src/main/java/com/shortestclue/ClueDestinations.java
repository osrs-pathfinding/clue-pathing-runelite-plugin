package com.shortestclue;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.clues.ClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.FaloTheBardClue;
import net.runelite.client.plugins.cluescrolls.clues.LocationClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.LocationsClueScroll;
import net.runelite.client.plugins.cluescrolls.clues.SkillChallengeClue;

/**
 * Works out where a clue step sends the player, and holds the corrections that
 * the builtin clue plugin's locations need before Shortest Path can use them.
 * Has no RuneLite event or UI code, so it can be unit tested directly.
 */
public final class ClueDestinations
{
	/**
	 * Clue steps that are only reachable through the Wilderness, so their path is
	 * allowed to ignore the user's {@code avoidWilderness} setting. The clue
	 * destination is mandatory, so there is no non-wilderness alternative.
	 */
	static final Set<WorldPoint> WILDERNESS_REQUIRED_TARGETS = Set.of(
		new WorldPoint(2288, 4702, 0), // Cryptic: Kill the King Black Dragon (#25)
		new WorldPoint(2205, 4838, 0), // Emote: Flap at the death altar (#19)
		new WorldPoint(2011, 4712, 1), // Emote: Blow at Iban's temple (#34), currently only reachable via Abyss -> death altar -> portal
		new WorldPoint(2271, 4680, 0), // Emote: Dance in the King Black Dragon's lair
		new WorldPoint(3039, 4834, 0), // Anagram: Dark Mage, centre of the Abyss
		new WorldPoint(3049, 4839, 0), // Cryptic: Dig next to the law rift in the Abyss
		new WorldPoint(1863, 4639, 0)  // Cryptic: Thorgel, a dwarf approaching death (reachable via death altar portal)
	);

	/**
	 * Certain clues report a destination that differs from the walkable tile, so their
	 * destination is remapped before pathing (see https://github.com/runelite/runelite/pull/19302).
	 */
	static final Map<WorldPoint, WorldPoint> REMAPPED_DESTINATIONS = Map.ofEntries(
		// Heckel Funch, same tile but on plane 1
		Map.entry(new WorldPoint(2490, 3488, 0), new WorldPoint(2490, 3488, 1)),
		// Ambassador Spanfipple, first floor of the White Knights' Castle (OSRS Wiki map: 2983, 3337, plane 1)
		Map.entry(new WorldPoint(2979, 3340, 0), new WorldPoint(2983, 3337, 1)),
		// Iban's temple (#34) same tile but on plane 1
		Map.entry(new WorldPoint(2011, 4712, 0), new WorldPoint(2011, 4712, 1)),
		// Sir Vyvin (Surviving.), second floor of Falador castle (runelite/runelite#20517)
		Map.entry(new WorldPoint(2983, 3338, 0), new WorldPoint(2983, 3338, 2)),
		// Soar Leader Pitri (BXJA UNJMNA YRCAR), top of the Hunter Guild
		Map.entry(new WorldPoint(1559, 3045, 0), new WorldPoint(1558, 3046, 2)),
		// Bolkoy (BY LOOK), up the ladder in the Tree Gnome Village
		Map.entry(new WorldPoint(2526, 3162, 0), new WorldPoint(2529, 3162, 1)),
		// Eohric (HEORIC), top floor of Burthorpe Castle
		Map.entry(new WorldPoint(2897, 3565, 0), new WorldPoint(2900, 3565, 1)),
		// Wizard Traiborn (XJABSE USBJCPSO), first floor of the Wizards' Tower
		Map.entry(new WorldPoint(3112, 3162, 0), new WorldPoint(3112, 3162, 1)),
		// Donovan the Family Handyman, first floor of Sinclair Mansion
		Map.entry(new WorldPoint(2737, 3580, 0), new WorldPoint(2743, 3578, 1)),
		// Kamfreena, top floor of the Warriors' Guild
		Map.entry(new WorldPoint(2840, 3538, 0), new WorldPoint(2845, 3539, 2)),
		// Lucy, bar on the first floor of the Falador Party Room
		Map.entry(new WorldPoint(3046, 3382, 0), new WorldPoint(3046, 3383, 1)),

		// Guardian Mummy (#36, #30): the Jalsavrah sceptre lands in his chamber on plane 3
		Map.entry(new WorldPoint(1934, 4427, 0), new WorldPoint(1934, 4427, 3)),
		// 7th room of Pyramid Plunder (#29) redirect to outside, since the doors to it change between runs
		Map.entry(new WorldPoint(1944, 4427, 0), new WorldPoint(3289, 2787, 0)),
		// Mogre Camp (#24) redirect to Murphy
		Map.entry(new WorldPoint(2953, 9523, 1), new WorldPoint(2668, 3162, 0)),
		// Top of the Agility Pyramid (#28) redirect to start of Agility Pyramid
		Map.entry(new WorldPoint(3043, 4697, 3), new WorldPoint(3354, 2829, 0)),
		// Port Sarim jail bucket (#11) redirect to Shantay Pass
		Map.entry(new WorldPoint(3013, 3179, 0), new WorldPoint(3305, 3120, 0)),
		// Daer Krand (DARN DRAKE), upstairs in the Sisterhood Sanctuary
		Map.entry(new WorldPoint(3728, 3302, 0), new WorldPoint(3821, 9778, 2)),
		// Brimstail (BAIL TRIMS), from the cave entrance to inside his cave
		Map.entry(new WorldPoint(2402, 3419, 0), new WorldPoint(2407, 9816, 0)),
		// Martin Thwait (RAT MAT WITHIN), from the Burthorpe trapdoor to inside the Rogues' Den
		Map.entry(new WorldPoint(2906, 3537, 0), new WorldPoint(3044, 4969, 1)),
		// Prospector Percy (COPPER ORE CRYPTS), from the Falador mine stairs to inside the Motherlode Mine
		Map.entry(new WorldPoint(3061, 3377, 0), new WorldPoint(3756, 5666, 0)),
		// Elite coordinate west of the Tower of Voices, from the overworld to inside Prifddinas
		Map.entry(new WorldPoint(2222, 3331, 0), new WorldPoint(3246, 6083, 0)),
		// Barrows chest, redirect to the surface, since the crypt leading to it changes between runs
		Map.entry(new WorldPoint(3551, 9694, 0), new WorldPoint(3565, 3289, 0))
	);

	static final WorldPoint FALO_THE_BARD_LOCATION = new WorldPoint(2689, 3550, 0);
	static final WorldPoint SHERLOCK_LOCATION = new WorldPoint(2735, 3413, 0);
	static final WorldPoint CHARLIE_THE_TRAMP_LOCATION = new WorldPoint(3208, 3391, 0);

	private ClueDestinations()
	{
	}

	/**
	 * Whether any of {@code targets} can only be reached through the Wilderness,
	 * so the path must ignore the user's {@code avoidWilderness} setting.
	 */
	static boolean requiresWilderness(Set<WorldPoint> targets)
	{
		return targets.stream().anyMatch(WILDERNESS_REQUIRED_TARGETS::contains);
	}

	private static WorldPoint applyRemap(WorldPoint dest)
	{
		return REMAPPED_DESTINATIONS.getOrDefault(dest, dest);
	}

	/**
	 * The tiles to path to for {@code clue}, after remapping. Empty when the clue
	 * has no known location.
	 */
	public static Set<WorldPoint> forClue(ClueScroll clue, ClueScrollPlugin clueScrollPlugin)
	{
		Set<WorldPoint> newDests = new HashSet<>();
		if (clue instanceof LocationsClueScroll)
		{
			for (WorldPoint wp : ((LocationsClueScroll)clue).getLocations(clueScrollPlugin))
			{
				if (wp != null)
				{
					newDests.add(applyRemap(wp));
				}
			}
		}
		else if (clue instanceof LocationClueScroll)
		{
			WorldPoint wp = ((LocationClueScroll)clue).getLocation(clueScrollPlugin);
			if (wp != null)
			{
				newDests.add(applyRemap(wp));
			}
		}
		if (clue instanceof FaloTheBardClue) {
			newDests.add(FALO_THE_BARD_LOCATION);
		}
		if (clue instanceof SkillChallengeClue) {
			if (((SkillChallengeClue)clue).getNpcs(clueScrollPlugin)[0].equals("Sherlock"))
			{
				newDests.add(SHERLOCK_LOCATION);
			}
			else
			{
				newDests.add(CHARLIE_THE_TRAMP_LOCATION);
			}
		}
		return newDests;
	}
}
