package com.regionmenuswaps;

import com.google.common.base.Strings;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import com.google.inject.Provides;
import com.regionmenuswaps.ui.RegionSwapsPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.inject.Inject;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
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
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Region Menu Swaps",
	description = "Custom left-click swaps, shift-click swaps and menu hides for any item or entity, optionally limited to specific regions",
	tags = {"menu", "swap", "swapper", "region", "entry", "left click", "shift", "hide", "custom", "max cape"}
)
public class RegionMenuSwapsPlugin extends Plugin
{
	public static final int NO_REGION = -1;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private Gson gson;

	/**
	 * Profiles read/edited on the Swing thread.
	 */
	@Getter
	private final List<RegionProfile> profiles = new CopyOnWriteArrayList<>();

	// Compiled snapshot and region cache. Only touched on the client thread.
	private List<CompiledProfile> compiledProfiles = Collections.emptyList();
	private List<MenuRule> activeSwaps = Collections.emptyList();
	private List<MenuRule> activeShiftSwaps = Collections.emptyList();
	private List<MenuRule> activeHides = Collections.emptyList();
	private int activeRegion = Integer.MIN_VALUE;
	private int lastObservedRegion = Integer.MIN_VALUE;

	private RegionSwapsPanel panel;
	private NavigationButton navButton;

