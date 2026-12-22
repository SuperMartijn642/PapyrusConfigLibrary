package com.supermartijn642.papyrus.core;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.AnimationMode;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.file.FileWatcher;
import com.supermartijn642.papyrus.core.screen.PauseButtonPosition;
import net.minecraft.world.item.Items;

/**
 * Papyrus's own settings: {@code papyrus-client.toml} and {@code papyrus-server.toml}.
 */
public final class PapyrusConfig {

    public static final ConfigValue<Boolean> CLIENT_WATCH_FILES;
    public static final ConfigValue<Boolean> PAUSE_MENU_BUTTON;
    public static final ConfigValue<PauseButtonPosition> PAUSE_MENU_BUTTON_POSITION;
    public static final ConfigValue<Boolean> SHOW_OTHER_MODS;
    public static final ConfigValue<Boolean> EXIT_MESSAGE;
    public static final ConfigValue<AnimationMode> ANIMATIONS;
    public static final ConfigValue<Boolean> MENU_INTEGRATIONS;
    public static final ConfigValue<Integer> ACCENT_COLOUR;
    public static final ConfigValue<Integer> BACKGROUND_COLOUR;
    public static final ConfigValue<Boolean> COLOURED_ICONS;
    public static final ConfigValue<Boolean> SERVER_WATCH_FILES;
    public static final ConfigValue<Boolean> REMOTE_EDITING_ENABLED;
    public static final ConfigValue<Integer> REMOTE_EDITING_OP_LEVEL;

    static{
        ConfigBuilder client = Papyrus.builder(Papyrus.MODID, ConfigSide.CLIENT);
        CLIENT_WATCH_FILES = client.booleanValue("watchFiles")
            .comment("Whether changes to config files apply while the game runs.")
            .defaultValue(true)
            .live()
            .onChange((oldValue, newValue) -> updateWatcher());
        client.push("screen").comment("The config screens.").icon(() -> Items.PAINTING);
        PAUSE_MENU_BUTTON = client.booleanValue("pauseMenuButton")
            .comment("Whether the pause menu shows a button that lists every mod's configs.")
            .defaultValue(true)
            .live();
        PAUSE_MENU_BUTTON_POSITION = client.enumValue("pauseMenuButtonPosition", PauseButtonPosition.class)
            .comment("Where the pause menu's config button goes.")
            .defaultValue(PauseButtonPosition.NEXT_TO_MODS)
            .live();
        SHOW_OTHER_MODS = client.booleanValue("showOtherMods")
            .comment("Whether the list of configs also shows mods that have their own config screen.")
            .defaultValue(true)
            .live();
        EXIT_MESSAGE = client.booleanValue("exitMessage")
            .comment("Whether closing a config screen says which saved changes need a restart or a rejoin.")
            .defaultValue(true)
            .live();
        ANIMATIONS = client.enumValue("animations", AnimationMode.class)
            .comment("How much the config screens animate.")
            .defaultValue(AnimationMode.ON)
            .live();
        MENU_INTEGRATIONS = client.booleanValue("menuIntegrations")
            .comment("Whether other mods' menus, such as Create's, get a button that opens the configs.")
            .defaultValue(true)
            .live();
        client.push("colours").comment("The colours of the config screens. Changes show right away.").icon(() -> Items.BRUSH);
        ACCENT_COLOUR = client.colourValue("accent")
            .comment("The colour of switches, sliders and everything selected.")
            .defaultValue(0xFF45C4A0)
            .live();
        BACKGROUND_COLOUR = client.colourValue("background")
            .comment("The colour of the window. Light colours are darkened, so the text stays readable.")
            .defaultValue(0xFF1A2033)
            .live();
        COLOURED_ICONS = client.booleanValue("colouredIcons")
            .comment("Whether icons and sections have their own colours.")
            .defaultValue(true)
            .live();
        client.pop();
        client.pop();
        client.build();

        ConfigBuilder server = Papyrus.builder(Papyrus.MODID, ConfigSide.SERVER);
        SERVER_WATCH_FILES = server.booleanValue("watchFiles")
            .comment("Whether changes to config files apply while a dedicated server runs.")
            .defaultValue(true)
            .live()
            .onChange((oldValue, newValue) -> updateWatcher());
        server.push("remoteEditing").comment("Editing the server's configs from a client.").icon(() -> Items.ENDER_EYE);
        REMOTE_EDITING_ENABLED = server.booleanValue("enabled")
            .comment("Whether operators can edit the server's configs from their game.")
            .defaultValue(true)
            .live()
            .onChange((oldValue, newValue) -> updateEditors())
            .locked();
        REMOTE_EDITING_OP_LEVEL = server.intValue("opLevel")
            .comment("The permission level a player needs to edit the server's configs.")
            .range(0, 4)
            .defaultValue(2)
            .live()
            .onChange((oldValue, newValue) -> updateEditors())
            .locked();
        server.pop();
        server.build();
        updateWatcher();
    }

    private PapyrusConfig(){
    }

    private static void updateEditors(){
        PapyrusPlatform platform = PapyrusCore.getPlatform();
        if(platform != null)
            platform.onEditorsChanged();
    }

    /**
     * Turns the file watcher on or off: the client setting counts on a physical client, the server setting on a
     * dedicated server.
     */
    static void updateWatcher(){
        FileWatcher watcher = ConfigManager.getWatcher();
        if(watcher == null)
            return;
        ConfigValue<Boolean> setting = ConfigManager.isPhysicalClient() ? CLIENT_WATCH_FILES : SERVER_WATCH_FILES;
        watcher.setEnabled(setting == null || setting.get());
    }
}
