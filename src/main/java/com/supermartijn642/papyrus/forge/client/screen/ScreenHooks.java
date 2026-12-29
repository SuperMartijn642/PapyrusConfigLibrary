package com.supermartijn642.papyrus.forge.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.papyrus.client.ItemPictureRenderer;
import com.supermartijn642.papyrus.client.PapyrusScreen;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.PauseButtonPosition;
import com.supermartijn642.papyrus.core.screen.ScreenWarmUp;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterPictureInPictureRendererEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;

import java.util.List;
import java.util.Set;

/**
 * Hooks the config screens into the game on Forge: the screen platform, a config screen factory for every mod with
 * Papyrus configs that has none, the pause-menu button, menu integrations and the keybind.
 */
public final class ScreenHooks {

    private static final String MODS_BUTTON_KEY = "fml.menu.mods";
    private static final String MOD_LIST_SCREEN = "net.minecraftforge.client.gui.ModListScreen";
    /**
     * Simple class names of menu screens of other mods that get a Papyrus button when {@code menuIntegrations} is on.
     * The package of Create's menu screen changed between its versions while the class name stayed, so the simple name
     * is matched; a screen of a mod that isn't installed never shows up, so those entries do nothing.
     */
    private static final Set<String> INTEGRATION_SCREENS = Set.of("CreateMainMenuScreen");
    /**
     * Mods whose pause-menu button opens a screen from {@link #INTEGRATION_SCREENS}; with one of them installed, the
     * entry in that screen replaces Papyrus's own pause-menu button.
     */
    private static final Set<String> INTEGRATION_MODS = Set.of("create");
    private static final int BUTTON_SIZE = 20;
    private static final int MARGIN = 4;

    private static KeyMapping openKey;

    private ScreenHooks(){
    }

    /**
     * Registers the listeners; called from the client setup of the mod's constructor. Must not touch other mods or
     * the game's screens yet.
     */
    public static void register(BusGroup modBusGroup){
        PapyrusScreens.setPlatform(new ForgeScreenPlatform());
        RegisterKeyMappingsEvent.BUS.addListener(ScreenHooks::onRegisterKeyMappings);
        FMLLoadCompleteEvent.getBus(modBusGroup).addListener(ScreenHooks::onLoadComplete);
        RegisterPictureInPictureRendererEvent.BUS.addListener(ScreenHooks::onRegisterPictureRenderers);
        ScreenEvent.Init.Post.BUS.addListener(ScreenHooks::onScreenInit);
        ScreenEvent.Opening.BUS.addListener(ScreenHooks::onScreenOpening);
        TickEvent.ClientTickEvent.Post.BUS.addListener(ScreenHooks::onClientTick);
    }

    private static void onRegisterPictureRenderers(RegisterPictureInPictureRendererEvent event){
        event.register(new ItemPictureRenderer());
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event){
        openKey = new KeyMapping("key.papyrus.configs", InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC);
        event.register(openKey);
    }

    private static void onClientTick(TickEvent.ClientTickEvent.Post event){
        if(openKey == null)
            return;
        boolean pressed = false;
        while(openKey.consumeClick())
            pressed = true;
        if(pressed && Minecraft.getInstance().gui.screen() == null)
            PapyrusScreens.openModList();
    }

    // Config screen factories

    private static void onLoadComplete(FMLLoadCompleteEvent event){
        event.enqueueWork(ScreenHooks::registerScreenFactories);
    }

    /**
     * Gives every mod with Papyrus configs and no config screen of its own a factory for its Papyrus screen, so the
     * mod list's Config button opens it. Safe to repeat.
     */
    private static void registerScreenFactories(){
        for(String modid : PapyrusScreens.getModsWithScreens()){
            ModContainer container = ModList.getModContainerById(modid).orElse(null);
            if(container == null || container.getCustomExtension(ConfigScreenHandler.ConfigScreenFactory.class).isPresent())
                continue;
            ConfigScreenHandler.ConfigScreenFactory factory = new ConfigScreenHandler.ConfigScreenFactory((minecraft, modListScreen) -> PapyrusScreen.create(PapyrusScreens.createConfigScreen(modid), modListScreen));
            container.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class, () -> factory);
        }
    }

    /**
     * A mod that registered its Papyrus configs late still gets its factory before the mod list shows.
     */
    private static void onScreenOpening(ScreenEvent.Opening event){
        if(event.getNewScreen() != null && event.getNewScreen().getClass().getName().equals(MOD_LIST_SCREEN))
            registerScreenFactories();
    }

    // Buttons

    private static void onScreenInit(ScreenEvent.Init.Post event){
        ScreenWarmUp.start(PapyrusScreen.class);
        Screen screen = event.getScreen();
        if(screen instanceof PauseScreen pauseScreen){
            if(pauseScreen.showsPauseMenu() && PapyrusConfig.PAUSE_MENU_BUTTON.get() && !hasIntegrationMod())
                addButton(event, PapyrusConfig.PAUSE_MENU_BUTTON_POSITION.get(), true);
        }else if(PapyrusConfig.MENU_INTEGRATIONS.get() && INTEGRATION_SCREENS.contains(screen.getClass().getSimpleName())){
            PauseButtonPosition position = PapyrusConfig.PAUSE_MENU_BUTTON_POSITION.get();
            addButton(event, position == PauseButtonPosition.NEXT_TO_MODS ? PauseButtonPosition.TOP_RIGHT : position, false);
        }
    }

    private static boolean hasIntegrationMod(){
        if(!PapyrusConfig.MENU_INTEGRATIONS.get())
            return false;
        for(String modid : INTEGRATION_MODS){
            if(ModList.isLoaded(modid))
                return true;
        }
        return false;
    }

    private static void addButton(ScreenEvent.Init.Post event, PauseButtonPosition position, boolean pauseMenu){
        Screen screen = event.getScreen();
        Component title = Component.translatableWithFallback("papyrus.menu.title", "Mod configs");
        PapyrusMenuButton button = new PapyrusMenuButton(BUTTON_SIZE, title, pressed -> PapyrusScreens.openModList());
        int x, y;
        switch(position){
            case TOP_LEFT -> {
                x = MARGIN;
                y = MARGIN;
            }
            case TOP_RIGHT -> {
                x = screen.width - BUTTON_SIZE - MARGIN;
                y = MARGIN;
            }
            case BOTTOM_LEFT -> {
                x = MARGIN;
                y = screen.height - BUTTON_SIZE - MARGIN;
            }
            case BOTTOM_RIGHT -> {
                x = screen.width - BUTTON_SIZE - MARGIN;
                y = screen.height - BUTTON_SIZE - MARGIN;
            }
            default -> {
                AbstractWidget anchor = pauseMenu ? findAnchor(event.getListenersList()) : null;
                x = anchor == null ? screen.width / 2 + 106 : anchor.getX() + anchor.getWidth() + MARGIN;
                y = anchor == null ? screen.height / 4 + 120 : anchor.getY();
            }
        }
        button.setPosition(x, y);
        event.addListener(button);
    }

    /**
     * The Mods button of the pause menu, else its lowest button.
     */
    private static AbstractWidget findAnchor(List<? extends Object> listeners){
        AbstractWidget lowest = null;
        for(Object listener : listeners){
            if(!(listener instanceof AbstractWidget widget))
                continue;
            if(widget.getMessage().getContents() instanceof TranslatableContents contents && contents.getKey().equals(MODS_BUTTON_KEY))
                return widget;
            if(lowest == null || widget.getY() > lowest.getY())
                lowest = widget;
        }
        return lowest;
    }
}
