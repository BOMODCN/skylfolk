package dev.skylfolk.loliboss.registry;

import dev.skylfolk.loliboss.Skylfolk;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 模组专属创造模式物品栏（需求 R-15）。
 *
 * <p>按要求<b>只放两件东西</b>：刷怪蛋与调试棒。
 */
public final class ModTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Skylfolk.MODID);

    public static final RegistryObject<CreativeModeTab> LOLI_TAB =
            TABS.register("loli_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.skylfolk.loli_tab"))
                    .icon(() -> new ItemStack(ModItems.LOLI_BOSS_SPAWN_EGG.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.LOLI_BOSS_SPAWN_EGG.get());
                        output.accept(ModItems.TRAINING_ROD.get());
                    })
                    .build());

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    private ModTabs() {
    }
}
