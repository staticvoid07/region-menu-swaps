package com.regionmenuswaps;

import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class MenuRuleTest
{
	@Test
	public void ignoresBlankAndCommentLines()
	{
		assertNull(MenuRule.parse(""));
		assertNull(MenuRule.parse("   "));
		assertNull(MenuRule.parse("// note"));
		assertNull(MenuRule.parse("# note"));
		assertNull(MenuRule.parse(", max cape"));
		assertNull(MenuRule.parse("12342:"));
	}

	@Test
	public void ruleWithoutRegionsAppliesEverywhere()
	{
		MenuRule rule = MenuRule.parse("Crafting guild, Max cape");
		assertTrue(rule.getRegions().isEmpty());
		assertTrue(rule.appliesIn(12342));
		assertTrue(rule.appliesIn(-1));
		assertTrue(rule.matches("crafting guild", "max cape", "wear", "max cape"));
		assertFalse(rule.matches("crafting guild", "max hood", "", ""));
		assertFalse(rule.matches("tele to poh", "max cape", "", ""));
	}

	@Test
	public void parsesRegionPrefix()
	{
		MenuRule rule = MenuRule.parse(" 12342, 11828 : Crafting guild, Max cape");
		assertEquals(2, rule.getRegions().size());
		assertTrue(rule.appliesIn(12342));
		assertTrue(rule.appliesIn(11828));
		assertFalse(rule.appliesIn(12850));
		assertTrue(rule.matches("crafting guild", "max cape", "", ""));

		MenuRule star = MenuRule.parse("*: Bank, Banker");
		assertTrue(star.getRegions().isEmpty());
		assertTrue(star.matches("bank", "banker", "", ""));
	}

	@Test
	public void colonInTextIsNotARegionPrefix()
	{
		MenuRule rule = MenuRule.parse("Teleport: home, *");
		assertTrue(rule.getRegions().isEmpty());
		assertTrue(rule.matches("teleport: home", "anything", "", ""));
	}

	@Test
	public void missingFieldsMatchAnything()
	{
		MenuRule rule = MenuRule.parse("Use");
		assertTrue(rule.matches("use", "rune pouch", "", ""));
		assertTrue(rule.matches("use", "", "drop", "rune pouch"));
		assertFalse(rule.matches("use-quickly", "rune pouch", "", ""));
	}

	@Test
	public void wildcards()
	{
		MenuRule rule = MenuRule.parse("Withdraw-*, *rune*");
		assertTrue(rule.matches("withdraw-all", "fire rune", "", ""));
		assertTrue(rule.matches("withdraw-1", "rune pouch", "", ""));
		assertFalse(rule.matches("deposit-all", "fire rune", "", ""));
		assertFalse(rule.matches("withdraw-all", "coins", "", ""));

		MenuRule regexChars = MenuRule.parse("Pick (1)*");
		assertTrue(regexChars.matches("pick (1) now", "", "", ""));
		assertFalse(regexChars.matches("pick 1", "", "", ""));
	}

	@Test
	public void topEntryConditions()
	{
		MenuRule rule = MenuRule.parse("Empty, Rune pouch, Fill");
		assertTrue(rule.matches("empty", "rune pouch", "fill", "rune pouch"));
		assertFalse(rule.matches("empty", "rune pouch", "open", "rune pouch"));

		MenuRule topTarget = MenuRule.parse("Walk here, , , Fire*");
		assertTrue(topTarget.matches("walk here", "", "light", "fire"));
		assertFalse(topTarget.matches("walk here", "", "light", "logs"));
	}

	@Test
	public void parseAllKeepsOrder()
	{
		List<MenuRule> rules = MenuRule.parseAll("a\n\n// skip\n12342: b\nc, d\n");
		assertEquals(3, rules.size());
		assertTrue(rules.get(0).matches("a", "", "", ""));
		assertTrue(rules.get(1).matches("b", "", "", ""));
		assertFalse(rules.get(1).appliesIn(1));
		assertTrue(rules.get(2).matches("c", "d", "", ""));
	}
}
