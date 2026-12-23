package com.supermartijn642.papyrus.api;

import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.config.ConfigEditImpl;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.ScreenSettingsImpl;

/**
 * Where configs start. A mod builds its configs in a class's static initializer and registers that class from its
 * constructor or entrypoint:
 * <pre>{@code
 * public class MyConfig {
 *     public static final ConfigValue<Integer> RADIUS;
 *     static{
 *         ConfigBuilder builder = Papyrus.builder("mymod", ConfigSide.COMMON);
 *         RADIUS = builder.intValue("radius").range(1, 6).defaultValue(2).live();
 *         builder.build();
 *     }
 * }
 *
 * Papyrus.register(MyConfig.class);
 * }</pre>
 * Configs must be built while mods initialize. A config built later crashes the game in a development environment and
 * is refused with an error in a normal game.
 */
public final class Papyrus {

    public static final String MODID = "papyrus";

    private Papyrus(){
    }

    /**
     * Loads the class, so its static initializer builds its configs.
     */
    public static void register(Class<?> configClass){
        try{
            Class.forName(configClass.getName(), true, configClass.getClassLoader());
        }catch(ClassNotFoundException e){
            throw new IllegalStateException("Could not load config class '" + configClass.getName() + "'!", e);
        }
    }

    /**
     * A builder for the config file {@code <modid>-<side>.toml}.
     */
    public static ConfigBuilder builder(String modid, ConfigSide side){
        return PapyrusCore.createBuilder(modid, null, side);
    }

    /**
     * A builder for the config file {@code <modid>-<name>-<side>.toml}, for mods with more than one config per side.
     */
    public static ConfigBuilder builder(String modid, String name, ConfigSide side){
        return PapyrusCore.createBuilder(modid, name, side);
    }

    /**
     * Settings for the mod's config screen: its icon and background.
     */
    public static ScreenSettings screen(String modid){
        return ScreenSettingsImpl.get(modid);
    }

    /**
     * Opens the mod's config screen over the current screen, such as from a button or a key of the mod. Closing it goes
     * back to that screen.
     * <p>
     * The game closes the chat after it ran a client command, along with a screen the command opened, so a command should
     * open the screen in the next tick.
     *
     * @return false when there is no screen to open: the mod has no values to show, or this is a dedicated server
     */
    public static boolean openConfigScreen(String modid){
        return PapyrusScreens.tryOpenConfigScreen(modid);
    }

    /**
     * Sets several values together. To set a single one, use {@link ConfigValue#set}.
     */
    public static ConfigEdit edit(){
        return new ConfigEditImpl();
    }
}
