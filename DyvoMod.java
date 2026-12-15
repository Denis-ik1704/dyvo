package ua.dyvo;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.PaintingVariant;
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

    public static final DeferredRegister<PaintingVariant> PAINTINGS =
            DeferredRegister.create(ForgeRegistries.PAINTING_VARIANTS, MODID);
    public static final RegistryObject<PaintingVariant> PAINT_TRAP =
            PAINTINGS.register("trap", () -> new PaintingVariant(32, 32));
    public static final RegistryObject<PaintingVariant> PAINT_DROP =
            PAINTINGS.register("drop", () -> new PaintingVariant(16, 16));
    public static final RegistryObject<PaintingVariant> PAINT_MOUTH =
            PAINTINGS.register("mouth", () -> new PaintingVariant(32, 16));

    public DyvoMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        PAINTINGS.register(bus);
        bus.addListener(this::attributes);
        MinecraftForge.EVENT_BUS.register(CampEvents.class);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(SAVAGE.get(), SavageEntity.createAttributes().build());
    }
}
