package dev.skylfolk.loliboss.combat;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.config.SkyfolkConfig.OverflowMode;
import dev.skylfolk.loliboss.gear.GearGuard;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * 伤害总闸门（需求 R-12 / R-13 / R-17 / R-18）。
 *
 * <p>之所以在 {@code LivingEntity#hurt} 这一层做判定，而不是监听 Forge 事件：
 * 1.20.1 的 {@code LivingHurtEvent}/{@code LivingDamageEvent} 在 1.21.1 被改名成
 * {@code LivingIncomingDamageEvent}/{@code LivingDamageEvent.Pre|Post}，
 * 直接覆写 {@code hurt()} 是双版本 API 差异最小的方案，也不会漏掉任何伤害入口。
 *
 * <p>判定顺序（与 PLAN §6.2 一致）：
 * <ol>
 *   <li>黑名单伤害类型（generic_kill / fell_out_of_world / generic …） → 免伤</li>
 *   <li>攻击者身上有违规装备 → 免伤，并触发装备剥离</li>
 *   <li>伤害类型不在「圆满伤害」白名单内 → 免伤</li>
 *   <li>超过单次上限 → 钳制到上限</li>
 * </ol>
 */
public final class DamagePolicy {

    /** 已被免疫过的伤害类型（用于去重日志）。 */
    private static final Set<ResourceLocation> LOGGED_BLOCKED_TYPES = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger BLOCKED_LOG_COUNT = new AtomicInteger();
    private static final int BLOCKED_LOG_LIMIT = 20;

    private DamagePolicy() {
    }

    /**
     * 硬性黑名单：与武器无关，任何情况下都免疫。
     *
     * <p>只包含秒杀类与虚空 —— 这两类<b>不是</b>攻击，没有"攻击者主手"可供判定，
     * 所以必须在进入 {@code DamageRules} 之前就挡掉。
     */
    public static boolean isHardDenied(DamageSource source) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.enableMod, true)) {
            return false;
        }
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.immuneKillCommand, true)
                && (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD));
    }

    public static DamageDecision evaluate(LivingEntity victim, DamageSource source, float amount) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.enableMod, true)) {
            return DamageDecision.ALLOW;
        }

        // ---- 1. 秒杀 / 虚空（R-13） ---------------------------------------
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.immuneKillCommand, true)
                && (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD))) {
            return DamageDecision.deny();
        }

        // ---- 2. 攻击者装备违规 → 完全免伤（R-18 / R-24） --------------------
        Entity attacker = source.getEntity();
        if (attacker != null && GearGuard.attackerHasBannedGear(attacker)) {
            return DamageDecision.deny();
        }

        // ---- 3. 只接受「圆满伤害」（R-17） --------------------------------
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.legitDamageWhitelistEnabled, true)
                && !LegitDamageSet.isLegit(source)) {
            logBlockedType(source);
            return DamageDecision.deny();
        }

        // ---- 4. 单次伤害上限（R-12） --------------------------------------
        float cap = SkyfolkConfig.f(SkyfolkConfig.COMMON.perHitDamageCap, 20.0F);
        if (cap > 0.0F && amount > cap) {
            OverflowMode mode = SkyfolkConfig.e(SkyfolkConfig.COMMON.overflowMode, OverflowMode.DISCARD);
            if (mode == OverflowMode.DISCARD) {
                return DamageDecision.cap(cap);
            }
            return DamageDecision.cap(cap);
        }

        return DamageDecision.ALLOW;
    }

    /**
     * 被免疫的伤害类型首次出现时记一条 INFO 日志。
     *
     * <p>三四百个模组的整合包里，模组武器的伤害类型五花八门。没有这条日志，
     * 玩家只会看到"这个模组的枪打不动 Boss"，而服主完全不知道该怎么放行。
     * 同一种类型只记一次，总量封顶 20 条，避免刷屏。
     */
    private static void logBlockedType(DamageSource source) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.logBlockedDamageTypes, true)) {
            return;
        }
        ResourceLocation id = LegitDamageSet.idOf(source);
        if (id == null || BLOCKED_LOG_COUNT.get() >= BLOCKED_LOG_LIMIT) {
            return;
        }
        if (LOGGED_BLOCKED_TYPES.add(id) && BLOCKED_LOG_COUNT.incrementAndGet() <= BLOCKED_LOG_LIMIT) {
            Skylfolk.LOG.info("""
                    [skylfolk] 伤害类型 {} 不在「圆满伤害」白名单内，已被免疫。
                    若希望它生效，把它加进 data/<你的命名空间>/skylfolk/legit_damage.json 的 allowed 列表，
                    或把配置 combat.legitDamageWhitelistEnabled 设为 false 改成"只按黑名单免疫"。""", id);
        }
    }
}
