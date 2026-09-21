package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * 透视索敌（需求 R-10 / R-11）。
 *
 * <p>三个关键点：
 * <ul>
 *   <li>{@code mustSee = false} —— 完全不看视线，隔墙照样锁定；</li>
 *   <li>{@code ignoreInvisibilityTesting()} —— 隐身也照锁（可配置）；</li>
 *   <li>覆写 {@link #getTargetSearchArea} —— 原版只在 ±4 格高度内找目标，
 *       这里改成三轴等半径，地下室、洞穴、高塔上的玩家一样会被发现。</li>
 * </ul>
 * 搜索半径来自配置 {@code hardFollowRange}（默认 256 格）。
 */
public class LoliHuntPlayerGoal extends NearestAttackableTargetGoal<Player> {

    /** 垂直方向的最小搜索半径，保证跨楼层也能锁定。 */
    private static final double MIN_VERTICAL_RANGE = 24.0D;

    private final LoliBossEntity boss;
    private final double searchRange;

    public LoliHuntPlayerGoal(LoliBossEntity boss) {
        // 参数依次：目标类型、扫描间隔(5t)、mustSee=false、mustReach=false
        // 间隔取 5 而不是原版的 10：大整合包里别的模组可能通过
        // LivingChangeTargetEvent 清掉我们的目标，扫描快一点能立刻重锁回来。
        super(boss, Player.class, 5, false, false, null);
        this.boss = boss;
        this.searchRange = SkyfolkConfig.d(SkyfolkConfig.COMMON.hardFollowRange, 256.0D);

        TargetingConditions conditions = TargetingConditions.forCombat().range(this.searchRange);
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.ignoreInvisibility, true)) {
            conditions = conditions.ignoreInvisibilityTesting();
        }
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.ignoresLineOfSight, true)) {
            conditions = conditions.ignoreLineOfSight();
        }
        this.targetConditions = conditions;
    }

    @Override
    protected AABB getTargetSearchArea(double range) {
        double horizontal = Math.max(range, this.searchRange);
        double vertical = Math.max(range, MIN_VERTICAL_RANGE);
        return this.boss.getBoundingBox().inflate(horizontal, vertical, horizontal);
    }

    /**
     * 目标保持距离。
     *
     * <p>{@code TargetGoal#canContinueToUse} 用的是 FOLLOW_RANGE（128），
     * 而寻找目标用的是 hardFollowRange（256）。不覆写的话会出现
     * "256 格内能找到，但一超过 128 格就丢掉"的割裂行为。
     */
    @Override
    protected double getFollowDistance() {
        return Math.max(super.getFollowDistance(), this.searchRange);
    }
}
