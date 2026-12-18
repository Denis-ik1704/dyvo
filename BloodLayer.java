package ua.dyvo;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.Villager;

/** Кров поверх звичайного жителя — лише на тому, кого приніс дикун (за його іменем). */
public class BloodLayer extends RenderLayer<Villager, VillagerModel<Villager>> {
    static final String NAME = "Закривавлений житель";
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(DyvoMod.MODID, "textures/entity/villager_blood.png");

    public BloodLayer(RenderLayerParent<Villager, VillagerModel<Villager>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, Villager villager,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {
        if (!villager.hasCustomName() || !NAME.equals(villager.getCustomName().getString())) return;
        renderColoredCutoutModel(getParentModel(), TEXTURE, pose, buffer, light, villager, 1.0F, 1.0F, 1.0F);
    }
}
