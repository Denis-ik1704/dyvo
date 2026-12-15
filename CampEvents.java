package ua.dyvo;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class CampEvents {

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.server.overworld();
        CampData data = level.getDataStorage().computeIfAbsent(CampData::load, CampData::new, "dyvo_camp");
        if (data.built) return;

        BlockPos spawn = level.getSharedSpawnPos();
        int x = spawn.getX() + 6;
        int z = spawn.getZ() + 6;
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos center = new BlockPos(x, y, z);
        build(level, center);

        SavageEntity savage = DyvoMod.SAVAGE.get().create(level);
        if (savage == null) return;
        savage.moveTo(x + 0.5, y, z + 0.5, 135.0F, 0.0F);
        savage.setYBodyRot(135.0F);
        savage.setYHeadRot(135.0F);
        level.addFreshEntity(savage);

        data.built = true;
        data.setDirty();
        player.sendSystemMessage(Component.literal(
                "§7Десь поруч брязкотить залізо... (X: " + x + ", Y: " + y + ", Z: " + z + ")"));
    }

    private static void build(ServerLevel level, BlockPos c) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlockAndUpdate(c.offset(dx, -1, dz), Blocks.COARSE_DIRT.defaultBlockState());
                for (int dy = 0; dy <= 3; dy++) {
                    level.setBlockAndUpdate(c.offset(dx, dy, dz), Blocks.AIR.defaultBlockState());
                }
            }
        }
        // стовпи з ліхтарями по кутах
        for (int dx = -2; dx <= 2; dx += 4) {
            for (int dz = -2; dz <= 2; dz += 4) {
                level.setBlockAndUpdate(c.offset(dx, 0, dz), Blocks.DARK_OAK_FENCE.defaultBlockState());
                level.setBlockAndUpdate(c.offset(dx, 1, dz), Blocks.LANTERN.defaultBlockState());
            }
        }
    }
}
