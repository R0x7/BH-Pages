package com.BHPages;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.BHPages.session.SavedGear;
import com.BHPages.session.SessionHandler;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;

public class BHP_MaxHitTest
{
    @Test
    public void maxHit()
    {
        //osrs wiki "Maximum melee hit": the F2P max hit is 31 at 99 str with a strength potion (+12),
        //Ultimate Strength, rune 2h (+70), amulet of strength (+10) and gold decorative boots (+1)
        assertEquals(31, BHP_MaxHit.maxHit(111, 81, BHP_MaxHit.OffensivePrayer.ULTIMATE_STRENGTH.strengthPercent));

        //99 str with a super combat is 118
        assertEquals(118, BHP_MaxHit.superCombat(99));
        //no prayer, no gear: 118 + 11 = 129, floor(0.5 + 129 * 64 / 640) = 13
        assertEquals(13, BHP_MaxHit.maxHit(118, 0, 0));
        //piety: floor(118 * 1.23) + 11 = 156, floor(0.5 + 156 * 259 / 640) = 63
        assertEquals(63, BHP_MaxHit.maxHit(118, 195, BHP_MaxHit.OffensivePrayer.PIETY.strengthPercent));
        //zeal: floor(118 * 1.28) + 11 = 162, floor(0.5 + 162 * 259 / 640) = 66
        assertEquals(66, BHP_MaxHit.maxHit(118, 195, BHP_MaxHit.OffensivePrayer.ZEAL.strengthPercent));
    }

    @Test
    public void special()
    {
        //best gear with ultor is +148 with a granite maul, 52 with piety
        int maxHit = BHP_MaxHit.maxHit(118, 148, BHP_MaxHit.OffensivePrayer.PIETY.strengthPercent);
        assertEquals(52, maxHit);
        assertEquals("52/104", BHP_MaxHit.Weapon.GRANITE_MAUL.special(maxHit));
        assertEquals("62", BHP_MaxHit.Weapon.VESTAS_LONGSWORD.special(maxHit)); //floor(52 * 1.2)
        assertEquals("78", BHP_MaxHit.Weapon.VOIDWAKER.special(maxHit)); //floor(52 * 1.5)
        assertEquals("49/98", BHP_MaxHit.Weapon.ABYSSAL_DAGGER_BH.special(maxHit)); //floor(52 * 0.95) twice
        assertEquals("71", BHP_MaxHit.Weapon.ARMADYL_GODSWORD.special(maxHit)); //floor(floor(52 * 1.1) * 1.25)
        assertEquals("57+25", BHP_MaxHit.Weapon.ANCIENT_GODSWORD.special(maxHit));
        assertEquals("52/91", BHP_MaxHit.Weapon.VESTAS_SPEAR.special(maxHit)); //52 + floor(52 * 0.75)
        assertEquals("52", BHP_MaxHit.Weapon.ELDER_MAUL.special(maxHit)); //has a special, with no extra damage
        assertEquals("", BHP_MaxHit.Weapon.ABYSSAL_WHIP.special(maxHit)); //no special at all

        //osrs wiki "Dragon claws": the highest sequence against players is 45-22-11-12, 90 in total (a max hit of 46)
        assertEquals("45/90", BHP_MaxHit.Weapon.DRAGON_CLAWS.special(46));
        //osrs wiki "Burning claws": a max hit of 39 gives up to 68 damage, split 17-17-34
        assertEquals("34/68", BHP_MaxHit.Weapon.BURNING_CLAWS.special(39));
    }

    //what the ranged and magic rows are given when nothing else is said: dragon arrows, dragonstone bolts and ice barrage
    private static String hit(BHP_MaxHit.Weapon weapon, int level, int bonus, int prayer)
    {
        return weapon.hit(level, bonus, prayer, BHP_MaxHit.Arrow.DRAGON, BHP_MaxHit.Bolt.DRAGONSTONE, BHP_MaxHit.Spell.ICE_BARRAGE);
    }

    private static String special(BHP_MaxHit.Weapon weapon, int level, int bonus, int prayer)
    {
        return weapon.special(level, bonus, prayer, BHP_MaxHit.Arrow.DRAGON, BHP_MaxHit.Bolt.DRAGONSTONE, BHP_MaxHit.Spell.ICE_BARRAGE);
    }

