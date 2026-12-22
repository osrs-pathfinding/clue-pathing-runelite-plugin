package com.shortestclue;

import net.runelite.api.NPC;
import net.runelite.api.gameval.NpcID;

/**
 * Followers that can dig Treasure Trail steps in place of a spade.
 *
 * <p>Since A Ruff Situation (8 September 2026), adult dogs of any breed and the Bloodhound pet
 * can dig clue steps. Puppies can't. Only a dog that is following the player right now counts.
 *
 * <p>Dogs also have item forms, so the spade group could take them and let Shortest Path fetch one
 * from the bank. That's left out for now: the wiki doesn't say whether a dog in the inventory can
 * dig, so the player might also have to drop it. See
 * https://github.com/osrs-pathfinding/shortest-clue/issues/8.
 *
 * <p>Sources: <a href="https://oldschool.runescape.wiki/w/Dog">Dog</a> and
 * <a href="https://oldschool.runescape.wiki/w/Bloodhound">Bloodhound</a> on the OSRS Wiki.
 */
final class DiggingDogs
{
	/** Adult follower dogs: 12 breeds in 3 colours each, Labrador yellow to Yorkie yellow. */
	private static final int FIRST_ADULT_DOG = NpcID.LABRADOR_YELLOW;
	private static final int LAST_ADULT_DOG = NpcID.YORKIE_YELLOW;

	private DiggingDogs()
	{
	}

	/** Whether {@code follower}, the player's current follower or null, can dig a clue step. */
	static boolean canDig(NPC follower)
	{
		return follower != null && canDig(follower.getId());
	}

	static boolean canDig(int npcId)
	{
		return (npcId >= FIRST_ADULT_DOG && npcId <= LAST_ADULT_DOG)
			|| npcId == NpcID.BLOODHOUNDPET;
	}
}
