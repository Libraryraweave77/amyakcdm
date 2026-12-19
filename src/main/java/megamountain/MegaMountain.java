package megamountain;

import megamountain.client.ClientSetup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("megamountain")
public class MegaMountain {
   public static final String MODID = "megamountain";
   public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, "megamountain");
   public static final DeferredHolder<Feature<?>, MegaMountainFeature> MOUNTAIN = FEATURES.register("mega_mountain", MegaMountainFeature::new);

   public MegaMountain(IEventBus modBus, ModContainer container) {
      FEATURES.register(modBus);
      ModSounds.register(modBus);
      ModBlocks.register(modBus);
      ModItems.register(modBus);
      modBus.addListener(Net::register);
      modBus.addListener(Peril::register);
      modBus.addListener(Logbook::register);
      if (FMLEnvironment.dist == Dist.CLIENT) {
         ClientSetup.init(modBus, container);
      }

      container.registerConfig(Type.COMMON, Config.SPEC);
      NeoForge.EVENT_BUS.register(new MountainEvents());
      NeoForge.EVENT_BUS.register(new Falls());
      NeoForge.EVENT_BUS.register(new Team());
      NeoForge.EVENT_BUS.register(new Radio());
      NeoForge.EVENT_BUS.register(new Logbook());
   }
}
