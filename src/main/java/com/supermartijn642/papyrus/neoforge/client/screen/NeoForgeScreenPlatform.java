package com.supermartijn642.papyrus.neoforge.client.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.client.ClientScreenPlatform;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.screen.ModLogo;
import com.supermartijn642.papyrus.core.screen.OtherModScreen;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The NeoForge parts of the screen platform: mod names and versions from the mod list, and other mods' config screens
 * from their {@code IConfigScreenFactory}.
 */
public class NeoForgeScreenPlatform extends ClientScreenPlatform {

    @Override
    public String getModName(String modid){
        Optional<? extends ModContainer> container = ModList.get().getModContainerById(modid);
        if(container.isEmpty())
            return modid;
        String name = container.get().getModInfo().getDisplayName();
        return name == null || name.isEmpty() ? modid : name;
    }

    @Override
    public String getModVersion(String modid){
        Optional<? extends ModContainer> container = ModList.get().getModContainerById(modid);
        return container.isPresent() ? container.get().getModInfo().getVersion().toString() : null;
    }

    @Override
    public ModLogo getModLogo(String modid){
        return ModLogos.get(modid);
    }

    @Override
    public String getPapyrusVersion(){
        Optional<? extends ModContainer> container = ModList.get().getModContainerById(Papyrus.MODID);
        return container.isPresent() ? container.get().getModInfo().getVersion().toString() : "";
    }

    @Override
    public List<OtherModScreen> getOtherModScreens(){
        List<OtherModScreen> screens = new ArrayList<>();
        ModList.get().forEachModContainer((modid, container) -> {
            // Mods with Papyrus configs open their Papyrus screen, which ScreenHooks registers as their factory
            if(!PapyrusScreens.hasScreen(modid) && container.getCustomExtension(IConfigScreenFactory.class).isPresent())
                screens.add(new OtherModScreen(modid, container.getModInfo().getDisplayName()));
        });
        return screens;
    }

    @Override
    public Message openOtherModScreen(String modid){
        Optional<? extends ModContainer> container = ModList.get().getModContainerById(modid);
        Optional<IConfigScreenFactory> factory = container.flatMap(c -> c.getCustomExtension(IConfigScreenFactory.class));
        if(factory.isEmpty())
            return Message.translatable("papyrus.command.unknown_mod", "The mod '%s' has no configs", modid);
        Minecraft minecraft = Minecraft.getInstance();
        try{
            Screen screen = factory.get().createScreen(container.get(), minecraft.gui.screen());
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
