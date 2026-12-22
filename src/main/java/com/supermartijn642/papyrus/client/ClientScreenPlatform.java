package com.supermartijn642.papyrus.client;

import com.mojang.realmsclient.RealmsMainScreen;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;

import java.nio.file.Path;

/**
 * The parts of {@link ScreenPlatform} that only need Minecraft: world state, text, clipboard, sounds, opening files and
 * links, showing screens and registries. Each loader adds the mod list parts in a subclass.
 */
public abstract class ClientScreenPlatform implements ScreenPlatform {

    @Override
    public WorldState getWorldState(){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.level == null)
            return WorldState.NONE;
        return minecraft.getSingleplayerServer() != null ? WorldState.SINGLEPLAYER : WorldState.REMOTE;
    }

    @Override
    public TextMetrics getText(){
        return new FontTextMetrics(Minecraft.getInstance().font);
    }

    @Override
    public boolean hasTranslation(String key){
        return Language.getInstance().has(key);
    }

    @Override
    public String getClipboard(){
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void setClipboard(String text){
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    @Override
    public void playClickSound(){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public void openFolder(Path folder){
        Util.getPlatform().openPath(folder);
    }

    @Override
    public void openLink(String url){
        Util.getPlatform().openUri(url);
    }

    /**
     * Opens a {@link PapyrusScreen} with the current screen as its parent.
     */
    @Override
    public void show(ScreenRoot root){
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(PapyrusScreen.create(root, minecraft.screen));
    }

    @Override
    public void close(ScreenRoot root){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.screen instanceof PapyrusScreen screen && screen.getRoot() == root)
            screen.onClose();
    }

    /**
     * Does what the pause menu's disconnect button does.
     */
    @Override
    public void quitToTitle(){
        Minecraft minecraft = Minecraft.getInstance();
        boolean singleplayer = minecraft.isLocalServer();
        ServerData server = minecraft.getCurrentServer();
        if(minecraft.level != null)
            minecraft.level.disconnect();
        if(singleplayer)
            minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        else
            minecraft.disconnect();

        TitleScreen title = new TitleScreen();
        if(singleplayer)
            minecraft.setScreen(title);
        else if(server != null && server.isRealm())
            minecraft.setScreen(new RealmsMainScreen(title));
        else
            minecraft.setScreen(new JoinMultiplayerScreen(title));
    }

    /**
     * The client's registry access while connected, else the static registries; null for registries that only come
     * with a world.
     */
    @Override
    @SuppressWarnings("unchecked")
    public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.getConnection() != null){
            RegistryAccess access = minecraft.getConnection().registryAccess();
            return access.<R>lookup(registry).orElse(null);
        }
        return (Registry<R>)BuiltInRegistries.REGISTRY.getValue(registry.location());
    }
}
