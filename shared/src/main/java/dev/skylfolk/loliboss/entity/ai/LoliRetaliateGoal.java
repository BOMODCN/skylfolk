package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.entity.LoliBossEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jetbrains.annotations.Nullable;

/**
 * 反击（需求 R-11）。
 *
 * <p>比原版 {@code HurtByTargetGoal} 更凶：<b>不看视线</b>，
 * 被谁打就立刻反锁谁 —— 哪怕对方躲在墙后放暗箭。
 */
public class LoliRetaliateGoal extends TargetGoal {

    private static final TargetingConditions RETALIATE_CONDITIONS =
            TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();

    private final LoliBossEntity boss;
    private int lastTimestamp;

    public LoliRetaliateGoal(LoliBossEntity boss) {
        super(boss, false, false);
        this.boss = boss;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        int timestamp = this.boss.getLastHurtByMobTimestamp();
        LivingEntity attacker = this.boss.getLastHurtByMob();
        if (timestamp == this.lastTimestamp || attacker == null) {
            return false;
        }
        this.lastTimestamp = timestamp;
        if (!this.canAttack(attacker, RETALIATE_CONDITIONS)) {
            return false;
        }
        this.targetMob = attacker;
        return true;
    }

    @Override
    public void start() {
        this.boss.setTarget(this.targetMob);
        super.start();
    }

    /** 方便自检读取。 */
    @Nullable
    public LivingEntity peekTarget() {
        return this.targetMob;
    }
}
