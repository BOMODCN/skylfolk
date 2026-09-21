package dev.skylfolk.loliboss.client;

import dev.skylfolk.loliboss.compat.Compat;
import dev.skylfolk.loliboss.entity.BossShadeEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;

/**
 * 魅影模型 —— 与 Boss 共用同一套 64×64 皮肤 UV，所以看起来就是"披着 Boss 皮的玩家"。
 *
 * <p>没有额外动画：它本来就只是站着看你。
 */
public class BossShadeModel extends HumanoidModel<BossShadeEntity> {

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(Compat.id("boss_shade"), "main");

    public BossShadeModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 64);
    }
}
