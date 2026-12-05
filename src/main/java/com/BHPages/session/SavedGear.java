package com.BHPages.session;

import lombok.Value;

//An opponent's gear as it was last inspected. Saved per player like the notes, so their max hits can be listed again before they are in view.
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

    //the file can be edited by hand, an entry that would break the max hit list is dropped when loading
    public boolean valid()
    {
        return weaponName != null && weaponStyle >= 0 && weaponStyle < 3
                && gear != null && gear.length == 3 && weapon != null && weapon.length == 3 && shield != null && shield.length == 3;
    }
}
