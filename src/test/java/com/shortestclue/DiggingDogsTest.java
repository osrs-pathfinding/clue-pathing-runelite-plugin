package com.shortestclue;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.runelite.api.gameval.NpcID;
import org.junit.Test;

public class DiggingDogsTest
{
	@Test
	public void everyAdultBreedCanDig()
	{
		int[] adults = {
			NpcID.LABRADOR_YELLOW, NpcID.CHIHUAHUA_TAN, NpcID.COLLIE_CHOCO, NpcID.CORGI_TAN,
			NpcID.GREYHOUND_TAN, NpcID.HUSKY_BW, NpcID.PUG_FAWN, NpcID.SAMOYED_WHITE,
			NpcID.SHEPARD_CHOCO, NpcID.SHIBA_TAN, NpcID.SPANIEL_RED, NpcID.YORKIE_YELLOW,
		};
		for (int id : adults)
		{
			assertTrue("NPC " + id, DiggingDogs.canDig(id));
		}
		assertTrue(DiggingDogs.canDig(NpcID.BLOODHOUNDPET));
	}

	@Test
	public void puppiesAndOtherDogsCannotDig()
	{
		int[] others = {
			NpcID.LABRADOR_YELLOW_PUPPY, NpcID.YORKIE_YELLOW_PUPPY, NpcID.TOB_DOG_STRANGER,
			NpcID.CHIHUAHUA_WANDER_MULTI, NpcID.GREYHOUND_SHELTER, NpcID.DOG, NpcID.POH_BLOODHOUNDPET,
		};
		for (int id : others)
		{
			assertFalse("NPC " + id, DiggingDogs.canDig(id));
		}
		assertFalse(DiggingDogs.canDig(null));
	}
}
