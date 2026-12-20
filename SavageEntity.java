package ua.dyvo;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.joml.Vector3f;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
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
import net.minecraft.tags.ItemTags;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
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
    private static final int BUILD_A = 10;     // будує храм: підлога, стіни, вівтар
    private static final int CALL_SHEEP = 11;  // кличе гравця по другий дар
    private static final int SHEEP_OFFER = 12; // тримає вівцю
    private static final int NEED_WOOD = 13;   // просить дерево
    private static final int THANKS = 14;      // радіє і питає про дім
    private static final int WAIT_HOUSE = 15;  // чекає на дім для богів
    private static final int BUILD_B = 16;     // дах і двері храму
    private static final int FINAL_CALL = 17;  // кличе гравця до готового храму
    private static final int PORTRAIT = 18;    // малює гравця
    private static final int RULES = 19;       // правила діють, іде до оселі гравця
    private static final int INSPECT = 20;     // оглядає оселю
    private static final int LEAD_TEMPLE = 21; // веде гравця до храму
    private static final int GO_BEHIND = 22;   // іде за храм
    private static final int SLAUGHTER = 23;   // хвилина за храмом
    private static final int BACK_TEMPLE = 24; // повертається
    private static final int END = 25;
    private static final int CANDLE_INTRO = 26; // «боги не сплять», настає ніч
    private static final int CANDLE_AWAY = 27;  // дикун за храмом, 2 хвилини свічки гаснуть
    private static final int CANDLE_BACK = 28;  // повертається до храму
    private static final int CANDLE_CHECK = 29; // перевіряє свічки
    private static final int DAWN = 30;         // «так і знав»
    private static final int LEAD_RUINS = 31;   // веде до руїн
    private static final int RUINS_TALK = 32;   // розповідь про минулого бога
    private static final int RETURN_TEMPLE = 33;
    private static final int RUINS_WAIT = 34;   // чекає, поки гравець торкнеться його
    private static final int RETURN_FADE = 35;  // екран тухне, повернення до храму
    private static final int THIRD_INTRO = 36;  // «зачекай у храмі, я принесу третій дар»
    private static final int THIRD_AWAY = 37;   // його немає, двері заблоковано
    private static final int THIRD_BACK = 38;   // повертається з жителем на руках
    private static final int THIRD_OFFER = 39;  // тримає закривавленого жителя
    private static final int THIRD_AWAY_TICKS = 1800; // 1.5 хвилини
    private static final int CANDLE_GAME_TICKS = 2400; // 2 хвилини

    // швидкості (базове значення атрибута). SNEAK ≈ 1.7 блока/с (0.04). Хочете швидше чи повільніше — міняйте це число.
    private static final double SPEED_SNEAK = 0.04;
    private static final double SPEED_WORK = 0.12;
    // справжня швидкість ходи в блоках за секунду
    private static final double SPEED_LEAD_BPS = 1.7;  // коли веде гравця
    private static final double SPEED_WALK_BPS = 4.3;  // коли йде по дерево і назад

    private static final EntityDataAccessor<Boolean> DATA_CAPTIVE =
            SynchedEntityData.defineId(SavageEntity.class, EntityDataSerializers.BOOLEAN);
    // 0 — нічого, 1 — тримає колоду, 2 — тримає вівцю
    private static final EntityDataAccessor<Integer> DATA_OFFER =
            SynchedEntityData.defineId(SavageEntity.class, EntityDataSerializers.INT);

    private int stage = CAPTIVE;
    private int timer = 0;
    private BlockPos home;
    private BlockPos site;
    private BlockPos tree;
    private BlockPos altar;
    private BlockPos ruin;
    private Set<BlockPos> before;
    private final List<ItemStack> gifts = new ArrayList<>();
    private ArrayDeque<BlockPos> chopQueue;
    private final Map<Item, Integer> chopped = new LinkedHashMap<>();
    private UUID portraitId;
    private BlockPos houseCell;
    private BlockPos houseDoor;
    private BlockPos houseOutside;
    private boolean bloodSaid = false;
    private List<BlockPos> route;
    private int routeIdx;
    private boolean decorated = false;
    private int buildIdx = 0;
    private boolean cleared = false;
    private int woodPoints = 0;
    private UUID sheepId;
    private Sheep sheep;
    private UUID villagerId;
    private Villager villager;
    private List<Plan> plan;
    private int side = 1;
    private List<BlockPos> path;
    private int pathIdx;
    private BlockPos pathGoal;
    private int pathTick = -1000;
    private int lastSearch = -1000;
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
        entityData.define(DATA_OFFER, 0);
    }

    public boolean isCaptive() {
        return entityData.get(DATA_CAPTIVE);
    }

    public boolean isOffering() {
        return entityData.get(DATA_OFFER) > 0;
    }

    public int offerKind() {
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
            case SHEEP_OFFER -> giveSheep(player);
            case NEED_WOOD -> takeWood(player, held);
            case WAIT_HOUSE -> say(HOUSE_RULES);
            case BUILD_A, BUILD_B -> say("Я будую наш храм, о боже. Займайся своїми божими справами!");
            case PORTRAIT -> say("Не ворушись, о боже, я ще малюю!");
            case THIRD_OFFER -> say("Це мій третій дар, о боже!");
            case RUINS_WAIT -> {
                say("Повертаємось до храму, о боже.");
                setStage(RETURN_FADE);
            }
            case RULES -> say("Пам'ятай правила, о боже: боги не їдять, не мають крові й не сплять.");
            default -> say("Зачекай, мій боже, я працюю для тебе...");
        }
        return InteractionResult.CONSUME;
    }

    private static final String HOUSE_RULES = "Збудуй собі дім, о боже! Усередині щонайменше 6 на 6 блоків, "
            + "стіни й дах без щілин, а ще верстак, піч і двері.";

    private void giveGifts(Player player) {
        for (ItemStack stack : gifts) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        gifts.clear();
        entityData.set(DATA_OFFER, 0);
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
            case BUILD_A -> tickBuild(false);
            case CALL_SHEEP -> tickCallSheep();
            case SHEEP_OFFER -> holdSheep();
            case NEED_WOOD -> {
                if (timer % 600 == 599) say("Мені не вистачає дерева, о боже. Принеси, будь ласка!");
            }
            case THANKS -> {
                if (timer == 60) say(HOUSE_RULES);
                if (timer >= 100) setStage(WAIT_HOUSE);
            }
            case WAIT_HOUSE -> {
                if (timer % 40 == 0 && (creativeNear() || houseBuilt())) {
                    say("Яка чудова оселя! Тепер я добудую наш храм.");
                    setStage(BUILD_B);
                } else if (timer % 2400 == 2399) {
                    say(HOUSE_RULES);
                }
            }
            case BUILD_B -> tickBuild(true);
            case FINAL_CALL -> tickFinalCall();
            case PORTRAIT -> tickPortrait();
            case RULES -> tickGoHouse();
            case INSPECT -> tickInspect();
            case LEAD_TEMPLE -> tickLeadTemple();
            case GO_BEHIND -> tickGoBehind();
            case SLAUGHTER -> tickSlaughter();
            case BACK_TEMPLE -> tickBackTemple();
            case CANDLE_INTRO -> tickCandleIntro();
            case CANDLE_AWAY -> tickCandleAway();
            case CANDLE_BACK -> tickCandleBack();
            case CANDLE_CHECK -> tickCandleCheck();
            case DAWN -> tickDawn();
            case LEAD_RUINS -> tickLeadRuins();
            case RUINS_TALK -> tickRuinsTalk();
            case RETURN_TEMPLE -> tickReturnTemple();
            case RUINS_WAIT -> { }
            case RETURN_FADE -> tickReturnFade();
            case THIRD_INTRO -> tickThirdIntro();
            case THIRD_AWAY -> tickThirdAway();
            case THIRD_BACK -> tickThirdBack();
            case THIRD_OFFER -> tickThirdOffer();
            default -> { }
        }
        if (!decorated && cleared && site != null && stage >= CALL_SHEEP && timer % 20 == 5) {
            hangFrames();
            decorated = true;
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
            entityData.set(DATA_OFFER, 1);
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
            say("Я його побудую, а ти, о великий боже, займайся своїми божими справами.");
            setStage(BUILD_A);
        }
    }

    // ---------------------------------------------------------------- допоміжне

    record Plan(BlockPos pos, BlockState state) { }

    private static final int WOOD_NEEDED = 64; // колода = 4 очки, дошка = 1

    private static final int FREE = 0;
    private static final int JUMP = 1;
    private static final int BLOCKED = 2;

    /** Власний рух: точна швидкість, стрибки, обхід ям, ламання листя й льоду. */
    /** Іде до цілі: шукає шлях по блоках (A*), обходить стіни, стрибає, ламає листя й лід. */
    private void stepToward(BlockPos target, double bps) {
        double dx = target.getX() + 0.5 - getX();
        double dz = target.getZ() + 0.5 - getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist < 0.3) return;

        // чи рухаємось взагалі
        if (tickCount % 20 == 0) {
            double moved = Math.hypot(getX() - lastX, getZ() - lastZ);
            stuck = moved < 0.3 ? stuck + 20 : 0;
            lastX = getX();
            lastZ = getZ();
            if (stuck > 0 && stuck % 40 == 0) side = -side;
            if (stuck >= 400) {
                unstuck(dx / dist, dz / dist);
                path = null;
                return;
            }
        }

        if (dist < 2.0 && Math.abs(target.getY() - getY()) < 2.5) {
            steerToward(target, bps);
            return;
        }
        boolean stale = path == null || !target.equals(pathGoal) || pathIdx >= path.size()
                || tickCount - pathTick > 120 || stuck >= 40;
        if (stale && tickCount - lastSearch >= 20) {
            path = findPath(target);
            pathGoal = target;
            pathIdx = 0;
            pathTick = tickCount;
            lastSearch = tickCount;
        }
        if (path == null || path.isEmpty()) {
            steerToward(target, bps);
            return;
        }
        while (pathIdx < path.size()) {
            BlockPos n = path.get(pathIdx);
            double nx = n.getX() + 0.5 - getX();
            double nz = n.getZ() + 0.5 - getZ();
            if (nx * nx + nz * nz < 0.36 && Math.abs(n.getY() - getY()) < 1.6) pathIdx++;
            else break;
        }
        if (pathIdx >= path.size()) {
            steerToward(target, bps);
            return;
        }
        BlockPos n = path.get(pathIdx);
        double ang = Math.atan2(n.getZ() + 0.5 - getZ(), n.getX() + 0.5 - getX());
        if (horizontalCollision && (breakAhead(ang) || openDoorAhead(ang))) return;
        drive(ang, bps, n.getY() > getBlockY());
    }

    // ------------------------------------------------------------- пошук шляху (A*)

    private static final class PNode {
        final BlockPos pos;
        final PNode parent;
        final double g;
        final double f;

        PNode(BlockPos pos, PNode parent, double g, double f) {
            this.pos = pos;
            this.parent = parent;
            this.g = g;
            this.f = f;
        }
    }

    private static double heur(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ()) + 0.5 * Math.abs(a.getY() - b.getY());
    }

    private boolean clearCell(BlockPos p) {
        BlockState st = level().getBlockState(p);
        return st.getCollisionShape(level(), p).isEmpty() || breakable(st);
    }

    /** Клітинка, де можна стояти: два блоки вільного місця, твердий ґрунт, без води й вогню. */
    private boolean walkable(BlockPos p) {
        if (!level().hasChunkAt(p)) return false;
        if (!clearCell(p) || !clearCell(p.above())) return false;
        BlockState feet = level().getBlockState(p);
        if (!feet.getFluidState().isEmpty() || feet.is(BlockTags.FIRE)) return false;
        if (!level().getBlockState(p.above()).getFluidState().isEmpty()) return false;
        BlockPos below = p.below();
        BlockState b = level().getBlockState(below);
        if (!b.isFaceSturdy(level(), below, Direction.UP) || !b.getFluidState().isEmpty()) return false;
        return !b.is(Blocks.MAGMA_BLOCK) && !b.is(Blocks.CACTUS);
    }

    private boolean canStep(BlockPos from, Direction d, int dy) {
        BlockPos side = from.relative(d);
        BlockPos n = side.above(dy);
        if (!walkable(n)) return false;
        if (dy > 0) return clearCell(from.above(2));
        for (int k = dy + 1; k <= 0; k++) {
            if (!clearCell(side.above(k)) || !clearCell(side.above(k + 1))) return false;
        }
        return true;
    }

    private double stepCost(BlockPos n, int dy) {
        double c = 1.0 + (dy != 0 ? 1.0 : 0.0);
        if (breakable(level().getBlockState(n)) || breakable(level().getBlockState(n.above()))) c += 3.0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!clearCell(n.relative(d))) c += 0.6; // тримається подалі від стін
        }
        return c;
    }

    private BlockPos standCell(BlockPos pos) {
        if (walkable(pos)) return pos;
        for (int dy = 1; dy <= 3; dy++) {
            if (walkable(pos.below(dy))) return pos.below(dy);
        }
        if (walkable(pos.above())) return pos.above();
        return pos;
    }

    private List<BlockPos> findPath(BlockPos target) {
        BlockPos start = standCell(blockPosition());
        PriorityQueue<PNode> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
        HashMap<Long, Double> best = new HashMap<>();
        PNode first = new PNode(start, null, 0.0, heur(start, target));
        open.add(first);
        best.put(start.asLong(), 0.0);
        PNode bestNode = first;
        double bestH = heur(start, target);
        int expanded = 0;
        int[] dys = {0, 1, -1, -2};
        while (!open.isEmpty() && expanded < 6000) {
            PNode cur = open.poll();
            if (best.getOrDefault(cur.pos.asLong(), 1e18) < cur.g - 1e-9) continue;
            expanded++;
            double h = heur(cur.pos, target);
            if (h < bestH) {
                bestH = h;
                bestNode = cur;
            }
            if (Math.abs(cur.pos.getX() - target.getX()) + Math.abs(cur.pos.getZ() - target.getZ()) <= 1
                    && Math.abs(cur.pos.getY() - target.getY()) <= 2) {
                bestNode = cur;
                break;
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy : dys) {
                    BlockPos n = cur.pos.relative(d).above(dy);
                    if (Math.abs(n.getX() - start.getX()) > 90 || Math.abs(n.getZ() - start.getZ()) > 90) continue;
                    if (!canStep(cur.pos, d, dy)) continue;
                    double ng = cur.g + stepCost(n, dy);
                    long key = n.asLong();
                    if (ng >= best.getOrDefault(key, 1e18)) continue;
                    best.put(key, ng);
                    open.add(new PNode(n.immutable(), cur, ng, ng + heur(n, target)));
                }
            }
        }
        List<BlockPos> out = new ArrayList<>();
        for (PNode p = bestNode; p != null; p = p.parent) out.add(p.pos);
        Collections.reverse(out);
        if (!out.isEmpty()) out.remove(0);
        return out;
    }

    /** Запасний простий рух (коли шлях не знайдено або ціль зовсім поруч). */
    private void steerToward(BlockPos target, double bps) {
        double dx = target.getX() + 0.5 - getX();
        double dz = target.getZ() + 0.5 - getZ();
        double base = Math.atan2(dz, dx);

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
        if (openDoorAhead(base)) return;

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

    /** Відчиняє дерев'яні двері на шляху. */
    private boolean openDoorAhead(double ang) {
        for (int h = 0; h < 2; h++) {
            BlockPos p = BlockPos.containing(getX() + Math.cos(ang) * 0.9, getY() + 0.1 + h, getZ() + Math.sin(ang) * 0.9);
            BlockState st = level().getBlockState(p);
            if (st.is(BlockTags.WOODEN_DOORS) && st.getBlock() instanceof DoorBlock door && !st.getValue(DoorBlock.OPEN)) {
                door.setOpen(this, level(), st, p, true);
                return true;
            }
        }
        return false;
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

    // ============================================================ храм

    private void tickBuild(boolean phaseB) {
        if (site == null) return;
        if (!cleared) {
            moveTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5, getYRot(), 0.0F);
            clearArea();
            cleared = true;
        }
        if (plan == null) plan = phaseB ? planB(site) : planA(site, false);
        if (timer % 3 != 0) return;
        if (buildIdx >= plan.size()) {
            plan = null;
            buildIdx = 0;
            if (phaseB) {
                setStage(FINAL_CALL);
            } else {
                hangFrames();
                decorated = true;
                say("Стіни стоять! Але мені потрібна твоя поміч, о боже...");
                setStage(CALL_SHEEP);
            }
            return;
        }
        Plan p = plan.get(buildIdx++);
        level().setBlock(p.pos(), p.state(), 3);
        swing(InteractionHand.MAIN_HAND);
        if (buildIdx % 6 == 0) {
            level().playSound(null, p.pos(), SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
        }
    }

    private void clearArea() {
        int cx = site.getX();
        int cz = site.getZ();
        int y0 = site.getY();
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 6; dz++) {
                for (int y = y0; y <= y0 + 8; y++) {
                    BlockPos p = new BlockPos(cx + dx, y, cz + dz);
                    if (!level().getBlockState(p).isAir()) level().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    static int hash(int x, int y, int z) {
        return Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, 100);
    }

    /** Старий мшистий мур: цегла, тріщини, мох і світлі латки кругляка. */
    private static BlockState wallBlock(int x, int y, int z) {
        int h = hash(x, y, z);
        if (h < 14) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (h < 24) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        if (h < 31) return Blocks.COBBLESTONE.defaultBlockState();
        if (h < 37) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    private static BlockState floorBlock(int x, int z) {
        int h = hash(x, 0, z);
        if (h < 40) return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        if (h < 80) return Blocks.COBBLESTONE.defaultBlockState();
        return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
    }

    /** Храм 9×9, стіни заввишки 6. Фаза A — камінь, вівтар, вікно, факели. */
    static List<Plan> planA(BlockPos site, boolean ruins) {
        List<Plan> l = new ArrayList<>();
        int cx = site.getX();
        int cz = site.getZ();
        int y0 = site.getY();
        BlockState pillar = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        for (int dz = -4; dz <= 4; dz++) {
            for (int dx = -4; dx <= 4; dx++) {
                l.add(new Plan(new BlockPos(cx + dx, y0 - 1, cz + dz), floorBlock(cx + dx, cz + dz)));
            }
        }
        for (int layer = 0; layer <= 6; layer++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dx = -4; dx <= 4; dx++) {
                    if (Math.abs(dx) != 4 && Math.abs(dz) != 4) continue;
                    boolean corner = Math.abs(dx) == 4 && Math.abs(dz) == 4;
                    if (!corner && layer > 5) continue;
                    if (dz == 4 && Math.abs(dx) <= 1 && layer <= 2) continue; // вхід 3×3
                    BlockState st = corner ? pillar : wallBlock(cx + dx, y0 + layer, cz + dz);
                    if (dx == 0 && dz == -4 && (layer == 2 || layer == 3)) st = Blocks.GLASS_PANE.defaultBlockState();
                    l.add(new Plan(new BlockPos(cx + dx, y0 + layer, cz + dz), st));
                }
            }
        }
        // вхідна рама: другий шар муру перед входом, проріз 3×3, факел над перемичкою
        for (int dx = -2; dx <= 2; dx++) {
            l.add(new Plan(new BlockPos(cx + dx, y0 - 1, cz + 5), floorBlock(cx + dx, cz + 5)));
            for (int layer = 0; layer <= 4; layer++) {
                if (Math.abs(dx) <= 1 && layer <= 2) continue;
                l.add(new Plan(new BlockPos(cx + dx, y0 + layer, cz + 5), wallBlock(cx + dx, y0 + layer, cz + 5)));
            }
        }
        l.add(new Plan(new BlockPos(cx, y0 + 4, cz + 6),
                Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.SOUTH)));
        if (ruins) {
            // лише для руїн: багаття під блоком редстоуну (звідси дим), угорі громовідвід,
            // по боках вічний вогонь на незерняку
            l.add(new Plan(new BlockPos(cx, y0 - 1, cz - 3), Blocks.CAMPFIRE.defaultBlockState()));
            l.add(new Plan(new BlockPos(cx, y0, cz - 3), Blocks.REDSTONE_BLOCK.defaultBlockState()));
            l.add(new Plan(new BlockPos(cx, y0 + 1, cz - 3), Blocks.LIGHTNING_ROD.defaultBlockState()));
            for (int sx = -1; sx <= 1; sx += 2) {
                l.add(new Plan(new BlockPos(cx + sx, y0 - 1, cz - 3), Blocks.NETHERRACK.defaultBlockState()));
                l.add(new Plan(new BlockPos(cx + sx, y0, cz - 3), Blocks.FIRE.defaultBlockState()));
            }
        } else {
            // справжній храм: вівтар із різьбленого каменю та свічки на ньому
            l.add(new Plan(new BlockPos(cx, y0, cz - 3), Blocks.CHISELED_STONE_BRICKS.defaultBlockState()));
            l.add(new Plan(new BlockPos(cx, y0 + 1, cz - 3), Blocks.CANDLE.defaultBlockState()
                    .setValue(CandleBlock.CANDLES, 4).setValue(AbstractCandleBlock.LIT, true)));
        }
        // факели над малюнками на західній стіні
        for (int dz = -2; dz <= 2; dz += 2) {
            l.add(new Plan(new BlockPos(cx - 3, y0 + 4, cz + dz),
                    Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.EAST)));
        }
        return l;
    }

    /** Фаза B — з дерева: двері, драбина, балкон із перилами, дах. */
    static List<Plan> planB(BlockPos site) {
        List<Plan> l = new ArrayList<>();
        int cx = site.getX();
        int cz = site.getZ();
        int y0 = site.getY();
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        // драбина вздовж південної стіни веде на балкон
        for (int y = 0; y <= 4; y++) {
            l.add(new Plan(new BlockPos(cx + 3, y0 + y, cz + 3),
                    Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH)));
        }
        // балкон уздовж східної стіни (без клітинки з драбиною)
        for (int dz = -3; dz <= 3; dz++) {
            for (int dx = 2; dx <= 3; dx++) {
                if (dx == 3 && dz == 3) continue;
                l.add(new Plan(new BlockPos(cx + dx, y0 + 3, cz + dz), planks));
            }
        }
        for (int dz = -3; dz <= 3; dz++) {
            l.add(new Plan(new BlockPos(cx + 1, y0 + 4, cz + dz), Blocks.SPRUCE_FENCE.defaultBlockState()));
        }
        for (int dz = -3; dz <= 3; dz += 2) {
            l.add(new Plan(new BlockPos(cx + 1, y0 + 5, cz + dz), Blocks.CANDLE.defaultBlockState()
                    .setValue(CandleBlock.CANDLES, 2).setValue(AbstractCandleBlock.LIT, true)));
        }
        // дах
        for (int dz = -4; dz <= 4; dz++) {
            for (int dx = -4; dx <= 4; dx++) {
                if (Math.abs(dx) == 4 && Math.abs(dz) == 4) continue;
                l.add(new Plan(new BlockPos(cx + dx, y0 + 6, cz + dz), planks));
            }
        }
        return l;
    }

    // ----------------------------------------------------------- невидимі рамки

    /** Невидимі рамки з ліжком, редстоуном і хлібом на західній стіні та багато свічок. */
    private void hangFrames() {
        if (site == null || !(level() instanceof ServerLevel sl)) return;
        decorate(sl, site);
    }

    static void decorate(ServerLevel level, BlockPos site) {
        int cx = site.getX();
        int cz = site.getZ();
        int y0 = site.getY();

        // малюнки зі старої версії мода більше не потрібні
        for (Painting p : level.getEntitiesOfClass(Painting.class,
                new AABB(cx - 5, y0 - 1, cz - 5, cx + 6, y0 + 8, cz + 6))) {
            p.discard();
        }

        int wx = cx - 3; // клітинка перед західною стіною, рамки дивляться на схід
        frame(level, wx, y0 + 2, cz - 2, new ItemStack(Items.RED_BED));
        frame(level, wx, y0 + 2, cz, new ItemStack(Items.REDSTONE));
        frame(level, wx, y0 + 2, cz + 2, new ItemStack(Items.BREAD));

        // свічки: вздовж північної стіни, біля вівтаря і по кутах
        for (int dx = -3; dx <= 3; dx++) {
            if (dx != 0) putCandle(level, cx + dx, y0, cz - 3, 1 + hash(cx + dx, y0, cz) % 4);
        }
        putCandle(level, cx - 1, y0, cz - 2, 3);
        putCandle(level, cx + 1, y0, cz - 2, 3);
        putCandle(level, cx - 3, y0, cz - 1, 2);
        putCandle(level, cx - 3, y0, cz + 1, 2);
        putCandle(level, cx - 3, y0, cz + 3, 4);
        putCandle(level, cx - 2, y0, cz + 3, 2);
        putCandle(level, cx + 2, y0, cz + 3, 2);
        putCandle(level, cx + 3, y0, cz - 2, 3);
        putCandle(level, cx + 3, y0, cz - 1, 1);
    }

    private static void putCandle(ServerLevel level, int x, int y, int z, int count) {
        BlockPos p = new BlockPos(x, y, z);
        if (!level.getBlockState(p).isAir()) return;
        if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) return;
        level.setBlock(p, Blocks.CANDLE.defaultBlockState()
                .setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, count)))
                .setValue(AbstractCandleBlock.LIT, true), 3);
    }

    private static void frame(ServerLevel level, int x, int y, int z, ItemStack stack) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!level.getEntitiesOfClass(ItemFrame.class, new AABB(pos)).isEmpty()) return;
        ItemFrame f = new ItemFrame(level, pos, Direction.EAST);
        f.setItem(stack);
        f.setInvisible(true);
        f.setInvulnerable(true);
        if (f.survives()) level.addFreshEntity(f);
    }

    private void sayAll(String text) {
        if (!(level() instanceof ServerLevel server)) return;
        Component message = Component.literal("§6<Дикун> §f" + text);
        for (ServerPlayer p : server.players()) p.sendSystemMessage(message);
    }

    private void tickCallSheep() {
        if (timer % 400 == 1) {
            sayAll("О великий боже! Прийди до мене, я маю для тебе другий дар!");
        }
        if (level().getNearestPlayer(this, 8.0) != null) {
            spawnSheep();
            entityData.set(DATA_OFFER, 2);
            say("Другий дар — ця вівця, о боже! Торкнись моєї руки, щоб прийняти її.");
            setStage(SHEEP_OFFER);
        }
    }

    private void spawnSheep() {
        if (!(level() instanceof ServerLevel sl)) return;
        if (sheep == null && sheepId != null) {
            Entity e = sl.getEntity(sheepId);
            if (e instanceof Sheep sh) sheep = sh;
        }
        if (sheep == null || !sheep.isAlive()) {
            Sheep s = EntityType.SHEEP.create(sl);
            if (s == null) return;
            s.setNoAi(true);
            s.setNoGravity(true);
            s.setInvulnerable(true);
            s.setPersistenceRequired();
            sl.addFreshEntity(s);
            sheep = s;
            sheepId = s.getUUID();
        }
    }

    /** Вівця висить у нього перед грудьми, ніби в руках. */
    private void holdSheep() {
        spawnSheep();
        if (sheep == null) return;
        double rad = Math.toRadians(yBodyRot);
        sheep.moveTo(getX() - Math.sin(rad) * 1.0, getY() + 0.9, getZ() + Math.cos(rad) * 1.0, yBodyRot, 0.0F);
        sheep.setDeltaMovement(0, 0, 0);
        if (timer % 400 == 399) say("Прийми вівцю, о боже! Торкнись моєї руки.");
    }

    private void giveSheep(Player player) {
        if (sheep != null) {
            sheep.setNoAi(false);
            sheep.setNoGravity(false);
            sheep.setInvulnerable(false);
            sheep.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        }
        sheep = null;
        sheepId = null;
        entityData.set(DATA_OFFER, 0);
        level().playSound(null, blockPosition(), SoundEvents.SHEEP_AMBIENT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        say("Це твоя вівця. А мені, о боже, не вистачає дерева на дах і двері.");
        say("Принеси дерево і торкнись мене ним: колод 16 або 64 дошки.");
        setStage(NEED_WOOD);
    }

    private void takeWood(Player player, ItemStack held) {
        int per = held.is(ItemTags.LOGS) ? 4 : held.is(ItemTags.PLANKS) ? 1 : 0;
        if (per == 0) {
            say("Мені потрібне дерево: колоди чи дошки. Візьми їх у руку й торкнись мене.");
            return;
        }
        woodPoints += per * held.getCount();
        if (!player.getAbilities().instabuild) held.setCount(0);
        if (woodPoints >= WOOD_NEEDED) {
            say("Дерево! Ти найщедріший з богів!");
            setStage(THANKS);
        } else {
            int left = WOOD_NEEDED - woodPoints;
            say("Дякую! Ще трохи: не вистачає десь " + Math.max(1, left / 4) + " колод.");
        }
    }

    private void tickFinalCall() {
        if (timer % 400 == 1) sayAll("О великий боже! Храм готовий! Прийди до мене!");
        if (level().getNearestPlayer(this, 10.0) != null) {
            Player p = level().getNearestPlayer(this, 10.0);
            portraitId = p.getUUID();
            say("Стій на місці, о боже! Я хочу тебе намалювати.");
            setStage(PORTRAIT);
        }
    }

    public boolean rulesActive() {
        return stage >= RULES;
    }

    public void shout(String text) {
        say(text);
    }

    /** Малює гравця: невидима рамка з його головою над свічкою вівтаря, потім правила богів. */
    private void tickPortrait() {
        if (timer == 80) putPortrait();
        if (timer == 130) say("Готово! Тепер храм точно готовий!");
        if (timer == 190) say("На стіні зображені правила, які мені розповіли дуже давно.");
        if (timer == 250) say("Перше: боги не їдять.");
        if (timer == 300) say("Друге: боги не мають крові.");
        if (timer == 350) say("Третє: боги не сплять.");
        if (timer == 420) setStage(RULES);
    }

    private void putPortrait() {
        if (site == null || !(level() instanceof ServerLevel sl)) return;
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        Player p = portraitId != null ? sl.getPlayerByUUID(portraitId) : null;
        if (p != null) {
            head.getOrCreateTag().put("SkullOwner", NbtUtils.writeGameProfile(new CompoundTag(), p.getGameProfile()));
        }
        BlockPos pos = new BlockPos(site.getX(), site.getY() + 2, site.getZ() - 3);
        // у північній стіні тут вікно; забиваємо клітинку цеглою, щоб рамка трималась
        BlockPos wall = pos.north();
        if (sl.getBlockState(wall).is(Blocks.GLASS_PANE)) {
            sl.setBlock(wall, Blocks.STONE_BRICKS.defaultBlockState(), 3);
        }
        if (!sl.getEntitiesOfClass(ItemFrame.class, new AABB(pos)).isEmpty()) return;
        ItemFrame f = new ItemFrame(sl, pos, Direction.SOUTH);
        f.setItem(head);
        f.setInvisible(true);
        f.setInvulnerable(true);
        if (f.survives()) sl.addFreshEntity(f);
    }

    // ============================================== оселя, храм, вівці

    private boolean walkRoute(double bps) {
        if (route == null || routeIdx >= route.size()) return true;
        BlockPos t = route.get(routeIdx);
        double dx = t.getX() + 0.5 - getX();
        double dz = t.getZ() + 0.5 - getZ();
        if (dx * dx + dz * dz < 2.25) {
            routeIdx++;
            return routeIdx >= route.size();
        }
        stepToward(t, bps);
        return false;
    }

    private void setRoute(int... xz) {
        route = new ArrayList<>();
        for (int i = 0; i < xz.length; i += 2) route.add(new BlockPos(xz[i], site.getY(), xz[i + 1]));
        routeIdx = 0;
    }

    private boolean leadTo(BlockPos target) {
        return leadTo(target, SPEED_LEAD_BPS);
    }

    private boolean leadTo(BlockPos target, double bps) {
        Player player = level().getNearestPlayer(this, 200.0);
        if (player != null && distanceToSqr(player) > 12.0 * 12.0) {
            if (timer % 200 == 0) say("Ходи за мною, о боже, я зачекаю.");
            return false;
        }
        stepToward(target, bps);
        double dx = target.getX() + 0.5 - getX();
        double dz = target.getZ() + 0.5 - getZ();
        return dx * dx + dz * dz < 4.0;
    }

    /** Іде до оселі гравця повільно: за цей час ліжко встигають прибрати. Про це він не каже. */
    private void tickGoHouse() {
        if (timer == 40) say("Тепер я піду до вашої оселі й перевірю, чи є в ній ліжко.");
        if (timer < 80) return;
        if (houseCell == null) {
            houseBuilt();
            if (houseCell == null) {
                Player p = level().getNearestPlayer(this, 200.0);
                if (p == null) return;
                houseCell = p.blockPosition();
            }
        }
        BlockPos goal = houseOutside != null ? houseOutside : houseCell;
        stepToward(goal, SPEED_LEAD_BPS);
        double dx = goal.getX() + 0.5 - getX();
        double dz = goal.getZ() + 0.5 - getZ();
        double reach = houseOutside != null ? 2.25 : 9.0;
        if ((dx * dx + dz * dz < reach && Math.abs(goal.getY() - getY()) < 3.0) || timer > 4800) {
            setStage(INSPECT);
        }
    }

    /** Усі клітинки кімнати оселі (або null, якщо вона відкрита назовні). */
    private Set<BlockPos> houseRoom() {
        if (houseCell == null) return null;
        Set<BlockPos> room = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        room.add(houseCell);
        open.add(houseCell);
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            if (room.size() > 1500) return null;
            for (Direction dir : Direction.values()) {
                BlockPos n = p.relative(dir);
                if (room.contains(n) || !passable(n)) continue;
                room.add(n);
                open.add(n);
            }
        }
        return room;
    }

    private boolean bedNearHouse() {
        Set<BlockPos> room = houseRoom();
        if (room != null) {
            for (BlockPos p : room) {
                for (Direction dir : Direction.values()) {
                    if (level().getBlockState(p.relative(dir)).is(BlockTags.BEDS)) return true;
                }
            }
            return false;
        }
        BlockPos c = houseCell != null ? houseCell : blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -3, -8), c.offset(8, 4, 8))) {
            if (level().getBlockState(p).is(BlockTags.BEDS)) return true;
        }
        return false;
    }

    private void setHouseDoor(boolean open) {
        if (houseDoor == null) return;
        BlockState st = level().getBlockState(houseDoor);
        if (st.getBlock() instanceof DoorBlock door) door.setOpen(this, level(), st, houseDoor, open);
    }

    /** Відкриває двері, зазирає всередину (не заходить) і дивиться, чи є ліжко. */
    private void tickInspect() {
        if (timer == 1) setHouseDoor(true);
        if (houseCell != null && timer < 70) {
            getLookControl().setLookAt(houseCell.getX() + 0.5, houseCell.getY() + 1.0, houseCell.getZ() + 0.5);
            double yaw = Math.toDegrees(Math.atan2(houseCell.getZ() + 0.5 - getZ(), houseCell.getX() + 0.5 - getX())) - 90.0;
            setYRot((float) yaw);
            yBodyRot = (float) yaw;
        }
        if (timer != 70) return;
        ServerLevel sl = (ServerLevel) level();
        Player target = portraitId != null ? sl.getPlayerByUUID(portraitId) : null;
        if (target == null) target = level().getNearestPlayer(this, 200.0);
        if (bedNearHouse()) {
            String text = "ЛІЖКО! Боги не сплять! Ти не бог!";
            if (target instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()) {
                CampEvents.condemn(sp, this, text);
            } else {
                say(text); // у творчому режимі чи без гравця — лише слова, без вироку
            }
            setStage(END);
        } else {
            setHouseDoor(false);
            say("Ліжка немає... Ти точно бог!");
            say("Прослідуй за мною до храму, о боже.");
            setStage(LEAD_TEMPLE);
        }
    }

    private void tickLeadTemple() {
        if (site == null) return;
        BlockPos front = new BlockPos(site.getX(), site.getY(), site.getZ() + 1); // всередині храму
        if (leadTo(front)) {
            say("Зачекай тут, о боже. Я скоро повернуся.");
            setRoute(site.getX() + 7, site.getZ() + 6, site.getX() + 7, site.getZ() - 8, site.getX(), site.getZ() - 11);
            setStage(GO_BEHIND);
        }
    }

    private void tickGoBehind() {
        if (route == null) setRoute(site.getX() + 7, site.getZ() + 6, site.getX() + 7, site.getZ() - 8, site.getX(), site.getZ() - 11);
        if (walkRoute(SPEED_WALK_BPS)) setStage(SLAUGHTER);
    }

    private void tickSlaughter() {
        if (timer == 1) spawnPen();
        // якщо хтось підглядає, він це помічає
        if (!bloodSaid && timer % 10 == 0 && level() instanceof ServerLevel sl) {
            for (ServerPlayer p : sl.players()) {
                if (p.isSpectator() || p.distanceToSqr(this) > 20.0 * 20.0 || !hasLineOfSight(p)) continue;
                say("Я беру кров для портретів, о боже!");
                bloodSaid = true;
                break;
            }
        }
        if (timer % 240 == 100 && timer < 1200) killOneSheep();
        if (timer >= 1200) {
            setRoute(site.getX() + 7, site.getZ() - 8, site.getX() + 7, site.getZ() + 6, site.getX(), site.getZ() + 7);
            setStage(BACK_TEMPLE);
        }
    }

    /** Найближчий гравець у творчому режимі — тоді завдання зі свічками й домом можна пропустити. */
    private boolean creativeNear() {
        Player p = level().getNearestPlayer(this, 150.0);
        return p != null && p.isCreative() && !p.isSpectator();
    }

    private BlockPos templeInside() {
        return new BlockPos(site.getX(), site.getY(), site.getZ() + 1);
    }

    private boolean near(BlockPos t, double r) {
        double dx = t.getX() + 0.5 - getX();
        double dz = t.getZ() + 0.5 - getZ();
        return dx * dx + dz * dz < r * r;
    }

    private void tickBackTemple() {
        // обходить храм і заходить досередини
        stepToward(templeInside(), SPEED_WALK_BPS);
        if (near(templeInside(), 2.0)) setStage(CANDLE_INTRO);
    }

    // ------------------------------------------------ ніч зі свічками

    /** Свічки біля вівтаря (запалені й погашені): лише вони гаснуть і лише їх перевіряють. */
    private List<BlockPos> candles() {
        List<BlockPos> l = new ArrayList<>();
        if (site == null) return l;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= -2; dz++) {
                for (int y = site.getY(); y <= site.getY() + 2; y++) {
                    BlockPos p = new BlockPos(site.getX() + dx, y, site.getZ() + dz);
                    if (level().getBlockState(p).getBlock() instanceof CandleBlock) l.add(p);
                }
            }
        }
        return l;
    }

    private void lightAllCandles() {
        for (BlockPos p : candles()) {
            BlockState st = level().getBlockState(p);
            if (!st.getValue(AbstractCandleBlock.LIT) && !st.getValue(CandleBlock.WATERLOGGED)) {
                level().setBlock(p, st.setValue(AbstractCandleBlock.LIT, true), 3);
            }
        }
    }

    private void extinguishRandom() {
        List<BlockPos> lit = new ArrayList<>();
        for (BlockPos p : candles()) {
            if (level().getBlockState(p).getValue(AbstractCandleBlock.LIT)) lit.add(p);
        }
        if (lit.isEmpty() || !(level() instanceof ServerLevel sl)) return;
        BlockPos p = lit.get(random.nextInt(lit.size()));
        sl.setBlock(p, sl.getBlockState(p).setValue(AbstractCandleBlock.LIT, false), 3);
        sl.playSound(null, p, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
        sl.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.01);
    }

    private boolean anyCandleOut() {
        for (BlockPos p : candles()) {
            if (!level().getBlockState(p).getValue(AbstractCandleBlock.LIT)) return true;
        }
        return false;
    }

    /** Зараз іде нічна гра: свічки можна запалювати правою кнопкою. */
    public boolean candleGame() {
        return stage == CANDLE_AWAY || stage == CANDLE_BACK;
    }

    private void tickCandleIntro() {
        if (timer == 20) say("Боги не сплять, о боже. Тож за цю ніч жодна свічка в храмі не має згаснути.");
        if (timer == 80 && level() instanceof ServerLevel sl) {
            lightAllCandles();
            long t = sl.getDayTime();
            long m = t % 24000L;
            long base = t - m;
            if (m < 13000L) sl.setDayTime(base + 13000L);
            else if (m > 22000L) sl.setDayTime(base + 24000L + 13000L);
        }
        if (timer == 100) say("Я скоро повернуся.");
        if (timer >= 120) {
            if (creativeNear()) {
                lightAllCandles(); // у творчому режимі гру зі свічками можна пропустити
                setStage(CANDLE_BACK);
            } else {
                setStage(CANDLE_AWAY);
            }
        }
    }

    private void tickCandleAway() {
        BlockPos away = new BlockPos(site.getX(), site.getY(), site.getZ() - 11);
        if (!near(away, 2.0)) stepToward(away, SPEED_WALK_BPS);
        if (timer % 20 == 5 && creativeNear()) {
            lightAllCandles();
            setStage(CANDLE_BACK);
            return;
        }
        if (timer % 20 == 10 && random.nextInt(3) == 0) extinguishRandom();
        if (timer >= CANDLE_GAME_TICKS) setStage(CANDLE_BACK);
    }

    private void tickCandleBack() {
        stepToward(templeInside(), SPEED_WALK_BPS);
        if (near(templeInside(), 2.0)) setStage(CANDLE_CHECK);
    }

    private void tickCandleCheck() {
        if (timer < 40) return;
        if (anyCandleOut()) {
            ServerLevel sl = (ServerLevel) level();
            Player target = portraitId != null ? sl.getPlayerByUUID(portraitId) : null;
            if (target == null) target = level().getNearestPlayer(this, 200.0);
            String text = "СВІЧКА ЗГАСЛА! Боги не сплять! Ти не бог!";
            if (target instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator()) {
                CampEvents.condemn(sp, this, text);
            } else {
                say(text);
            }
            setStage(END);
        } else {
            say("Так і знав.");
            setStage(DAWN);
        }
    }

    private void tickDawn() {
        if (timer == 20 && level() instanceof ServerLevel sl) {
            long t = sl.getDayTime();
            sl.setDayTime(t - t % 24000L + 24000L); // ранок
        }
        if (timer == 80) say("Я хочу привести тебе в одне місце, о боже. Прослідуй за мною.");
        if (timer >= 120) setStage(LEAD_RUINS);
    }

    /** Гравці поруч із дикуном: їм гаснe екран на час «переходу». */
    private List<ServerPlayer> companions() {
        List<ServerPlayer> l = new ArrayList<>();
        if (!(level() instanceof ServerLevel sl)) return l;
        for (ServerPlayer p : sl.players()) {
            if (!p.isSpectator() && p.distanceToSqr(this) < 40.0 * 40.0) l.add(p);
        }
        return l;
    }

    private void blackout() {
        for (ServerPlayer p : companions()) {
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0, false, false, false));
        }
    }

    /** Переносить дикуна й гравців до точки перед входом у будівлю (у темряві). */
    private void jumpTo(BlockPos center) {
        if (!(level() instanceof ServerLevel sl)) return;
        for (int cx = (center.getX() - 8) >> 4; cx <= (center.getX() + 8) >> 4; cx++) {
            for (int cz = (center.getZ() - 8) >> 4; cz <= (center.getZ() + 12) >> 4; cz++) sl.getChunk(cx, cz);
        }
        int px = center.getX();
        int pz = center.getZ() + 8;
        int py = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
        for (ServerPlayer p : companions()) {
            p.teleportTo(sl, px + 0.5, py, pz + 0.5, 180.0F, 0.0F);
        }
        path = null;
        pathGoal = null;
        moveTo(center.getX() + 0.5, center.getY(), center.getZ() + 1.5, 0.0F, 0.0F);
        setDeltaMovement(0.0, 0.0, 0.0);
    }

    private void tickLeadRuins() {
        if (ruin == null && level() instanceof ServerLevel sl) ruin = CampEvents.ruinsFor(sl);
        if (ruin == null) {
            say("Я не знайшов дороги до того місця... Нехай це буде іншим разом.");
            setStage(END);
            return;
        }
        if (timer == 1) blackout();
        if (timer == 45) jumpTo(ruin);
        if (timer >= 110) setStage(RUINS_TALK);
    }

    private void tickRuinsTalk() {
        if (timer == 20) say("Дивись, о боже. Це руїни такого самого храму, як наш.");
        if (timer == 100) say("Тут жив минулий бог. Але коли в нього влучила блискавка, він заснув.");
        if (timer == 180) say("Виходить, він не був богом...");
        if (timer == 260) say("Повертаймося до храму, о боже. Скажіть мені — і ми повернемось.");
        if (timer >= 270) setStage(RUINS_WAIT);
    }

    private void tickReturnFade() {
        if (site == null) return;
        if (timer == 1) blackout();
        if (timer == 45) {
            jumpTo(site);
            moveTo(site.getX() + 0.5, site.getY(), site.getZ() + 1.5, 0.0F, 0.0F);
        }
        if (timer >= 110) setStage(THIRD_INTRO);
    }

    // ------------------------------------------------ третій дар

    /** Поки дикуна немає, гравець не може торкатися дверей. */
    public boolean doorsLocked() {
        return stage == THIRD_AWAY;
    }

    private void tickThirdIntro() {
        if (timer == 20) say("Зачекай у храмі, о боже. Я принесу тобі третій дар.");
        if (timer >= 80) setStage(THIRD_AWAY);
    }

    private void tickThirdAway() {
        BlockPos away = new BlockPos(site.getX(), site.getY(), site.getZ() - 11);
        if (!near(away, 2.0)) stepToward(away, SPEED_WALK_BPS);
        if (timer >= THIRD_AWAY_TICKS) {
            spawnVillager();
            entityData.set(DATA_OFFER, 3);
            setStage(THIRD_BACK);
        }
    }

    private void tickThirdBack() {
        stepToward(templeInside(), SPEED_WALK_BPS);
        holdVillager();
        if (near(templeInside(), 2.0)) setStage(THIRD_OFFER);
    }

    private void tickThirdOffer() {
        Player p = level().getNearestPlayer(this, 30.0);
        if (p != null) {
            double yaw = Math.toDegrees(Math.atan2(p.getZ() - getZ(), p.getX() - getX())) - 90.0;
            setYRot((float) yaw);
            yBodyRot = (float) yaw;
            getLookControl().setLookAt(p, 30.0F, 30.0F);
        }
        holdVillager();
        if (timer == 20) say("Третій дар, о боже. Приймай.");
    }

    private void spawnVillager() {
        if (!(level() instanceof ServerLevel sl)) return;
        if (villager == null && villagerId != null) {
            Entity e = sl.getEntity(villagerId);
            if (e instanceof Villager v) villager = v;
        }
        if (villager == null || !villager.isAlive()) {
            Villager v = EntityType.VILLAGER.create(sl);
            if (v == null) return;
            v.setNoAi(true);
            v.setNoGravity(true);
            v.setInvulnerable(true);
            v.setPersistenceRequired();
            v.setCustomName(Component.literal("Закривавлений житель"));
            v.setCustomNameVisible(false);
            v.moveTo(getX(), getY() + 0.1, getZ(), yBodyRot, 0.0F);
            sl.addFreshEntity(v);
            villager = v;
            villagerId = v.getUUID();
        }
    }

    private void holdVillager() {
        spawnVillager();
        if (villager == null || !(level() instanceof ServerLevel sl)) return;
        double rad = Math.toRadians(yBodyRot);
        double x = getX() - Math.sin(rad) * 0.9;
        double z = getZ() + Math.cos(rad) * 0.9;
        villager.moveTo(x, getY() + 0.1, z, yBodyRot, 0.0F);
        villager.setDeltaMovement(0, 0, 0);
        // кров: червоні краплі навколо жителя
        if (tickCount % 4 == 0) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(0.65F, 0.0F, 0.0F), 1.3F),
                    x, getY() + 1.1, z, 5, 0.25, 0.5, 0.25, 0.0);
        }
        if (tickCount % 120 == 0) {
            sl.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 0.6F, 0.8F);
        }
    }

    private void tickReturnTemple() {
        if (site == null) return;
        if (leadTo(templeInside(), SPEED_WALK_BPS)) setStage(END);
    }

    private void spawnPen() {
        if (!(level() instanceof ServerLevel sl)) return;
        for (int i = 0; i < 5; i++) {
            int x = site.getX() - 4 + i * 2;
            int z = site.getZ() - 14;
            int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            Sheep s = EntityType.SHEEP.create(sl);
            if (s == null) continue;
            s.moveTo(x + 0.5, y, z + 0.5, 0.0F, 0.0F);
            s.setNoAi(true);
            s.setPersistenceRequired();
            sl.addFreshEntity(s);
        }
    }

    private void killOneSheep() {
        Sheep best = null;
        double bd = Double.MAX_VALUE;
        for (Sheep s : level().getEntitiesOfClass(Sheep.class, getBoundingBox().inflate(14.0))) {
            if (!s.isNoAi() || !s.isAlive()) continue;
            double d = s.distanceToSqr(this);
            if (d < bd) {
                bd = d;
                best = s;
            }
        }
        if (best == null) return;
        double yaw = Math.toDegrees(Math.atan2(best.getZ() - getZ(), best.getX() - getX())) - 90.0;
        setYRot((float) yaw);
        yBodyRot = (float) yaw;
        swing(InteractionHand.MAIN_HAND);
        BlockPos under = best.blockPosition().below();
        if (level().getBlockState(under).isFaceSturdy(level(), under, Direction.UP)) {
            level().setBlock(under, Blocks.RED_WOOL.defaultBlockState(), 3);
        }
        best.kill();
    }

    // --------------------------------------------------- дім для богів

    private boolean houseBuilt() {
        if (!(level() instanceof ServerLevel sl)) return false;
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(this) > 120.0 * 120.0) continue;
            BlockPos c = p.blockPosition();
            int checked = 0;
            for (BlockPos t : BlockPos.betweenClosed(c.offset(-24, -6, -24), c.offset(24, 8, 24))) {
                if (!sl.getBlockState(t).is(Blocks.CRAFTING_TABLE)) continue;
                if (roomAround(t.immutable())) return true;
                if (++checked > 6) break;
            }
        }
        return false;
    }

    private boolean passable(BlockPos p) {
        BlockState st = level().getBlockState(p);
        return st.getCollisionShape(level(), p).isEmpty() && !st.is(BlockTags.DOORS);
    }

    private boolean roomAround(BlockPos table) {
        for (Direction d : Direction.values()) {
            BlockPos start = table.relative(d);
            if (!passable(start)) continue;
            Set<BlockPos> room = new HashSet<>();
            Deque<BlockPos> open = new ArrayDeque<>();
            room.add(start);
            open.add(start);
            boolean leaked = false;
            while (!open.isEmpty()) {
                BlockPos p = open.poll();
                if (room.size() > 1500) {
                    leaked = true;
                    break;
                }
                for (Direction dir : Direction.values()) {
                    BlockPos n = p.relative(dir);
                    if (room.contains(n) || !passable(n)) continue;
                    room.add(n);
                    open.add(n);
                }
            }
            if (leaked || !has6x6(room)) continue;
            boolean furnace = false;
            BlockPos doorPos = null;
            for (BlockPos p : room) {
                for (Direction dir : Direction.values()) {
                    BlockState st = level().getBlockState(p.relative(dir));
                    if (st.is(Blocks.FURNACE) || st.is(Blocks.BLAST_FURNACE) || st.is(Blocks.SMOKER)) furnace = true;
                    if (doorPos == null && st.is(BlockTags.DOORS)) doorPos = p.relative(dir).immutable();
                }
                if (furnace && doorPos != null) {
                    houseCell = start.immutable();
                    rememberDoor(doorPos, room);
                    return true;
                }
            }
        }
        return false;
    }

    /** Запам'ятовує двері оселі та клітинку просто перед ними зовні. */
    private void rememberDoor(BlockPos doorPos, Set<BlockPos> room) {
        BlockState st = level().getBlockState(doorPos);
        if (st.hasProperty(DoorBlock.HALF) && st.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            doorPos = doorPos.below();
        }
        houseDoor = doorPos;
        houseOutside = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos in = doorPos.relative(d);
            if (room.contains(in) || room.contains(in.above())) {
                houseOutside = doorPos.relative(d.getOpposite());
                break;
            }
        }
    }

    /** Чи є всередині кімнати площа 6×6 з висотою 2 блоки. */
    private static boolean has6x6(Set<BlockPos> room) {
        for (BlockPos p : room) {
            boolean ok = true;
            for (int dx = 0; dx < 6 && ok; dx++) {
                for (int dz = 0; dz < 6; dz++) {
                    if (!room.contains(p.offset(dx, 0, dz)) || !room.contains(p.offset(dx, 1, dz))) {
                        ok = false;
                        break;
                    }
                }
            }
            if (ok) return true;
        }
        return false;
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
        if (ruin != null) tag.putLong("DyvoRuin", ruin.asLong());
        ListTag list = new ListTag();
        for (ItemStack s : gifts) list.add(s.save(new CompoundTag()));
        tag.put("DyvoGifts", list);
        tag.putInt("DyvoBuildIdx", buildIdx);
        tag.putBoolean("DyvoDecorated", decorated);
        if (portraitId != null) tag.putUUID("DyvoPortrait", portraitId);
        if (houseCell != null) tag.putLong("DyvoHouse", houseCell.asLong());
        if (houseDoor != null) tag.putLong("DyvoHouseDoor", houseDoor.asLong());
        if (houseOutside != null) tag.putLong("DyvoHouseOut", houseOutside.asLong());
        tag.putBoolean("DyvoCleared", cleared);
        tag.putInt("DyvoWood", woodPoints);
        if (sheepId != null) tag.putUUID("DyvoSheep", sheepId);
        if (villagerId != null) tag.putUUID("DyvoVillager", villagerId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stage = tag.getInt("DyvoStage");
        if (stage == CHOPPING) stage = TO_TREE;
        if (tag.contains("DyvoHome")) home = BlockPos.of(tag.getLong("DyvoHome"));
        if (tag.contains("DyvoSite")) site = BlockPos.of(tag.getLong("DyvoSite"));
        if (tag.contains("DyvoAltar")) altar = BlockPos.of(tag.getLong("DyvoAltar"));
        if (tag.contains("DyvoRuin")) ruin = BlockPos.of(tag.getLong("DyvoRuin"));
        gifts.clear();
        ListTag list = tag.getList("DyvoGifts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) gifts.add(ItemStack.of(list.getCompound(i)));
        buildIdx = tag.getInt("DyvoBuildIdx");
        decorated = tag.getBoolean("DyvoDecorated");
        if (tag.hasUUID("DyvoPortrait")) portraitId = tag.getUUID("DyvoPortrait");
        if (tag.contains("DyvoHouse")) houseCell = BlockPos.of(tag.getLong("DyvoHouse"));
        if (tag.contains("DyvoHouseDoor")) houseDoor = BlockPos.of(tag.getLong("DyvoHouseDoor"));
        if (tag.contains("DyvoHouseOut")) houseOutside = BlockPos.of(tag.getLong("DyvoHouseOut"));
        cleared = tag.getBoolean("DyvoCleared");
        woodPoints = tag.getInt("DyvoWood");
        if (tag.hasUUID("DyvoSheep")) sheepId = tag.getUUID("DyvoSheep");
        if (tag.hasUUID("DyvoVillager")) villagerId = tag.getUUID("DyvoVillager");
        entityData.set(DATA_CAPTIVE, stage == CAPTIVE);
        entityData.set(DATA_OFFER, stage == OFFERING ? 1 : stage == SHEEP_OFFER ? 2
                : (stage == THIRD_BACK || stage == THIRD_OFFER) ? 3 : 0);
        if (stage == LEADING) setSpeed(SPEED_SNEAK);
        if (stage == WAITING || stage == FREED) before = null;
        if (stage == LEADING && site == null) stage = FIND_TEMPLE;
    }
}
