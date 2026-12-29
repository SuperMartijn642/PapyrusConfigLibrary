package com.supermartijn642.papyrus.client;

import com.mojang.blaze3d.Blaze3D;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.PapyrusCore;
import com.supermartijn642.papyrus.core.screen.PlayingSound;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * The parts of {@link ScreenPlatform} that only need Minecraft: world state, text, clipboard, sounds, opening files and
 * links, showing screens and registries. Each loader adds the mod list parts in a subclass.
 */
public abstract class ClientScreenPlatform implements ScreenPlatform {

    @Override
    public List<TextColour> getTextColours(){
        return Arrays.stream(ChatFormatting.values()).map(TextColor::fromLegacyFormat).filter(Objects::nonNull)
            .map(colour -> new TextColour(colour.serialize(), colour.getValue())).toList();
    }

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
        Blaze3D.openPath(folder);
    }

    @Override
    public void openLink(String url){
        try{
            Blaze3D.openUri(new URI(url));
        }catch(URISyntaxException e){
            PapyrusCore.LOGGER.error("Failed to open the link '" + url + "'!", e);
        }
    }

    /**
     * Opens a {@link PapyrusScreen} with the current screen as its parent.
     */
    @Override
    public void show(ScreenRoot root){
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(PapyrusScreen.create(root, minecraft.gui.screen()));
    }

    @Override
    public void close(ScreenRoot root){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.gui.screen() instanceof PapyrusScreen screen && screen.getRoot() == root)
            screen.onClose();
    }

    @Override
    public void quitToTitle(){
        Minecraft.getInstance().disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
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
        return (Registry<R>)BuiltInRegistries.REGISTRY.getValue(registry.identifier());
    }
}
