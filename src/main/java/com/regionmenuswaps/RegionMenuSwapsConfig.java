package com.regionmenuswaps;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;

@ConfigGroup(RegionMenuSwapsConfig.GROUP)
public interface RegionMenuSwapsConfig extends Config
{
	String GROUP = "regionmenuswaps";
	String PROFILES_KEY = "profiles";
}
