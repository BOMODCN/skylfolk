package dev.skylfolk.loliboss.compat;

import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeSpawnEggItem;

/**
 * 版本差异的唯一出口（1.20.1 实现）。
 *
 * <p>本类被 shared 源码大量引用，每个 MC 版本子工程提供各自的实现。
 *
 * <p>1.20.1 的具体形态：
 * <ul>
 *   <li>{@code new ResourceLocation(...)} 尚未废弃（1.21 起必须用
 *       {@code ResourceLocation.fromNamespaceAndPath}）—— PLAN P-03；</li>
 *   <li>物品附加数据仍走 {@code ItemStack#getOrCreateTag()} 的 CompoundTag
 *       （1.20.5 起换成 {@code DataComponents.CUSTOM_DATA}）—— PLAN P-14；</li>
 *   <li>刷怪蛋用 {@code ForgeSpawnEggItem} —— PLAN P-08。</li>
 * </ul>
 */
public final class Compat {

    private Compat() {
    }

    /** {@code skylfolk:<path>} */
    public static ResourceLocation id(String path) {
        return new ResourceLocation(dev.skylfolk.loliboss.Skylfolk.MODID, path);
    }

    public static ResourceLocation id(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    // ----- 物品附加数据（调试棒模式 / 伤害档位） ---------------------------

    public static int getInt(ItemStack stack, String key, int fallback) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(key) ? tag.getInt(key) : fallback;
    }

    public static void putInt(ItemStack stack, String key, int value) {
        stack.getOrCreateTag().putInt(key, value);
    }

    // ----- 刷怪蛋 ----------------------------------------------------------

    public static Item createSpawnEgg(Supplier<? extends EntityType<? extends Mob>> type,
                                      int backgroundColor, int highlightColor, Item.Properties properties) {
        return new ForgeSpawnEggItem(type, backgroundColor, highlightColor, properties);
    }
}
