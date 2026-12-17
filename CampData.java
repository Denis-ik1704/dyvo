package ua.dyvo;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Пам'ятає, що табір уже побудовано, і хто назавжди загинув від руки дикуна. */
public class CampData extends SavedData {
    public boolean built = false;
    /** Центр руїн храму (підлога); null, доки їх не збудовано. */
    public net.minecraft.core.BlockPos ruin = null;
    public final Set<UUID> condemned = new HashSet<>();

    public static CampData load(CompoundTag tag) {
        CampData data = new CampData();
        data.built = tag.getBoolean("Built");
        if (tag.contains("Ruin")) data.ruin = net.minecraft.core.BlockPos.of(tag.getLong("Ruin"));
        ListTag list = tag.getList("Condemned", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < list.size(); i++) data.condemned.add(NbtUtils.loadUUID(list.get(i)));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Built", built);
        if (ruin != null) tag.putLong("Ruin", ruin.asLong());
        ListTag list = new ListTag();
        for (UUID id : condemned) list.add(NbtUtils.createUUID(id));
        tag.put("Condemned", list);
        return tag;
    }
}
