package dev.skylfolk.loliboss.item;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.TrainingRodProjectile;
import dev.skylfolk.loliboss.registry.ModEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * 调教棒 —— 全游戏<b>唯一</b>能击败 Boss「喜欢萝莉」的物品。
 *
 * <h2>它只有一个功能</h2>
 * 右键发射一根末地烛投射物；命中 Boss → 击败它。命中其它任何目标 → 什么都不发生。
 * <b>没有</b>调试模式、没有方块交互、没有实体检视。
 *
 * <p>（原先的 11 个调试能力已整体搬迁到 {@code /skylfolk debug ...} 指令树下，
 * 这样调教棒保持纯粹，而你排查问题时依然有工具可用。）
 */
public class TrainingRodItem extends Item {

    public TrainingRodItem(Properties properties) {
        super(properties);
    }

    /**
     * 能不能用这根棒子。
     *
     * <p><b>默认没有任何权限门槛</b> —— 任何人都能直接使用（{@code training_rod.requiresOp} 默认 false）。
     * 调教棒本身只能从创造栏或 {@code /give} 拿到，所以不需要再叠一层管理员权限。
     * 只有把它当成"管理员专属终结技"时，才需要把那个配置打开。
     */
    private static boolean allowed(Player player) {
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.enableMod, true)
                || !SkyfolkConfig.b(SkyfolkConfig.COMMON.rodEnabled, true)) {
            player.displayClientMessage(Component.translatable("msg.skylfolk.rod.disabled"), true);
            return false;
        }
        // 权限只在服务端判定：客户端读的是它自己的配置，多人服上可能不一致
        if (!player.level().isClientSide
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.rodRequiresOp, false)
                && !player.hasPermissions(2)) {
            player.displayClientMessage(Component.translatable("msg.skylfolk.rod.no_permission"), true);
            return false;
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!allowed(player)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide) {
            TrainingRodProjectile projectile = new TrainingRodProjectile(level, player);
            float speed = SkyfolkConfig.f(SkyfolkConfig.COMMON.rodProjectileSpeed, 1.6F);
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(),
                    0.0F, speed, 0.6F);
            level.addFreshEntity(projectile);

            int cooldown = SkyfolkConfig.i(SkyfolkConfig.COMMON.rodCooldownTicks, 10);
            if (cooldown > 0 && !player.isCreative()) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            // 音效由玩家侧发出，与"Boss 完全静音"不冲突
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.8F, 1.4F);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.skylfolk.training_rod").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.skylfolk.training_rod.only")
                .withStyle(ChatFormatting.DARK_RED));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    /** 供文档/指令引用。 */
    public static String projectileId() {
        return ModEntities.TRAINING_ROD.getId().toString();
    }
}