    @Test
    public void weaponRules()
    {
        //soulreaper axe at 5 stacks: floor(118 * (1.23 + 0.30)) + 11 = 191, floor(0.5 + 191 * 264 / 640) = 79.
        //its special is 30% on top of the unstacked 64
        assertEquals("79", hit(BHP_MaxHit.Weapon.SOULREAPER_AXE, 118, 200, 23));
        assertEquals("83", special(BHP_MaxHit.Weapon.SOULREAPER_AXE, 118, 200, 23));
        //osmumten's fang: normal hits stop at 85% of the max hit (floor(64 * 0.85)), the special uses all of it
        assertEquals("54", hit(BHP_MaxHit.Weapon.OSMUMTENS_FANG, 118, 200, 23));
        assertEquals("64", special(BHP_MaxHit.Weapon.OSMUMTENS_FANG, 118, 200, 23));
        assertEquals("50+37", BHP_MaxHit.Weapon.MORRIGANS_JAVELIN.special(50));
    }

    @Test
    public void bows()
    {
        //99 ranged with a ranging potion is 112, floor(112 * 1.23) + 11 = 148 with rigour
        assertEquals(112, BHP_MaxHit.rangingPotion(99));

        //the magic shortbow can't fire dragon arrows, so it gets amethyst (+55): floor(0.5 + 148 * (25 + 55 + 64) / 640) = 33
        assertEquals("33", hit(BHP_MaxHit.Weapon.MAGIC_SHORTBOW, 112, 25, 23));
        //osrs wiki "Magic shortbow (i)": floor(0.5 + (112 + 10) * (55 + 64) / 640) = 23 per arrow, whatever the gear and prayer
        assertEquals("23/46", special(BHP_MaxHit.Weapon.MAGIC_SHORTBOW, 112, 25, 23));
        //rune arrows (+49): floor(0.5 + 122 * 113 / 640) = 22
        assertEquals("22/44", BHP_MaxHit.Weapon.MAGIC_SHORTBOW.special(112, 25, 23, BHP_MaxHit.Arrow.RUNE, null, null));

        //dark bow fires two arrows: floor(0.5 + 148 * (10 + 60 + 64) / 640) = 31 each with dragon arrows.
        //the special is 150% with dragon arrows and 130% with others, capped at 48 each
        assertEquals("31/62", hit(BHP_MaxHit.Weapon.DARK_BOW, 112, 10, 23));
        assertEquals("46/92", special(BHP_MaxHit.Weapon.DARK_BOW, 112, 10, 23));
        assertEquals("48/96", special(BHP_MaxHit.Weapon.DARK_BOW, 112, 40, 23)); //38 * 1.5 = 57, capped
        //amethyst arrows: floor(0.5 + 148 * 129 / 640) = 30, floor(30 * 1.3) = 39
        assertEquals("39/78", BHP_MaxHit.Weapon.DARK_BOW.special(112, 10, 23, BHP_MaxHit.Arrow.AMETHYST, null, null));

        //the heavy ballista's own +15 comes with the gear, its dragon javelins (+150) are added here:
        //floor(0.5 + 148 * (15 + 150 + 64) / 640) = 53, floor(53 * 1.25) = 66
        assertEquals("53", hit(BHP_MaxHit.Weapon.HEAVY_BALLISTA, 112, 15, 23));
        assertEquals("66", special(BHP_MaxHit.Weapon.HEAVY_BALLISTA, 112, 15, 23));
    }

