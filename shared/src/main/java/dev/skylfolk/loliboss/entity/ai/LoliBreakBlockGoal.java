package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.util.PathUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * 挖方块（需求 R-07）。
 *
 * <p>每 {@code breakIntervalTicks} 检查一次；只在「有目标 && 没有视线 && 距离够近」时出手，
 * 并且只挖<b>挡住去路的那一个方块</b>，不沿途拆迁 —— 既省性能也不破坏地形。
 */
public class LoliBreakBlockGoal extends Goal {

    private final LoliBossEntity boss;
    private int timer;

    public LoliBreakBlockGoal(LoliBossEntity boss) {
        this.boss = boss;
    }

    @Override
    public boolean canUse() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.canBreakBlocks, true)
                && !this.boss.level().isClientSide()
                && this.boss.getTarget() != null;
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
        if (this.timer > 0) {
            --this.timer;
            return;
        }
        this.timer = SkyfolkConfig.i(SkyfolkConfig.COMMON.breakIntervalTicks, 40);

        LivingEntity target = this.boss.getTarget();
        if (target == null || this.boss.hasLineOfSight(target)) {
            return;
        }
        double maxDistance = SkyfolkConfig.d(SkyfolkConfig.COMMON.breakMaxDistance, 5.0D);
        BlockPos blocking = PathUtil.firstBlockingBlock(this.boss.level(),
                this.boss.getEyePosition(), target.getEyePosition(), maxDistance);
        if (blocking != null) {
            this.boss.tryBreakBlock(blocking);
        }
    }
}
