package dev.skylfolk.loliboss.registry;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.compat.Compat;
import dev.skylfolk.loliboss.entity.BossShadeEntity;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.entity.TrainingRodProjectile;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * 实体类型注册。
 *
 * <p>碰撞箱 {@code 0.6 × 1.95}、眼高 {@code 1.74} —— 与普通僵尸逐位一致（需求 R-02）。
 */
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Skylfolk.MODID);

    public static final RegistryObject<EntityType<LoliBossEntity>> LOLI_BOSS =
            ENTITY_TYPES.register("loli_boss", () -> EntityType.Builder
                    .of(LoliBossEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)          // 普通僵尸尺寸
                    // 1.20.1 的 EntityType.Builder 没有 eyeHeight()，
                    // 视高由 LoliBossEntity#getStandingEyeHeight 覆写为 1.74F
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build(Compat.id("loli_boss").toString()));

    /** 调教棒的投射物（末地烛）。 */
    public static final RegistryObject<EntityType<TrainingRodProjectile>> TRAINING_ROD =
            ENTITY_TYPES.register("training_rod", () -> EntityType.Builder
                    .<TrainingRodProjectile>of(TrainingRodProjectile::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build(Compat.id("training_rod").toString()));

    /**
     * 魅影：披着 Boss 皮肤、没有任何攻击行为的被动实体。
     *
     * <p>与 Boss 同尺寸（0.6 × 1.95），因为需求要的就是"披着 Boss 皮的玩家"。
     * 用 {@code MobCategory.CREATURE} 且不注册任何自然生成规则，所以不会自己刷出来。
     */
    public static final RegistryObject<EntityType<BossShadeEntity>> BOSS_SHADE =
            ENTITY_TYPES.register("boss_shade", () -> EntityType.Builder
                    .of(BossShadeEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build(Compat.id("boss_shade").toString()));

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
    }

    private ModEntities() {
    }
}
