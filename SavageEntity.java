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
    // справжня швидкість ходи в блоках за секунду
    private static final double SPEED_LEAD_BPS = 1.7;  // коли веде гравця
    private static final double SPEED_WALK_BPS = 4.3;  // коли йде по дерево і назад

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
    private int side = 1;
    private int stuck = 0;
    private int lastBreak = -100;
    private double lastX, lastZ;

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
        stepToward(tree, SPEED_WALK_BPS);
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
        stepToward(player.blockPosition(), SPEED_WALK_BPS);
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
        stepToward(site, SPEED_LEAD_BPS);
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

    private static final int FREE = 0;
    private static final int JUMP = 1;
    private static final int BLOCKED = 2;

    /** Власний рух: точна швидкість, стрибки, обхід ям, ламання листя й льоду. */
    private void stepToward(BlockPos target, double bps) {
        double dx = target.getX() + 0.5 - getX();
        double dz = target.getZ() + 0.5 - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 0.3) return;
        double base = Math.atan2(dz, dx);

        // чи рухаємось взагалі
        if (tickCount % 20 == 0) {
            double moved = Math.hypot(getX() - lastX, getZ() - lastZ);
            stuck = moved < 0.3 ? stuck + 20 : 0;
            lastX = getX();
            lastZ = getZ();
            if (stuck > 0 && stuck % 40 == 0) side = -side;
            if (stuck >= 400) {
                unstuck(dx / dist, dz / dist);
                return;
            }
        }

        int direct = probe(base);
        if (direct == FREE) {
            drive(base, bps, false);
            return;
        }
        if (direct == JUMP) {
            drive(base, bps, true);
            return;
        }
        if (breakAhead(base)) return;

        // обхід: пробуємо кути, спершу в бік, яким уже обходили
        int[] offs = {25, 50, 80, 110, 140, 170};
        for (int off : offs) {
            for (int sgn : new int[] {side, -side}) {
                double ang = base + Math.toRadians(off * sgn);
                int r = probe(ang);
                if (r == FREE) {
                    drive(ang, bps, false);
                    return;
                }
                if (r == JUMP) {
                    drive(ang, bps, true);
                    return;
                }
            }
        }
    }

    private void drive(double ang, double bps, boolean jump) {
        double v = bps / 20.0;
        double vy = getDeltaMovement().y;
        if (jump && onGround()) vy = 0.45;
        setDeltaMovement(Math.cos(ang) * v, vy, Math.sin(ang) * v);
        hasImpulse = true;
        float yaw = (float) (Math.toDegrees(ang) - 90.0);
        setYRot(yaw);
        yBodyRot = yaw;
    }

    /** FREE — крок вперед по землі; JUMP — перешкода до блока; BLOCKED — стіна, яма або вода. */
    private int probe(double ang) {
        double ox = Math.cos(ang) * 0.9;
        double oz = Math.sin(ang) * 0.9;
        AABB bb = getBoundingBox();
        AABB ahead = bb.move(ox, 0, oz);
        if (level().noCollision(this, ahead)) {
            // потрібна опора не глибше блока (інакше яма)
            if (level().noCollision(this, ahead.move(0, -1.05, 0))) return BLOCKED;
            BlockPos fp = BlockPos.containing(getX() + ox, getY() - 0.5, getZ() + oz);
            if (!level().getFluidState(fp).isEmpty() || !level().getFluidState(fp.above()).isEmpty()) {
                return BLOCKED;
            }
            return FREE;
        }
        if (level().noCollision(this, ahead.move(0, 1.1, 0)) && level().noCollision(this, bb.move(0, 1.1, 0))) {
            return JUMP;
        }
        return BLOCKED;
    }

    private static boolean breakable(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE)
                || s.is(Blocks.BLUE_ICE) || s.is(Blocks.FROSTED_ICE);
    }

    /** Ламає листя й лід попереду. true — якщо саме вони перегородили шлях. */
    private boolean breakAhead(double ang) {
        List<BlockPos> toBreak = new ArrayList<>();
        for (double lat = -0.4; lat <= 0.41; lat += 0.4) {
            for (int h = 0; h < 3; h++) {
                double sx = getX() + Math.cos(ang) * 0.9 - Math.sin(ang) * lat;
                double sz = getZ() + Math.sin(ang) * 0.9 + Math.cos(ang) * lat;
                BlockPos p = BlockPos.containing(sx, getY() + 0.1 + h * 0.9, sz);
                BlockState st = level().getBlockState(p);
                if (st.getCollisionShape(level(), p).isEmpty()) continue;
                if (!breakable(st)) return false;
                if (!toBreak.contains(p)) toBreak.add(p);
            }
        }
        if (toBreak.isEmpty()) return false;
        if (tickCount - lastBreak >= 6) {
            lastBreak = tickCount;
            swing(InteractionHand.MAIN_HAND);
            for (BlockPos p : toBreak) level().destroyBlock(p, false);
        }
        return true;
    }

    /** Крайній випадок: довго стоїть на місці — переходить на кілька блоків уперед. */
    private void unstuck(double ux, double uz) {
        int x = (int) Math.floor(getX() + ux * 8.0);
        int z = (int) Math.floor(getZ() + uz * 8.0);
        if (level().hasChunkAt(new BlockPos(x, 0, z))) {
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            moveTo(x + 0.5, y, z + 0.5, getYRot(), 0.0F);
        }
        stuck = 0;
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
