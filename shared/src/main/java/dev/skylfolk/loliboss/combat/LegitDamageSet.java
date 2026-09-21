package dev.skylfolk.loliboss.combat;

import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

/**
 * 「圆满伤害」名单（需求 R-17）。
 *
 * <p>Boss 只接受"圆满"的伤害：伤害类型必须在白名单内、且不在黑名单内。
 * 其余（例如第三方模组自造的超标伤害类型、{@code /damage} 用的 generic）一律免疫。
 *
 * <p>名单可由数据包 {@code data/<ns>/skylfolk/legit_damage.json} 覆盖，
 * 整合包作者不用改代码就能放行自己模组的伤害类型。
 */
public final class LegitDamageSet {

    /** 默认白名单：所有原版"说得通"的伤害。 */
    private static final Set<String> DEFAULT_ALLOWED = Set.of(
            "minecraft:player_attack",
            "minecraft:mob_attack",
            "minecraft:mob_attack_no_aggro",
            "minecraft:arrow",
            "minecraft:trident",
            "minecraft:thrown",
            "minecraft:fireball",
            "minecraft:unattributed_fireball",
            "minecraft:wither_skull",
            "minecraft:explosion",
            "minecraft:player_explosion",
            "minecraft:magic",
            "minecraft:indirect_magic",
            "minecraft:sonic_boom",
            "minecraft:fall",
            "minecraft:falling_block",
            "minecraft:falling_stalactite",
            "minecraft:anvil",
            "minecraft:lava",
            "minecraft:on_fire",
            "minecraft:in_fire",
            "minecraft:hot_floor",
            "minecraft:lightning_bolt",
            "minecraft:cactus",
            "minecraft:sweet_berry_bush",
            "minecraft:fly_into_wall",
            "minecraft:sting",
            "minecraft:freeze",
            "minecraft:thorns",
            "minecraft:dragon_breath",
            "minecraft:wither",
            "minecraft:mob_projectile",
            "minecraft:wind_charge");

    /** 默认黑名单：秒杀与"不讲道理"的来源。 */
    private static final Set<String> DEFAULT_DENIED = Set.of(
            "minecraft:generic_kill",
            "minecraft:fell_out_of_world",
            "minecraft:out_of_world",
            "minecraft:generic");

    private static volatile Set<ResourceLocation> allowed = parse(DEFAULT_ALLOWED);
    private static volatile Set<ResourceLocation> denied = parse(DEFAULT_DENIED);

    private LegitDamageSet() {
    }

    private static Set<ResourceLocation> parse(Set<String> raw) {
        return raw.stream().map(ResourceLocation::new).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    /** 取伤害类型的注册 ID；拿不到时返回 null。 */
    public static ResourceLocation idOf(DamageSource source) {
        return source.typeHolder().unwrapKey().map(ResourceKey::location).orElse(null);
    }

    /**
     * 该伤害是否属于「圆满伤害」。
     *
     * <p>注意：白名单是否<b>启用</b>由配置决定，本方法只做名单判定。
     */
    public static boolean isLegit(DamageSource source) {
        ResourceLocation id = idOf(source);
        if (id == null) {
            // 拿不到 ID（理论上不会发生）时保守放行，避免 Boss 变成完全无敌
            return true;
        }
        if (denied.contains(id)) {
            return false;
        }
        return allowed.contains(id);
    }

    /** 数据包覆盖。传 null 表示恢复默认。 */
    public static void apply(Set<ResourceLocation> newAllowed, Set<ResourceLocation> newDenied) {
        if (newAllowed != null && !newAllowed.isEmpty()) {
            allowed = Set.copyOf(newAllowed);
        }
        if (newDenied != null && !newDenied.isEmpty()) {
            denied = Set.copyOf(newDenied);
        }
    }

    public static void resetToDefaults() {
        allowed = parse(DEFAULT_ALLOWED);
        denied = parse(DEFAULT_DENIED);
    }

    public static Set<ResourceLocation> allowed() {
        return allowed;
    }

    public static Set<ResourceLocation> denied() {
        return denied;
    }
}
