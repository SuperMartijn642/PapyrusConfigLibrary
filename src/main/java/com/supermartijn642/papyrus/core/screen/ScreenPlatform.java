package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.nio.file.Path;
import java.util.List;

/**
 * What the screens need from the game: implemented per Minecraft version ({@code client.ClientScreenPlatform}) with the
 * loader's parts added per loader ({@code neoforge.client.screen.NeoForgeScreenPlatform}). Tests use a fake.
 */
public interface ScreenPlatform {

    WorldState getWorldState();

    TextMetrics getText();

    boolean hasTranslation(String key);

    String getClipboard();

    void setClipboard(String text);

    void playClickSound();

    /**
     * Plays the sound once at the player's volume settings.
     *
     * @return null when nothing played
     */
    default PlayingSound playSound(SoundEvent sound, SoundSource category, float volume, float pitch){
        return null;
    }

    /**
     * Whether the player's volume settings let sounds of the category be heard.
     */
    default boolean isSoundAudible(SoundSource category){
        return true;
    }

    void openFolder(Path folder);

    void openLink(String url);

    /**
     * Shows the screen over the current one; closing it returns there.
     */
    void show(ScreenRoot root);

    /**
     * Closes the screen and returns to the screen it was opened from.
     */
    void close(ScreenRoot root);

    /**
     * Saves and leaves the singleplayer world, back to the title screen, for the exit message's "Save and quit to
     * title".
     */
    void quitToTitle();

    /**
     * The mod's display name, or the mod id when the mod isn't known.
     */
    String getModName(String modid);

    String getPapyrusVersion();

    /**
     * The mod's version for the About panel, or null when it isn't known.
     */
    default String getModVersion(String modid){
        return null;
    }

    /**
     * The logo from the mod's metadata, or null when it has none or it is still loading. Cheap enough to call every frame.
     */
    default ModLogo getModLogo(String modid){
        return null;
    }

    /**
     * Mods without Papyrus configs that registered a config screen with the loader, in no particular order.
     */
    List<OtherModScreen> getOtherModScreens();

    /**
     * Opens another mod's own config screen over the current screen.
     *
     * @return null when it opened, else the message to show (the screen failed to build)
     */
    Message openOtherModScreen(String modid);

    /**
     * The registry for pickers, or null when it isn't available outside a world.
     */
    <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry);

    /**
     * Minecraft's colours for text, in the game's order, for the colour picker.
     */
    default List<TextColour> getTextColours(){
        return List.of();
    }

    /**
     * @param name the game's name of the colour, such as {@code dark_blue}
     * @param rgb  the colour without alpha
     */
    record TextColour(String name, int rgb) {
    }
}
