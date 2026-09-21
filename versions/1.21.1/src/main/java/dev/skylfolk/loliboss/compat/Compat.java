package dev.skylfolk.loliboss.compat;

import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraftforge.common.ForgeSpawnEggItem;

/**
 * 版本差异的唯一出口（1.21.1 实现）。
 *
 * <p>与 1.20.1 版的差别（对应 PLAN §15）：
 * <ul>
 *   <li><b>P-03</b>：{@code ResourceLocation} 的构造函数已私有化，必须用
 *       {@link ResourceLocation#fromNamespaceAndPath}；</li>
 *   <li><b>P-14</b>：物品附加数据改走 {@code DataComponents.CUSTOM_DATA} 的
 *       {@link CustomData}，不再有 {@code ItemStack#getOrCreateTag()}；</li>
 *   <li><b>P-08</b>：刷怪蛋。Forge 1.21.1 仍提供 {@code ForgeSpawnEggItem}，
 *       若某个构建里被移除了，用下面注释掉的 Supplier 版本替换即可，
 *       shared 代码不需要任何改动。</li>
 * </ul>
 */
public final class Compat {

    private Compat() {
    }

    /** {@code skylfolk:<path>} */
    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(dev.skylfolk.loliboss.Skylfolk.MODID, path);
    }

    public static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    // ----- 物品附加数据（调试棒模式 / 伤害档位） ---------------------------

    public static int getInt(ItemStack stack, String key, int fallback) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return fallback;
        }
        CompoundTag tag = data.copyTag();
        return tag.contains(key) ? tag.getInt(key) : fallback;
    }

    public static void putInt(ItemStack stack, String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(key, value));
    }

    // ----- 刷怪蛋 ----------------------------------------------------------

    public static Item createSpawnEgg(Supplier<? extends EntityType<? extends Mob>> type,
                                      int backgroundColor, int highlightColor, Item.Properties properties) {
        return new ForgeSpawnEggItem(type, backgroundColor, highlightColor, properties);
    }

    /*
     * 若上面的 ForgeSpawnEggItem 在目标 Forge 版本里已被移除，改成这样：
     *
     * public static Item createSpawnEgg(Supplier<? extends EntityType<? extends Mob>> type,
     *                                   int backgroundColor, int highlightColor, Item.Properties properties) {
     *     return new SpawnEggItem(type, backgroundColor, highlightColor, properties);
     * }
     *
     * 并在本文件里加一个自定义刷怪蛋（原版 SpawnEggItem 在 1.21 已经拿掉了
     * EntityType 构造参数，所以必须自己持有 Supplier）：
     *
     * private static final class SpawnEggItem extends Item {
     *     private final Supplier<? extends EntityType<? extends Mob>> type;
     *     SpawnEggItem(Supplier<? extends EntityType<? extends Mob>> type, int bg, int fg, Properties props) {
     *         super(props);
     *         this.type = type;
     *         ((SpawnEggItemAccessor) this).skylfolk$setColors(bg, fg); // 如需双色需自行处理渲染
     *     }
     * }
     */
}
