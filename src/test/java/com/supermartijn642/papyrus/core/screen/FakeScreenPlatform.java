package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A {@link ScreenPlatform} without the game: text is eight units wide per character, the clipboard is a field and
 * every call that does something is counted.
 */
public class FakeScreenPlatform implements ScreenPlatform {

    public String clipboard = "";
    public int clickSounds;
    public WorldState worldState = WorldState.NONE;
    public final List<ScreenRoot> closed = new ArrayList<>();

    @Override
    public WorldState getWorldState(){
        return this.worldState;
    }

    @Override
    public TextMetrics getText(){
        return new TextMetrics() {
            @Override
            public int width(String text){
                return text.length() * 8;
            }

            @Override
            public int width(Message message){
                return message.getText().length() * 8;
            }

            @Override
            public int lineHeight(){
                return 9;
            }

            @Override
            public String translate(Message message){
                return message.getText();
            }

            @Override
            public List<String> wrap(String text, int width){
                return List.of(text);
            }

            @Override
            public String shorten(String text, int width){
                return text;
            }
        };
    }

    @Override
    public boolean hasTranslation(String key){
        return false;
    }

    @Override
    public String getClipboard(){
        return this.clipboard;
    }

    @Override
    public void setClipboard(String text){
        this.clipboard = text;
    }

    @Override
    public void playClickSound(){
        this.clickSounds++;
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
        this.closed.add(root);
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
