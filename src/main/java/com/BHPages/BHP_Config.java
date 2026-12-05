package com.BHPages;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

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

	//managed from the dropdown in the notes panel, the granite maul is always listed so it isn't stored here
	@ConfigItem(
			keyName = "maxHitWeapons",
			name = "Max hit weapons",
			description = "Weapons listed in the max hit estimate.",
			hidden = true
	)
	default Set<BHP_MaxHit.Weapon> maxHitWeapons()
	{
		return EnumSet.of(BHP_MaxHit.Weapon.VESTAS_LONGSWORD, BHP_MaxHit.Weapon.VOIDWAKER,
				BHP_MaxHit.Weapon.ABYSSAL_DAGGER_BH, BHP_MaxHit.Weapon.DRAGON_MACE_BH);
	}

	@ConfigItem(
			keyName = "maxHitWeapons",
			name = "",
			description = ""
	)
	void maxHitWeapons(Set<BHP_MaxHit.Weapon> weapons);

}
