package com.BHPages.session;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import lombok.Value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

//An opponent's gear as it was inspected. Saved per player like the notes, one for each of their last weapons, so their max hits can be listed again before they are in view.
//The arrays hold strength, ranged strength and magic damage (in tenths of a percent).
@Value
public class SavedGear
{
    String weaponName;
    int weaponStyle;
    boolean twoHanded;
    int[] gear;
    int[] weapon;
    int[] shield;
    //stab, slash, crush, ranged and magic attack of all the gear, the weapon and the shield. null in files saved before the hit chance.
    int[][] attack;

    //the file can be edited by hand, an entry that would break the max hit list is dropped when loading
    public boolean valid()
    {
        return weaponName != null && weaponStyle >= 0 && weaponStyle < 3
                && gear != null && gear.length == 3 && weapon != null && weapon.length == 3 && shield != null && shield.length == 3
                && (attack == null || attack.length == 3 && Arrays.stream(attack).allMatch(bonuses -> bonuses != null && bonuses.length == 5));
    }

    //A player's saved gear with a newly inspected one added: most recent first, one per weapon, at most max
    public static List<SavedGear> remember(List<SavedGear> saved, SavedGear inspected, int max)
    {
        List<SavedGear> result = new ArrayList<>();
        result.add(inspected);
        for (SavedGear gear : saved)
        {
            if (result.size() < max && !gear.getWeaponName().equals(inspected.getWeaponName()))
            {
                result.add(gear);
            }
        }
        return result;
    }

    //A player's saved gear with a weapon added by hand: it goes after their current gear, which stays first, at most max (2 or more)
    public static List<SavedGear> add(List<SavedGear> saved, SavedGear added, int max)
    {
        List<SavedGear> result = new ArrayList<>(saved.subList(0, 1));
        result.addAll(remember(saved.subList(1, saved.size()), added, max - 1));
        return result;
    }

    //This gear with its weapon (and shield, for a two-handed one) swapped for another. weaponAttack is null when this gear has no attack bonuses.
    public SavedGear swap(String name, int style, boolean twoHanded, int[] newWeapon, int[] weaponAttack)
    {
        int[] newGear = new int[3];
        for (int i = 0; i < 3; i++)
        {
            newGear[i] = gear[i] - weapon[i] - (twoHanded ? shield[i] : 0) + newWeapon[i];
        }
        int[][] newAttack = null;
        if (attack != null && weaponAttack != null)
        {
            newAttack = new int[][]{new int[5], weaponAttack, twoHanded ? new int[5] : attack[2]};
            for (int i = 0; i < 5; i++)
            {
                newAttack[0][i] = attack[0][i] - attack[1][i] - (twoHanded ? attack[2][i] : 0) + weaponAttack[i];
            }
        }
        return new SavedGear(name, style, twoHanded, newGear, newWeapon, twoHanded ? new int[3] : shield, newAttack);
    }

    //A player's entry of the gear file. It was a single gear before more than one weapon was saved, those files still load.
    public static List<SavedGear> load(Gson gson, JsonElement entry)
    {
        List<SavedGear> saved = new ArrayList<>(Arrays.asList(entry.isJsonArray()
                ? gson.fromJson(entry, SavedGear[].class)
                : new SavedGear[]{gson.fromJson(entry, SavedGear.class)}));
        saved.removeIf(gear -> gear == null || !gear.valid());
        return saved;
    }
}
