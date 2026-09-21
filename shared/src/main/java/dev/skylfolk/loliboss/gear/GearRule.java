package dev.skylfolk.loliboss.gear;

import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 一条装备禁用规则（需求 R-24）。
 *
 * @param kind            规则种类
 * @param namespaces      命名空间（{@code avaritia} 之类）
 * @param itemIds         精确物品 ID
 * @param tags            物品标签 ID（不含 {@code #}）
 * @param nameContains    显示名包含的关键字（小写）
 * @param minAttackDamage 攻击力阈值（{@code >0} 时生效）
 * @param describe        用于提示玩家的描述
 */
public record GearRule(
        Kind kind,
        Set<String> namespaces,
        Set<ResourceLocation> itemIds,
        Set<ResourceLocation> tags,
        List<String> nameContains,
        double minAttackDamage,
        String describe) {

    public enum Kind {
        NAMESPACE,
        ITEM,
        TAG,
        NAME,
        DAMAGE,
        NON_VANILLA
    }

    public static GearRule namespace(Set<String> namespaces, String describe) {
        return new GearRule(Kind.NAMESPACE, namespaces, Set.of(), Set.of(), List.of(), 0.0D, describe);
    }

    public static GearRule items(Set<ResourceLocation> ids, String describe) {
        return new GearRule(Kind.ITEM, Set.of(), ids, Set.of(), List.of(), 0.0D, describe);
    }

    public static GearRule tags(Set<ResourceLocation> tags, String describe) {
        return new GearRule(Kind.TAG, Set.of(), Set.of(), tags, List.of(), 0.0D, describe);
    }

    public static GearRule names(List<String> keywords, String describe) {
        return new GearRule(Kind.NAME, Set.of(), Set.of(), Set.of(), keywords, 0.0D, describe);
    }

    public static GearRule damage(double threshold, String describe) {
        return new GearRule(Kind.DAMAGE, Set.of(), Set.of(), Set.of(), List.of(), threshold, describe);
    }

    public static GearRule nonVanilla(String describe) {
        return new GearRule(Kind.NON_VANILLA, Set.of(), Set.of(), Set.of(), List.of(), 0.0D, describe);
    }

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return switch (this.kind) {
            case NAMESPACE -> this.namespaces.contains(GearMatcher.namespaceOf(stack));
            case ITEM -> this.itemIds.contains(GearMatcher.idOf(stack));
            case TAG -> this.tags.stream().anyMatch(tag -> GearMatcher.hasTag(stack, tag));
            case NAME -> {
                String name = GearMatcher.plainName(stack);
                yield !name.isEmpty() && this.nameContains.stream().anyMatch(name::contains);
            }
            case DAMAGE -> this.minAttackDamage > 0.0D
                    && GearMatcher.attackDamageOf(stack) >= this.minAttackDamage;
            // NON_VANILLA 需要白名单上下文，由 GearRuleSet 统一处理
            case NON_VANILLA -> false;
        };
    }
}
