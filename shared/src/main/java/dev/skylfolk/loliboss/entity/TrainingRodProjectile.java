package dev.skylfolk.loliboss.entity;

import dev.skylfolk.loliboss.registry.ModEntities;
import dev.skylfolk.loliboss.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 调教棒的投射物 —— 一根飞出去的末地烛。
 *
 * <p>命中 {@link LoliBossEntity} → 击败它（全游戏唯一击杀途径）。
 * 命中其它实体或方块 → 直接消失，<b>不产生任何效果</b>。
 */
public class TrainingRodProjectile extends ThrowableItemProjectile {

    public TrainingRodProjectile(EntityType<? extends TrainingRodProjectile> type, Level level) {
        super(type, level);
    }

    public TrainingRodProjectile(Level level, LivingEntity owner) {
        super(ModEntities.TRAINING_ROD.get(), owner, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.TRAINING_ROD.get();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) {
            return;
        }
        if (result.getEntity() instanceof LoliBossEntity boss) {
            boss.defeatByTrainingRod();
        }
        // 命中其它任何实体：什么都不做
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            this.discard();
        }
    }
}
