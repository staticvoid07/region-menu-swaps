package com.regionmenuswaps;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RegionProfileTest
{
	@Test
	public void globalProfileAppliesEverywhere()
	{
		RegionProfile profile = new RegionProfile();
		profile.setGlobal(true);

		assertTrue(profile.appliesIn(12342));
		assertTrue(profile.appliesIn(12598));
		assertTrue(profile.appliesIn(RegionMenuSwapsPlugin.NO_REGION));
	}

	@Test
	public void emptyNonGlobalProfileAppliesNowhere()
	{
		RegionProfile profile = new RegionProfile();
		profile.setGlobal(false);

		assertFalse(profile.appliesIn(12342));
		assertFalse(profile.appliesIn(RegionMenuSwapsPlugin.NO_REGION));
	}

	@Test
	public void capturedRegionsMatchAndDeduplicate()
	{
		RegionProfile profile = new RegionProfile();
		assertTrue(profile.addRegion(12598));
		assertFalse(profile.addRegion(12598));
		assertTrue(profile.addRegion(12342));
		assertFalse(profile.addRegion(-1));

		assertEquals(2, profile.getRegions().size());
		assertTrue(profile.appliesIn(12598));
		assertTrue(profile.appliesIn(12342));
		assertFalse(profile.appliesIn(11571));
		assertFalse(profile.appliesIn(RegionMenuSwapsPlugin.NO_REGION));
	}
}
