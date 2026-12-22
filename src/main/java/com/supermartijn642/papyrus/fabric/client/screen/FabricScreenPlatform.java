package com.supermartijn642.papyrus.fabric.client.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.client.ClientScreenPlatform;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.screen.ModLogo;
import com.supermartijn642.papyrus.core.screen.OtherModScreen;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Fabric parts of the screen platform: mod names and versions from the mod metadata, and other mods' config screens
 * from Mod Menu, when it's installed.
 */
public class FabricScreenPlatform extends ClientScreenPlatform {

    private static final String MOD_MENU = "modmenu";
    /**
     * Mod Menu lists the game's options as the config screen of this entry, which isn't a mod.
     */
    private static final String MINECRAFT = "minecraft";

    @Override
    public String getModName(String modid){
        Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(modid);
        if(container.isEmpty())
            return modid;
        String name = container.get().getMetadata().getName();
        return name == null || name.isEmpty() ? modid : name;
    }

    @Override
    public String getModVersion(String modid){
        Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(modid);
        return container.isPresent() ? container.get().getMetadata().getVersion().getFriendlyString() : null;
    }

    @Override
    public ModLogo getModLogo(String modid){
        return ModLogos.get(modid);
    }

    @Override
    public String getPapyrusVersion(){
        Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(Papyrus.MODID);
        return container.isPresent() ? container.get().getMetadata().getVersion().getFriendlyString() : "";
    }

    @Override
    public List<OtherModScreen> getOtherModScreens(){
        List<OtherModScreen> screens = new ArrayList<>();
        if(!FabricLoader.getInstance().isModLoaded(MOD_MENU))
            return screens;
        for(ModContainer container : FabricLoader.getInstance().getAllMods()){
            String modid = container.getMetadata().getId();
            // Mods with Papyrus configs open their Papyrus screen, which ModMenuIntegration gives Mod Menu as their factory
            if(!modid.equals(MINECRAFT) && !PapyrusScreens.hasScreen(modid) && ModMenuIntegration.hasConfigScreen(modid))
                screens.add(new OtherModScreen(modid, container.getMetadata().getName()));
        }
        return screens;
    }

    @Override
    public Message openOtherModScreen(String modid){
        if(!FabricLoader.getInstance().isModLoaded(MOD_MENU) || !ModMenuIntegration.hasConfigScreen(modid))
            return Message.translatable("papyrus.command.unknown_mod", "The mod '%s' has no configs", modid);
        Minecraft minecraft = Minecraft.getInstance();
        try{
            Screen screen = ModMenuIntegration.createConfigScreen(modid, minecraft.gui.screen());
            if(screen == null)
                return Message.translatable("papyrus.menu.error", "The config screen of %s failed to open", this.getModName(modid));
            minecraft.gui.setScreen(screen);
            return null;
        }catch(Throwable e){
            PapyrusCore.LOGGER.error("Failed to open the config screen of mod '" + modid + "'!", e);
            return Message.translatable("papyrus.menu.error", "The config screen of %s failed to open", this.getModName(modid));
        }
    }
}
