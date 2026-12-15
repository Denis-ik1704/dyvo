package ua.dyvo;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(DyvoMod.MODID)
public class DyvoMod {
    public static final String MODID = "dyvo";

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    public static final RegistryObject<EntityType<SavageEntity>> SAVAGE = ENTITIES.register("savage",
            () -> EntityType.Builder.<SavageEntity>of(SavageEntity::new, MobCategory.MISC)
                    .sized(1.2F, 2.1F).fireImmune().build("savage"));

    public DyvoMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        bus.addListener(this::attributes);
        MinecraftForge.EVENT_BUS.register(CampEvents.class);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(SAVAGE.get(), SavageEntity.createAttributes().build());
    }
}
