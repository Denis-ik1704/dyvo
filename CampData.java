package ua.dyvo;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/** Пам'ятає, що табір у цьому світі вже побудовано. */
public class CampData extends SavedData {
    public boolean built = false;

    public static CampData load(CompoundTag tag) {
        CampData data = new CampData();
        data.built = tag.getBoolean("Built");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Built", built);
        return tag;
    }
}
