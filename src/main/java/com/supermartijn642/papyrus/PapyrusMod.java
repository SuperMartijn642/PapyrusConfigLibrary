package com.supermartijn642.papyrus;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.neoforge.NeoForgePlatform;
import com.supermartijn642.papyrus.neoforge.PapyrusEvents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(Papyrus.MODID)
public class PapyrusMod {

    public PapyrusMod(IEventBus modEventBus, ModContainer container){
        // The platform may exist already: other mods can build configs before this constructor runs
        PapyrusCore.init();
        if(!(PapyrusCore.getPlatform() instanceof NeoForgePlatform platform))
            throw new IllegalStateException("The platform of Papyrus isn't the NeoForge platform!");
        new PapyrusEvents(platform).register(modEventBus);
    }
}
