package dev.skylfolk.loliboss.entity.ai;

import dev.skylfolk.loliboss.entity.LoliBossEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/**
 * 飞行位移控制（需求 R-06 / R-26 / R-27）。
 *
 * <p>不复用原版 {@code FlyingMoveControl}：那条路径把速度喂给
 * {@code FlyingMob#travel} 的 {@code moveRelative(0.02F, ...)}，稳态速度只有
 * 约 {@code 0.02 × FLYING_SPEED / 0.09}，慢得完全追不上玩家。
 * 这里改用 Vex 的思路 —— 直接写 {@code deltaMovement}，速度单位就是"格/tick"，
 * 可预测、可调、且天然不会被地形"卡住"。
 */
public class LoliFlightMoveControl extends MoveControl {

    /** 每 tick 向目标速度靠拢的比例，越大越"硬"，越小越"飘"。 */
    private static final double SMOOTHING = 0.35D;

    /** 距离目标小于该值时视为到位。 */
    private static final double ARRIVE_EPSILON = 0.75D;

    private final LoliBossEntity boss;

    public LoliFlightMoveControl(LoliBossEntity boss) {
        super(boss);
        this.boss = boss;
    }

    @Override
    public void tick() {
        this.boss.setNoGravity(true);

        if (this.operation != MoveControl.Operation.MOVE_TO) {
            // 待机：缓慢刹车 + 轻微上下浮动，避免像方块一样定在空中
            Vec3 current = this.boss.getDeltaMovement();
            double bob = Math.sin(this.boss.tickCount * 0.12D) * 0.006D;
            this.boss.setDeltaMovement(current.x * 0.55D, current.y * 0.55D + bob, current.z * 0.55D);
            return;
        }

        double dx = this.wantedX - this.boss.getX();
        double dy = this.wantedY - this.boss.getY();
        double dz = this.wantedZ - this.boss.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (distance < ARRIVE_EPSILON) {
            this.operation = MoveControl.Operation.WAIT;
            this.boss.setDeltaMovement(this.boss.getDeltaMovement().scale(0.55D));
            return;
        }

        double speed = this.boss.getFlightSpeed() * Math.max(0.2D, this.speedModifier);
        Vec3 wanted = new Vec3(dx / distance * speed, dy / distance * speed, dz / distance * speed);
        Vec3 current = this.boss.getDeltaMovement();
        this.boss.setDeltaMovement(current.add(wanted.subtract(current).scale(SMOOTHING)));
        this.boss.hasImpulse = true;

        // 朝向目标
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        this.boss.setYRot(this.rotlerp(this.boss.getYRot(), yaw, 30.0F));
        this.boss.yBodyRot = this.boss.getYRot();
    }
}
