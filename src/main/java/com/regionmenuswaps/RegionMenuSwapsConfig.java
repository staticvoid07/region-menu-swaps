package com.regionmenuswaps;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(RegionMenuSwapsConfig.GROUP)
public interface RegionMenuSwapsConfig extends Config
{
	String GROUP = "regionmenuswaps";

	String SYNTAX = "One rule per line: [regionIds:] option, target[, topOption, topTarget]<br>"
		+ "e.g. <i>12342,11828: Crafting guild, Max cape</i><br>"
		+ "Leave out the region IDs to apply a rule everywhere.<br>"
		+ "Not case sensitive. * is a wildcard and an empty field matches anything.<br>"
		+ "Lines starting with // or # are ignored.";

	@ConfigSection(
		name = "General",
		description = "General settings",
		position = 0
	)
	String generalSection = "general";

	@ConfigSection(
		name = "Swaps",
		description = "Left-click swaps",
		position = 1
	)
	String swapsSection = "swaps";

	@ConfigSection(
		name = "Shift-click Swaps",
		description = "Swaps used while shift is held",
		position = 2
	)
	String shiftSwapsSection = "shiftSwaps";

	@ConfigSection(
		name = "Hides",
		description = "Menu entries to remove",
		position = 3
	)
	String hidesSection = "hides";

	@ConfigItem(
		keyName = "printRegionId",
		name = "Print region ID",
		description = "Prints your current region ID in chat whenever it changes, so you can find the IDs to use in your rules",
		section = generalSection,
		position = 0
	)
	default boolean printRegionId()
	{
		return false;
	}

	@ConfigItem(
		keyName = "customSwaps",
		name = "Swaps",
		description = "Menu entries to move to left-click.<br>"
			+ "When more than one rule matches, the higher line wins.<br><br>" + SYNTAX,
		section = swapsSection,
		position = 0
	)
	default String customSwaps()
	{
		return "";
	}

	@ConfigItem(
		keyName = "customShiftSwaps",
		name = "Shift-click swaps",
		description = "Menu entries to move to left-click while shift is held. These replace the regular swaps while shift is down.<br>"
			+ "When more than one rule matches, the higher line wins.<br><br>" + SYNTAX,
		section = shiftSwapsSection,
		position = 0
	)
	default String customShiftSwaps()
	{
		return "";
	}

	@ConfigItem(
		keyName = "customHides",
		name = "Hides",
		description = "Menu entries to remove from the menu.<br><br>" + SYNTAX,
		section = hidesSection,
		position = 0
	)
	default String customHides()
	{
		return "";
	}
}
