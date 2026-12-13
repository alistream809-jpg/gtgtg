package com.mindcraft.ai.client;

import com.mindcraft.ai.AiNpcEntity;
import com.mindcraft.ai.Skins;
import com.mindcraft.ai.TaczCompat;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

public class AiNpcRenderer extends HumanoidMobRenderer<AiNpcEntity, PlayerModel<AiNpcEntity>> {
    public AiNpcRenderer(EntityRendererProvider.Context c) {
        super(c, new PlayerModel<>(c.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), c.getModelManager()));
    }

    @Override public ResourceLocation getTextureLocation(AiNpcEntity e) { return Skins.texture(e.skinId()); }

    @Override public void render(AiNpcEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        this.model.crouching = e.isSitting();
        boolean gun = TaczCompat.isGun(e.getMainHandItem());
        this.model.rightArmPose = e.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : gun ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.ITEM;
        this.model.leftArmPose = gun ? HumanoidModel.ArmPose.BOW_AND_ARROW : e.getOffhandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        super.render(e, yaw, pt, ps, buf, light);
    }
}