    @Test
    public void crossbows()
    {
        //rune crossbow with diamond bolts (e) (+105): floor(0.5 + 148 * (7 + 105 + 64) / 640) = 41, the bolt effect adds floor(41 * 0.15)
        assertEquals("41+6", BHP_MaxHit.Weapon.RUNE_CROSSBOW.hit(112, 7, 23, null, BHP_MaxHit.Bolt.DIAMOND, null));
        assertEquals("", BHP_MaxHit.Weapon.RUNE_CROSSBOW.special(112, 7, 23, null, BHP_MaxHit.Bolt.DIAMOND, null));

        //the others fire the dragon bolt version (+122): floor(0.5 + 148 * (7 + 122 + 64) / 640) = 45.
        //osrs wiki "Dragonstone bolts (e)": the effect adds 22 at a ranged level of 112
        assertEquals("45+22", hit(BHP_MaxHit.Weapon.ARMADYL_CROSSBOW, 112, 7, 23));
        assertEquals("", special(BHP_MaxHit.Weapon.ARMADYL_CROSSBOW, 112, 7, 23));
        //dragon crossbow special: 20% more damage, no bolt effect
        assertEquals("54", special(BHP_MaxHit.Weapon.DRAGON_CROSSBOW, 112, 7, 23));
        //zaryte crossbow: 22% of the level instead of 20%, and the special guarantees it
        assertEquals("45+24", hit(BHP_MaxHit.Weapon.ZARYTE_CROSSBOW, 112, 7, 23));
        assertEquals("69", special(BHP_MaxHit.Weapon.ZARYTE_CROSSBOW, 112, 7, 23));

        //osrs wiki "Opal bolts (e)": 11 extra damage at 112, a ninth of the level with the zaryte crossbow
        assertEquals(11, BHP_MaxHit.Bolt.OPAL.effect(45, 112, false));
        assertEquals(12, BHP_MaxHit.Bolt.OPAL.effect(45, 112, true));
        assertEquals(9, BHP_MaxHit.Bolt.ONYX.effect(45, 112, false));
        assertEquals(11, BHP_MaxHit.Bolt.DIAMOND.effect(45, 112, true));

        //the hunters' crossbows fire their own bolts whatever is picked, with no bolt effect.
        //moonlight antler bolts (+60): floor(0.5 + 148 * (7 + 60 + 64) / 640) = 30
        assertEquals("30", hit(BHP_MaxHit.Weapon.HUNTERS_SUNLIGHT_CROSSBOW, 112, 7, 23));
        assertEquals("", special(BHP_MaxHit.Weapon.HUNTERS_SUNLIGHT_CROSSBOW, 112, 7, 23));
        //long kebbit bolts (+38): floor(0.5 + 148 * (7 + 38 + 64) / 640) = 25
        assertEquals("25", hit(BHP_MaxHit.Weapon.HUNTERS_CROSSBOW, 112, 7, 23));
    }

    @Test
    public void magic()
    {
        //magic damage is in tenths of a percent. Kodai wand (15%) with augury (4%): floor(30 * 1.19) = 35
        assertEquals("35", hit(BHP_MaxHit.Weapon.KODAI_WAND, 99, 150, 4));
        assertEquals("", special(BHP_MaxHit.Weapon.KODAI_WAND, 99, 150, 4));
        //halves count: floor(30 * 1.165) = 34, floor(30 * 1.17) = 35
        assertEquals(34, BHP_MaxHit.Spell.ICE_BARRAGE.maxHit(165));
        assertEquals(35, BHP_MaxHit.Spell.ICE_BARRAGE.maxHit(170));
        //a tome of fire adds 50% against players after the rest: floor(floor(24 * 1.19) * 1.5) = 42
        assertEquals(28, BHP_MaxHit.Spell.FIRE_SURGE.maxHit(190));
        assertEquals(42, BHP_MaxHit.Spell.FIRE_SURGE_TOME.maxHit(190));

        //osrs wiki "Volatile Nightmare staff": the special's base is min(floor(58 * level / 99) + 1, 58), 66 with the staff's 15%
        assertEquals("66", special(BHP_MaxHit.Weapon.VOLATILE_NIGHTMARE_STAFF, 99, 150, 0));
        assertEquals("66", special(BHP_MaxHit.Weapon.VOLATILE_NIGHTMARE_STAFF, 112, 150, 0)); //boosts past the cap add nothing
        assertEquals("50", special(BHP_MaxHit.Weapon.VOLATILE_NIGHTMARE_STAFF, 75, 150, 0)); //floor(44 * 1.15)
        //osrs wiki "Eldritch Nightmare staff": base 44, floor(44 * 1.15) = 50
        assertEquals("50", special(BHP_MaxHit.Weapon.ELDRITCH_NIGHTMARE_STAFF, 99, 150, 0));
        //82 magic with a saturated heart is 94
        assertEquals(94, BHP_MaxHit.saturatedHeart(82));
    }

