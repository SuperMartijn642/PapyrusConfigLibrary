package com.supermartijn642.papyrus.fabric.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.papyrus.client.ItemPictureRenderer;
import com.supermartijn642.papyrus.client.PapyrusScreen;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.PauseButtonPosition;
import com.supermartijn642.papyrus.core.screen.ScreenWarmUp;
import com.supermartijn642.papyrus.fabric.client.PapyrusClient;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.List;
import java.util.Set;

/**
 * Hooks the config screens into the game on Fabric: the screen platform, the pause-menu button, menu integrations and
 * the keybind. Mod Menu gets the config screens from {@link ModMenuIntegration}.
 */
public final class ScreenHooks {

    private static final String MODS_BUTTON_KEY = "modmenu.title";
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
     * Registers the listeners; called from the client entrypoint. Must not touch other mods or the game's screens yet.
     */
    public static void register(){
        PapyrusScreens.setPlatform(new FabricScreenPlatform());
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.papyrus.configs", InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        PictureInPictureRendererRegistry.register(context -> new ItemPictureRenderer(context.bufferSource()));
        // After the other mods' listeners: Mod Menu adds or moves its pause-menu button in one, which findAnchor looks for
        ScreenEvents.AFTER_INIT.addPhaseOrdering(Event.DEFAULT_PHASE, PapyrusClient.LATE_PHASE);
        ScreenEvents.AFTER_INIT.register(PapyrusClient.LATE_PHASE, (minecraft, screen, width, height) -> onScreenInit(screen));
        ClientTickEvents.END_CLIENT_TICK.register(ScreenHooks::onClientTick);
    }

    private static void onClientTick(Minecraft minecraft){
        boolean pressed = false;
        while(openKey.consumeClick())
            pressed = true;
        if(pressed && minecraft.screen == null)
            PapyrusScreens.openModList();
    }

    // Buttons

    private static void onScreenInit(Screen screen){
        ScreenWarmUp.start(PapyrusScreen.class);
        if(screen instanceof PauseScreen pauseScreen){
            if(pauseScreen.showsPauseMenu() && PapyrusConfig.PAUSE_MENU_BUTTON.get() && !hasIntegrationMod())
                addButton(screen, PapyrusConfig.PAUSE_MENU_BUTTON_POSITION.get(), true);
        }else if(PapyrusConfig.MENU_INTEGRATIONS.get() && INTEGRATION_SCREENS.contains(screen.getClass().getSimpleName())){
            PauseButtonPosition position = PapyrusConfig.PAUSE_MENU_BUTTON_POSITION.get();
            addButton(screen, position == PauseButtonPosition.NEXT_TO_MODS ? PauseButtonPosition.TOP_RIGHT : position, false);
        }
    }

    private static boolean hasIntegrationMod(){
        if(!PapyrusConfig.MENU_INTEGRATIONS.get())
            return false;
        for(String modid : INTEGRATION_MODS){
            if(FabricLoader.getInstance().isModLoaded(modid))
                return true;
        }
        return false;
    }

    private static void addButton(Screen screen, PauseButtonPosition position, boolean pauseMenu){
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
                AbstractWidget anchor = pauseMenu ? findAnchor(Screens.getWidgets(screen)) : null;
                x = anchor == null ? screen.width / 2 + 106 : anchor.getX() + anchor.getWidth() + MARGIN;
                y = anchor == null ? screen.height / 4 + 120 : anchor.getY();
            }
        }
        button.setPosition(x, y);
        Screens.getWidgets(screen).add(button);
    }

    /**
     * Mod Menu's button in the pause menu, else the menu's lowest button.
     */
    private static AbstractWidget findAnchor(List<AbstractWidget> widgets){
        AbstractWidget lowest = null;
        for(AbstractWidget widget : widgets){
            if(widget.getMessage().getContents() instanceof TranslatableContents contents && contents.getKey().equals(MODS_BUTTON_KEY))
                return widget;
            if(lowest == null || widget.getY() > lowest.getY())
                lowest = widget;
        }
        return lowest;
    }
}
