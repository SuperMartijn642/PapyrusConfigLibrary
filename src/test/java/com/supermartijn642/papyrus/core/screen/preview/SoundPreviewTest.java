package com.supermartijn642.papyrus.core.screen.preview;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.api.screen.preview.PreviewSound;
import com.supermartijn642.papyrus.api.screen.preview.Previews;
import com.supermartijn642.papyrus.core.screen.FakeDrawContext;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.PapyrusScreens;
import com.supermartijn642.papyrus.core.screen.PlayingSound;
import com.supermartijn642.papyrus.core.screen.ScreenPlatform;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SoundPreviewTest {

    private final List<String> played = new ArrayList<>();
    private ScreenPlatform previous;

    @BeforeEach
    public void setUp(){
        this.previous = PapyrusScreens.getPlatform();
    }

    @AfterEach
    public void tearDown(){
        PapyrusScreens.setPlatform(this.previous);
    }

    private static SoundEvent sound(String name){
        return SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace(name));
    }

    /**
     * Sounds play on until they're stopped, as music does.
     */
    private FakeScreenPlatform platform(){
        return new FakeScreenPlatform() {
            @Override
            public PlayingSound playSound(SoundEvent sound, SoundSource category, float volume, float pitch){
                String name = sound.getLocation().getPath();
                SoundPreviewTest.this.played.add(name + " " + pitch);
                return new PlayingSound() {
                    @Override
                    public int getLength(){
                        return -1;
                    }

                    @Override
                    public boolean isPlaying(){
                        return true;
                    }

                    @Override
                    public void stop(){
                        SoundPreviewTest.this.played.add("stop " + name);
                    }
                };
            }
        };
    }

    @Test
    public void soundsWithoutAnEndAreStopped(){
        FakeScreenPlatform platform = this.platform();
        PapyrusScreens.setPlatform(platform);
        ScreenRoot root = new ScreenRoot(platform, Message.literal("Test"),
            Previews.sound(PreviewSound.of(Message.literal("Music"), sound("music"), SoundSource.MUSIC)));
        root.init(200, 100);
        root.render(new FakeDrawContext(platform.getText(), root.getClock(), 200, 100), 0, 0, 0, 1000);
        root.keyPressed(new KeyInput(Keys.TAB, 0, 0));
        root.keyPressed(new KeyInput(Keys.ENTER, 0, 0));
        // The screen's clock only counts a part of long gaps between frames
        for(int millis = 1050; millis <= 20000; millis += 50)
            root.render(new FakeDrawContext(platform.getText(), root.getClock(), 200, 100), 0, 0, 0, millis);
        assertEquals(List.of("music 1.0"), this.played);
        for(int millis = 20050; millis <= 40000; millis += 50)
            root.render(new FakeDrawContext(platform.getText(), root.getClock(), 200, 100), 0, 0, 0, millis);
        assertEquals(List.of("music 1.0", "stop music"), this.played);
        root.removed();
    }

    @Test
    public void playsWhatTheValuesSayAtThePressAndStopsWithTheScreen(){
        FakeScreenPlatform platform = this.platform();
        PapyrusScreens.setPlatform(platform);
        boolean[] electronic = new boolean[1];
        SoundEvent blip = sound("blip"), click = sound("click");
        Widget preview = Previews.sound(PreviewSound.of(Message.literal("Switch"), () -> electronic[0] ? blip : click, SoundSource.BLOCKS)
            .pitch(() -> electronic[0] ? 1.5 : 1));
        ScreenRoot root = new ScreenRoot(platform, Message.literal("Test"), preview);
        root.init(200, 100);

        root.keyPressed(new KeyInput(Keys.TAB, 0, 0));
        assertEquals(List.of(), this.played);
        root.keyPressed(new KeyInput(Keys.ENTER, 0, 0));
        electronic[0] = true;
        root.keyPressed(new KeyInput(Keys.ENTER, 0, 0));
        root.removed();
        assertEquals(List.of("click 1.0", "stop click", "blip 1.5", "stop blip"), this.played);
    }
}
