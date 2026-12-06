package com.BHPages;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

import java.util.EnumSet;
import java.util.Set;

@ConfigGroup("BH Pages")
public interface BHP_Config extends Config
{
	@ConfigItem(
			position = 1,
			keyName = "virtualLevels",
			name = "Display virtual levels",
			description = "Display levels over 99 in the hiscore panel."
	)
	default boolean virtualLevels()
	{
		return true;
	}

	@ConfigItem(
			position = 2,
			keyName = "autocomplete",
			name = "Autocomplete",
			description = "Predict names when typing a name to lookup."
	)
	default boolean autocomplete()
	{
		return true;
	}

	@ConfigItem(
			position = 3,
			keyName = "playerOption",
			name = "Player lookup option",
			description = "Add BH Lookup option to players."
	)
	default boolean playerOption()
	{
		return true;
	}

	@ConfigItem(
			position = 4,
			keyName = "bossPanel",
			name = "Show boss kc on lookups",
			description = "Add the boss kc panel below LMS/BH kc"
	)
	default boolean bossPanel()
	{
		return false;
	}

	@ConfigItem(
			position = 5,
			keyName = "maxHitPanel",
			name = "Show max hit estimate",
			description = "Add the max hit estimate (Inspect gear) below LMS/BH kc"
	)
	default boolean maxHitPanel()
	{
		return true;
	}

	@Range(min = 1)
	@ConfigItem(
			position = 6,
			keyName = "maxSavedWeapons",
			name = "Saved weapons per opponent",
			description = "How many different weapons are remembered for each opponent you inspect, the most recent ones are kept. Lower it to keep the saved gear file small."
	)
	default int maxSavedWeapons()
	{
		return 3;
	}

	@ConfigItem(
			position = 7,
			keyName = "showMelee",
			name = "Show melee options",
			description = "Show the melee prayer picker in the max hit estimate. Turn off if your opponents do not use melee."
	)
	default boolean showMelee()
	{
		return true;
	}

	@ConfigItem(
			position = 8,
			keyName = "showRanged",
			name = "Show ranged options",
			description = "Show the ranged prayer, arrow and bolt pickers in the max hit estimate. Turn off if your opponents do not use ranged."
	)
	default boolean showRanged()
	{
		return true;
	}

	@ConfigItem(
			position = 9,
			keyName = "showMagic",
			name = "Show magic options",
			description = "Show the magic prayer and spell pickers in the max hit estimate. Turn off if your opponents do not use magic."
	)
	default boolean showMagic()
	{
		return true;
	}

	@ConfigItem(
			position = 10,
			keyName = "hitChance",
			name = "Show hit chance",
			description = "Show your opponent's chance to hit you next to each max hit, worked out from their gear and your current gear, prayers and levels."
	)
	default boolean hitChance()
	{
		return true;
	}

	@ConfigItem(
			position = 11,
			keyName = "maxHitTooltip",
			name = "Show max hit tooltip",
			description = "Show the gear and notes tooltip when hovering the max hit estimate."
	)
	default boolean maxHitTooltip()
	{
		return true;
	}

	//managed from the dropdown in the notes panel
	@ConfigItem(
			keyName = "maxHitWeapons",
			name = "Max hit weapons",
			description = "Weapons listed in the max hit estimate.",
			hidden = true
	)
	default Set<BHP_MaxHit.Weapon> maxHitWeapons()
	{
		return EnumSet.noneOf(BHP_MaxHit.Weapon.class);
	}

	@ConfigItem(
			keyName = "maxHitWeapons",
			name = "",
			description = ""
	)
	void maxHitWeapons(Set<BHP_MaxHit.Weapon> weapons);

}
