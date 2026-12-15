package ua.dyvo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public class SavageEntity extends PathfinderMob {
    // етапи сюжету
    private static final int CAPTIVE = 0;
    private static final int FREED = 1;
    private static final int WAITING = 2;   // чекає на чудо
    private static final int MIRACLE = 3;   // вівтар зі свічкою, «почекайте»
    private static final int TO_TREE = 4;
    private static final int CHOPPING = 5;
    private static final int RETURNING = 6;
    private static final int OFFERING = 7;  // простягає руку з деревом
    private static final int FIND_TEMPLE = 8;
    private static final int LEADING = 9;
    private static final int DONE = 10;

    // швидкості (базове значення атрибута). SNEAK ≈ 1.7 блока/с (0.04). Хочете швидше чи повільніше — міняйте це число.
    private static final double SPEED_SNEAK = 0.04;
    private static final double SPEED_WORK = 0.12;

    private static final EntityDataAccessor<Boolean> DATA_CAPTIVE =
            SynchedEntityData.defineId(SavageEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_OFFER =
            SynchedEntityData.defineId(SavageEntity.class, EntityDataSerializers.BOOLEAN);

    private int stage = CAPTIVE;
    private int timer = 0;
    private BlockPos home;
    private BlockPos site;
    private BlockPos tree;
    private BlockPos altar;
    private Set<BlockPos> before;
    private final List<ItemStack> gifts = new ArrayList<>();
    private ArrayDeque<BlockPos> chopQueue;
    private final Map<Item, Integer> chopped = new LinkedHashMap<>();

    public SavageEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, SPEED_WORK)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 10.0F));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_CAPTIVE, true);
        entityData.define(DATA_OFFER, false);
    }

    public boolean isCaptive() {
        return entityData.get(DATA_CAPTIVE);
    }

    public boolean isOffering() {
        return entityData.get(DATA_OFFER);
    }

    private void setStage(int s) {
        stage = s;
        timer = 0;
    }

    private void setSpeed(double v) {
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(v);
    }

    // ---------------------------------------------------------------- взаємодія

    public void free() {
        if (stage != CAPTIVE || level().isClientSide) return;
        entityData.set(DATA_CAPTIVE, false);
        setStage(FREED);
        level().playSound(null, blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
        say("Капкан... розімкнувся? Ти мене звільнив!");
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (stage != CAPTIVE && (held.is(Items.WATER_BUCKET) || held.is(Items.FLINT_AND_STEEL))) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide) return InteractionResult.SUCCESS;

        switch (stage) {
            case CAPTIVE -> free();
            case WAITING -> say("Яви мені чудо! Запали вогонь або розлий воду біля мене.");
            case OFFERING -> giveGifts(player);
            case DONE -> say("Тут буде наш храм, о великий боже!");
            default -> say("Зачекай, мій боже, я працюю для тебе...");
        }
        return InteractionResult.CONSUME;
    }

    private void giveGifts(Player player) {
        for (ItemStack stack : gifts) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        gifts.clear();
        entityData.set(DATA_OFFER, false);
        level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 1.0F, 1.0F);
        say("Прийми цей дар, о боже!");
        setStage(FIND_TEMPLE);
    }

    // ------------------------------------------------------------- логіка по тікам

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null) home = blockPosition();
        timer++;

        switch (stage) {
            case FREED -> {
                if (timer == 50) say("Тільки всемогутній міг це зробити... Ти — БОГ!");
                if (timer >= 120) {
                    say("Благаю, яви мені чудо! Запали вогонь або пролий воду біля мене.");
                    before = findFireAndWater();
                    setStage(WAITING);
                }
            }
            case WAITING -> tickWaiting();
            case MIRACLE -> {
                if (timer == 60) say("Я принесу вам дари. Але треба трохи почекати.");
                if (timer >= 100) {
                    tree = null;
                    setSpeed(SPEED_WORK);
                    setStage(TO_TREE);
                }
            }
            case TO_TREE -> tickToTree();
            case CHOPPING -> tickChopping();
            case RETURNING -> tickReturning();
            case OFFERING -> {
                if (timer % 400 == 399) say("Натисни на мою руку, о боже, прийми дар!");
            }
            case FIND_TEMPLE -> tickFindTemple();
            case LEADING -> tickLeading();
            default -> { }
        }
    }

    private void tickWaiting() {
        if (tickCount % 10 != 0) return;
        if (before == null) {
            before = findFireAndWater();
            return;
        }
        if (!before.containsAll(findFireAndWater())) {
            say("ЧУДО!!! Я бачив це на власні очі!");
            say("Тепер я точно знаю: ти — БОГ!");
            placeAltar();
            setStage(MIRACLE);
        }
    }

    private void tickToTree() {
        if (tree == null) {
            if (timer % 40 == 1) tree = findTree();
            if (tree == null) {
                if (timer == 401) {
                    say("Дерев поблизу не бачу... Дари почекають, ходімо далі.");
                    setStage(FIND_TEMPLE);
                }
                return;
            }
        }
        walkToward(tree, 1.0);
        double dx = tree.getX() + 0.5 - getX();
        double dz = tree.getZ() + 0.5 - getZ();
        if (dx * dx + dz * dz < 9.0 || timer > 1500) {
            getNavigation().stop();
            buildChopQueue();
            setStage(CHOPPING);
        }
    }

    private void tickChopping() {
        if (chopQueue == null) buildChopQueue();
        if (chopQueue.isEmpty()) {
            if (chopped.isEmpty()) {
                tree = null;
                setStage(TO_TREE);
                return;
            }
            gifts.clear();
            for (Map.Entry<Item, Integer> e : chopped.entrySet()) {
                int left = e.getValue();
                while (left > 0) {
                    int n = Math.min(64, left);
                    gifts.add(new ItemStack(e.getKey(), n));
                    left -= n;
                }
            }
            chopped.clear();
            chopQueue = null;
            setStage(RETURNING);
            return;
        }
        if (timer % 4 != 0) return;
        BlockPos p = chopQueue.pollFirst();
        BlockState state = level().getBlockState(p);
        if (!state.is(BlockTags.LOGS)) return;
        chopped.merge(state.getBlock().asItem(), 1, Integer::sum);
        swing(InteractionHand.MAIN_HAND);
        level().destroyBlock(p, false);
    }

    private void tickReturning() {
        Player player = level().getNearestPlayer(this, 160.0);
        if (player == null) return;
        walkToward(player.blockPosition(), 1.0);
        if (distanceTo(player) < 3.5F || timer > 1500) {
            if (distanceTo(player) >= 3.5F) {
                moveTo(player.getX() + 2.0, player.getY(), player.getZ(), getYRot(), 0.0F);
            }
            getNavigation().stop();
            entityData.set(DATA_OFFER, true);
            say("Ось мій перший дар тобі, о боже! Торкнись моєї руки.");
            setStage(OFFERING);
        }
    }

    private void tickFindTemple() {
        if (timer == 40) say("Тепер я оберу ідеальне місце для нашого храму...");
        if (timer >= 100 && timer % 100 == 0) {
            site = findTempleSite();
            if (site == null) {
                if (timer == 100) say("Гм... тут немає рівного місця. Шукаю далі.");
                return;
            }
            say("Ходімо, я покажу.");
            setSpeed(SPEED_SNEAK);
            setStage(LEADING);
        }
    }

    private void tickLeading() {
        Player player = level().getNearestPlayer(this, 200.0);
        if (player != null && distanceToSqr(player) > 12.0 * 12.0) {
            getNavigation().stop();
            if (timer % 200 == 0) say("Ходи за мною, о боже, я зачекаю.");
            return;
        }
        walkToward(site, 1.0);
        double dx = site.getX() + 0.5 - getX();
        double dz = site.getZ() + 0.5 - getZ();
        if (dx * dx + dz * dz < 4.0) {
            getNavigation().stop();
            setSpeed(SPEED_WORK);
            say("Ось це місце, де буде наш храм!");
            setStage(DONE);
        }
    }

    // ---------------------------------------------------------------- допоміжне

    /** Іде до цілі короткими етапами по 14 блоків (шлях на велику відстань моб не прокладає). */
    private void walkToward(BlockPos target, double speedMod) {
        if (tickCount % 20 != 0) return;
        double dx = target.getX() + 0.5 - getX();
        double dz = target.getZ() + 0.5 - getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.5) return;
        BlockPos wp = target;
        if (d > 14.0) {
            int wx = (int) Math.floor(getX() + dx / d * 14.0);
            int wz = (int) Math.floor(getZ() + dz / d * 14.0);
            if (level().hasChunkAt(new BlockPos(wx, 0, wz))) {
                wp = new BlockPos(wx, level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz), wz);
            }
        }
        getNavigation().moveTo(wp.getX() + 0.5, wp.getY(), wp.getZ() + 0.5, speedMod);
    }

    private void placeAltar() {
        Player p = level().getNearestPlayer(this, 16.0);
        Direction dir = Direction.NORTH;
        if (p != null) dir = Direction.getNearest(p.getX() - getX(), 0.0, p.getZ() - getZ());
        BlockPos base = blockPosition().relative(dir, 2);
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
        altar = new BlockPos(base.getX(), y, base.getZ());
        level().setBlockAndUpdate(altar, Blocks.COBBLESTONE.defaultBlockState());
        level().setBlockAndUpdate(altar.above(),
                Blocks.CANDLE.defaultBlockState().setValue(AbstractCandleBlock.LIT, true));
    }

    private BlockPos findTree() {
        BlockPos c = blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -48; dx <= 48; dx++) {
            for (int dz = -48; dz <= 48; dz++) {
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                if (!level().hasChunkAt(new BlockPos(x, 0, z))) continue;
                int top = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                BlockPos p = new BlockPos(x, top, z);
                if (!level().getBlockState(p).is(BlockTags.LOGS)) continue;
                while (level().getBlockState(p.below()).is(BlockTags.LOGS)) p = p.below();
                if (!level().getBlockState(p.below()).is(BlockTags.DIRT)) continue;
                double dist = p.distSqr(c);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = p;
                }
            }
        }
        return best;
    }

    private void buildChopQueue() {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        if (tree != null && level().getBlockState(tree).is(BlockTags.LOGS)) {
            open.add(tree);
            seen.add(tree);
        }
        while (!open.isEmpty() && found.size() < 200) {
            BlockPos p = open.poll();
            found.add(p);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = p.offset(dx, dy, dz);
                        if (seen.contains(n)) continue;
                        if (level().getBlockState(n).is(BlockTags.LOGS)) {
                            seen.add(n);
                            open.add(n);
                        }
                    }
                }
            }
        }
        found.sort((a, b) -> Integer.compare(b.getY(), a.getY())); // зверху вниз
        chopQueue = new ArrayDeque<>(found);
        chopped.clear();
    }

    private BlockPos findTempleSite() {
        if (!(level() instanceof ServerLevel sl)) return null;
        BlockPos camp = home != null ? home : blockPosition();

        // село знаходимо лише серед уже прогружених жителів
        List<Villager> villagers = sl.getEntitiesOfClass(Villager.class, new AABB(camp).inflate(160.0));
        double vx = 0, vz = 0;
        boolean village = !villagers.isEmpty();
        if (village) {
            for (Villager v : villagers) {
                vx += v.getX();
                vz += v.getZ();
            }
            vx /= villagers.size();
            vz /= villagers.size();
        }

        RandomSource r = getRandom();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < 400; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double dist = 35 + r.nextDouble() * 60;
            int x = camp.getX() + (int) (Math.cos(ang) * dist);
            int z = camp.getZ() + (int) (Math.sin(ang) * dist);
            if (!sl.hasChunkAt(new BlockPos(x - 4, 0, z - 4)) || !sl.hasChunkAt(new BlockPos(x + 4, 0, z + 4))
                    || !sl.hasChunkAt(new BlockPos(x - 4, 0, z + 4)) || !sl.hasChunkAt(new BlockPos(x + 4, 0, z - 4))) {
                continue;
            }
            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            long sum = 0;
            boolean ok = true;
            for (int dx = -4; dx <= 4 && ok; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int h = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                    BlockState below = sl.getBlockState(new BlockPos(x + dx, h - 1, z + dz));
                    if (!below.getFluidState().isEmpty() || below.is(BlockTags.LEAVES)
                            || below.is(BlockTags.LOGS) || !below.blocksMotion()) {
                        ok = false;
                        break;
                    }
                    min = Math.min(min, h);
                    max = Math.max(max, h);
                    sum += h;
                }
            }
            if (!ok || max - min > 1) continue;

            double score = (max - min) * 20.0;
            if (village) {
                double dv = Math.sqrt((x - vx) * (x - vx) + (z - vz) * (z - vz));
                score += Math.abs(dv - 60.0);      // не надто близько до села, але й не далеко
                if (dv < 40.0) score += 200.0;
            } else {
                score += Math.abs(dist - 50.0);
            }
            if (score < bestScore) {
                bestScore = score;
                best = new BlockPos(x, (int) (sum / 81), z);
            }
        }
        return best;
    }

    private Set<BlockPos> findFireAndWater() {
        Set<BlockPos> found = new HashSet<>();
        BlockPos c = blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-5, -2, -5), c.offset(5, 3, 5))) {
            BlockState s = level().getBlockState(p);
            boolean fire = s.is(Blocks.FIRE) || s.is(Blocks.SOUL_FIRE);
            boolean water = s.getFluidState().is(FluidTags.WATER) && s.getFluidState().isSource();
            if (fire || water) found.add(p.immutable());
        }
        return found;
    }

    private void say(String text) {
        if (!(level() instanceof ServerLevel server)) return;
        Component message = Component.literal("§6<Дикун> §f" + text);
        for (ServerPlayer p : server.players()) {
            if (p.distanceToSqr(this) < 48 * 48) p.sendSystemMessage(message);
        }
    }

    // ------------------------------------------------------------------ різне

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // невразливий, але команда /kill працює
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("DyvoStage", stage);
        if (home != null) tag.putLong("DyvoHome", home.asLong());
        if (site != null) tag.putLong("DyvoSite", site.asLong());
        if (altar != null) tag.putLong("DyvoAltar", altar.asLong());
        ListTag list = new ListTag();
        for (ItemStack s : gifts) list.add(s.save(new CompoundTag()));
        tag.put("DyvoGifts", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stage = tag.getInt("DyvoStage");
        if (stage == CHOPPING) stage = TO_TREE;
        if (tag.contains("DyvoHome")) home = BlockPos.of(tag.getLong("DyvoHome"));
        if (tag.contains("DyvoSite")) site = BlockPos.of(tag.getLong("DyvoSite"));
        if (tag.contains("DyvoAltar")) altar = BlockPos.of(tag.getLong("DyvoAltar"));
        gifts.clear();
        ListTag list = tag.getList("DyvoGifts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) gifts.add(ItemStack.of(list.getCompound(i)));
        entityData.set(DATA_CAPTIVE, stage == CAPTIVE);
        entityData.set(DATA_OFFER, stage == OFFERING);
        if (stage == LEADING) setSpeed(SPEED_SNEAK);
        if (stage == WAITING || stage == FREED) before = null;
        if (stage == LEADING && site == null) stage = FIND_TEMPLE;
    }
}
