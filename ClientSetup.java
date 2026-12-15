package ua.dyvo;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DyvoMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SavageModel.LAYER, SavageModel::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DyvoMod.SAVAGE.get(), SavageRenderer::new);
    }

    static class SavageRenderer extends MobRenderer<SavageEntity, SavageModel> {
        private static final ResourceLocation TEXTURE =
                new ResourceLocation(DyvoMod.MODID, "textures/entity/savage.png");

        SavageRenderer(EntityRendererProvider.Context context) {
            super(context, new SavageModel(context.bakeLayer(SavageModel.LAYER)), 1.0F);
        }

        @Override
        public ResourceLocation getTextureLocation(SavageEntity entity) {
            return TEXTURE;
        }
    }
}
