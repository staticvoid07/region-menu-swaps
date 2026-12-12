package com.regionmenuswaps.ui;

import com.regionmenuswaps.RegionMenuSwapsPlugin;
import com.regionmenuswaps.RegionProfile;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.PluginErrorPanel;

/**
 * Side panel for managing region-scoped and global menu swap profiles.
 */
public class RegionSwapsPanel extends PluginPanel
{
	private final RegionMenuSwapsPlugin plugin;
	private final JPanel listPanel = new JPanel(new GridBagLayout());
	private final PluginErrorPanel emptyPanel = new PluginErrorPanel();
	private final JLabel activeStatusLabel = new JLabel();
	private final List<RegionProfilePanel> cardPanels = new ArrayList<>();
	private int currentRegion = RegionMenuSwapsPlugin.NO_REGION;

	public RegionSwapsPanel(RegionMenuSwapsPlugin plugin)
	{
		this.plugin = plugin;

		setLayout(new BorderLayout());
		setBorder(new EmptyBorder(10, 10, 10, 10));

		JPanel header = new JPanel();
		header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
		header.setBorder(new EmptyBorder(0, 0, 10, 0));

		JLabel title = new JLabel("Region Menu Swaps");
		title.setForeground(Color.WHITE);
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setAlignmentX(LEFT_ALIGNMENT);
		header.add(title);

		JPanel buttons = new JPanel(new GridLayout(2, 1, 0, 4));
		buttons.setBorder(new EmptyBorder(6, 0, 6, 0));
		buttons.setAlignmentX(LEFT_ALIGNMENT);

		JButton addRegionButton = new JButton("Add current region");
		addRegionButton.setToolTipText("Create a rule group for the region you are currently standing in");
		addRegionButton.addActionListener(e -> plugin.addCurrentRegion());
		buttons.add(addRegionButton);

		JButton addGlobalButton = new JButton("Add global");
		addGlobalButton.setToolTipText("Create a rule group that applies in all regions");
		addGlobalButton.addActionListener(e -> plugin.addGlobalProfile());
		buttons.add(addGlobalButton);

		header.add(buttons);

		activeStatusLabel.setFont(FontManager.getRunescapeSmallFont());
		activeStatusLabel.setAlignmentX(LEFT_ALIGNMENT);
		activeStatusLabel.setBorder(new EmptyBorder(0, 0, 4, 0));
		header.add(activeStatusLabel);

		JLabel hint = new JLabel(
			"<html>Syntax: <i>option[, target[, topOption[, topTarget]]]</i><br>"
				+ "* is a wildcard. Lower cards and lower lines win.</html>");
		hint.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		hint.setFont(FontManager.getRunescapeSmallFont());
		hint.setAlignmentX(LEFT_ALIGNMENT);
		header.add(hint);

		emptyPanel.setContent("No region swaps",
			"Stand in an area and click \"Add current region\", or click \"Add global\" for everywhere.");

		add(header, BorderLayout.NORTH);
		add(listPanel, BorderLayout.CENTER);

		rebuild();
	}

	/**
	 * Recreates the list of profile cards. Must be called on the Swing thread.
	 */
	public void rebuild()
	{
		listPanel.removeAll();
		cardPanels.clear();

		GridBagConstraints c = new GridBagConstraints();
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		c.gridx = 0;
		c.gridy = 0;
		c.insets = new Insets(0, 0, 10, 0);

		List<RegionProfile> profiles = plugin.getProfiles();
		if (profiles.isEmpty())
		{
			listPanel.add(emptyPanel, c);
		}

		for (int i = 0; i < profiles.size(); i++)
		{
			RegionProfilePanel card = new RegionProfilePanel(
				plugin,
				profiles.get(i),
				i > 0,
				i < profiles.size() - 1,
				currentRegion
			);
			cardPanels.add(card);
			listPanel.add(card, c);
			c.gridy++;
		}

		refreshActiveStatusLabel();

		listPanel.revalidate();
		listPanel.repaint();
	}

	/**
	 * Updates the active region status indicators. Must be called on the Swing thread.
	 */
	public void updateRegionStatus(int regionId)
	{
		this.currentRegion = regionId;
		refreshActiveStatusLabel();
		for (RegionProfilePanel card : cardPanels)
		{
			card.updateActiveState(regionId);
		}
	}

	/**
	 * Updates only the header status label without touching card inputs. Must be called on the Swing thread.
	 */
	public void refreshActiveStatus()
	{
		refreshActiveStatusLabel();
	}

	private void refreshActiveStatusLabel()
	{
		if (currentRegion == RegionMenuSwapsPlugin.NO_REGION)
		{
			activeStatusLabel.setText("<html>Log in to capture your current region.</html>");
			activeStatusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			return;
		}

		List<String> activeNames = new ArrayList<>();
		for (RegionProfile profile : plugin.getProfiles())
		{
			if (profile.isEnabled() && profile.appliesIn(currentRegion))
			{
				String name = profile.getName() == null ? "" : profile.getName().trim();
				activeNames.add(name.isEmpty() ? "(unnamed)" : escapeHtml(name));
			}
		}

		if (activeNames.isEmpty())
		{
			activeStatusLabel.setText("<html>Active here: none</html>");
			activeStatusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		}
		else
		{
			activeStatusLabel.setText("<html>Active here: " + String.join(", ", activeNames) + "</html>");
			activeStatusLabel.setForeground(ColorScheme.GRAND_EXCHANGE_PRICE);
		}
	}

	private static String escapeHtml(String text)
	{
		return text
			.replace("&", "&amp;")
			.replace("<", "&lt;")
			.replace(">", "&gt;");
	}
}