    @Test
    public void rubyBolts()
    {
        //the effect replaces the hit with 20% of your hitpoints (24 at 121), so against a max hit of 45 it adds nothing
        assertEquals(0, BHP_MaxHit.Bolt.RUBY.effect(45, 112, false));
        assertEquals(4, BHP_MaxHit.Bolt.RUBY.effect(20, 60, false));
        assertEquals(6, BHP_MaxHit.Bolt.RUBY.effect(20, 60, true)); //22% with the zaryte crossbow
        assertEquals("45+0", BHP_MaxHit.Weapon.ARMADYL_CROSSBOW.hit(112, 7, 23, null, BHP_MaxHit.Bolt.RUBY, null));
    }

    @Test
    public void rings()
    {
        assertEquals(12, BHP_MaxHit.Ring.ULTOR.bonus[BHP_MaxHit.MELEE]);
        assertEquals(2, BHP_MaxHit.Ring.VENATOR.bonus[BHP_MaxHit.RANGED]);
        assertEquals(20, BHP_MaxHit.Ring.MAGUS.bonus[BHP_MaxHit.MAGIC]); //2%, in tenths
        assertEquals("Ultor ring (+12)", BHP_MaxHit.Ring.ULTOR.toString());
        assertEquals("Venator ring (+2 ranged)", BHP_MaxHit.Ring.VENATOR.toString());
        assertEquals("Magus ring (+2% magic)", BHP_MaxHit.Ring.MAGUS.toString());
    }

    @Test
    public void savedGear()
    {
        //saved per player as json, like the notes
        Gson gson = new Gson();
        SavedGear gear = new SavedGear("Abyssal whip", BHP_MaxHit.MELEE, false, new int[]{125, 0, 0}, new int[]{82, 0, 0}, new int[]{6, 0, 0},
                new int[][]{{0, 102, 0, 0, 0}, {0, 82, 0, 0, 0}, {0, 0, 0, 0, 0}});
        SavedGear loaded = gson.fromJson(gson.toJson(gear), SavedGear.class);
        assertEquals(gear, loaded);
        assertTrue(loaded.valid());
        //gear saved before the hit chance has no attack bonuses and still loads, the wrong number of them doesn't
        assertTrue(gson.fromJson("{\"weaponName\":\"Abyssal whip\",\"gear\":[1,2,3],\"weapon\":[1,2,3],\"shield\":[1,2,3]}", SavedGear.class).valid());
        assertFalse(gson.fromJson("{\"weaponName\":\"Abyssal whip\",\"gear\":[1,2,3],\"weapon\":[1,2,3],\"shield\":[1,2,3],\"attack\":[[1,2]]}", SavedGear.class).valid());

        //a hand edited entry that would break the list is not valid
        assertFalse(gson.fromJson("{\"weaponName\":\"Abyssal whip\",\"gear\":[1,2]}", SavedGear.class).valid());
        assertFalse(gson.fromJson("{}", SavedGear.class).valid());

        //found again however the name was typed
        assertEquals(SessionHandler.gearKey("Zezima"), SessionHandler.gearKey(" zezima "));
    }

