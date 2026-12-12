package com.regionmenuswaps.ui;

import com.regionmenuswaps.RegionMenuSwapsPlugin;
import com.regionmenuswaps.RegionProfile;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * Editor card for a single {@link RegionProfile}. Every change saves immediately.
 */
class RegionProfilePanel extends JPanel
{
	private static final int ROW_GAP = 6;
	private static final int TEXT_AREA_HEIGHT = 64;
	private static final String EXPANDED_ARROW = "\u25BC";
	private static final String COLLAPSED_ARROW = "\u25B6";

	private final RegionMenuSwapsPlugin plugin;
	private final RegionProfile profile;
	private final JPanel header = new JPanel(new BorderLayout(4, 0));
	private final JPanel body = new JPanel(new BorderLayout());
	private final JLabel regionStatusLabel = new JLabel();
	private JButton clearRegionsButton;
	private int currentRegion;

	RegionProfilePanel(
		RegionMenuSwapsPlugin plugin,
		RegionProfile profile,
		boolean canMoveUp,
		boolean canMoveDown,
		int currentRegion)
	{
		this.plugin = plugin;
		this.profile = profile;
		this.currentRegion = currentRegion;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		updateCardBorder();

		body.setOpaque(false);
		body.add(createFields(), BorderLayout.CENTER);
		body.add(createActions(canMoveUp, canMoveDown), BorderLayout.SOUTH);

		add(createHeader(), BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		setCollapsed(profile.isCollapsed());
		updateActiveState(currentRegion);
	}

	void updateActiveState(int regionId)
	{
		this.currentRegion = regionId;
		updateCardBorder();

		if (profile.isGlobal())
		{
			regionStatusLabel.setText("Applies in all regions");
			regionStatusLabel.setForeground(profile.isEnabled()
				? ColorScheme.GRAND_EXCHANGE_PRICE
				: ColorScheme.LIGHT_GRAY_COLOR);
			return;
		}

		int count = profile.getRegions() == null ? 0 : profile.getRegions().size();
		boolean activeHere = regionId != RegionMenuSwapsPlugin.NO_REGION && profile.appliesIn(regionId);
		String base = count == 0
			? "No regions captured"
			: count == 1 ? "1 region" : count + " regions";

		if (activeHere && profile.isEnabled())
		{
			regionStatusLabel.setText(base + " (active here)");
			regionStatusLabel.setForeground(ColorScheme.GRAND_EXCHANGE_PRICE);
		}
		else if (activeHere)
		{
			regionStatusLabel.setText(base + " (here, disabled)");
			regionStatusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		}
		else
		{
			regionStatusLabel.setText(base);
			regionStatusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		}

		if (clearRegionsButton != null)
		{
			clearRegionsButton.setEnabled(count > 0);
		}
	}

	private void updateCardBorder()
	{
		Color accent;
		if (!profile.isEnabled())
		{
			accent = ColorScheme.MEDIUM_GRAY_COLOR;
		}
		else if (currentRegion != RegionMenuSwapsPlugin.NO_REGION && profile.appliesIn(currentRegion))
		{
			accent = ColorScheme.GRAND_EXCHANGE_PRICE;
		}
		else
		{
			accent = ColorScheme.BRAND_ORANGE;
		}

		setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
			new EmptyBorder(6, 6, 6, 6)));
	}

	private void setCollapsed(boolean collapsed)
	{
		body.setVisible(!collapsed);
		header.setBorder(new EmptyBorder(0, 0, collapsed ? 0 : 6, 0));
		revalidate();
		repaint();
	}

	private JComponent createHeader()
	{
		header.setOpaque(false);

		JLabel collapse = new JLabel(profile.isCollapsed() ? COLLAPSED_ARROW : EXPANDED_ARROW);
		collapse.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		collapse.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		collapse.setToolTipText(profile.isCollapsed() ? "Expand" : "Collapse");
		collapse.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mousePressed(MouseEvent e)
			{
				profile.setCollapsed(!profile.isCollapsed());
				plugin.saveProfiles();
				collapse.setText(profile.isCollapsed() ? COLLAPSED_ARROW : EXPANDED_ARROW);
				collapse.setToolTipText(profile.isCollapsed() ? "Expand" : "Collapse");
				setCollapsed(profile.isCollapsed());
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				collapse.setForeground(Color.WHITE);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				collapse.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			}
		});
		header.add(collapse, BorderLayout.WEST);

		JTextField name = new JTextField(profile.getName());
		name.setToolTipText("Group name");
		name.getDocument().addDocumentListener(onTextChange(() ->
		{
			profile.setName(name.getText());
			plugin.saveProfiles();
		}));
		header.add(name, BorderLayout.CENTER);

		JCheckBox enabled = new JCheckBox();
		enabled.setOpaque(false);
		enabled.setSelected(profile.isEnabled());
		enabled.setToolTipText("Enabled");
		enabled.addActionListener(e ->
		{
			profile.setEnabled(enabled.isSelected());
			plugin.saveProfiles();
			updateActiveState(currentRegion);
		});
		header.add(enabled, BorderLayout.EAST);

		return header;
	}

	private JComponent createFields()
	{
		JPanel fields = new JPanel();
		fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
		fields.setOpaque(false);

		regionStatusLabel.setFont(FontManager.getRunescapeSmallFont());
		regionStatusLabel.setAlignmentX(LEFT_ALIGNMENT);
		fields.add(regionStatusLabel);

		if (!profile.isGlobal())
		{
			JPanel regionButtons = new JPanel(new GridLayout(1, 2, 4, 0));
			regionButtons.setOpaque(false);
			regionButtons.setBorder(new EmptyBorder(4, 0, 0, 0));
			regionButtons.setAlignmentX(LEFT_ALIGNMENT);

			JButton includeCurrent = smallButton("Include current");
			includeCurrent.setToolTipText("Include the region you are currently standing in");
			includeCurrent.addActionListener(e -> plugin.includeCurrentRegion(profile));
			regionButtons.add(includeCurrent);

			clearRegionsButton = smallButton("Clear regions");
			clearRegionsButton.setToolTipText("Remove all captured regions from this group");
			clearRegionsButton.addActionListener(e ->
			{
				int count = profile.getRegions() == null ? 0 : profile.getRegions().size();
				if (count > 1)
				{
					int confirm = JOptionPane.showConfirmDialog(
						this,
						"Clear all " + count + " captured regions from \"" + displayName() + "\"?",
						"Clear regions",
						JOptionPane.YES_NO_OPTION);
					if (confirm != JOptionPane.YES_OPTION)
					{
						return;
					}
				}
				plugin.clearRegions(profile);
			});
			regionButtons.add(clearRegionsButton);

			fields.add(regionButtons);
		}

		fields.add(ruleBox(
			"Swaps",
			"Menu entries to move to left-click, one rule per line",
			profile.getSwaps(),
			text ->
			{
				profile.setSwaps(text);
				plugin.saveProfiles();
			}));

		fields.add(ruleBox(
			"Shift-click swaps",
			"Replaces regular swaps while Shift is held, one rule per line",
			profile.getShiftSwaps(),
			text ->
			{
				profile.setShiftSwaps(text);
				plugin.saveProfiles();
			}));

		fields.add(ruleBox(
			"Hides",
			"Menu entries to remove from the menu, one rule per line",
			profile.getHides(),
			text ->
			{
				profile.setHides(text);
				plugin.saveProfiles();
			}));

		return fields;
	}

	private JComponent ruleBox(String labelText, String tooltip, String initialText, Consumer<String> onChange)
	{
		JPanel wrapper = new JPanel(new BorderLayout(0, 2));
		wrapper.setOpaque(false);
		wrapper.setBorder(new EmptyBorder(ROW_GAP, 0, 0, 0));
		wrapper.setAlignmentX(LEFT_ALIGNMENT);

		JLabel label = new JLabel(labelText);
		label.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		label.setFont(FontManager.getRunescapeSmallFont());
		wrapper.add(label, BorderLayout.NORTH);

		JTextArea area = new JTextArea(initialText == null ? "" : initialText);
		area.setToolTipText(tooltip);
		area.setBackground(ColorScheme.DARK_GRAY_COLOR);
		area.setForeground(Color.WHITE);
		area.setCaretColor(Color.WHITE);
		area.setFont(FontManager.getRunescapeSmallFont());
		area.setLineWrap(false);
		area.setBorder(new EmptyBorder(4, 4, 4, 4));
		area.getDocument().addDocumentListener(onTextChange(() -> onChange.accept(area.getText())));

		JScrollPane scroll = new JScrollPane(area);
		scroll.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
		scroll.setPreferredSize(new Dimension(0, TEXT_AREA_HEIGHT));
		wrapper.add(scroll, BorderLayout.CENTER);

		return wrapper;
	}

	private JComponent createActions(boolean canMoveUp, boolean canMoveDown)
	{
		JPanel actions = new JPanel(new GridLayout(1, 3, 4, 0));
		actions.setOpaque(false);
		actions.setBorder(new EmptyBorder(8, 0, 0, 0));

		JButton up = smallButton("\u25B2");
		up.setToolTipText("Move up");
		up.setEnabled(canMoveUp);
		up.addActionListener(e -> plugin.moveProfile(profile, -1));

		JButton down = smallButton("\u25BC");
		down.setToolTipText("Move down");
		down.setEnabled(canMoveDown);
		down.addActionListener(e -> plugin.moveProfile(profile, 1));

		JButton delete = smallButton("Delete");
		delete.addActionListener(e ->
		{
			int result = JOptionPane.showConfirmDialog(
				this,
				"Delete \"" + displayName() + "\"?",
				"Delete region swaps",
				JOptionPane.YES_NO_OPTION);
			if (result == JOptionPane.YES_OPTION)
			{
				plugin.removeProfile(profile);
			}
		});

		actions.add(up);
		actions.add(down);
		actions.add(delete);
		return actions;
	}

	private String displayName()
	{
		String name = profile.getName() == null ? "" : profile.getName().trim();
		return name.isEmpty() ? "Untitled" : name;
	}

	private static JButton smallButton(String text)
	{
		JButton button = new JButton(text);
		button.setMargin(new Insets(2, 4, 2, 4));
		button.setFont(FontManager.getRunescapeSmallFont());
		return button;
	}

	private static DocumentListener onTextChange(Runnable runnable)
	{
		return new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				runnable.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				runnable.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				runnable.run();
			}
		};
	}
}
