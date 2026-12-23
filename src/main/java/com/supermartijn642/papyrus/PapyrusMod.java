package com.supermartijn642.papyrus;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.forge.ForgePlatform;
import com.supermartijn642.papyrus.forge.PapyrusEvents;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Papyrus.MODID)
public class PapyrusMod {

    // Forge 51 only calls a constructor without parameters
    public PapyrusMod(){
        // The platform may exist already: other mods can build configs before this constructor runs
        PapyrusCore.init();
        if(!(PapyrusCore.getPlatform() instanceof ForgePlatform platform))
            throw new IllegalStateException("The platform of Papyrus isn't the Forge platform!");
        new PapyrusEvents(platform).register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
