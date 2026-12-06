package com.BHPages;

import lombok.RequiredArgsConstructor;
import net.runelite.api.gameval.ItemID;

//Max hit estimate for an opponent. Rings, ammo, spells and offensive prayers can't be seen on other players, so they are picked or assumed.
//A weapon's own stats are read from RuneLite's item stats by the notes panel. The special attacks, ammo, spells, rings and prayers
//are constants checked against the osrs wiki: update this file when the game changes.
class BHP_MaxHit
{
    //combat styles, used to index the per style levels and gear bonuses
    static final int MELEE = 0;
    static final int RANGED = 1;
    static final int MAGIC = 2;
    //attack and defence bonuses are indexed stab, slash, crush, ranged, magic
    static final int RANGED_ATTACK = 3;
    static final int MAGIC_ATTACK = 4;

    //Weapons the user can list. Stats and special attacks are from each weapon's osrs wiki page.
    //Arguments: name, style, the item its strength, ranged strength or magic damage bonus and its hands are read from,
    //damage of one special attack hit as a percent of the max hit (0 for none), number of special attack hits
    @RequiredArgsConstructor
    enum Weapon
    {
        //always listed, must stay first. Instant special, 60% energy: two fit in one special bar only with the ornate handle (50% each)
        GRANITE_MAUL("Granite maul", MELEE, ItemID.GRANITE_MAUL, 100, 2),
        VESTAS_LONGSWORD("Vesta's longsword", MELEE, ItemID.VESTAS_LONGSWORD_BH, 120, 1),
        VOIDWAKER("Voidwaker", MELEE, ItemID.VOIDWAKER, 150, 1),
        ABYSSAL_DAGGER_BH("Abyssal dagger (bh)", MELEE, ItemID.BH_ABYSSAL_DAGGER_IMBUE, 95, 2),
        DRAGON_MACE_BH("Dragon mace (bh)", MELEE, ItemID.BH_DRAGON_MACE_IMBUE, 150, 1),
        ARMADYL_GODSWORD("Armadyl godsword", MELEE, ItemID.AGS, 100, 1)
        {
            //boosted by 10% then by 25%, rounded down in between
            @Override
            String special(int maxHit)
            {
                return String.valueOf(maxHit * 110 / 100 * 125 / 100);
            }
        },
        ANCIENT_GODSWORD("Ancient godsword", MELEE, ItemID.ANCIENT_GODSWORD, 110, 1)
        {
            //the blood sacrifice follows 8 ticks later if they stay within 5 tiles
            @Override
            String special(int maxHit)
            {
                return super.special(maxHit) + "+25";
            }
        },
        DRAGON_CLAWS("Dragon claws", MELEE, ItemID.DRAGON_CLAWS, 100, 4)
        {
            //highest sequence is max hit - 1, then half, a quarter, and a quarter + 1
            @Override
            String special(int maxHit)
            {
                int first = maxHit - 1;
                return first + "/" + (first + first / 2 + first / 4 + first / 4 + 1);
            }
        },
        BURNING_CLAWS("Burning claws", MELEE, ItemID.BONE_CLAWS, 175, 3)
        {
            //175% of the max hit split 25% - 25% - 50%, each rounded down. Burn damage is not included.
            @Override
            String special(int maxHit)
            {
                int total = maxHit * 175 / 100;
                return total * 50 / 100 + "/" + (2 * (total * 25 / 100) + total * 50 / 100);
            }
        },
        DRAGON_DAGGER("Dragon dagger", MELEE, ItemID.DRAGON_DAGGER, 115, 2),
        STATIUSS_WARHAMMER("Statius's warhammer", MELEE, ItemID.STATIUS_WARHAMMER_BH, 125, 1),
        VESTAS_SPEAR("Vesta's spear", MELEE, ItemID.VESTAS_SPEAR_BH, 100, 2)
        {
            //the second hit is up to 75% of the first
            @Override
            String special(int maxHit)
            {
                return maxHit + "/" + (maxHit + maxHit * 75 / 100);
            }
        },
        //must stay before the regular one so named() matches it first
        DRAGON_LONGSWORD_BH("Dragon longsword (bh)", MELEE, ItemID.BH_DRAGON_LONGSWORD_IMBUE, 125, 1),
        DRAGON_LONGSWORD("Dragon longsword", MELEE, ItemID.DRAGON_LONGSWORD, 125, 1),
        BARRELCHEST_ANCHOR_BH("Barrelchest anchor (bh)", MELEE, ItemID.BH_BRAIN_ANCHOR_IMBUE, 125, 1),
        DRAGON_WARHAMMER("Dragon warhammer", MELEE, ItemID.DRAGON_WARHAMMER, 150, 1),
        ELDER_MAUL("Elder maul", MELEE, ItemID.ELDER_MAUL, 100, 1), //Pulverize only adds accuracy and drains defence
        DHAROKS_GREATAXE("Dharok's greataxe", MELEE, ItemID.BARROWS_DHAROK_WEAPON, 0, 1),
        //5 soul stacks assumed: +30% strength (added to the prayer) on normal hits,
        //the special trades the stacks for 30% more damage on the unstacked max hit
        SOULREAPER_AXE("Soulreaper axe", MELEE, ItemID.SOULREAPER, 130, 1)
        {
            @Override
            String hit(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                return super.hit(level, bonus, prayerPercent + 30, arrow, bolt, spell);
            }
        },
        ABYSSAL_WHIP("Abyssal whip", MELEE, ItemID.ABYSSAL_WHIP, 0, 1),
        ABYSSAL_TENTACLE("Abyssal tentacle", MELEE, ItemID.ABYSSAL_TENTACLE, 0, 1),
        //normal hits are capped at 85% of the max hit, the special uses all of it
        OSMUMTENS_FANG("Osmumten's fang", MELEE, ItemID.OSMUMTENS_FANG, 100, 1)
        {
            @Override
            String hit(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                return String.valueOf(maxHit(level, bonus, prayerPercent, arrow, bolt, spell) * 85 / 100);
            }
        },
        GHRAZI_RAPIER("Ghrazi rapier", MELEE, ItemID.GHRAZI_RAPIER, 0, 1),
        BLADE_OF_SAELDOR("Blade of saeldor", MELEE, ItemID.BLADE_OF_SAELDOR, 0, 1),
        DRAGON_SCIMITAR("Dragon scimitar", MELEE, ItemID.DRAGON_SCIMITAR, 0, 1),
        //fires amethyst arrows at best
        MAGIC_SHORTBOW("Magic shortbow", RANGED, ItemID.MAGIC_SHORTBOW, 100, 2)
        {
            @Override
            int ammo(Arrow arrow, Bolt bolt)
            {
                return Math.min(arrow.rangedStrength, Arrow.AMETHYST.rangedStrength);
            }

            //the special ignores prayer and gear: only the boosted level and the arrows count, with a fixed style bonus of 10
            @Override
            String special(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                int hit = ((level + 10) * (ammo(arrow, bolt) + 64) + 320) / 640;
                return hit + "/" + hit * 2;
            }
        },
        DRAGON_KNIFE("Dragon knife", RANGED, ItemID.DRAGON_KNIFE, 100, 2),
        //every attack fires two arrows
        DARK_BOW("Dark bow", RANGED, ItemID.DARKBOW, 150, 2)
        {
            @Override
            int ammo(Arrow arrow, Bolt bolt)
            {
                return arrow.rangedStrength;
            }

            @Override
            String hit(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                int hit = maxHit(level, bonus, prayerPercent, arrow, bolt, spell);
                return hit + "/" + hit * 2;
            }

            //150% with dragon arrows and 130% with any other, capped at 48 per arrow
            @Override
            String special(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                int hit = Math.min(48, maxHit(level, bonus, prayerPercent, arrow, bolt, spell) * (arrow == Arrow.DRAGON ? 150 : 130) / 100);
                return hit + "/" + hit * 2;
            }
        },
        //dragon javelins (+150) assumed
        HEAVY_BALLISTA("Heavy ballista", RANGED, ItemID.HEAVY_BALLISTA, 125, 1)
        {
            @Override
            int ammo(Arrow arrow, Bolt bolt)
            {
                return 150;
            }
        },
        MORRIGANS_JAVELIN("Morrigan's javelin", RANGED, ItemID.MORRIGANS_JAVELIN_BH, 100, 1)
        {
            //the target then bleeds for 75% of the damage dealt
            @Override
            String special(int maxHit)
            {
                return maxHit + "+" + maxHit * 75 / 100;
            }
        },
        MORRIGANS_THROWING_AXE("Morrigan's throwing axe", RANGED, ItemID.MORRIGANS_THROWNAXE_BH, 150, 1),
        //crossbows: the hit reads "max hit+enchanted bolt effect". The rune crossbow can't fire dragon bolts, the others are assumed to
        RUNE_CROSSBOW("Rune crossbow", RANGED, ItemID.XBOWS_CROSSBOW_RUNITE, 0, 1),
        //bolt effects can't activate on its special
        DRAGON_CROSSBOW("Dragon crossbow", RANGED, ItemID.XBOWS_CROSSBOW_DRAGON, 120, 1),
        //the special only adds accuracy
        ARMADYL_CROSSBOW("Armadyl crossbow", RANGED, ItemID.ACB, 0, 1),
        //bolt effects are stronger, and the special guarantees one
        ZARYTE_CROSSBOW("Zaryte crossbow", RANGED, ItemID.ZARYTE_XBOW, 100, 1)
        {
            @Override
            String special(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                int hit = maxHit(level, bonus, prayerPercent, arrow, bolt, spell);
                return String.valueOf(hit + bolt.effect(hit, level, true));
            }
        },
        //the hunters' crossbows only fire their own bolts, which have no effect to add. The stronger of the two is assumed:
        //moonlight antler bolts (+60) over sunlight antler bolts (+55)
        HUNTERS_SUNLIGHT_CROSSBOW("Hunters' sunlight crossbow", RANGED, ItemID.HUNTING_CROSSBOW_SUNLIGHT, 0, 1)
        {
            @Override
            int ammo(Arrow arrow, Bolt bolt)
            {
                return 60;
            }
        },
        //long kebbit bolts (+38) over kebbit bolts (+28)
        HUNTERS_CROSSBOW("Hunters' crossbow", RANGED, ItemID.HUNTING_CROSSBOW, 0, 1)
        {
            @Override
            int ammo(Arrow arrow, Bolt bolt)
            {
                return 38;
            }
        },
        //magic: the hit is the picked spell
        //the specials are spells of their own, their base max hit grows with the boosted magic level up to a cap
        VOLATILE_NIGHTMARE_STAFF("Volatile nightmare staff", MAGIC, ItemID.NIGHTMARE_STAFF_VOLATILE, 100, 1)
        {
            @Override
            String special(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                return String.valueOf(magicHit(Math.min(58 * level / 99 + 1, 58), bonus + prayerPercent * 10));
            }
        },
        ELDRITCH_NIGHTMARE_STAFF("Eldritch nightmare staff", MAGIC, ItemID.NIGHTMARE_STAFF_ELDRITCH, 100, 1)
        {
            @Override
            String special(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
            {
                return String.valueOf(magicHit(Math.min(44 * level / 99 + 1, 44), bonus + prayerPercent * 10));
            }
        },
        KODAI_WAND("Kodai wand", MAGIC, ItemID.KODAI_WAND, 0, 1),
        TOXIC_STAFF_OF_THE_DEAD("Toxic staff of the dead", MAGIC, ItemID.TOXIC_SOTD_CHARGED, 0, 1),
        STAFF_OF_THE_DEAD("Staff of the dead", MAGIC, ItemID.SOTD, 0, 1),
        ANCIENT_SCEPTRE("Ancient sceptre", MAGIC, ItemID.ANCIENT_SCEPTRE, 0, 1),
        ZURIELS_STAFF("Zuriel's staff", MAGIC, ItemID.ZURIELS_STAFF_BH, 0, 1),
        AHRIMS_STAFF("Ahrim's staff", MAGIC, ItemID.BARROWS_AHRIM_WEAPON, 0, 1),
        ANCIENT_STAFF("Ancient staff", MAGIC, ItemID.STAFF_OF_ZAROS, 0, 1);

        final String displayName;
        final int style;
        final int itemId;
        private final int specialPercent;
        private final int specialHits;

        private boolean crossbow()
        {
            return this == RUNE_CROSSBOW || this == DRAGON_CROSSBOW || this == ARMADYL_CROSSBOW || this == ZARYTE_CROSSBOW;
        }

        //ranged strength of the ammo fired, for the weapons whose ammo is picked
        int ammo(Arrow arrow, Bolt bolt)
        {
            if (!crossbow())
            {
                return 0;
            }
            return this == RUNE_CROSSBOW ? bolt.rangedStrength : Bolt.DRAGON_RANGED_STRENGTH;
        }

        //level is the boosted level of the weapon's style, bonus the gear total of that style with this weapon but without its ammo
        int maxHit(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
        {
            return style == MAGIC
                    ? spell.maxHit(bonus + prayerPercent * 10)
                    : BHP_MaxHit.maxHit(level, bonus + ammo(arrow, bolt), prayerPercent);
        }

        String hit(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
        {
            int hit = maxHit(level, bonus, prayerPercent, arrow, bolt, spell);
            return crossbow() ? hit + "+" + bolt.effect(hit, level, this == ZARYTE_CROSSBOW) : String.valueOf(hit);
        }

        String special(int level, int bonus, int prayerPercent, Arrow arrow, Bolt bolt, Spell spell)
        {
            return special(maxHit(level, bonus, prayerPercent, arrow, bolt, spell));
        }

        //"hit", or "one hit/all hits" when the special lands more than once
        String special(int maxHit)
        {
            if (specialPercent == 0)
            {
                return "";
            }

            int hit = maxHit * specialPercent / 100;
            return specialHits == 1 ? String.valueOf(hit) : hit + "/" + hit * specialHits;
        }

        //The chance the special attack hits, from the rolls of a normal attack (osrs wiki, Special attacks).
        //For the weapons that hit more than once it is the chance of each hit, the claws aside.
        //shortcut: specials roll against the same defence as the normal attack unless noted
        double specialChance(int attackRoll, int defenceRoll)
        {
            switch (this)
            {
                case VOIDWAKER: //always hits
                    return 1;
                case VESTAS_LONGSWORD: //rolls against a quarter of the defence
                    return hitChance(attackRoll, defenceRoll / 4);
                case ARMADYL_GODSWORD:
                case ANCIENT_GODSWORD:
                case BARRELCHEST_ANCHOR_BH:
                case ARMADYL_CROSSBOW:
                case ZARYTE_CROSSBOW:
                    return hitChance(attackRoll * 2, defenceRoll);
                case SOULREAPER_AXE: //12% for each of the 5 soul stacks
                    return hitChance(attackRoll * 160 / 100, defenceRoll);
                case OSMUMTENS_FANG:
                case MORRIGANS_JAVELIN:
                case MORRIGANS_THROWING_AXE:
                case VOLATILE_NIGHTMARE_STAFF:
                    return hitChance(attackRoll * 150 / 100, defenceRoll);
                case MAGIC_SHORTBOW:
                    return hitChance(attackRoll * 143 / 100, defenceRoll);
                case DRAGON_MACE_BH: //rolls against 60% of the crush defence
                    return hitChance(attackRoll * 125 / 100, defenceRoll * 60 / 100);
                case ABYSSAL_DAGGER_BH: //one roll decides both hits
                case DRAGON_LONGSWORD_BH:
                case ELDER_MAUL:
                case HEAVY_BALLISTA:
                    return hitChance(attackRoll * 125 / 100, defenceRoll);
                case DRAGON_DAGGER:
                    return hitChance(attackRoll * 115 / 100, defenceRoll);
                case DRAGON_CLAWS: //rolls up to 4 times and deals damage once one lands, less the later it does
                    return 1 - Math.pow(1 - hitChance(attackRoll, defenceRoll), 4);
                case BURNING_CLAWS: //3 attacks, the ones after the first to land can't miss
                    return 1 - Math.pow(1 - hitChance(attackRoll, defenceRoll), 3);
                default:
                    return hitChance(attackRoll, defenceRoll);
            }
        }

        //The weapon an item name belongs to, variants like (or), (bh) and (p++) included, or null when it isn't one of these
        static Weapon named(String itemName)
        {
            for (Weapon weapon : values())
            {
                if (itemName.toLowerCase().startsWith(weapon.displayName.toLowerCase()))
                {
                    return weapon;
                }
            }
            return null;
        }
    }

    @RequiredArgsConstructor
    enum Arrow
    {
        RUNE("Rune arrows", 49),
        AMETHYST("Amethyst arrows", 55),
        DRAGON("Dragon arrows", 60);

        private final String name;
        final int rangedStrength;

        @Override
        public String toString()
        {
            return name + " (+" + rangedStrength + ")";
        }
    }

    //Enchanted bolts. effect() is the most damage the bolt effect adds to a hit (osrs wiki, Enchanted bolts and each bolt's page),
    //the zaryte crossbow makes the effects stronger.
    @RequiredArgsConstructor
    enum Bolt
    {
        DIAMOND("Diamond bolts (e)", 105)
        {
            //max hit raised by 15%
            @Override
            int effect(int maxHit, int rangedLevel, boolean zaryte)
            {
                return maxHit * (zaryte ? 26 : 15) / 100;
            }
        },
        DRAGONSTONE("Dragonstone bolts (e)", 117)
        {
            //20% of the boosted ranged level. Antifire and Protect from Magic block it.
            @Override
            int effect(int maxHit, int rangedLevel, boolean zaryte)
            {
                return rangedLevel * (zaryte ? 22 : 20) / 100;
            }
        },
        OPAL("Opal bolts (e)", 14)
        {
            //10% of the boosted ranged level
            @Override
            int effect(int maxHit, int rangedLevel, boolean zaryte)
            {
                return rangedLevel / (zaryte ? 9 : 10);
            }
        },
        ONYX("Onyx bolts (e)", 120)
        {
            //20% extra damage
            @Override
            int effect(int maxHit, int rangedLevel, boolean zaryte)
            {
                return maxHit * (zaryte ? 32 : 20) / 100;
            }
        },
        RUBY("Ruby bolts (e)", 103)
        {
            //the hit becomes 20% of the target's current hitpoints instead, which only adds damage when that is over the max hit.
            //shortcut: assumes you are at 121 hitpoints (99 boosted by an anglerfish), read the real hitpoints if that is too cautious
            @Override
            int effect(int maxHit, int rangedLevel, boolean zaryte)
            {
                return Math.max(0, 121 * (zaryte ? 22 : 20) / 100 - maxHit);
            }
        };

        //every gem tipped dragon bolt has the same ranged strength
        static final int DRAGON_RANGED_STRENGTH = 122;

        private final String name;
        final int rangedStrength;

        //the most the bolt effect adds on top of the max hit
        abstract int effect(int maxHit, int rangedLevel, boolean zaryte);

        @Override
        public String toString()
        {
            return name;
        }
    }

    //Base max hits from the osrs wiki, Maximum magic hit
    @RequiredArgsConstructor
    enum Spell
    {
        ICE_BARRAGE("Ice Barrage", 30, 100),
        BLOOD_BARRAGE("Blood Barrage", 29, 100),
        ICE_BLITZ("Ice Blitz", 26, 100),
        BLOOD_BLITZ("Blood Blitz", 25, 100),
        ICE_BURST("Ice Burst", 22, 100),
        FIRE_SURGE("Fire Surge", 24, 100),
        //a charged tome of fire adds 50% to fire spells against players
        FIRE_SURGE_TOME("Fire Surge + tome", 24, 150),
        FIRE_WAVE("Fire Wave", 20, 100),
        //20, and 10 more under Charge with the god cape
        GOD_SPELL_CHARGE("God spell + Charge", 30, 100);

        private final String name;
        private final int baseHit;
        private final int tomePercent;

        int maxHit(int damageTenths)
        {
            return magicHit(baseHit, damageTenths) * tomePercent / 100;
        }

        @Override
        public String toString()
        {
            return name + " (" + baseHit + ")";
        }
    }

    enum Ring
    {
        RECOIL("Recoil / other", 0, 0, 0),
        BERSERKER("Berserker ring", 4, 0, 0),
        BRIMSTONE("Brimstone ring", 4, 0, 0, 4, 4, 4, 4, 6),
        BELLATOR("Bellator ring", 6, 0, 0, 0, 20, 0, 0, 0),
        BERSERKER_I("Berserker ring (i)", 8, 0, 0),
        ULTOR("Ultor ring", 12, 0, 0),
        VENATOR("Venator ring", 0, 2, 0, 0, 0, 0, 10, 0),
        MAGUS("Magus ring", 0, 0, 20, 0, 0, 0, 0, 15);

        private final String name;
        //strength, ranged strength and magic damage in tenths of a percent, indexed by style
        final int[] bonus;
        //stab, slash, crush, ranged and magic attack
        final int[] attack;

        Ring(String name, int strength, int rangedStrength, int magicDamageTenths, int... attack)
        {
            this.name = name;
            this.bonus = new int[]{strength, rangedStrength, magicDamageTenths};
            this.attack = attack.length == 0 ? new int[5] : attack;
        }

        @Override
        public String toString()
        {
            if (bonus[RANGED] != 0)
            {
                return name + " (+" + bonus[RANGED] + " ranged)";
            }
            if (bonus[MAGIC] != 0)
            {
                return name + " (+" + bonus[MAGIC] / 10 + "% magic)";
            }
            return name + " (+" + bonus[MELEE] + ")";
        }
    }

    //Arguments: name, strength (or magic damage) percent, attack percent.
    //Ultimate Strength is taken to be used with Incredible Reflexes.
    @RequiredArgsConstructor
    enum OffensivePrayer
    {
        NONE("No melee prayer", 0, 0),
        ULTIMATE_STRENGTH("Ultimate Strength", 15, 15),
        CHIVALRY("Chivalry", 18, 15),
        PIETY("Piety", 23, 20),
        ZEAL("Zeal", 28, 25),
        NO_RANGED("No ranged prayer", 0, 0),
        EAGLE_EYE("Eagle Eye", 15, 15),
        DEADEYE("Deadeye", 18, 18),
        RIGOUR("Rigour", 23, 20),
        NO_MAGIC("No magic prayer", 0, 0),
        MYSTIC_LORE("Mystic Lore", 1, 10),
        MYSTIC_MIGHT("Mystic Might", 2, 15),
        MYSTIC_VIGOUR("Mystic Vigour", 3, 18),
        AUGURY("Augury", 4, 25);

        static final OffensivePrayer[] MELEE_PRAYERS = {NONE, ULTIMATE_STRENGTH, CHIVALRY, PIETY, ZEAL};
        static final OffensivePrayer[] RANGED_PRAYERS = {NO_RANGED, EAGLE_EYE, DEADEYE, RIGOUR};
        static final OffensivePrayer[] MAGIC_PRAYERS = {NO_MAGIC, MYSTIC_LORE, MYSTIC_MIGHT, MYSTIC_VIGOUR, AUGURY};

        private final String name;
        final int strengthPercent;
        final int attackPercent;

        @Override
        public String toString()
        {
            return name + " (+" + strengthPercent + "%)";
        }
    }

    //super combat: floor(level * 15%) + 5 (osrs wiki, Super combat potion)
    static int superCombat(int strengthLevel)
    {
        return strengthLevel + 5 + strengthLevel * 15 / 100;
    }

    //ranging potion: floor(level * 10%) + 4 (osrs wiki, Ranging potion)
    static int rangingPotion(int rangedLevel)
    {
        return rangedLevel + 4 + rangedLevel / 10;
    }

    //saturated heart: floor(level * 10%) + 4 (osrs wiki, Saturated heart). Only the nightmare staff specials use the magic level.
    static int saturatedHeart(int magicLevel)
    {
        return magicLevel + 4 + magicLevel / 10;
    }

    //osrs wiki, Maximum magic hit: floor(base max hit * (1 + magic damage from gear + prayer)), in tenths of a percent as gear has halves
    //shortcut: no virtus or void bonuses, add inputs if users need them
    static int magicHit(int baseHit, int damageTenths)
    {
        return baseHit * (1000 + damageTenths) / 1000;
    }

    //osrs wiki, Maximum melee hit and Maximum ranged hit: the same formula with the strength or the ranged level and bonus.
    //The highest hitting style (aggressive / accurate, +3) is assumed as the worst case.
    //shortcut: no set effects (void, dharok, obsidian), add inputs if users need them
    static int maxHit(int boostedLevel, int strengthBonus, int prayerPercent)
    {
        int effective = boostedLevel * (100 + prayerPercent) / 100 + 3 + 8;
        return (effective * (strengthBonus + 64) + 320) / 640; //integer form of floor(0.5 + effective * (bonus + 64) / 640)
    }

    //The bonus a weapon attacks with: ranged or magic for those styles, the highest of its stab, slash and crush for melee
    static int attackType(int style, int[] weaponAttack)
    {
        if (style != MELEE)
        {
            return style == RANGED ? RANGED_ATTACK : MAGIC_ATTACK;
        }

        int type = 0;
        for (int i = 1; i < 3; i++)
        {
            if (weaponAttack[i] > weaponAttack[type])
            {
                type = i;
            }
        }
        return type;
    }

    //osrs wiki, Damage per second/Melee, /Ranged and /Magic: floor(level * prayer) + style + 8, times the attack bonus + 64.
    //The accurate style (+3) is assumed as the worst case. Spells have no style and a constant of 9.
    static int attackRoll(int style, int boostedLevel, int prayerPercent, int attackBonus)
    {
        int effective = boostedLevel * (100 + prayerPercent) / 100 + (style == MAGIC ? 9 : 3 + 8);
        return effective * Math.max(0, attackBonus + 64);
    }

    //Your defence rolls against stab, slash, crush, ranged and magic: floor(defence * prayer) + 8, times the defence bonus + 64.
    //Against magic the level is 70% of your magic and 30% of your defence (osrs wiki, Defence).
    //shortcut: no +3 or +1 for your own defensive or controlled style, and the wiki doesn't say how the 70 / 30 split
    //rounds, so each part is rounded down. Read your attack style if the chance needs to be tighter
    static int[] defenceRolls(int defence, int magic, int defencePrayerPercent, int magicPrayerPercent, int[] defenceBonus)
    {
        int level = defence * (100 + defencePrayerPercent) / 100;
        int magicLevel = magic * (100 + magicPrayerPercent) / 100 * 7 / 10 + level * 3 / 10;

        int[] rolls = new int[5];
        for (int type = 0; type < 5; type++)
        {
            rolls[type] = ((type == MAGIC_ATTACK ? magicLevel : level) + 8) * Math.max(0, defenceBonus[type] + 64);
        }
        return rolls;
    }

    //osrs wiki, Damage per second/Melee, step seven
    static double hitChance(int attackRoll, int defenceRoll)
    {
        return attackRoll > defenceRoll
                ? 1 - (defenceRoll + 2) / (2.0 * (attackRoll + 1))
                : attackRoll / (2.0 * (defenceRoll + 1));
    }

    //Style of a weapon that isn't in the table, from its attack bonuses: the highest one wins, melee on a tie
    static int styleOf(int meleeAttack, int rangedAttack, int magicAttack)
    {
        if (rangedAttack > Math.max(meleeAttack, magicAttack))
        {
            return RANGED;
        }
        return magicAttack > meleeAttack ? MAGIC : MELEE;
    }
}
