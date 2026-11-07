package com.regionmenuswaps;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * A single swap or hide rule, parsed from one line of config text.
 * <p>
 * Syntax: {@code [regionIds:] option[, target[, topOption[, topTarget]]]}
 * <ul>
 *     <li>{@code regionIds} is an optional comma separated list of region IDs. Without it (or with {@code *}),
 *     the rule applies everywhere.</li>
 *     <li>Each text field is case insensitive and supports {@code *} as a wildcard. An empty field matches
 *     anything.</li>
 *     <li>{@code topOption}/{@code topTarget} restrict the rule to menus whose current left-click entry
 *     matches.</li>
 *     <li>Lines starting with {@code //} or {@code #} are ignored.</li>
 * </ul>
 */
@Getter
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class MenuRule
{
	private static final Pattern REGION_PREFIX = Pattern.compile("^\\s*(\\*|[\\d\\s,]*\\d[\\d\\s,]*)\\s*:(.*)$");

	/**
	 * Regions this rule is active in. Empty means every region.
	 */
	private final Set<Integer> regions;
	/**
	 * A null pattern matches anything.
	 */
	private final Pattern option;
	private final Pattern target;
	private final Pattern topOption;
	private final Pattern topTarget;

	boolean appliesIn(int regionId)
	{
		return regions.isEmpty() || regions.contains(regionId);
	}

	/**
	 * All arguments must already be standardized (tags removed, lower case, trimmed).
	 */
	boolean matches(String option, String target, String topOption, String topTarget)
	{
		return matches(this.option, option)
			&& matches(this.target, target)
			&& matches(this.topOption, topOption)
			&& matches(this.topTarget, topTarget);
	}

	private static boolean matches(Pattern pattern, String text)
	{
		return pattern == null || pattern.matcher(text).matches();
	}

	static List<MenuRule> parseAll(String text)
	{
		if (text == null || text.isEmpty())
		{
			return Collections.emptyList();
		}

		List<MenuRule> rules = new ArrayList<>();
		for (String line : text.split("\n"))
		{
			MenuRule rule = parse(line);
			if (rule != null)
			{
				rules.add(rule);
			}
		}
		return Collections.unmodifiableList(rules);
	}

	/**
	 * @return the parsed rule, or null if the line is blank, a comment, or has no option.
	 */
	static MenuRule parse(String line)
	{
		String s = line.trim();
		if (s.isEmpty() || s.startsWith("//") || s.startsWith("#"))
		{
			return null;
		}

		Set<Integer> regions = Collections.emptySet();
		Matcher m = REGION_PREFIX.matcher(s);
		if (m.matches())
		{
			regions = parseRegions(m.group(1));
			s = m.group(2);
		}

		String[] parts = s.split(",", -1);
		Pattern option = compile(parts[0]);
		if (option == null)
		{
			return null;
		}

		return new MenuRule(
			regions,
			option,
			parts.length > 1 ? compile(parts[1]) : null,
			parts.length > 2 ? compile(parts[2]) : null,
			parts.length > 3 ? compile(parts[3]) : null
		);
	}

	private static Set<Integer> parseRegions(String s)
	{
		if (s.trim().equals("*"))
		{
			return Collections.emptySet();
		}

		Set<Integer> regions = new HashSet<>();
		for (String id : s.split(","))
		{
			id = id.trim();
			if (id.isEmpty())
			{
				continue;
			}
			try
			{
				regions.add(Integer.parseInt(id));
			}
			catch (NumberFormatException ignored)
			{
				// out of int range, skip
			}
		}
		return Collections.unmodifiableSet(regions);
	}

	/**
	 * Turns a wildcard expression into a pattern. Returns null for an empty field or a lone {@code *},
	 * both of which match anything.
	 */
	static Pattern compile(String text)
	{
		String s = text.trim().toLowerCase();
		if (s.isEmpty() || s.matches("\\*+"))
		{
			return null;
		}

		StringBuilder regex = new StringBuilder();
		int start = 0;
		int star;
		while ((star = s.indexOf('*', start)) != -1)
		{
			if (star > start)
			{
				regex.append(Pattern.quote(s.substring(start, star)));
			}
			regex.append(".*");
			start = star + 1;
		}
		if (start < s.length())
		{
			regex.append(Pattern.quote(s.substring(start)));
		}
		return Pattern.compile(regex.toString(), Pattern.DOTALL);
	}
}
