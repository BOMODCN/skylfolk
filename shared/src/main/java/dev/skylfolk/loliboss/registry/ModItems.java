package dev.skylfolk.loliboss.registry;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.compat.Compat;
import dev.skylfolk.loliboss.item.TrainingRodItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 物品注册：刷怪蛋 + 调试棒（需求 R-14 / R-15）。
 *
 * <p>颜色取自皮肤采样：主色 {@code #B73333}、副色 {@code #393939}。
 *
 * <p>刷怪蛋的<b>创建</b>走 {@link Compat#createSpawnEgg}，因为
 * 1.20.1 用 {@code ForgeSpawnEggItem}，而 1.21.1 可能已经换了 API（PLAN P-08）。
 */
public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, Skylfolk.MODID);

    /** 喜欢萝莉刷怪蛋 */
    public static final RegistryObject<Item> LOLI_BOSS_SPAWN_EGG =
            ITEMS.register("loli_boss_spawn_egg", () -> Compat.createSpawnEgg(
                    ModEntities.LOLI_BOSS, 0xB73333, 0x393939, new Item.Properties()));

    /** 调教棒：外形为末地烛，唯一功能是击败 Boss。 */
    public static final RegistryObject<Item> TRAINING_ROD =
            ITEMS.register("training_rod", () -> new TrainingRodItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    private ModItems() {
    }
}
