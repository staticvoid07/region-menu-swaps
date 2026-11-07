package com.regionmenuswaps;

import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.KeyCode;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.Text;

@PluginDescriptor(
	name = "Region Menu Swaps",
	description = "Custom left-click swaps, shift-click swaps and menu hides for any item or entity, optionally limited to specific regions",
	tags = {"menu", "swap", "swapper", "region", "entry", "left click", "shift", "hide", "custom", "max cape"}
)
public class RegionMenuSwapsPlugin extends Plugin
{
	private static final int NO_REGION = -1;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private RegionMenuSwapsConfig config;

	// All rules, as configured. Only touched on the client thread.
	private List<MenuRule> swapRules = Collections.emptyList();
	private List<MenuRule> shiftSwapRules = Collections.emptyList();
	private List<MenuRule> hideRules = Collections.emptyList();

	// Rules active in the current region, rebuilt when the region or the config changes.
	private List<MenuRule> activeSwaps = Collections.emptyList();
	private List<MenuRule> activeShiftSwaps = Collections.emptyList();
	private List<MenuRule> activeHides = Collections.emptyList();
	private int activeRegion = Integer.MIN_VALUE;

	private int lastPrintedRegion = Integer.MIN_VALUE;

	@Provides
	RegionMenuSwapsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RegionMenuSwapsConfig.class);
	}

	@Override
	protected void startUp()
	{
		clientThread.invoke(this::loadRules);
	}

	@Override
	protected void shutDown()
	{
		clientThread.invoke(() ->
		{
			swapRules = shiftSwapRules = hideRules = Collections.emptyList();
			activeSwaps = activeShiftSwaps = activeHides = Collections.emptyList();
			activeRegion = Integer.MIN_VALUE;
			lastPrintedRegion = Integer.MIN_VALUE;
		});
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!RegionMenuSwapsConfig.GROUP.equals(event.getGroup()))
		{
			return;
		}

		if ("printRegionId".equals(event.getKey()))
		{
			// print straight away when toggled on
			clientThread.invoke(() -> lastPrintedRegion = Integer.MIN_VALUE);
			return;
		}

		clientThread.invoke(this::loadRules);
	}

	private void loadRules()
	{
		swapRules = MenuRule.parseAll(config.customSwaps());
		shiftSwapRules = MenuRule.parseAll(config.customShiftSwaps());
		hideRules = MenuRule.parseAll(config.customHides());
		activeRegion = Integer.MIN_VALUE;
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			lastPrintedRegion = Integer.MIN_VALUE;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (!config.printRegionId())
		{
			return;
		}

		int region = currentRegion();
		if (region != NO_REGION && region != lastPrintedRegion)
		{
			lastPrintedRegion = region;
			client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "Region ID: " + region, null);
		}
	}

	/**
	 * The region the player is standing in. Inside instances this is the region the instance was copied from.
	 */
	private int currentRegion()
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return NO_REGION;
		}
		return WorldPoint.fromLocalInstance(client, player.getLocalLocation()).getRegionID();
	}

	private void updateActiveRules()
	{
		int region = currentRegion();
		if (region == activeRegion)
		{
			return;
		}

		activeRegion = region;
		activeSwaps = filterByRegion(swapRules, region);
		activeShiftSwaps = filterByRegion(shiftSwapRules, region);
		activeHides = filterByRegion(hideRules, region);
	}

	private static List<MenuRule> filterByRegion(List<MenuRule> rules, int region)
	{
		List<MenuRule> active = new ArrayList<>();
		for (MenuRule rule : rules)
		{
			if (rule.appliesIn(region))
			{
				active.add(rule);
			}
		}
		return active;
	}

	// Runs after the core menu entry swapper and most other swap plugins, so region specific rules win.
	@Subscribe(priority = -10)
	public void onPostMenuSort(PostMenuSort event)
	{
		if (client.isMenuOpen())
		{
			return;
		}

		MenuEntry[] entries = client.getMenu().getMenuEntries();
		if (entries.length == 0)
		{
			return;
		}

		updateActiveRules();

		if (!activeHides.isEmpty())
		{
			entries = applyHides(entries, false);
			client.getMenu().setMenuEntries(entries);
			if (entries.length == 0)
			{
				return;
			}
		}

		List<MenuRule> swaps = client.isKeyPressed(KeyCode.KC_SHIFT) ? activeShiftSwaps : activeSwaps;
		if (!swaps.isEmpty())
		{
			applySwaps(entries, swaps);
		}
	}

	// Examine and Cancel are hidden only once the menu is opened. Removing them earlier stops the core menu entry
	// swapper from adding its shift-click config entries, and breaks cancelling a selected spell.
	@Subscribe(priority = -10)
	public void onMenuOpened(MenuOpened event)
	{
		updateActiveRules();
		if (activeHides.isEmpty())
		{
			return;
		}

		MenuEntry[] entries = client.getMenu().getMenuEntries();
		if (entries.length == 0)
		{
			return;
		}

		client.getMenu().setMenuEntries(applyHides(entries, true));
	}

	private static boolean isHiddenLate(MenuEntry entry)
	{
		return entry.getType() == MenuAction.CANCEL || "Examine".equals(Text.removeTags(entry.getOption()));
	}

	/**
	 * @param menuOpened true to only hide Examine/Cancel entries, false to hide everything else
	 */
	private MenuEntry[] applyHides(MenuEntry[] entries, boolean menuOpened)
	{
		MenuEntry top = entries[entries.length - 1];
		String topOption = Text.standardize(top.getOption());
		String topTarget = Text.standardize(top.getTarget());

		List<MenuEntry> kept = new ArrayList<>(entries.length);
		for (MenuEntry entry : entries)
		{
			String target = Text.standardize(entry.getTarget());
			if (!shouldHide(entry, target, topOption, topTarget, menuOpened))
			{
				kept.add(entry);
			}

			Menu subMenu = entry.getSubMenu();
			if (subMenu != null)
			{
				MenuEntry[] subEntries = subMenu.getMenuEntries();
				List<MenuEntry> subKept = new ArrayList<>(subEntries.length);
				for (MenuEntry subEntry : subEntries)
				{
					// sub menu entries usually have no target, so use the parent's
					String subTarget = Text.standardize(subEntry.getTarget());
					if (subTarget.isEmpty())
					{
						subTarget = target;
					}
					if (!shouldHide(subEntry, subTarget, topOption, topTarget, menuOpened))
					{
						subKept.add(subEntry);
					}
				}
				if (subKept.size() != subEntries.length)
				{
					subMenu.setMenuEntries(subKept.toArray(new MenuEntry[0]));
				}
			}
		}

		return kept.size() == entries.length ? entries : kept.toArray(new MenuEntry[0]);
	}

	private boolean shouldHide(MenuEntry entry, String target, String topOption, String topTarget, boolean menuOpened)
	{
		if (isHiddenLate(entry) != menuOpened || isProtected(entry))
		{
			return false;
		}
		return firstMatch(activeHides, Text.standardize(entry.getOption()), target, topOption, topTarget) != -1;
	}

	private void applySwaps(MenuEntry[] entries, List<MenuRule> swaps)
	{
		int topIndex = entries.length - 1;
		MenuEntry top = entries[topIndex];
		if (isProtected(top))
		{
			return;
		}

		String topOption = Text.standardize(top.getOption());
		String topTarget = Text.standardize(top.getTarget());

		int bestRule = -1;
		int lastRule = swaps.size() - 1;
		int bestIndex = -1;
		MenuEntry best = null;
		boolean bestInSubMenu = false;

		// Walk from the top of the menu down so that, between equally ranked rules, the entry nearest the top wins.
		for (int i = topIndex; i >= 0 && bestRule < lastRule; i--)
		{
			MenuEntry entry = entries[i];
			String target = Text.standardize(entry.getTarget());

			int rule = lastMatch(swaps, Text.standardize(entry.getOption()), target, topOption, topTarget);
			if (rule > bestRule)
			{
				bestRule = rule;
				bestIndex = i;
				best = entry;
				bestInSubMenu = false;
			}

			Menu subMenu = entry.getSubMenu();
			if (subMenu == null)
			{
				continue;
			}

			MenuEntry[] subEntries = subMenu.getMenuEntries();
			for (int j = subEntries.length - 1; j >= 0; j--)
			{
				MenuEntry subEntry = subEntries[j];
				String subTarget = Text.standardize(subEntry.getTarget());
				if (subTarget.isEmpty())
				{
					subTarget = target;
				}

				rule = lastMatch(swaps, Text.standardize(subEntry.getOption()), subTarget, topOption, topTarget);
				if (rule > bestRule)
				{
					bestRule = rule;
					bestIndex = i;
					best = subEntry;
					bestInSubMenu = true;
				}
			}
		}

		if (best == null || (!bestInSubMenu && bestIndex == topIndex) || isProtected(best))
		{
			return;
		}

		// The client opens the menu instead of running a low priority entry when it is left-clicked.
		if (best.getType() == MenuAction.CC_OP_LOW_PRIORITY)
		{
			best.setType(MenuAction.CC_OP);
		}

		if (bestInSubMenu)
		{
			// Sub menu entries can't be moved into the main menu, so add a copy on top.
			client.getMenu().createMenuEntry(-1)
				.setOption(best.getOption())
				.setTarget(best.getTarget())
				.setIdentifier(best.getIdentifier())
				.setType(best.getType())
				.setParam0(best.getParam0())
				.setParam1(best.getParam1())
				.setItemId(best.getItemId())
				.setWorldViewId(best.getWorldViewId())
				.onClick(best.onClick());
		}
		else
		{
			entries[bestIndex] = top;
			entries[topIndex] = best;
			client.getMenu().setMenuEntries(entries);
		}
	}

	private static int firstMatch(List<MenuRule> rules, String option, String target, String topOption, String topTarget)
	{
		for (int i = 0; i < rules.size(); i++)
		{
			if (rules.get(i).matches(option, target, topOption, topTarget))
			{
				return i;
			}
		}
		return -1;
	}

	/**
	 * Index of the lowest rule in the list that matches, so later lines take priority. -1 if none match.
	 */
	private static int lastMatch(List<MenuRule> rules, String option, String target, String topOption, String topTarget)
	{
		for (int i = rules.size() - 1; i >= 0; i--)
		{
			if (rules.get(i).matches(option, target, topOption, topTarget))
			{
				return i;
			}
		}
		return -1;
	}

	/**
	 * Entries that must never be swapped or hidden: player options, blackjacking options, and spells cast on
	 * players or NPCs.
	 */
	private boolean isProtected(MenuEntry entry)
	{
		MenuAction type = entry.getType();
		int id = type.getId();

		if (id >= MenuAction.PLAYER_FIRST_OPTION.getId() && id <= MenuAction.PLAYER_EIGHTH_OPTION.getId())
		{
			return true;
		}

		if (type == MenuAction.WIDGET_TARGET_ON_PLAYER || type == MenuAction.WIDGET_TARGET_ON_NPC)
		{
			Widget selected = client.getSelectedWidget();
			if (selected != null && WidgetUtil.componentToInterface(selected.getId()) == InterfaceID.MAGIC_SPELLBOOK)
			{
				return true;
			}
		}

		if (type == MenuAction.NPC_FOURTH_OPTION || type == MenuAction.NPC_FIFTH_OPTION)
		{
			NPC npc = entry.getNpc();
			if (npc != null && npc.getTransformedComposition() != null)
			{
				String[] actions = npc.getTransformedComposition().getActions();
				if ((actions.length >= 4 && "Lure".equals(actions[3]))
					|| (actions.length >= 5 && "Knock-Out".equals(actions[4])))
				{
					return true;
				}
			}
		}

		return false;
	}
}
