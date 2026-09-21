package dev.skylfolk.loliboss.combat;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.util.Feedback;
import net.minecraft.world.entity.LivingEntity;

/**
 * 暴击判定（需求 R-23）：10% 概率打出 500 点。
 *
 * <p>大伤害本身没什么意思，所以配了一段前摇（{@code critTelegraphTicks}，默认 8 tick = 0.4 秒）：
 * Boss 会亮起灵魂火粒子并发出尖啸，玩家来得及拉开距离。
 */
public final class CritResolver {

    private CritResolver() {
    }

    public static float chance() {
        return SkyfolkConfig.f(SkyfolkConfig.COMMON.critChance, 0.10F);
    }

    public static float damage() {
        return SkyfolkConfig.f(SkyfolkConfig.COMMON.critDamage, 500.0F);
    }

    public static int telegraphTicks() {
        return SkyfolkConfig.i(SkyfolkConfig.COMMON.critTelegraphTicks, 8);
    }

    /** 掷骰：这次普攻是否升级为暴击。 */
    public static boolean roll(LivingEntity boss) {
        float chance = chance();
        return chance > 0.0F && boss.getRandom().nextFloat() < chance;
    }

    /** 前摇结束，真正打出暴击。 */
    public static boolean strike(LivingEntity boss, LivingEntity target) {
        boolean hit = target.hurt(boss.damageSources().mobAttack(boss), damage());
        if (hit) {
            Feedback.crit(boss, target);
        }
        return hit;
    }
}
