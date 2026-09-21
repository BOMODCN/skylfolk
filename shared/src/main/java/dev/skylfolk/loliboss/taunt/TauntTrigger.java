package dev.skylfolk.loliboss.taunt;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * 台词触发与防刷屏（REBALANCE-PLAN §5.3）。
 *
 * <p>每个 Boss 各持有一个实例。因为 Boss 完全静音，台词以**聊天栏文字**发出，
 * 只发给半径 {@code taunt.radius} 内的玩家。
 */
public final class TauntTrigger {

    private int globalCooldown;
    private int ambientTimer;
    /** 只应该出现一次的类别（半血、解锁、濒死…），避免反复播。 */
    private final Set<BossTaunts.Category> firedOnce = EnumSet.noneOf(BossTaunts.Category.class);

    public TauntTrigger() {
    }

    // =====================================================================
    //  每 tick
    // =====================================================================

    public void tick(LoliBossEntity boss) {
        if (this.globalCooldown > 0) {
            --this.globalCooldown;
        }
        if (!enabled()) {
            return;
        }
        // 只有锁定到目标时才闲聊
        if (boss.getTarget() == null) {
            this.ambientTimer = 0;
            return;
        }
        if (this.ambientTimer > 0) {
            --this.ambientTimer;
            return;
        }
        this.ambientTimer = randomAmbientInterval(boss);
        fire(boss, BossTaunts.Category.AMBIENT);
    }

    private static int randomAmbientInterval(LoliBossEntity boss) {
        int min = Math.max(20, SkyfolkConfig.i(SkyfolkConfig.COMMON.tauntAmbientMinTicks, 300));
        int max = Math.max(min, SkyfolkConfig.i(SkyfolkConfig.COMMON.tauntAmbientMaxTicks, 800));
        return min + boss.getRandom().nextInt(max - min + 1);
    }

    // =====================================================================
    //  触发
    // =====================================================================

    /** 普通触发，受全局冷却限制。 */
    public void fire(LoliBossEntity boss, BossTaunts.Category category) {
        if (!enabled() || !categoryEnabled(category)) {
            return;
        }
        if (this.globalCooldown > 0) {
            return;
        }
        Optional<String> line = BossTaunts.pick(category, boss.getRandom());
        if (line.isEmpty()) {
            return;
        }
        this.globalCooldown = Math.max(1, SkyfolkConfig.i(SkyfolkConfig.COMMON.tauntGlobalCooldownTicks, 60));
        speak(boss, line.get());
    }

    /**
     * 整局只播一次的触发（半血、解锁、濒死…）。
     *
     * <p><b>无视全局冷却</b> —— 这类台词是剧情节点，被冷却吞掉会很突兀。
     */
    public void fireOnce(LoliBossEntity boss, BossTaunts.Category category) {
        if (!enabled() || !categoryEnabled(category)) {
            return;
        }
        if (!this.firedOnce.add(category)) {
            return;
        }
        Optional<String> line = BossTaunts.pick(category, boss.getRandom());
        line.ifPresent(text -> speak(boss, text));
    }

    /** 强制播放（调试指令用），绕过所有开关与冷却。 */
    public void force(LoliBossEntity boss, BossTaunts.Category category) {
        BossTaunts.pick(category, boss.getRandom()).ifPresent(text -> speak(boss, text));
    }

    // =====================================================================
    //  内部
    // =====================================================================

    private static boolean enabled() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.tauntEnabled, true);
    }

    private static boolean categoryEnabled(BossTaunts.Category category) {
        var spec = SkyfolkConfig.COMMON.tauntCategoryEnabled.get(category.key());
        if (spec == null) {
            return true;
        }
        return SkyfolkConfig.b(spec, true);
    }

    private static void speak(LoliBossEntity boss, String text) {
        if (boss.level().isClientSide) {
            return;
        }
        double radius = SkyfolkConfig.d(SkyfolkConfig.COMMON.tauntRadius, 32.0D);
        Component message = Component.literal("§4[" + boss.getName().getString() + "] §f" + text);
        List<ServerPlayer> listeners = boss.level().getEntitiesOfClass(ServerPlayer.class,
                boss.getBoundingBox().inflate(radius));
        for (ServerPlayer player : listeners) {
            player.sendSystemMessage(message);
        }
    }
}
