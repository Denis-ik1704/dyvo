package ua.dyvo;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class CampEvents {

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.server.overworld();
        CampData data = level.getDataStorage().computeIfAbsent(CampData::load, CampData::new, "dyvo_camp");
        if (data.condemned.contains(player.getUUID())) player.setGameMode(GameType.SPECTATOR);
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

    // ================================================================ правила богів

    /** Радіус, у якому дикун «бачить» гравця й карає за порушення правил. */
    private static final double WATCH_RADIUS = 32.0;

    private static final Map<UUID, Integer> PENDING = new HashMap<>();

    private static CampData data(ServerPlayer player) {
        return player.server.overworld().getDataStorage().computeIfAbsent(CampData::load, CampData::new, "dyvo_camp");
    }

    private static SavageEntity watcher(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) return null;
        for (SavageEntity s : player.level().getEntitiesOfClass(SavageEntity.class,
                player.getBoundingBox().inflate(WATCH_RADIUS))) {
            if (s.rulesActive()) return s;
        }
        return null;
    }

    private static void condemn(ServerPlayer player, SavageEntity savage, String text) {
        if (PENDING.containsKey(player.getUUID())) return;
        savage.shout(text);
        CampData data = data(player);
        data.condemned.add(player.getUUID());
        data.setDirty();
        PENDING.put(player.getUUID(), 20); // секунда, щоб гравець устиг прочитати
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().isEdible()) return;
        SavageEntity s = watcher(player);
        if (s != null) condemn(player, s, "БОГИ НЕ ЇДЯТЬ! Ти не бог!");
    }

    @SubscribeEvent
    public static void onSleep(PlayerSleepInBedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        SavageEntity s = watcher(player);
        if (s != null) condemn(player, s, "БОГИ НЕ СПЛЯТЬ! Ти не бог!");
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getAmount() <= 0 || event.getSource().is(DamageTypes.GENERIC_KILL)) return;
        SavageEntity s = watcher(player);
        if (s != null) condemn(player, s, "БОГИ НЕ МАЮТЬ КРОВІ! Ти не бог!");
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        Iterator<Map.Entry<UUID, Integer>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            int left = e.getValue() - 1;
            if (left > 0) {
                e.setValue(left);
                continue;
            }
            it.remove();
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(e.getKey());
            if (p != null && p.isAlive()) p.kill();
        }
    }

    /** Той, кого вбив дикун, навіть після відродження лишається спостерігачем — як у хардкорі. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (data(player).condemned.contains(player.getUUID())) {
            player.setGameMode(GameType.SPECTATOR);
            player.sendSystemMessage(Component.literal("§4Дикун вбив тебе. Боги не повертаються."));
        }
    }
}
