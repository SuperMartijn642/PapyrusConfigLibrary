package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.config.ConfigImpl;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.page.ConfigScreenPage;
import com.supermartijn642.papyrus.core.screen.page.ModListPage;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Where every entry point opens screens from: the mod list's Config button, the pause-menu button, the keybind, the
 * client command and menu integrations.
 */
public final class PapyrusScreens {

    private static volatile ScreenPlatform platform;

    private PapyrusScreens(){
    }

    public static void setPlatform(ScreenPlatform platform){
        PapyrusScreens.platform = platform;
    }

    /**
     * The platform, or null on a dedicated server and in tests that set none.
     */
    public static ScreenPlatform getPlatform(){
        return platform;
    }

    /**
     * Mods with Papyrus configs (1.1.x mods included) that have at least one value to show, sorted by name.
     */
    public static List<String> getModsWithScreens(){
        List<String> mods = new ArrayList<>(collectMods());
        ScreenPlatform platform = PapyrusScreens.platform;
        Function<String,String> names = modid -> {
            String name = platform == null ? modid : platform.getModName(modid);
            return (name == null ? modid : name).toLowerCase(Locale.ROOT);
        };
        mods.sort(Comparator.comparing(names).thenComparing(Comparator.naturalOrder()));
        return mods;
    }

    public static boolean hasScreen(String modid){
        return collectMods().contains(modid);
    }

    private static Set<String> collectMods(){
        Set<String> mods = new TreeSet<>();
        for(ConfigImpl config : ConfigManager.getConfigs()){
            if(!config.isPresent() || mods.contains(config.getModid()))
                continue;
            for(ValueImpl<?,?> value : config.getValues()){
                if(value.isPresent() && !value.isHidden()){
                    mods.add(config.getModid());
                    break;
                }
            }
        }
        return mods;
    }

    public static ScreenRoot createConfigScreen(String modid){
        return ConfigScreenPage.createRoot(modid, platform);
    }

    /**
     * The pause-menu list (D40).
     */
    public static ScreenRoot createModList(){
        return ModListPage.createRoot(platform);
    }

    public static void openConfigScreen(String modid){
        platform.show(createConfigScreen(modid));
    }

    /**
     * Opens the mod's screen on the client thread, for mods.
     *
     * @return false when there is none
     */
    public static boolean tryOpenConfigScreen(String modid){
        if(platform == null || !hasScreen(modid))
            return false;
        ConfigManager.runOnMainThread(false, () -> openConfigScreen(modid));
        return true;
    }

    public static void openModList(){
        platform.show(createModList());
    }

    /**
     * Opens the mod's Papyrus screen, or else its own config screen when it registered one with the loader.
     *
     * @return null when a screen opened, else the message to show
     */
    public static Message openModScreen(String modid){
        if(hasScreen(modid)){
            openConfigScreen(modid);
            return null;
        }
        for(OtherModScreen other : platform.getOtherModScreens()){
            if(other.modid().equals(modid))
                return platform.openOtherModScreen(modid);
        }
        return Message.translatable("papyrus.command.unknown_mod", "The mod '%s' has no configs", modid);
    }
}
