package com.regionmenuswaps;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A configured set of swaps, shift-click swaps, and hides scoped to either captured regions or all regions.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegionProfile
{
	private String name = "";
	private boolean global;
	private List<Integer> regions = new ArrayList<>();
	private String swaps = "";
	private String shiftSwaps = "";
	private String hides = "";
	private boolean enabled = true;
	private boolean collapsed;

	public boolean appliesIn(int regionId)
	{
		if (global)
		{
			return true;
		}
		return regionId >= 0 && regions != null && regions.contains(regionId);
	}

	/**
	 * Adds {@code regionId} if valid and not already included.
	 *
	 * @return true if the region was added
	 */
	public boolean addRegion(int regionId)
	{
		if (regionId < 0)
		{
			return false;
		}
		if (regions == null)
		{
			regions = new ArrayList<>();
		}
		if (regions.contains(regionId))
		{
			return false;
		}
		regions.add(regionId);
		return true;
	}
}
