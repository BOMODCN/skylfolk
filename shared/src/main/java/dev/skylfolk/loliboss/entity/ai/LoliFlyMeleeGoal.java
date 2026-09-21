package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * 空中近战（需求 R-06 / R-22）。
 *
 * <p>不用原版 {@code MeleeAttackGoal}：它依赖地面寻路，会和飞行位移控制打架。
 * 这里直接驱动 {@code MoveControl} 贴着目标飞，进入攻击距离就出手。
 */
public class LoliFlyMeleeGoal extends Goal {

    /** 额外的攻击距离余量（格）。 */
    private static final double REACH_MARGIN = 1.6D;

    private final LoliBossEntity boss;
    private int cooldown;

    public LoliFlyMeleeGoal(LoliBossEntity boss) {
        this.boss = boss;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    /** 攻击间隔（tick）。默认 5，与「氪金萝莉」一致；原版僵尸是 20。 */
    private static int attackInterval() {
        return Math.max(1, SkyfolkConfig.i(SkyfolkConfig.COMMON.attackIntervalTicks, 5));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.boss.getTarget();
        return target != null && target.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.boss.getTarget();
        if (target == null) {
            return;
        }

        this.boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
        // 略微瞄准眼睛下方，避免 Boss 一直悬在玩家头顶
        this.boss.getMoveControl().setWantedPosition(
                target.getX(), target.getEyeY() - 0.6D, target.getZ(), 1.0D);

        if (this.cooldown > 0) {
            --this.cooldown;
            return;
        }

        double reach = this.boss.getBbWidth() * 2.0D + REACH_MARGIN;
        if (this.boss.distanceToSqr(target) <= reach * reach) {
            this.boss.doHurtTarget(target);
            this.cooldown = attackInterval();
        }
    }

    @Override
    public void stop() {
        this.cooldown = 0;
    }
}
