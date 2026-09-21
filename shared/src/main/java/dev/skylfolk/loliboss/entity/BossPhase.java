package dev.skylfolk.loliboss.entity;

/**
 * Boss 阶段（需求 R-19 / R-23）。
 *
 * <p>通过 {@code SynchedEntityData} 同步到客户端，供渲染姿态与 HUD 使用。
 */
public enum BossPhase {

    /** 常规状态。 */
    NORMAL,

    /** 血量低于阈值，进入狂暴，开始 roll 指令惩罚。 */
    ENRAGED,

    /** 正在为 500 点暴击蓄力（有前摇，玩家可以躲）。 */
    CRIT_CHARGE;

    public static BossPhase byId(int id) {
        BossPhase[] values = values();
        if (id < 0 || id >= values.length) {
            return NORMAL;
        }
        return values[id];
    }
}
