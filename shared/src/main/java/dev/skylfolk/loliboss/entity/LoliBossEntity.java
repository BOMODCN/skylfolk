package dev.skylfolk.loliboss.entity;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.combat.CritResolver;
import dev.skylfolk.loliboss.combat.DamagePolicy;
import dev.skylfolk.loliboss.combat.DamageRules;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.data.SkyfolkData;
import dev.skylfolk.loliboss.entity.ai.LoliAntiTrapGoal;
import dev.skylfolk.loliboss.entity.ai.LoliBreakBlockGoal;
import dev.skylfolk.loliboss.entity.ai.LoliFlightMoveControl;
import dev.skylfolk.loliboss.entity.ai.LoliFlyMeleeGoal;
import dev.skylfolk.loliboss.entity.ai.LoliHuntPlayerGoal;
import dev.skylfolk.loliboss.entity.ai.LoliPhaseGoal;
import dev.skylfolk.loliboss.entity.ai.LoliRetaliateGoal;
import dev.skylfolk.loliboss.gear.GearGuard;
import dev.skylfolk.loliboss.punish.CommandPunisher;
import dev.skylfolk.loliboss.taunt.BossTaunts;
import dev.skylfolk.loliboss.taunt.TauntTrigger;
import dev.skylfolk.loliboss.util.Feedback;
import dev.skylfolk.loliboss.util.PathUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Boss「喜欢萝莉」—— 天穹生灵模组的不死之物。
 *
 * <h2>核心特性</h2>
 * <ul>
 *   <li><b>不死之身</b>：{@code setHealth(0)}、{@code die()}、{@code discard()} 全部被接管，
 *       未经授权谁也杀不死它（对应需求「它无法被伤害，kill、清除实体都不能清除它」）；</li>
 *   <li><b>唯一弱点是调教棒</b>：只有 {@link #authorizeDebugKill()} 打开授权窗口后才允许死亡；</li>
 *   <li><b>完全静音</b>：{@code isSilent()} 恒真 + 所有声音 getter 返回 null；</li>
 *   <li><b>末影龙式血条</b>：{@link ServerBossEvent}，屏幕正上方，颜色可配；</li>
 *   <li>会飞、会挖方块、会穿墙、无视视线追踪玩家、体形与普通僵尸一致。</li>
 * </ul>
 *
 * <h2>⚠️ 为什么必须覆写 {@code setHealth} 而不是只覆写 {@code hurt}</h2>
 * 「氪金萝莉」模组的击杀链路（{@code LoliPickaxeUtil.killEntityLiving}）是：
 * <pre>
 *   entity.setHealth(0.0F);   // 直接改血量，不走 hurt()
 *   entity.die(ds);           // 直接调 die()，不走 hurt()
 *   entity.discard();         // 21 tick 后直接移除
 * </pre>
 * 全程<b>不触发任何伤害事件</b>，所以只覆写 {@code hurt} 或监听
 * {@code LivingAttackEvent} / {@code LivingHurtEvent} 都是完全无效的。
 * 必须把 {@code setHealth} / {@code die} / {@code remove} 三个入口全部接管。
 * 这也是「参考氪金萝莉的防御能力」的真正含义 —— 用它自己的技术防住它自己的攻击。
 */
public class LoliBossEntity extends Monster {

    /**
     * MOVEMENT_SPEED 属性 → 实际飞行速度（格/tick）的换算系数。
     *
     * <p>玩家 MOVEMENT_SPEED = 0.1 时步行约 4.32 m/s ≈ 0.216 格/tick，故系数约 2.16。
     * 因此 0.145 的属性值 ≈ 0.313 格/tick ≈ 6.3 m/s，恰好"比冲刺的玩家快一点点"。
     */
    private static final double FLIGHT_SPEED_FACTOR_DEFAULT = 2.16D;

    /** 玩家冲刺速度 ≈ 0.13 属性值，作为"比玩家快一点点"的参照。 */
    public static final double PLAYER_SPRINT_ATTRIBUTE = 0.13D;

    /** 已加载的 Boss（弱引用，供装备扫描与指令惩罚遍历用）。 */
    private static final Set<LoliBossEntity> LOADED =
            Collections.newSetFromMap(new WeakHashMap<>());

    private static final EntityDataAccessor<Byte> DATA_PHASE =
            SynchedEntityData.defineId(LoliBossEntity.class, EntityDataSerializers.BYTE);

    /** 储物栏的物理上限，配置只能往下调。 */
    public static final int MAX_STASH_SLOTS = 108;

    private static final String NBT_STASH = "SkylfolkStash";

    /** 存活 tick 计数的 NBT 键（15 分钟保护期）。 */
    private static final String NBT_FIELD_TICKS = "SkylfolkFieldTicks";

    /** 「氪金萝莉」模组的命名空间。它的萝莉实体要排除出索敌。 */
    private static final String LOLIPICKAXE_NAMESPACE = "lolipickaxe";

    // =====================================================================
    //  授权击杀（唯一死法）
    // =====================================================================

    /**
     * 授权窗口时长（tick）。
     *
     * <p>死亡动画本身要 20 tick 才走完 {@code tickDeath → remove(KILLED)}，
     * 所以窗口必须开得比它宽裕，否则会卡在"死了但移除不掉"的状态。
     */
    public static final int DEBUG_KILL_WINDOW_TICKS = 100;

    private boolean debugKillAuthorized;

    /** 被卡住的连续 tick 数，由 {@code LoliAntiTrapGoal} 维护。 */
    private int stuckTicks;

    /** 暴击前摇剩余 tick。 */
    private int critChargeTicks;
    @Nullable
    private Entity pendingCritTarget;

    /**
     * 收缴储物栏：被装备检测剥下来的武器/护甲都寄存在这里，Boss 死亡时统一掉落。
     */
    private final NonNullList<ItemStack> stash =
            NonNullList.withSize(MAX_STASH_SLOTS, ItemStack.EMPTY);
    private int stashUsed;

    /** 末影龙式血条。只在服务端创建。 */
    @Nullable
    private ServerBossEvent bossBar;

    public LoliBossEntity(EntityType<? extends LoliBossEntity> type, Level level) {
        super(type, level);

        this.moveControl = new LoliFlightMoveControl(this);
        this.navigation = new FlyingPathNavigation(this, level);
        this.setNoGravity(true);
        this.setPersistenceRequired();
        // 完全静音：Boss 自身不发出任何声音
        this.setSilent(true);
        this.xpReward = SkyfolkConfig.i(SkyfolkConfig.COMMON.xpReward, 500);
    }

    /** 服务器端所有存活 Boss 的快照。 */
    public static List<LoliBossEntity> loaded() {
        synchronized (LOADED) {
            return new ArrayList<>(LOADED);
        }
    }

    // =====================================================================
    //  属性
    // =====================================================================

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, SkyfolkConfig.d(SkyfolkConfig.COMMON.maxHealth, 1000.0D))
                .add(Attributes.ATTACK_DAMAGE, SkyfolkConfig.d(SkyfolkConfig.COMMON.attackDamage, 20.0D))
                .add(Attributes.MOVEMENT_SPEED, SkyfolkConfig.d(SkyfolkConfig.COMMON.movementSpeed, 0.145D))
                .add(Attributes.FLYING_SPEED, 0.40D)
                .add(Attributes.FOLLOW_RANGE, SkyfolkConfig.d(SkyfolkConfig.COMMON.followRange, 128.0D))
                .add(Attributes.KNOCKBACK_RESISTANCE,
                        SkyfolkConfig.d(SkyfolkConfig.COMMON.knockbackResistance, 1.0D))
                .add(Attributes.ARMOR, 0.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 0.0D);
    }

    /**
     * 当前飞行速度，单位"格/tick"。
     */
    public double getFlightSpeed() {
        double attribute = this.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double factor = SkyfolkConfig.d(SkyfolkConfig.COMMON.flightSpeedFactor, FLIGHT_SPEED_FACTOR_DEFAULT);
        double speed = attribute * factor;

        LivingEntity target = this.getTarget();
        if (target != null) {
            double farDistance = SkyfolkConfig.d(SkyfolkConfig.COMMON.farChaseDistance, 16.0D);
            if (this.distanceTo(target) > farDistance) {
                speed *= SkyfolkConfig.d(SkyfolkConfig.COMMON.farChaseMultiplier, 1.35D);
            }
        }
        return Math.min(speed, SkyfolkConfig.d(SkyfolkConfig.COMMON.maxFlightSpeed, 0.40D));
    }

    private static boolean invulnerable() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.invulnerable, true);
    }

    // =====================================================================
    //  不死之身 —— 三层接管
    // =====================================================================

    /** 是否处于「调教棒授权击杀」窗口内。 */
    public boolean isDebugKillAuthorized() {
        return this.debugKillAuthorized;
    }

    /**
     * 打开授权击杀窗口。**只有调教棒会调用它。**
     *
     * <p>窗口期内 {@link #setHealth}、{@link #die}、{@link #remove} 全部放行，
     * 超时或死亡后自动复位。
     */
    public void authorizeDebugKill() {
        this.debugKillAuthorized = true;
        this.debugKillTicks = DEBUG_KILL_WINDOW_TICKS;
        Skylfolk.LOG.debug("[skylfolk] Boss {} 已授权击杀", this.getUUID());
    }

    private int debugKillTicks;

    /**
     * 只在处理「合法伤害」的 {@code super.hurt()} 期间为 true。
     *
     * <p>原版调用链是同步的：{@code LivingEntity.hurt()} 内部先
     * {@code actuallyHurt()} → {@code setHealth(health - dmg)}，紧接着
     * {@code this.die(source)}。所以这个标记能同时覆盖"血量归零"与"触发死亡"两个点，
     * 用来区分「原版武器打死的」和「外部强杀的」。
     */
    private boolean applyingLegitDamage;

    /** 已存活 tick 数，用于 15 分钟保护期。随实体 NBT 存档。 */
    private int fieldTicks;

    /** 台词触发与防刷屏。 */
    private final TauntTrigger tauntTrigger = new TauntTrigger();

    /**
     * 保护期是否已结束（"在场内待满 15 分钟"）。
     *
     * <p>用实体自身存活 tick 计数：区块卸载时实体不 tick，计时随之暂停 ——
     * 这符合"在场内待满"的字面语义。
     */
    public boolean isProtectionExpired() {
        int required = SkyfolkConfig.i(SkyfolkConfig.COMMON.protectionTicks, 18000);
        return required <= 0 || this.fieldTicks >= required;
    }

    /** 保护期剩余 tick（已结束返回 0）。 */
    public int getProtectionTicksLeft() {
        int required = SkyfolkConfig.i(SkyfolkConfig.COMMON.protectionTicks, 18000);
        if (required <= 0) {
            return 0;
        }
        return Math.max(0, required - this.fieldTicks);
    }

    /**
     * 唯一决定「能不能死」的地方。
     *
     * <ul>
     *   <li><b>调教棒</b>：默认无视保护期，随时可以终结（{@code rodIgnoresProtection}）</li>
     *   <li><b>保护期内</b>：原版武器照常造成伤害，但血量锁死最低 1 点，谁都杀不死</li>
     *   <li><b>保护期后</b>：合法伤害（原版武器打的）可以打死它</li>
     *   <li><b>外部强杀</b>（{@code /kill}、其它模组的 {@code setHealth(0)}、{@code discard()}）
     *       永远走不到这里为 true 的分支</li>
     * </ul>
     */
    private boolean allowLethal() {
        if (this.debugKillAuthorized) {
            return SkyfolkConfig.b(SkyfolkConfig.COMMON.rodIgnoresProtection, true)
                    || this.isProtectionExpired();
        }
        if (!this.isProtectionExpired()) {
            return false;
        }
        return this.applyingLegitDamage;
    }

    private void tickDebugKillWindow() {
        if (!this.debugKillAuthorized) {
            return;
        }
        // 一旦真正进入死亡流程就停止倒计时，保证 20 tick 的死亡动画能走完
        if (this.getHealth() <= 0.0F) {
            return;
        }
        if (--this.debugKillTicks <= 0) {
            this.debugKillAuthorized = false;
            Skylfolk.LOG.debug("[skylfolk] Boss {} 的授权窗口已过期", this.getUUID());
        }
    }

    /**
     * 被调教棒击败 —— <b>全游戏唯一的死亡途径</b>。
     *
     * <p>时序：开授权窗口 → 用 {@code super.setHealth(0)} 绕过第 1 层的血量钳制
     * → 再走 {@link #die} 第 2 层（授权已开，放行）→ 20 tick 后
     * {@code tickDeath} 调 {@link #remove} 第 3 层（授权仍开，放行）。
     *
     * <p>窗口时长刻意开到 {@link #DEBUG_KILL_WINDOW_TICKS}，且在血量归零后
     * 停止倒计时，保证死亡动画能完整走完、不会卡在"死了但移除不掉"。
     */
    public void defeatByTrainingRod() {
        if (this.level().isClientSide()) {
            return;
        }
        // 调教棒默认无视保护期；把 rodIgnoresProtection 关掉就变成"必须等满 15 分钟"
        if (!this.isProtectionExpired()
                && !SkyfolkConfig.b(SkyfolkConfig.COMMON.rodIgnoresProtection, true)) {
            Feedback.immune(this);
            this.tauntTrigger.force(this, BossTaunts.Category.PROTECTED);
            return;
        }
        this.debugKillAuthorized = true;
        this.debugKillTicks = DEBUG_KILL_WINDOW_TICKS;
        Feedback.defeated(this);
        super.setHealth(0.0F);
        this.die(this.damageSources().genericKill());
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("msg.skylfolk.boss_defeated"), false);
        }
        Skylfolk.LOG.info("[skylfolk] Boss {} 已被调教棒击败", this.getUUID());
    }

    /**
     * 【第 1 层】接管 {@code setHealth}。
     *
     * <p>这是「氪金萝莉」的核心杀招 —— {@code LoliPickaxeUtil} 直接
     * {@code entity.setHealth(0.0F)}，完全绕过 {@code hurt()}。不覆写这里就防不住。
     *
     * <p>两种"血量归零"要分开处理：
     * <ul>
     *   <li><b>合法伤害打空的</b>：钳到 1 点（保护期的地板 / 濒死线）</li>
     *   <li><b>外部强设的</b>：完全拒绝本次设置，保持当前血量不变
     *       （否则一个 {@code setHealth(0)} 就能把满血 Boss 直接摁到 1 点）</li>
     * </ul>
     */
    @Override
    public void setHealth(float health) {
        if (health <= 0.0F && !this.allowLethal()) {
            if (this.applyingLegitDamage) {
                super.setHealth(1.0F);
            } else {
                super.setHealth(Math.max(1.0F, super.getHealth()));
            }
            return;
        }
        super.setHealth(health);
    }

    /**
     * 【第 2 层】接管 {@code die}。
     *
     * <p>同样被 {@code LoliPickaxeUtil} 直接调用（{@code entity.die(ds)}），不经过 {@code hurt()}。
     */
    @Override
    public void die(DamageSource source) {
        if (!this.allowLethal()) {
            // 拒绝死亡，并把死亡状态清干净
            this.deathTime = 0;
            this.hurtTime = 0;
            if (super.getHealth() <= 0.0F) {
                super.setHealth(1.0F);
            }
            Feedback.immune(this);
            return;
        }
        try {
            super.die(source);
        } catch (Throwable t) {
            // ⚠️ 绝不能把异常抛回调用方：
            // 「氪金萝莉」的 LoliPickaxeEvent 在 killEntityLiving 的 die() 外面用 finally 维护
            // antiEntity 黑名单，一旦 die() 抛异常，整条击杀链会异常中断。
            Skylfolk.LOG.error("[skylfolk] Boss 死亡流程出错（已吞掉，避免连累调用方）", t);
        }
        this.tauntTrigger.force(this, BossTaunts.Category.DEFEATED);
        this.dropStash();
        this.removeBossBar();
    }

    /** 【第 4 层】不能死的时候，永远不承认自己死了。 */
    @Override
    public boolean isDeadOrDying() {
        if (!this.allowLethal()) {
            return false;
        }
        return super.isDeadOrDying();
    }

    /**
     * 【第 3 层】接管 {@code remove}。
     *
     * <p>{@code Entity#discard()} 最终也会走到这里（{@code RemovalReason.DISCARDED}），
     * 所以这一个覆写同时挡住了服务端的 {@code discard()} 和「氪金萝莉」
     * {@code LoliKillEntityPacket} 在客户端发起的 {@code discard()}。
     */
    @Override
    public void remove(RemovalReason reason) {
        boolean lethal = reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED;
        if (lethal && !this.allowLethal()
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.immuneExternalKill, true)
                && this.getHealth() > 0.0F) {
            Feedback.immune(this);
            return;
        }

        // 收缴物不能凭空消失：区块卸载/跨维度之外的移除都要掉出来
        if (this.stashUsed > 0
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.dropStashOnRemove, true)
                && reason != RemovalReason.UNLOADED_TO_CHUNK
                && reason != RemovalReason.UNLOADED_WITH_PLAYER
                && reason != RemovalReason.CHANGED_DIMENSION) {
            this.dropStash();
        }

        this.removeBossBar();
        synchronized (LOADED) {
            LOADED.remove(this);
        }
        super.remove(reason);
    }

    /**
     * 伤害入口 —— 按 {@code REBALANCE-PLAN §3} 的流水线处理。
     *
     * <pre>
     *  1. 调试用完全免疫（invulnerable）
     *  2. 黑名单：generic_kill / 虚空 → 免疫
     *  3. 攻击者装备违规 → 免疫
     *  4. DamageRules 分类：模组物品 → 0 伤害；空手 → 0.05；原版武器 → min(原始 × 0.047, 20)
     *  5. super.hurt()，期间打开 applyingLegitDamage，让合法伤害能在保护期后致死
     * </pre>
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.invulnerable, false)) {
            Feedback.immune(this);
            CommandPunisher.onBossDamaged(this, source);
            return false;
        }

        if (DamagePolicy.isHardDenied(source)) {
            Feedback.immune(this);
            CommandPunisher.onBossDamaged(this, source);
            return false;
        }

        LivingEntity attacker = DamageRules.attackerOf(source);
        if (attacker != null && GearGuard.attackerHasBannedGear(attacker)) {
            Feedback.immune(this);
            CommandPunisher.onBossDamaged(this, source);
            return false;
        }

        DamageRules.Result result = DamageRules.resolve(source, amount);
        if (result.immune()) {
            // 模组武器 / 无主伤害 —— 0 伤害，并嘲讽
            Feedback.immune(this);
            this.tauntTrigger.fire(this, BossTaunts.Category.IMMUNE);
            CommandPunisher.onBossDamaged(this, source);
            return false;
        }

        // 取消原版受击无敌帧：否则每秒只能生效 1 刀，和剑的 1.6 下/秒对不上
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.disableHurtImmunity, true)) {
            this.invulnerableTime = 0;
        }

        this.applyingLegitDamage = true;
        boolean damaged;
        try {
            damaged = super.hurt(source, result.finalDamage());
        } finally {
            this.applyingLegitDamage = false;
        }

        if (damaged) {
            this.tauntTrigger.fire(this, BossTaunts.Category.DAMAGED);
            if (this.getHealth() <= this.getMaxHealth() * 0.5F) {
                this.tauntTrigger.fireOnce(this, BossTaunts.Category.HALF_HEALTH);
            }
            CommandPunisher.onBossDamaged(this, source);
        }
        return damaged;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return true;
        }
        return super.isInvulnerableTo(source);
    }

    /** 掉出世界时传送回可建造高度。 */
    @Override
    protected void onBelowWorld() {
        double safeY = this.level().getMinBuildHeight() + 8.0D;
        this.moveTo(this.getX(), safeY, this.getZ(), this.getYRot(), this.getXRot());
        this.setDeltaMovement(Vec3.ZERO);
        this.fallDistance = 0.0F;
    }

    // =====================================================================
    //  完全静音
    // =====================================================================

    /** 恒为静音。注意这只静音「实体自身」发出的一半，另一半靠下面的 getter 返回 null。 */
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
    protected void playStepSound(BlockPos pos, BlockState state) {
        // 静音：不播放脚步声
    }

    // =====================================================================
    //  末影龙式血条
    // =====================================================================

    @Nullable
    private ServerBossEvent ensureBossBar() {
        if (this.level().isClientSide) {
            return null;
        }
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.bossBarEnabled, true)) {
            return null;
        }
        if (this.bossBar == null) {
            BossEvent.BossBarColor color = SkyfolkConfig.e(SkyfolkConfig.COMMON.bossBarColor,
                    BossEvent.BossBarColor.PINK);
            this.bossBar = new ServerBossEvent(this.getDisplayName(), color,
                    BossEvent.BossBarOverlay.PROGRESS);
            this.bossBar.setCreateWorldFog(
                    SkyfolkConfig.b(SkyfolkConfig.COMMON.bossBarCreateWorldFog, false));
        }
        return this.bossBar;
    }

    private void removeBossBar() {
        if (this.bossBar != null) {
            this.bossBar.removeAllPlayers();
            this.bossBar = null;
        }
    }

    private void tickBossBar() {
        ServerBossEvent bar = ensureBossBar();
        if (bar == null) {
            return;
        }
        float max = this.getMaxHealth();
        bar.setProgress(max <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, this.getHealth() / max)));
        bar.setName(this.buildBossBarName(max));
    }

    /** 血条文字会随阶段变化：保护中（带倒计时）/ 正常 / 残血警告。 */
    private Component buildBossBarName(float max) {
        String base = this.getCustomName() != null
                ? this.getCustomName().getString()
                : "\u559c\u6b22\u841d\u8389";

        if (!this.isProtectionExpired()) {
            int left = this.getProtectionTicksLeft();
            String clock = String.format("%d:%02d", left / 1200, (left % 1200) / 20);
            return Component.literal(base + " \u00b7 \u4fdd\u62a4\u4e2d " + clock
                    + "   " + (int) this.getHealth() + " / " + (int) max);
        }
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.bossBarShowNumbers, true)) {
            return this.getDisplayName();
        }
        return Component.literal(base + "  " + (int) this.getHealth() + " / " + (int) max);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        ServerBossEvent bar = ensureBossBar();
        if (bar != null) {
            bar.addPlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (this.bossBar != null) {
            this.bossBar.removePlayer(player);
        }
    }

    // =====================================================================
    //  AI
    // =====================================================================

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LoliAntiTrapGoal(this));
        this.goalSelector.addGoal(2, new LoliPhaseGoal(this));
        this.goalSelector.addGoal(3, new LoliBreakBlockGoal(this));
        this.goalSelector.addGoal(4, new LoliFlyMeleeGoal(this));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 16.0F));

        this.targetSelector.addGoal(1, new LoliRetaliateGoal(this));
        this.targetSelector.addGoal(2, new LoliHuntPlayerGoal(this));
    }

    /**
     * 索敌过滤：不把「氪金萝莉」的萝莉当目标。
     *
     * <p>原因（源码调研结论）：
     * <ul>
     *   <li>那只萝莉因自身的 {@code invHaveLoliPickaxe} 白名单机制几乎完全免伤，Boss 打它纯属白费力气；</li>
     *   <li>它的击杀经验是 {@code Integer.MAX_VALUE}，Boss 一旦"击杀"它会喷出海量经验。</li>
     * </ul>
     */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && isExcludedTarget(target)) {
            return;
        }
        super.setTarget(target);
    }

    private static boolean isExcludedTarget(LivingEntity target) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.excludeLoliPickaxeTargets, true)) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
        return id != null && LOLIPICKAXE_NAMESPACE.equals(id.getNamespace());
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.isNoGravity() && !this.onGround() && !this.isInWater() && !this.isInLava()) {
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.setDeltaMovement(this.getDeltaMovement().scale(0.91D));
            this.calculateEntityAnimation(false);
            return;
        }
        super.travel(travelVector);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, (byte) BossPhase.NORMAL.ordinal());
    }

    // =====================================================================
    //  阶段与暴击
    // =====================================================================

    public BossPhase getBossPhase() {
        return BossPhase.byId(this.entityData.get(DATA_PHASE));
    }

    public void setBossPhase(BossPhase phase) {
        this.entityData.set(DATA_PHASE, (byte) phase.ordinal());
    }

    public boolean isCritCharging() {
        return this.critChargeTicks > 0 || this.getBossPhase() == BossPhase.CRIT_CHARGE;
    }

    /** 普攻 20 点；10% 概率升级为 500 点暴击，但会先亮 0.4 秒前摇。 */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (this.critChargeTicks <= 0 && target instanceof LivingEntity living && CritResolver.roll(this)) {
            this.pendingCritTarget = living;
            this.critChargeTicks = Math.max(1, CritResolver.telegraphTicks());
            this.setBossPhase(BossPhase.CRIT_CHARGE);
            Feedback.critCharge(this);
            return true;
        }
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer player && !player.isAlive()) {
            tauntKillPlayer();
        }
        return hit;
    }

    private void tickPhase() {
        if (this.critChargeTicks > 0) {
            if (--this.critChargeTicks == 0) {
                Entity target = this.pendingCritTarget;
                this.pendingCritTarget = null;
                if (target instanceof LivingEntity living && living.isAlive()
                        && this.distanceToSqr(living) <= 64.0D) {
                    CritResolver.strike(this, living);
                }
                refreshPhase();
            }
            return;
        }
        refreshPhase();
    }

    private void refreshPhase() {
        if (this.critChargeTicks > 0) {
            return;
        }
        BossPhase wanted = BossPhase.ENRAGED;
        if (!invulnerable()) {
            double threshold = SkyfolkConfig.d(SkyfolkConfig.COMMON.punishLowHealthThreshold, 50.0D);
            wanted = this.getHealth() < threshold ? BossPhase.ENRAGED : BossPhase.NORMAL;
        }
        if (this.getBossPhase() != wanted) {
            this.setBossPhase(wanted);
        }
    }

    /** 完全免疫调试模式下血量永远满，指令惩罚改为"每次被攻击都 roll"。 */
    public boolean isAlwaysEnraged() {
        return invulnerable();
    }

    /** 供调试指令与自检读取。 */
    public int getFieldTicks() {
        return this.fieldTicks;
    }

    /** 自检用：直接把保护期计时推到满。 */
    public void expireProtectionForTesting() {
        int required = SkyfolkConfig.i(SkyfolkConfig.COMMON.protectionTicks, 18000);
        this.fieldTicks = Math.max(this.fieldTicks, required);
    }

    /** 调教棒是否无视保护期（配置）。 */
    public boolean rodIgnoresProtection() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.rodIgnoresProtection, true);
    }

    // =====================================================================
    //  移动能力
    // =====================================================================

    public int getStuckTicks() {
        return this.stuckTicks;
    }

    public void setStuckTicks(int ticks) {
        this.stuckTicks = ticks;
    }

    /** 挖掉指定方块（受 {@code BlockBreakPolicy} 约束）。 */
    public boolean tryBreakBlock(BlockPos pos) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.canBreakBlocks, true)) {
            return false;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!SkyfolkData.blockPolicy().allows(level, pos)) {
            return false;
        }
        level.destroyBlock(pos, false, this);
        Feedback.blockBroken(level, pos);
        return true;
    }

    public boolean tryPhaseTowardsTarget() {
        LivingEntity target = this.getTarget();
        if (target == null) {
            return false;
        }
        return tryPhaseTo(target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D));
    }

    public boolean tryPhaseTo(Vec3 destination) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.canPhaseThroughWalls, true)) {
            return false;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return false;
        }
        int maxThickness = SkyfolkConfig.i(SkyfolkConfig.COMMON.phaseMaxThickness, 3);
        int thickness = PathUtil.maxSolidRun(level, this.getEyePosition(), destination);
        if (thickness > maxThickness) {
            return false;
        }
        Vec3 spot = PathUtil.findSafeSpot(level, this, destination, this.position());
        if (spot == null) {
            return false;
        }
        this.moveTo(spot.x, spot.y, spot.z, this.getYRot(), this.getXRot());
        this.setDeltaMovement(Vec3.ZERO);
        Feedback.phaseBurst(this);
        return true;
    }

    public boolean breakOutOfTrap() {
        if (!(this.level() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos origin = this.blockPosition();
        BlockPos best = null;
        float bestHardness = Float.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, -1, -2), origin.offset(2, 2, 2))) {
            if (!SkyfolkData.blockPolicy().allows(level, pos)) {
                continue;
            }
            float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
            if (hardness < bestHardness) {
                bestHardness = hardness;
                best = pos.immutable();
            }
        }
        if (best != null && this.tryBreakBlock(best)) {
            return true;
        }
        return this.escapeUpwards();
    }

    private boolean escapeUpwards() {
        if (!(this.level() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos.MutableBlockPos cursor = this.blockPosition().mutable();
        int maxY = level.getMaxBuildHeight() - 3;
        int steps = 0;
        while (cursor.getY() < maxY && steps++ < 64 && !level.isEmptyBlock(cursor.above())) {
            cursor.move(0, 1, 0);
        }
        if (steps == 0) {
            return false;
        }
        Vec3 spot = new Vec3(this.getX(), cursor.getY() + 1.0D, this.getZ());
        if (!PathUtil.isFree(level, this, spot)) {
            return false;
        }
        this.moveTo(spot.x, spot.y, spot.z, this.getYRot(), this.getXRot());
        this.setDeltaMovement(Vec3.ZERO);
        Feedback.phaseBurst(this);
        return true;
    }

    // =====================================================================
    //  绝不坐船 / 矿车
    // =====================================================================

    private boolean ridingAllowed() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.canRideVehicles, false);
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return this.ridingAllowed() && super.startRiding(vehicle, force);
    }

    @Override
    public boolean startRiding(Entity vehicle) {
        return this.ridingAllowed() && super.startRiding(vehicle);
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return this.ridingAllowed() && super.canRide(vehicle);
    }

    // =====================================================================
    //  收缴储物栏（装备检测没收的装备，死亡时统一掉落）
    // =====================================================================

    private int stashLimit() {
        int configured = SkyfolkConfig.i(SkyfolkConfig.COMMON.stashSlots, 54);
        return Math.max(1, Math.min(configured, MAX_STASH_SLOTS));
    }

    public int getStashCount() {
        return this.stashUsed;
    }

    private void recalcStashUsed() {
        int used = 0;
        for (int i = 0; i < this.stash.size(); i++) {
            if (!this.stash.get(i).isEmpty()) {
                used++;
            }
        }
        this.stashUsed = used;
    }

    /**
     * 收缴一件物品。
     *
     * @return 未能收下的部分；空表示全部收下（会由调用方掉在玩家脚下）
     */
    public ItemStack confiscate(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack remaining = stack.copy();
        int limit = this.stashLimit();

        for (int i = 0; i < limit && !remaining.isEmpty(); i++) {
            ItemStack existing = this.stash.get(i);
            if (existing.isEmpty() || !ItemStack.isSameItemSameTags(existing, remaining)) {
                continue;
            }
            int space = existing.getMaxStackSize() - existing.getCount();
            if (space <= 0) {
                continue;
            }
            int move = Math.min(space, remaining.getCount());
            existing.grow(move);
            remaining.shrink(move);
        }
        for (int i = 0; i < limit && !remaining.isEmpty(); i++) {
            if (!this.stash.get(i).isEmpty()) {
                continue;
            }
            this.stash.set(i, remaining.copy());
            remaining.setCount(0);
        }

        this.recalcStashUsed();
        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }

    /**
     * 把储物栏里的东西全部掉在脚下。
     *
     * <p>刻意不走 {@code dropCustomDeathLoot}：那条路受 {@code doMobLoot} 游戏规则和
     * {@code LivingDropsEvent} 影响，服务器一关掉落物，玩家的装备就凭空消失了。
     */
    public void dropStash() {
        if (this.level().isClientSide || this.stashUsed <= 0) {
            return;
        }
        for (int i = 0; i < this.stash.size(); i++) {
            ItemStack stack = this.stash.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack drop = stack.copy();
            this.stash.set(i, ItemStack.EMPTY);

            ItemEntity entity = new ItemEntity(this.level(),
                    this.getX() + (this.random.nextDouble() - 0.5D) * 0.6D,
                    this.getY() + 0.5D,
                    this.getZ() + (this.random.nextDouble() - 0.5D) * 0.6D,
                    drop);
            entity.setDefaultPickUpDelay();
            this.level().addFreshEntity(entity);
        }
        this.stashUsed = 0;
    }

    /** 静默清空（自检用，不产生掉落物）。 */
    public void clearStash() {
        for (int i = 0; i < this.stash.size(); i++) {
            this.stash.set(i, ItemStack.EMPTY);
        }
        this.stashUsed = 0;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt(NBT_FIELD_TICKS, this.fieldTicks);
        if (this.stashUsed <= 0) {
            return;
        }
        ListTag list = new ListTag();
        for (ItemStack stack : this.stash) {
            if (!stack.isEmpty()) {
                list.add(stack.save(new CompoundTag()));
            }
        }
        tag.put(NBT_STASH, list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.fieldTicks = Math.max(0, tag.getInt(NBT_FIELD_TICKS));
        this.clearStash();
        ListTag list = tag.getList(NBT_STASH, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size() && i < this.stash.size(); i++) {
            ItemStack stack = ItemStack.of(list.getCompound(i));
            if (!stack.isEmpty()) {
                this.stash.set(i, stack);
            }
        }
        this.recalcStashUsed();
    }

    // =====================================================================
    //  生命周期
    // =====================================================================

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            synchronized (LOADED) {
                LOADED.add(this);
            }
            if (!this.ridingAllowed() && this.isPassenger()) {
                this.stopRiding();
            }
            if (!this.isNoGravity()) {
                this.setNoGravity(true);
            }
            this.tickDebugKillWindow();
            this.tickPhase();
            this.tickBossBar();
            this.tickProtection();
            this.tauntTrigger.tick(this);
        }
    }

    /**
     * 15 分钟保护期计时。
     *
     * <p>用实体自身的存活 tick 累加 —— 区块卸载时实体不 tick，计时暂停，
     * 符合"在场内待满"的字面语义。到点那一刻**当场回满血**。
     */
    private void tickProtection() {
        int required = SkyfolkConfig.i(SkyfolkConfig.COMMON.protectionTicks, 18000);
        if (required <= 0 || this.fieldTicks >= required) {
            return;
        }
        this.fieldTicks++;
        if (this.fieldTicks < required) {
            return;
        }
        // ★ 保护期结束：当场回满血
        super.setHealth(this.getMaxHealth());
        this.deathTime = 0;
        Feedback.protectionEnded(this);
        this.tauntTrigger.force(this, BossTaunts.Category.FULL_HEAL);
        this.tauntTrigger.force(this, BossTaunts.Category.UNLOCKED);
        Skylfolk.LOG.info("[skylfolk] Boss {} 的保护期已结束，血量已回满", this.getUUID());
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 1.74F;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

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
    public boolean canChangeDimensions() {
        return false;
    }

    /** 给客户端的飞行姿态用（0 = 站立，1 = 飞行）。 */
    public float getFlyPoseTarget() {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.canFly, true)) {
            return 0.0F;
        }
        return this.onGround() ? 0.0F : 1.0F;
    }

    public float getHealthFraction() {
        float max = this.getMaxHealth();
        return max <= 0.0F ? 0.0F : this.getHealth() / max;
    }

    @Nullable
    public LivingEntity peekTarget() {
        return this.getTarget();
    }

    public void forceTarget(@Nullable LivingEntity target) {
        this.setTarget(target);
    }

    /** 供调试指令读取。 */
    @Nullable
    public ServerBossEvent bossBar() {
        return this.bossBar;
    }

    // =====================================================================
    //  台词对外接口
    // =====================================================================

    /** 被召唤 / 命名牌转化时的登场台词。 */
    public void announceSummon() {
        this.tauntTrigger.force(this, BossTaunts.Category.SUMMON);
    }

    /** 储物栏满时。 */
    public void tauntStashFull() {
        this.tauntTrigger.fire(this, BossTaunts.Category.STASH_FULL);
    }

    /** 指令惩罚前摇。 */
    public void tauntPunish() {
        this.tauntTrigger.fire(this, BossTaunts.Category.PUNISH);
    }

    /** 击杀玩家。 */
    public void tauntKillPlayer() {
        this.tauntTrigger.fire(this, BossTaunts.Category.KILL_PLAYER);
    }

    /** 调试指令用：强制播一句某类台词。 */
    public String forceTaunt(String categoryKey) {
        var category = BossTaunts.Category.byKey(categoryKey);
        if (category.isEmpty()) {
            return null;
        }
        var line = BossTaunts.pick(category.get(), this.getRandom());
        line.ifPresent(text -> this.tauntTrigger.force(this, category.get()));
        return line.orElse(null);
    }
}
