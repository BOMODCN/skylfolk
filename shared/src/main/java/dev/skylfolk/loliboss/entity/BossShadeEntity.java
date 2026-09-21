package dev.skylfolk.loliboss.entity;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 「魅影」—— 披着 Boss 皮肤、但<b>没有任何攻击行为</b>的被动实体。
 *
 * <h2>它是什么</h2>
 * 只要玩家在任意一个存档里召唤过「喜欢萝莉」，之后进入其它存档时，
 * 出生点附近就会站着这么一位。它不说话、不移动、不攻击，只是看着你。
 *
 * <p>状态存在 {@code config/skylfolk-haunt.json}（存档之外），所以能跨存档 ——
 * 这是需求里"在其他存档里生成"的实现方式。
 *
 * <h2>行为约束</h2>
 * <ul>
 *   <li>只注册「看向玩家」与「随机张望」两个 Goal，<b>没有任何目标选择或攻击 Goal</b></li>
 *   <li>不移动（没有寻路 / 闲逛 Goal）</li>
 *   <li>完全静音 —— 和 Boss 本体一致</li>
 *   <li>默认不可摧毁（{@code haunt.removable = false}），可配置成普通实体</li>
 *   <li>不会被推动、不会自然消失</li>
 * </ul>
 */
public class BossShadeEntity extends PathfinderMob {

    public BossShadeEntity(EntityType<? extends BossShadeEntity> type, Level level) {
        super(type, level);
        this.setSilent(true);
        this.setPersistenceRequired();
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)        // 不移动
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    /**
     * 只做"看"这件事。
     *
     * <p>刻意<b>不</b>注册任何 {@code MeleeAttackGoal} / {@code NearestAttackableTargetGoal} ——
     * 需求明确要求"没有任何攻击行为"。
     */
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(1, new RandomLookAroundGoal(this));
    }

    // =====================================================================
    //  不可摧毁（可配置）
    // =====================================================================

    private static boolean removable() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.hauntRemovable, false);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!removable()) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !removable() || super.isInvulnerableTo(source);
    }

    @Override
    public void kill() {
        if (!removable()) {
            return;
        }
        super.kill();
    }

    @Override
    public void remove(RemovalReason reason) {
        boolean lethal = reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED;
        if (lethal && !removable() && reason == RemovalReason.DISCARDED) {
            // 允许区块卸载/换维度，但拒绝"被清除实体工具抹掉"
            if (this.isAlive()) {
                return;
            }
        }
        super.remove(reason);
    }

    // =====================================================================
    //  杂项
    // =====================================================================

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isPersistenceRequired() {
        return true;
    }

    @Override
    public boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    // ---- 完全静音 ----

    @Override
    public boolean isSilent() {
        return true;
    }

    @Override
    protected float getSoundVolume() {
        return 0.0F;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos,
                                 net.minecraft.world.level.block.state.BlockState state) {
        // 静音
    }

    /** 生成时记一条日志，方便服主确认它确实出现了。 */
    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (!this.level().isClientSide) {
            Skylfolk.LOG.info("[skylfolk] 魅影已出现在 {}", this.blockPosition());
        }
    }
}
