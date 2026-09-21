package dev.skylfolk.loliboss.summon;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.registry.ModEntities;
import dev.skylfolk.loliboss.util.Feedback;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/**
 * 命名牌召唤（需求 R-16）。
 *
 * <p>把僵尸命名为「喜欢萝莉」即自动替换为 Boss。触发点有三处
 * （命名牌事件 / 实体加入世界 / 周期扫描），全部汇聚到这里。
 */
public final class BossConverter {

    /** 默认触发名。 */
    public static final String DEFAULT_TRIGGER_NAME = "\u559c\u6b22\u841d\u8389";

    private BossConverter() {
    }

    /** 该实体是否满足转化条件（类型 + 名字）。 */
    public static boolean matches(LivingEntity entity) {
        if (!(entity instanceof Zombie) || entity instanceof LoliBossEntity) {
            return false;
        }
        if (entity.getCustomName() == null) {
            return false;
        }
        String plain = ChatFormatting.stripFormatting(entity.getCustomName().getString()).trim();
        if (plain.isEmpty()) {
            return false;
        }
        for (String alias : triggerNames()) {
            if (alias.equals(plain)) {
                return true;
            }
        }
        return false;
    }

    private static List<? extends String> triggerNames() {
        // 缓存：matches() 会被 EntityJoinLevelEvent 与周期扫描高频调用，
        // 每次都去读 ForgeConfigSpec 在大型整合包里是白白浪费。
        List<String> cached = CACHED_TRIGGER_NAMES;
        if (cached != null) {
            return cached;
        }
        List<String> resolved;
        try {
            List<? extends String> configured = SkyfolkConfig.COMMON.bossTriggerNames.get();
            resolved = (configured == null || configured.isEmpty())
                    ? List.of(DEFAULT_TRIGGER_NAME)
                    : List.copyOf(configured);
        } catch (RuntimeException ex) {
            Skylfolk.LOG.debug("[skylfolk] 读取 bossTriggerNames 失败，回退默认值", ex);
            resolved = List.of(DEFAULT_TRIGGER_NAME);
        }
        CACHED_TRIGGER_NAMES = resolved;
        return resolved;
    }

    /** 配置/数据包重载后调用，让触发名缓存失效。 */
    public static void invalidateCache() {
        CACHED_TRIGGER_NAMES = null;
    }

    private static volatile List<String> CACHED_TRIGGER_NAMES;

    /**
     * 执行转化。返回是否真的转化了。
     *
     * <p>调用方需保证在服务端、且在实体已加入世界之后调用。
     */
    public static boolean tryConvert(Zombie zombie) {
        Level level = zombie.level();
        if (level.isClientSide() || zombie.isRemoved()) {
            return false;
        }
        if (!SkyfolkConfig.b(SkyfolkConfig.COMMON.enableMod, true)) {
            return false;
        }
        if (!matches(zombie) || zombie.isBaby()) {
            return false;
        }

        EntityType<LoliBossEntity> type = ModEntities.LOLI_BOSS.get();
        LoliBossEntity boss = type.create(level);
        if (boss == null) {
            Skylfolk.LOG.warn("[skylfolk] 创建 Boss 实体失败，跳过转化");
            return false;
        }

        if (zombie.isPassenger()) {
            zombie.stopRiding();
        }

        // 继承位置与朝向
        boss.moveTo(zombie.getX(), zombie.getY(), zombie.getZ(), zombie.getYRot(), zombie.getXRot());
        boss.setYHeadRot(zombie.getYHeadRot());
        boss.setDeltaMovement(zombie.getDeltaMovement());
        boss.setHealth(boss.getMaxHealth());
        boss.setCustomName(Component.literal(DEFAULT_TRIGGER_NAME));
        boss.setCustomNameVisible(true);
        boss.setPersistenceRequired();

        // 继承仇恨，转化瞬间不丢目标
        LivingEntity inheritedTarget = zombie.getTarget();

        level.addFreshEntity(boss);
        if (inheritedTarget != null) {
            boss.setTarget(inheritedTarget);
        }
        zombie.discard();

        Feedback.awaken(boss);
        boss.announceSummon();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("msg.skylfolk.boss_awakened"), false);
        }
        Skylfolk.LOG.info("[skylfolk] 僵尸已转化为「喜欢萝莉」于 {}", boss.blockPosition());
        return true;
    }

    /** 便捷方法：非僵尸实体直接忽略。 */
    public static boolean tryConvert(Mob mob) {
        return mob instanceof Zombie zombie && tryConvert(zombie);
    }
}
