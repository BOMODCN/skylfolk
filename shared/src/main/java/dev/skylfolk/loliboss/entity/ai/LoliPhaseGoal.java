package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.util.Feedback;
import dev.skylfolk.loliboss.util.PathUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * 穿墙瞬移（需求 R-09）。
 *
 * <p>触发条件（满足任一）：
 * <ol>
 *   <li>与目标之间没有视线，且直线距离在 {@code phaseDistance} 以内；</li>
 *   <li>被 {@link LoliAntiTrapGoal} 认定为卡住。</li>
 * </ol>
 *
 * <p>执行时有 {@code phaseChargeTicks} 的前摇（默认 0.5 秒，带传送门粒子和末影人音效），
 * 玩家来得及反应。若墙太厚（超过 {@code phaseMaxThickness}）则退化为挖洞。
 */
public class LoliPhaseGoal extends Goal {

    private final LoliBossEntity boss;
    private int chargeTicks = -1;
    private int cooldown;

    public LoliPhaseGoal(LoliBossEntity boss) {
        this.boss = boss;
    }

    @Override
    public boolean canUse() {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.canPhaseThroughWalls, true)) {
            return false;
        }
        if (this.cooldown > 0) {
            --this.cooldown;
            return false;
        }
        if (this.boss.level().isClientSide()) {
            return false;
        }
        LivingEntity target = this.boss.getTarget();
        if (target == null || !target.isAlive()) {
            return false;
        }
        double maxDistance = SkyfolkConfig.d(SkyfolkConfig.COMMON.phaseDistance, 8.0D);
        if (this.boss.distanceTo(target) > maxDistance) {
            return false;
        }
        int stuckThreshold = SkyfolkConfig.i(SkyfolkConfig.COMMON.stuckTicksBeforePhase, 40);
        boolean stuck = this.boss.getStuckTicks() >= stuckThreshold;
        boolean noSight = !this.boss.hasLineOfSight(target);
        return stuck || noSight;
    }

    @Override
    public boolean canContinueToUse() {
        return this.chargeTicks > 0 && this.boss.getTarget() != null && this.boss.getTarget().isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.chargeTicks = Math.max(1, SkyfolkConfig.i(SkyfolkConfig.COMMON.phaseChargeTicks, 10));
        Feedback.phaseCharge(this.boss);
    }

    @Override
    public void tick() {
        LivingEntity target = this.boss.getTarget();
        if (target == null) {
            return;
        }
        if (--this.chargeTicks > 0) {
            return;
        }
        this.executeTeleport(target);
    }

    @Override
    public void stop() {
        this.chargeTicks = -1;
        this.cooldown = SkyfolkConfig.i(SkyfolkConfig.COMMON.phaseCooldownTicks, 60);
    }

    private void executeTeleport(LivingEntity target) {
        Vec3 goal = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        int maxThickness = SkyfolkConfig.i(SkyfolkConfig.COMMON.phaseMaxThickness, 3);
        int thickness = PathUtil.maxSolidRun(this.boss.level(), this.boss.getEyePosition(), goal);

        if (thickness <= maxThickness) {
            Vec3 spot = PathUtil.findSafeSpot(this.boss.level(), this.boss, goal, this.boss.position());
            if (spot != null) {
                this.boss.moveTo(spot.x, spot.y, spot.z, this.boss.getYRot(), this.boss.getXRot());
                this.boss.setDeltaMovement(Vec3.ZERO);
                Feedback.phaseBurst(this.boss);
                return;
            }
        }

        // 墙太厚 → 退化为打洞
        double maxDistance = SkyfolkConfig.d(SkyfolkConfig.COMMON.breakMaxDistance, 5.0D);
        BlockPos blocking = PathUtil.firstBlockingBlock(this.boss.level(),
                this.boss.getEyePosition(), target.getEyePosition(), maxDistance);
        if (blocking != null) {
            this.boss.tryBreakBlock(blocking);
        }
    }
}