	@Provides
	RegionMenuSwapsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RegionMenuSwapsConfig.class);
	}

	@Override
	protected void startUp()
	{
		loadProfiles();

		panel = new RegionSwapsPanel(this);
		navButton = NavigationButton.builder()
			.tooltip("Region Menu Swaps")
			.icon(createIcon())
			.priority(7)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		List<CompiledProfile> initialCompiled = compileEnabled(profiles);
		clientThread.invoke(() ->
		{
			compiledProfiles = initialCompiled;
			activeRegion = Integer.MIN_VALUE;
			int region = currentRegion();
			lastObservedRegion = region;
			SwingUtilities.invokeLater(() -> updatePanelRegionStatus(region));
		});
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
		panel = null;
		navButton = null;
		profiles.clear();
		clientThread.invoke(() ->
		{
			compiledProfiles = Collections.emptyList();
			activeSwaps = activeShiftSwaps = activeHides = Collections.emptyList();
			activeRegion = Integer.MIN_VALUE;
			lastObservedRegion = Integer.MIN_VALUE;
		});
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			lastObservedRegion = NO_REGION;
			activeRegion = Integer.MIN_VALUE;
			SwingUtilities.invokeLater(() -> updatePanelRegionStatus(NO_REGION));
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		int region = currentRegion();
		if (region != lastObservedRegion)
		{
			lastObservedRegion = region;
			SwingUtilities.invokeLater(() -> updatePanelRegionStatus(region));
		}
	}

	// ---- Panel API (called on the Swing thread) ----

	public void addCurrentRegion()
	{
		clientThread.invoke(() ->
		{
			int region = currentRegion();
			SwingUtilities.invokeLater(() ->
			{
				if (region == NO_REGION)
				{
					showNotLoggedInMessage();
					return;
				}
				RegionProfile profile = new RegionProfile();
				profile.setName("Region " + (profiles.size() + 1));
				profile.setGlobal(false);
				profile.addRegion(region);
				profiles.add(profile);
				saveProfiles();
				rebuildPanel();
			});
		});
	}

	public void addGlobalProfile()
	{
		RegionProfile profile = new RegionProfile();
		profile.setName("Global");
		profile.setGlobal(true);
		profiles.add(profile);
		saveProfiles();
		rebuildPanel();
	}

	public void includeCurrentRegion(RegionProfile profile)
	{
		clientThread.invoke(() ->
		{
			int region = currentRegion();
			SwingUtilities.invokeLater(() ->
			{
				if (region == NO_REGION)
				{
					showNotLoggedInMessage();
					return;
				}
				if (!profile.addRegion(region))
				{
					if (panel != null)
					{
						JOptionPane.showMessageDialog(
							panel,
							"Your current region is already included in this group.",
							"Region Menu Swaps",
							JOptionPane.INFORMATION_MESSAGE);
					}
					return;
				}
				saveProfiles();
				updatePanelRegionStatus(region);
			});
		});
	}

	public void clearRegions(RegionProfile profile)
	{
		if (profile.getRegions() != null)
		{
			profile.getRegions().clear();
		}
		saveProfiles();
		if (panel != null)
		{
			panel.updateRegionStatus(lastObservedRegion);
		}
	}

	public void removeProfile(RegionProfile profile)
	{
		profiles.remove(profile);
		saveProfiles();
		rebuildPanel();
	}

	public void moveProfile(RegionProfile profile, int offset)
	{
		List<RegionProfile> copy = new ArrayList<>(profiles);
		int index = copy.indexOf(profile);
		int target = index + offset;
		if (index < 0 || target < 0 || target >= copy.size())
		{
			return;
		}
		Collections.swap(copy, index, target);
		profiles.clear();
		profiles.addAll(copy);
		saveProfiles();
		rebuildPanel();
	}

	/**
	 * Persists the current profiles and refreshes compiled rules on the client thread.
	 */
	public void saveProfiles()
	{
		if (profiles.isEmpty())
		{
			configManager.unsetConfiguration(RegionMenuSwapsConfig.GROUP, RegionMenuSwapsConfig.PROFILES_KEY);
		}
		else
		{
			configManager.setConfiguration(
				RegionMenuSwapsConfig.GROUP,
				RegionMenuSwapsConfig.PROFILES_KEY,
				gson.toJson(new ArrayList<>(profiles)));
		}

		List<CompiledProfile> snapshot = compileEnabled(profiles);
		clientThread.invoke(() ->
		{
			compiledProfiles = snapshot;
			activeRegion = Integer.MIN_VALUE;
		});

		if (panel != null)
		{
			panel.refreshActiveStatus();
		}
	}

	private void showNotLoggedInMessage()
	{
		if (panel != null)
		{
			JOptionPane.showMessageDialog(
				panel,
				"Log in to the game first to capture your current region.",
				"Region Menu Swaps",
				JOptionPane.INFORMATION_MESSAGE);
		}
	}

	private void rebuildPanel()
	{
		if (panel != null)
		{
			panel.rebuild();
		}
	}

	private void updatePanelRegionStatus(int regionId)
	{
		if (panel != null)
		{
			panel.updateRegionStatus(regionId);
		}
	}

	private void loadProfiles()
	{
		profiles.clear();
		String json = configManager.getConfiguration(RegionMenuSwapsConfig.GROUP, RegionMenuSwapsConfig.PROFILES_KEY);
		if (Strings.isNullOrEmpty(json))
		{
			return;
		}
		try
		{
			List<RegionProfile> loaded = gson.fromJson(json, new TypeToken<List<RegionProfile>>()
			{
			}.getType());
			if (loaded != null)
			{
				for (RegionProfile profile : loaded)
				{
					if (profile.getRegions() == null)
					{
						profile.setRegions(new ArrayList<>());
					}
					if (profile.getSwaps() == null)
					{
						profile.setSwaps("");
					}
					if (profile.getShiftSwaps() == null)
					{
						profile.setShiftSwaps("");
					}
					if (profile.getHides() == null)
					{
						profile.setHides("");
					}
					profiles.add(profile);
				}
			}
		}
		catch (JsonSyntaxException e)
		{
			log.warn("Unable to load region menu swap profiles", e);
		}
	}

	private static List<CompiledProfile> compileEnabled(List<RegionProfile> source)
	{
		List<CompiledProfile> compiled = new ArrayList<>();
		for (RegionProfile profile : source)
		{
			if (profile.isEnabled())
			{
				compiled.add(new CompiledProfile(profile));
			}
		}
		return Collections.unmodifiableList(compiled);
	}

	/**
	 * The region the player is standing in. Inside instances this is the region the instance was copied from.
	 */
	private int currentRegion()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return NO_REGION;
		}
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
		List<MenuRule> swaps = new ArrayList<>();
		List<MenuRule> shiftSwaps = new ArrayList<>();
		List<MenuRule> hides = new ArrayList<>();
		for (CompiledProfile profile : compiledProfiles)
		{
			if (profile.appliesIn(region))
			{
				swaps.addAll(profile.swaps);
				shiftSwaps.addAll(profile.shiftSwaps);
				hides.addAll(profile.hides);
			}
		}
		activeSwaps = swaps;
		activeShiftSwaps = shiftSwaps;
		activeHides = hides;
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

	private static BufferedImage createIcon()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		g.setColor(new Color(45, 50, 58));
		g.fillRoundRect(1, 1, 14, 14, 4, 4);
		g.setColor(new Color(220, 138, 0));
		g.setStroke(new BasicStroke(1.2f));
		g.drawRoundRect(1, 1, 14, 14, 4, 4);

		// Top arrow pointing right
		g.setColor(Color.WHITE);
		g.drawLine(4, 5, 11, 5);
		g.drawLine(9, 3, 11, 5);
		g.drawLine(9, 7, 11, 5);

		// Bottom arrow pointing left
		g.setColor(new Color(255, 165, 0));
		g.drawLine(4, 11, 11, 11);
		g.drawLine(6, 9, 4, 11);
		g.drawLine(6, 13, 4, 11);

		g.dispose();
		return image;
	}

	private static final class CompiledProfile
	{
		private final boolean global;
		private final Set<Integer> regions;
		private final List<MenuRule> swaps;
		private final List<MenuRule> shiftSwaps;
		private final List<MenuRule> hides;

		CompiledProfile(RegionProfile profile)
		{
			this.global = profile.isGlobal();
			this.regions = profile.getRegions() == null
				? Collections.emptySet()
				: Collections.unmodifiableSet(new HashSet<>(profile.getRegions()));
			this.swaps = MenuRule.parseAll(profile.getSwaps());
			this.shiftSwaps = MenuRule.parseAll(profile.getShiftSwaps());
			this.hides = MenuRule.parseAll(profile.getHides());
		}

		boolean appliesIn(int regionId)
		{
			return global || (regionId != NO_REGION && regions.contains(regionId));
		}
	}
}
