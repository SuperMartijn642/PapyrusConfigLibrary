package com.supermartijn642.papyrus;

import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.fabric.FabricPlatform;
import com.supermartijn642.papyrus.fabric.PapyrusEvents;
import net.fabricmc.api.ModInitializer;

public class PapyrusMod implements ModInitializer {

    @Override
    public void onInitialize(){
        // The platform may exist already: other mods can build configs before this entrypoint runs
        PapyrusCore.init();
        if(!(PapyrusCore.getPlatform() instanceof FabricPlatform platform))
            throw new IllegalStateException("The platform of Papyrus isn't the Fabric platform!");
        new PapyrusEvents(platform).register();
    }
}
