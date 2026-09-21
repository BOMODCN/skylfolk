package dev.skylfolk.loliboss.gear;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 违规装备的处理方式（需求 R-24）。
 *
 * <p>{@link #CONFISCATE} 是默认值：物品被 <b>Boss 收缴</b>，击杀 Boss 后统一掉落。
 * 这样既满足"直接去除装备"的需求，又让误判可以挽回 —— 大整合包里这一点很重要。
 */
public enum GearStripAction {

    /**
     * 收缴进 Boss 的储物栏，Boss 死亡时统一掉落（默认）。
     *
     * <p>{@link #apply} 会把取下的物品原样返回，由 {@code GearGuard} 交给 Boss 保管。
     */
    CONFISCATE {
        @Override
        public ItemStack apply(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
            player.setItemSlot(slot, ItemStack.EMPTY);
            return stack;
        }
    },

    /** 卸下并塞回背包（背包满则掉在地上）。 */
    UNEQUIP {
        @Override
        public ItemStack apply(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
            player.setItemSlot(slot, ItemStack.EMPTY);
            if (!player.getInventory().add(stack)) {
                dropAt(player, stack);
            }
            return ItemStack.EMPTY;
        }
    },

    /** 直接删除。 */
    DESTROY {
        @Override
        public ItemStack apply(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
            player.setItemSlot(slot, ItemStack.EMPTY);
            return ItemStack.EMPTY;
        }
    },

    /** 掉在脚下。 */
    DROP {
        @Override
        public ItemStack apply(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
            player.setItemSlot(slot, ItemStack.EMPTY);
            dropAt(player, stack);
            return ItemStack.EMPTY;
        }
    };

    /**
     * 从玩家身上取下这件装备。
     *
     * @return 需要交给 Boss 收缴的部分；空表示已被本策略自行处理掉了
     */
    public abstract ItemStack apply(ServerPlayer player, EquipmentSlot slot, ItemStack stack);

    /** 把物品掉在玩家脚下（Boss 储物栏满时也会用到）。 */
    public static void dropAt(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        BlockPos pos = player.blockPosition();
        ItemEntity entity = new ItemEntity(player.level(),
                player.getX(), player.getY() + 0.5D, player.getZ(), stack.copy());
        entity.setDefaultPickUpDelay();
        player.level().addFreshEntity(entity);
        Skylfolk.LOG.debug("[skylfolk] 掉落在 {} 的物品 {}", pos, stack);
    }

    public static GearStripAction current() {
        return SkyfolkConfig.e(SkyfolkConfig.COMMON.gearStripAction, CONFISCATE);
    }
}
