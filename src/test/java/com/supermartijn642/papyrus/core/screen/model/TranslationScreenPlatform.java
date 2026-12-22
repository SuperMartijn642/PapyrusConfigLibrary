package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.screen.OtherModScreen;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A screen platform for the edit model's tests: only translations and lookups that were asked for are recorded.
 */
public class TranslationScreenPlatform implements ScreenPlatform {

    public final Map<String,String> translations = new HashMap<>();
    public final List<String> lookups = new ArrayList<>();
    public WorldState worldState = WorldState.NONE;

    @Override
    public WorldState getWorldState(){
        return this.worldState;
    }

    @Override
    public TextMetrics getText(){
        return null;
    }

    @Override
    public boolean hasTranslation(String key){
        this.lookups.add(key);
        return this.translations.containsKey(key);
    }

    /**
     * Translates like the game: the translation when there is one, else the fallback.
     */
    public String translate(Message message){
        String key = message.getTranslationKey();
        if(key == null || !this.translations.containsKey(key))
            return message.getText();
        return Message.translatable(key, this.translations.get(key), message.getArguments()).getText();
    }

    @Override
    public String getClipboard(){
        return "";
    }

    @Override
    public void setClipboard(String text){
    }

    @Override
    public void playClickSound(){
    }

    @Override
    public void openFolder(Path folder){
    }

    @Override
    public void openLink(String url){
    }

    @Override
    public void show(ScreenRoot root){
    }

    @Override
    public void close(ScreenRoot root){
    }

    @Override
    public void quitToTitle(){
    }

    @Override
    public String getModName(String modid){
        return modid;
    }

    @Override
    public String getPapyrusVersion(){
        return "test";
    }

    @Override
    public List<OtherModScreen> getOtherModScreens(){
        return List.of();
    }

    @Override
    public Message openOtherModScreen(String modid){
        return null;
    }

    @Override
    public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
        return null;
    }
}
