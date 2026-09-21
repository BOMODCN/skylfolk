package dev.skylfolk.loliboss.client;

import dev.skylfolk.loliboss.compat.Compat;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/**
 * Boss 模型（需求 R-03 / R-25）。
 *
 * <p>直接用原版 {@link HumanoidModel} 的标准 64×64 皮肤 UV，所以用户提供的
 * 皮肤 PNG（已逐像素校验为标准皮肤布局）可以原样使用，六面 + 左臂左腿都不会缺面。
 * {@code CubeDeformation.NONE} 对应 4px 手臂的 classic/Steve 体型，与僵尸一致。
 *
 * <p>动画刻意从简：走路挥臂交给原版，这里只额外叠一个"悬浮姿态"插值。
 */
public class LoliBossModel extends HumanoidModel<LoliBossEntity> {

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Compat.id("loli_boss"), "main");

    /** 平滑用的上一帧飞行权重（0=站立，1=飞行）。 */
    private float flyAmount;

    public LoliBossModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 64);
    }

    @Override
    public void setupAnim(LoliBossEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        this.flyAmount = Mth.lerp(0.15F, this.flyAmount, entity.getFlyPoseTarget());
        float fly = this.flyAmount;
        if (fly <= 0.001F) {
            return;
        }

        // 身体前倾、双腿微屈、双臂外张下垂 —— 一个"飘着"的轮廓就够了
        this.body.xRot = Mth.lerp(fly, this.body.xRot, 0.18F);
        this.rightLeg.xRot = Mth.lerp(fly, this.rightLeg.xRot, -0.28F);
        this.leftLeg.xRot = Mth.lerp(fly, this.leftLeg.xRot, -0.28F);
        this.rightArm.xRot = Mth.lerp(fly, this.rightArm.xRot, -0.30F);
        this.leftArm.xRot = Mth.lerp(fly, this.leftArm.xRot, -0.30F);
        this.rightArm.zRot = Mth.lerp(fly, this.rightArm.zRot, -0.12F);
        this.leftArm.zRot = Mth.lerp(fly, this.leftArm.zRot, 0.12F);

        // 悬浮时轻微的左右摆幅
        float sway = Mth.sin(ageInTicks * 0.12F) * 0.05F * fly;
        this.body.zRot = sway;
        this.rightArm.zRot -= sway;
        this.leftArm.zRot += sway;
    }
}
