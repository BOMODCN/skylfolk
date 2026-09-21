package dev.skylfolk.loliboss.gear;

import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 装备规则的底层匹配工具。
 *
 * <p>性能取舍：先用命名空间字符串比较（O(1)）过滤掉 99% 的物品，
 * 再比对具体 id / tag / 攻击力，避免每 10 tick 扫描时产生明显开销。
 */
public final class GearMatcher {

    private GearMatcher() {
    }

    public static ResourceLocation idOf(ItemStack stack) {
        return ForgeRegistries.ITEMS.getKey(stack.getItem());
    }

    public static String namespaceOf(ItemStack stack) {
        ResourceLocation id = idOf(stack);
        return id == null ? "minecraft" : id.getNamespace();
    }

    /** 物品显示名（已去格式化）。 */
    public static String plainName(ItemStack stack) {
        Component name = stack.getHoverName();
        String raw = name.getString();
        return raw == null ? "" : raw.toLowerCase(Locale.ROOT);
    }

    /**
     * 物品在主手上的攻击力加成（不含玩家基础 1 点）。
     * 这是"超标武器"启发式判定的依据。
     */
    public static double attackDamageOf(ItemStack stack) {
        double total = 0.0D;
        try {
            var modifiers = stack.getAttributeModifiers(EquipmentSlot.MAINHAND);
            for (var entry : modifiers.entries()) {
                Attribute attribute = entry.getKey();
                AttributeModifier modifier = entry.getValue();
                if (attribute == Attributes.ATTACK_DAMAGE
                        && modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                    total += modifier.getAmount();
                }
            }
        } catch (RuntimeException ex) {
            return 0.0D;
        }
        return total;
    }

    public static boolean hasTag(ItemStack stack, ResourceLocation tagId) {
        try {
            return stack.is(TagKey.create(Registries.ITEM, tagId));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * 该物品放在指定槽位上时，算不算"战斗装备"。
     *
     * <p>这是大型整合包里最关键的过滤器：如果不加这一层，{"非原版"} 规则会把
     * Create 扳手、背包、食物、工具、唱片……统统判成违规并剥离，
     * 三四百个模组的环境下等于把玩家扒光。
     *
     * <p>判定标准：
     * <ul>
     *   <li>任意槽位：物品自带正数 {@code ATTACK_DAMAGE} 加成 → 是武器</li>
     *   <li>护甲槽：物品自带正数 {@code ARMOR} 加成 → 是护甲</li>
     * </ul>
     * 玩家本体的 1 点基础攻击力不来自物品，所以不会被误判。
     */
    public static boolean isCombatGear(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) {
            return false;
        }
        try {
            var modifiers = stack.getAttributeModifiers(slot);
            for (var entry : modifiers.entries()) {
                Attribute attribute = entry.getKey();
                AttributeModifier modifier = entry.getValue();
                if (modifier.getAmount() <= 0.0D) {
                    continue;
                }
                if (attribute == Attributes.ATTACK_DAMAGE) {
                    return true;
                }
                if (slot.isArmor() && attribute == Attributes.ARMOR) {
                    return true;
                }
            }
        } catch (RuntimeException ex) {
            // 有些模组的物品在取属性时会炸，保守当作"不是战斗装备"，避免误伤
            return false;
        }
        return false;
    }

    /** @param raw 形如 {@code "avaritia"} / {@code "avaritia:infinity_sword"} / {@code "#forge:op_weapons"} */
    public static ResourceLocation parseId(String raw) {
        String text = raw.trim();
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        if (!text.contains(":")) {
            text = "minecraft:" + text;
        }
        try {
            return new ResourceLocation(text);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 仅仅为了类型推断方便。 */
    public static Item itemOf(ItemStack stack) {
        return stack.getItem();
    }
}
