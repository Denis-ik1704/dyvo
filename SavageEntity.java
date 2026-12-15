package ua.dyvo;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class SavageEntity extends PathfinderMob {
    private static final int CAPTIVE = 0;
    private static final int FREED = 1;
    private static final int WAITING = 2;
    private static final int BELIEVER = 3;

    private static final EntityDataAccessor<Boolean> DATA_CAPTIVE =
            SynchedEntityData.defineId(SavageEntity.class, EntityDataSerializers.BOOLEAN);

    private int stage = CAPTIVE;
    private int talkTicks = 0;
    // вогонь і вода, які вже були поруч до прохання про чудо
    private Set<BlockPos> before;

    public SavageEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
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
    }

    public boolean isCaptive() {
        return entityData.get(DATA_CAPTIVE);
    }

    public void free() {
        if (stage != CAPTIVE || level().isClientSide) return;
        stage = FREED;
        talkTicks = 0;
        entityData.set(DATA_CAPTIVE, false);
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
        if (!level().isClientSide) {
            if (stage == CAPTIVE) free();
            else if (stage == WAITING) say("Яви мені чудо! Запали вогонь або розлий воду біля мене.");
            else if (stage == BELIEVER) say("Я твій вірний слуга, о великий боже!");
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (stage == FREED) {
            talkTicks++;
            if (talkTicks == 50) say("Тільки всемогутній міг це зробити... Ти — БОГ!");
            if (talkTicks >= 120) {
                say("Благаю, яви мені чудо! Запали вогонь або пролий воду біля мене.");
                before = findFireAndWater();
                stage = WAITING;
            }
        } else if (stage == WAITING && tickCount % 10 == 0) {
            if (before == null) {
                before = findFireAndWater();
                return;
            }
            Set<BlockPos> now = findFireAndWater();
            if (!before.containsAll(now)) {
                stage = BELIEVER;
                say("ЧУДО!!! Я бачив це на власні очі!");
                say("Тепер я точно знаю: ти — БОГ!");
            }
        }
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
            if (p.distanceToSqr(this) < 32 * 32) p.sendSystemMessage(message);
        }
    }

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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stage = tag.getInt("DyvoStage");
        entityData.set(DATA_CAPTIVE, stage == CAPTIVE);
    }
}
