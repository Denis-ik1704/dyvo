package ua.dyvo;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Руїни такого самого храму далеко від спавну: найкраще в джунглях, інакше в темному лісі.
 * Якщо в моді є файл structures/ruins.nbt (збережений структурним блоком) — ставиться саме він,
 * тобто будівля копіюється з вашого світу до блока. Інакше будується той самий храм за кодом.
 */
public final class Ruins {
    private static final int MIN_DIST = 250;
    private static final int MAX_DIST = 2500;
    private static final int STEP = 48;

    private Ruins() { }

    public static BlockPos ensure(ServerLevel level, CampData data) {
        if (data.ruin != null) return data.ruin;
        try {
            BlockPos spot = findSpot(level);
            build(level, spot);
            data.ruin = spot;
            data.setDirty();
        } catch (Exception e) {
            LogUtils.getLogger().error("Dyvo: не вдалося побудувати руїни", e);
        }
        return data.ruin;
    }

    private static boolean isJungle(Holder<Biome> h) {
        return h.is(Biomes.JUNGLE) || h.is(Biomes.SPARSE_JUNGLE) || h.is(Biomes.BAMBOO_JUNGLE);
    }

    private static boolean isDark(Holder<Biome> h) {
        return h.is(Biomes.DARK_FOREST);
    }

    /** Іде кільцями від спавну: перше підходяще місце — найближче. */
    private static BlockPos search(ServerLevel level, BlockPos spawn, boolean jungle) {
        int tries = 0;
        for (int r = MIN_DIST; r <= MAX_DIST; r += STEP) {
            for (int a = -r; a <= r; a += STEP) {
                for (int side = 0; side < 4; side++) {
                    int dx = side == 0 ? a : side == 1 ? r : side == 2 ? -a : -r;
                    int dz = side == 0 ? -r : side == 1 ? a : side == 2 ? r : a;
                    int x = spawn.getX() + dx;
                    int z = spawn.getZ() + dz;
                    Holder<Biome> b = level.getUncachedNoiseBiome(x >> 2, 64 >> 2, z >> 2);
                    if (jungle ? !isJungle(b) : !isDark(b)) continue;
                    if (tries++ > 40) return null;
                    BlockPos land = landAt(level, x, z);
                    if (land != null) return land;
                }
            }
        }
        return null;
    }

    /** Генерує ділянку й перевіряє, що там суша. */
    private static BlockPos landAt(ServerLevel level, int x, int z) {
        for (int cx = (x - 6) >> 4; cx <= (x + 6) >> 4; cx++) {
            for (int cz = (z - 6) >> 4; cz <= (z + 8) >> 4; cz++) level.getChunk(cx, cz);
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y < 63) return null;
        if (!level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) return null;
        return new BlockPos(x, y, z);
    }

    private static BlockPos findSpot(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        BlockPos spot = search(level, spawn, true);
        if (spot == null) spot = search(level, spawn, false);
        if (spot == null) {
            for (int i = 0; i < 8 && spot == null; i++) {
                spot = landAt(level, spawn.getX() + 400 + i * 40, spawn.getZ() + 400);
            }
        }
        if (spot == null) {
            int x = spawn.getX() + 400;
            int z = spawn.getZ() + 400;
            level.getChunk(x >> 4, z >> 4);
            spot = new BlockPos(x, Math.max(64, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z)), z);
        }
        return spot;
    }

    /** site — клітинка над центром підлоги (як і в справжнього храму). */
    public static void build(ServerLevel level, BlockPos site) {
        for (int cx = (site.getX() - 8) >> 4; cx <= (site.getX() + 8) >> 4; cx++) {
            for (int cz = (site.getZ() - 8) >> 4; cz <= (site.getZ() + 10) >> 4; cz++) level.getChunk(cx, cz);
        }
        // точна копія вашої будівлі, якщо файл є в моді
        Optional<StructureTemplate> t = level.getStructureManager().get(new ResourceLocation("dyvo", "ruins"));
        if (t.isPresent()) {
            Vec3i size = t.get().getSize();
            BlockPos origin = new BlockPos(site.getX() - size.getX() / 2, site.getY() - 1, site.getZ() - size.getZ() / 2);
            t.get().placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 2);
            return;
        }
        int cx = site.getX();
        int cz = site.getZ();
        int y0 = site.getY();
        // розчистити дерева й кущі
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 7; dz++) {
                for (int y = y0; y <= y0 + 9; y++) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // фундамент під підлогою
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 5; dz++) {
                for (int y = y0 - 2; y >= y0 - 14; y--) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    BlockState st = level.getBlockState(p);
                    if (!st.isAir() && !st.canBeReplaced() && st.getFluidState().isEmpty() && !st.is(net.minecraft.tags.BlockTags.LEAVES)
                            && !st.is(net.minecraft.tags.BlockTags.LOGS)) break;
                    level.setBlock(p, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                }
            }
        }
        // той самий храм, що будує дикун
        List<SavageEntity.Plan> all = new java.util.ArrayList<>(SavageEntity.planA(site, true));
        all.addAll(SavageEntity.planB(site));
        for (SavageEntity.Plan p : all) level.setBlock(p.pos(), p.state(), 2);
        SavageEntity.decorate(level, site);
        // «кров» на підлозі: червона вовна й редстоун
        int[][] wool = {{-2, 2}, {1, 1}, {0, -1}, {3, 1}, {-3, -2}};
        for (int[] w : wool) {
            level.setBlock(new BlockPos(cx + w[0], y0 - 1, cz + w[1]), Blocks.RED_WOOL.defaultBlockState(), 2);
        }
        int[][] dust = {{-2, 1}, {0, 2}, {2, 0}, {-1, 0}, {1, -1}, {2, 2}, {-2, -1}};
        for (int[] d : dust) {
            BlockPos p = new BlockPos(cx + d[0], y0, cz + d[1]);
            if (level.getBlockState(p).isAir()) level.setBlock(p, Blocks.REDSTONE_WIRE.defaultBlockState(), 2);
        }
    }
}