    @Test
    public void savedWeapons()
    {
        Gson gson = new Gson();
        int[] none = new int[3];
        SavedGear whip = new SavedGear("Abyssal whip", BHP_MaxHit.MELEE, false, none, none, none, null);
        SavedGear claws = new SavedGear("Dragon claws", BHP_MaxHit.MELEE, true, none, none, none, null);
        SavedGear maul = new SavedGear("Granite maul", BHP_MaxHit.MELEE, true, none, none, none, null);

        //five fights, three different weapons, a limit of two: the last two different ones are kept, most recent first
        List<SavedGear> saved = new ArrayList<>();
        for (SavedGear fight : new SavedGear[]{whip, claws, whip, maul, whip})
        {
            saved = SavedGear.remember(saved, fight, 2);
        }
        assertEquals(Arrays.asList(whip, maul), saved);
        assertEquals(Arrays.asList(claws), SavedGear.remember(saved, claws, 1));
        //a weapon added by hand goes after the current gear, which stays first
        assertEquals(Arrays.asList(whip, claws), SavedGear.add(saved, claws, 2));
        assertEquals(Arrays.asList(whip, claws, maul), SavedGear.add(saved, claws, 3));
        assertEquals(Arrays.asList(whip, maul), SavedGear.add(Arrays.asList(whip, maul), maul, 3));

        //swapping in a two-handed weapon drops the old weapon and the shield from the totals
        SavedGear worn = new SavedGear("Abyssal whip", BHP_MaxHit.MELEE, false, new int[]{100, 10, 5}, new int[]{82, 0, 0}, new int[]{3, 1, 0},
                new int[][]{{150, 150, 150, 20, 10}, {0, 82, 0, 0, 0}, {5, 5, 5, 1, 1}});
        SavedGear swapped = worn.swap("Granite maul", BHP_MaxHit.MELEE, true, new int[]{79, 0, 0}, new int[]{0, 0, 81, 0, 0});
        assertTrue(swapped.valid());
        assertEquals(Arrays.toString(new int[]{94, 9, 5}), Arrays.toString(swapped.getGear()));
        assertEquals(Arrays.toString(new int[]{0, 0, 0}), Arrays.toString(swapped.getShield()));
        assertEquals(Arrays.toString(new int[]{145, 63, 226, 19, 9}), Arrays.toString(swapped.getAttack()[0]));
        assertNull(new SavedGear("Abyssal whip", BHP_MaxHit.MELEE, false, none, none, none, null).swap("Granite maul", 0, true, none, null).getAttack());

        //saved as a list per player, a file from before the limit has a single gear per player and still loads
        assertEquals(saved, SavedGear.load(gson, gson.toJsonTree(saved)));
        assertEquals(Arrays.asList(whip), SavedGear.load(gson, gson.toJsonTree(whip)));
        //entries that would break the list are dropped
        assertEquals(Arrays.asList(whip), SavedGear.load(gson, gson.fromJson("[{}, null, " + gson.toJson(whip) + "]", JsonElement.class)));
    }

    @Test
    public void hitChance()
    {
        //osrs wiki "Damage per second/Melee": attack / (2 * (defence + 1)), or 1 - (defence + 2) / (2 * (attack + 1)) for the higher attack roll
        assertEquals(100 / 202.0, BHP_MaxHit.hitChance(100, 100), 1e-9);
        assertEquals(1 - 102 / 402.0, BHP_MaxHit.hitChance(200, 100), 1e-9);
        assertEquals(0, BHP_MaxHit.hitChance(0, 100), 1e-9);

        //99 attack with a super combat and piety (+20%): floor(118 * 1.2) + 3 + 8 = 152, times 136 + 64
        assertEquals(30400, BHP_MaxHit.attackRoll(BHP_MaxHit.MELEE, 118, BHP_MaxHit.OffensivePrayer.PIETY.attackPercent, 136));
        //spells have no style and a constant of 9: floor(99 * 1.25) + 9 = 132, times 100 + 64
        assertEquals(21648, BHP_MaxHit.attackRoll(BHP_MaxHit.MAGIC, 99, BHP_MaxHit.OffensivePrayer.AUGURY.attackPercent, 100));
        assertEquals(0, BHP_MaxHit.attackRoll(BHP_MaxHit.MELEE, 99, 0, -100)); //a bonus under -64 never hits

        //99 defence with piety (+25%) is 123, + 8 = 131. Magic defence is floor(99 * 0.7) + floor(123 * 0.3) + 8 = 113
        assertEquals(Arrays.asList(131 * 64, 131 * 164, 131 * 64, 131 * 64, 113 * 114),
                Arrays.stream(BHP_MaxHit.defenceRolls(99, 99, 25, 0, new int[]{0, 100, 0, 0, 50})).boxed().collect(Collectors.toList()));
        //augury also raises the magic part by 25%: floor(floor(99 * 1.25) * 0.7) + 36 + 8 = 130
        assertEquals(130 * 64, BHP_MaxHit.defenceRolls(99, 99, 25, 25, new int[5])[BHP_MaxHit.MAGIC_ATTACK]);

        //a whip attacks with slash, a granite maul with crush, bows and staves with their own style
        assertEquals(1, BHP_MaxHit.attackType(BHP_MaxHit.MELEE, new int[]{0, 82, 0, 0, 0}));
        assertEquals(2, BHP_MaxHit.attackType(BHP_MaxHit.MELEE, new int[]{0, 0, 81, 0, 0}));
        assertEquals(BHP_MaxHit.RANGED_ATTACK, BHP_MaxHit.attackType(BHP_MaxHit.RANGED, new int[5]));
        assertEquals(BHP_MaxHit.MAGIC_ATTACK, BHP_MaxHit.attackType(BHP_MaxHit.MAGIC, new int[5]));
    }

