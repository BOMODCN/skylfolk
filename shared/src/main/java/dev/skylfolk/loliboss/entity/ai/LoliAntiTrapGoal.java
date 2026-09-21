package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.util.PathUtil;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * 反困（需求 R-26）。
 *
 * <p>三层保险：
 * <ol>
 *   <li>身处方块内部 → 向上顶出去，并挖掉卡住自己的方块；</li>
 *   <li>连续 {@code stuckTicksBeforePhase} tick 位移几乎为 0 → 触发穿墙脱困；</li>
 *   <li>穿墙也失败 → 直接拆掉最弱的那面墙。</li>
 * </ol>
 *
 * <p>刻意不设置 {@link Goal.Flag}，让它可以和其它 Goal 并行运行。
 */
public class LoliAntiTrapGoal extends Goal {

    private static final double MOVEMENT_EPSILON = 0.01D;

    private final LoliBossEntity boss;
    private double lastX;
    private double lastY;
    private double lastZ;
    private int stuckTicks;
    private int cooldown;

    public LoliAntiTrapGoal(LoliBossEntity boss) {
        this.boss = boss;
        this.setFlags(EnumSet.noneOf(Goal.Flag.class));
    }

    @Override
    public boolean canUse() {
        return !this.boss.level().isClientSide();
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
    public void start() {
        this.lastX = this.boss.getX();
        this.lastY = this.boss.getY();
        this.lastZ = this.boss.getZ();
    }

    @Override
    public void tick() {
        if (this.cooldown > 0) {
            --this.cooldown;
        }

        double moved = this.boss.position().distanceTo(new Vec3(this.lastX, this.lastY, this.lastZ));
        this.lastX = this.boss.getX();
        this.lastY = this.boss.getY();
        this.lastZ = this.boss.getZ();

        boolean wantsToMove = this.boss.getTarget() != null;
        if (wantsToMove && moved < MOVEMENT_EPSILON) {
            ++this.stuckTicks;
        } else {
            this.stuckTicks = 0;
        }
        this.boss.setStuckTicks(this.stuckTicks);

        // ---- 1. 卡在方块内部 ----------------------------------------------
        if (PathUtil.isInsideBlocks(this.boss.level(), this.boss)) {
            Vec3 pos = this.boss.position();
            this.boss.moveTo(pos.x, pos.y + 0.25D, pos.z,
                    this.boss.getYRot(), this.boss.getXRot());
            BlockPos inside = BlockPos.containing(pos.x, this.boss.getBoundingBox().minY + 0.1D, pos.z);
            this.boss.tryBreakBlock(inside);
        }

        // ---- 2/3. 长时间不动 → 脱困 ---------------------------------------
        int threshold = SkyfolkConfig.i(SkyfolkConfig.COMMON.stuckTicksBeforePhase, 40);
        if (this.stuckTicks < threshold || this.cooldown > 0) {
            return;
        }
        this.cooldown = 40;
        this.stuckTicks = 0;
        this.boss.setStuckTicks(0);

        if (!this.boss.tryPhaseTowardsTarget()) {
            this.boss.breakOutOfTrap();
        }
    }
}
