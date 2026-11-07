package com.regionmenuswaps;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class RegionMenuSwapsPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(RegionMenuSwapsPlugin.class);
		RuneLite.main(args);
	}
}