    @Test
    public void specialChance()
    {
        double normal = BHP_MaxHit.hitChance(100, 100);
        assertEquals(normal, BHP_MaxHit.Weapon.GRANITE_MAUL.specialChance(100, 100), 1e-9); //no accuracy change
        assertEquals(1, BHP_MaxHit.Weapon.VOIDWAKER.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.hitChance(200, 100), BHP_MaxHit.Weapon.ARMADYL_GODSWORD.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.hitChance(100, 25), BHP_MaxHit.Weapon.VESTAS_LONGSWORD.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.hitChance(115, 100), BHP_MaxHit.Weapon.DRAGON_DAGGER.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.hitChance(160, 100), BHP_MaxHit.Weapon.SOULREAPER_AXE.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.hitChance(125, 60), BHP_MaxHit.Weapon.DRAGON_MACE_BH.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.hitChance(125, 100), BHP_MaxHit.Weapon.DRAGON_LONGSWORD_BH.specialChance(100, 100), 1e-9);
        assertEquals(BHP_MaxHit.Weapon.DRAGON_LONGSWORD_BH, BHP_MaxHit.Weapon.named("Dragon longsword (bh)"));
        assertEquals(BHP_MaxHit.Weapon.DRAGON_LONGSWORD, BHP_MaxHit.Weapon.named("Dragon longsword"));
        //claws miss only when every roll does
        assertEquals(1 - Math.pow(1 - normal, 4), BHP_MaxHit.Weapon.DRAGON_CLAWS.specialChance(100, 100), 1e-9);
        assertEquals(1 - Math.pow(1 - normal, 3), BHP_MaxHit.Weapon.BURNING_CLAWS.specialChance(100, 100), 1e-9);

        //rings: stab, slash, crush, ranged and magic attack
        assertEquals(20, BHP_MaxHit.Ring.BELLATOR.attack[1]);
        assertEquals(10, BHP_MaxHit.Ring.VENATOR.attack[BHP_MaxHit.RANGED_ATTACK]);
        assertEquals(15, BHP_MaxHit.Ring.MAGUS.attack[BHP_MaxHit.MAGIC_ATTACK]);
        assertEquals(0, BHP_MaxHit.Ring.ULTOR.attack[1]);
    }

    @Test
    public void styleOf()
    {
        assertEquals(BHP_MaxHit.MELEE, BHP_MaxHit.styleOf(45, 0, 0)); //rune scimitar
        assertEquals(BHP_MaxHit.RANGED, BHP_MaxHit.styleOf(0, 100, 0));
        assertEquals(BHP_MaxHit.MAGIC, BHP_MaxHit.styleOf(-1, 0, 20));
        assertEquals(BHP_MaxHit.MELEE, BHP_MaxHit.styleOf(0, 0, 0));
    }

    @Test
    public void named()
    {
        assertEquals(BHP_MaxHit.Weapon.ABYSSAL_WHIP, BHP_MaxHit.Weapon.named("Abyssal whip (or)"));
        assertEquals(BHP_MaxHit.Weapon.DRAGON_DAGGER, BHP_MaxHit.Weapon.named("Dragon dagger(p++)"));
        assertEquals(BHP_MaxHit.Weapon.VESTAS_LONGSWORD, BHP_MaxHit.Weapon.named("Vesta's longsword (bh)"));
        //the regular abyssal dagger has a weaker special than the (bh) one, so it must not match
        assertNull(BHP_MaxHit.Weapon.named("Abyssal dagger (p++)"));
        assertNull(BHP_MaxHit.Weapon.named("Rune scimitar"));
        assertEquals(BHP_MaxHit.Weapon.TOXIC_STAFF_OF_THE_DEAD, BHP_MaxHit.Weapon.named("Toxic staff of the dead"));
        assertEquals(BHP_MaxHit.Weapon.DRAGON_CROSSBOW, BHP_MaxHit.Weapon.named("Dragon crossbow (cr)"));
        assertEquals(BHP_MaxHit.Weapon.HUNTERS_SUNLIGHT_CROSSBOW, BHP_MaxHit.Weapon.named("Hunters' sunlight crossbow"));
        assertEquals(BHP_MaxHit.Weapon.HUNTERS_CROSSBOW, BHP_MaxHit.Weapon.named("Hunters' crossbow"));
    }
}
