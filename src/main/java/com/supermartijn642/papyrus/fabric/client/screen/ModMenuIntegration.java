package com.supermartijn642.papyrus.fabric.client.screen;

import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.client.PapyrusScreen;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.terraformersmc.modmenu.ModMenu;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.gui.screens.Screen;

import java.util.HashMap;
import java.util.Map;

/**
 * Everything that touches Mod Menu's classes: the {@code modmenu} entrypoint, which gives Mod Menu the config screens of
 * Papyrus and of every mod with Papyrus configs, and the lookup of other mods' config screens. Only loaded when Mod Menu
 * is installed.
 */
public class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory(){
        return parent -> createPapyrusScreen(Papyrus.MODID, parent);
    }

    @Override
    public Map<String,ConfigScreenFactory<?>> getProvidedConfigScreenFactories(){
        // Mod Menu asks again on every lookup, so configs registered later are found too; a mod's own factory wins
        Map<String,ConfigScreenFactory<?>> factories = new HashMap<>();
        for(String modid : PapyrusScreens.getModsWithScreens())
            factories.put(modid, parent -> createPapyrusScreen(modid, parent));
        return factories;
    }

    private static Screen createPapyrusScreen(String modid, Screen parent){
        return PapyrusScreen.create(PapyrusScreens.createConfigScreen(modid), parent);
    }

    static boolean hasConfigScreen(String modid){
        return ModMenu.hasConfigScreen(modid);
    }

    static Screen createConfigScreen(String modid, Screen parent){
        return ModMenu.getConfigScreen(modid, parent);
    }
}
