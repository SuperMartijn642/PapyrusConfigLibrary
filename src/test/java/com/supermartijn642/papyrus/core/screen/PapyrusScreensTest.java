package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class PapyrusScreensTest extends CoreTestBase {

    private static final Map<String,String> NAMES = Map.of("zmod", "Alpha", "amod", "Zulu", "mmod", "Middle");

    @AfterEach
    public void clearScreenPlatform(){
        PapyrusScreens.setPlatform(null);
    }

    private static void config(String modid, boolean hidden){
        ConfigBuilder builder = Papyrus.builder(modid, ConfigSide.COMMON);
        if(hidden)
            builder.intValue("radius").hidden().defaultValue(2);
        else
            builder.intValue("radius").defaultValue(2);
        builder.build();
    }

    @Test
    public void listsModsWithValuesSortedByName(){
        config("amod", false);
        config("zmod", false);
        config("mmod", false);
        PapyrusScreens.setPlatform(new StubPlatform(List.of()));
        assertEquals(List.of("zmod", "mmod", "amod"), PapyrusScreens.getModsWithScreens());
    }

    @Test
    public void sortsByModIdWithoutPlatform(){
        config("zmod", false);
        config("amod", false);
        assertEquals(List.of("amod", "zmod"), PapyrusScreens.getModsWithScreens());
    }

    @Test
    public void modsWithOnlyHiddenValuesHaveNoScreen(){
        config("amod", true);
        config("zmod", false);
        assertEquals(List.of("zmod"), PapyrusScreens.getModsWithScreens());
        assertTrue(PapyrusScreens.hasScreen("zmod"));
        assertFalse(PapyrusScreens.hasScreen("amod"));
        assertFalse(PapyrusScreens.hasScreen("unknown"));
    }

    @Test
    public void modsOpenTheirScreen(){
        config("amod", false);
        config("hiddenmod", true);
        // Without screens, as on a dedicated server
        assertFalse(Papyrus.openConfigScreen("amod"));
        StubPlatform platform = new StubPlatform(List.of());
        PapyrusScreens.setPlatform(platform);
        assertFalse(Papyrus.openConfigScreen("hiddenmod"));
        assertFalse(Papyrus.openConfigScreen("unknown"));
        assertTrue(platform.shown.isEmpty());
        this.platform.taskSides.clear();
        assertTrue(Papyrus.openConfigScreen("amod"));
        assertEquals(1, platform.shown.size());
        assertEquals(List.of(false), this.platform.taskSides);
    }

    @Test
    public void unknownModsAnswerWithAMessage(){
        PapyrusScreens.setPlatform(new StubPlatform(List.of(new OtherModScreen("other", "Other"))));
        Message message = PapyrusScreens.openModScreen("missing");
        assertNotNull(message);
        assertEquals("papyrus.command.unknown_mod", message.getTranslationKey());
        assertEquals("The mod 'missing' has no configs", message.getText());
    }

    @Test
    public void otherModsOpenTheirOwnScreen(){
        StubPlatform platform = new StubPlatform(List.of(new OtherModScreen("other", "Other")));
        PapyrusScreens.setPlatform(platform);
        assertNull(PapyrusScreens.openModScreen("other"));
        assertEquals(List.of("other"), platform.opened);
    }

    private static class StubPlatform implements ScreenPlatform {

        private final List<OtherModScreen> others;
        private final List<String> opened = new ArrayList<>();
        private final List<ScreenRoot> shown = new ArrayList<>();

        private StubPlatform(List<OtherModScreen> others){
            this.others = others;
        }

        @Override
        public WorldState getWorldState(){
            return null;
        }

        @Override
        public TextMetrics getText(){
            return null;
        }

        @Override
        public boolean hasTranslation(String key){
            return false;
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
            this.shown.add(root);
        }

        @Override
        public void close(ScreenRoot root){
        }

        @Override
        public void quitToTitle(){
        }

        @Override
        public String getModName(String modid){
            return NAMES.getOrDefault(modid, modid);
        }

        @Override
        public String getPapyrusVersion(){
            return "1.0.0";
        }

        @Override
        public List<OtherModScreen> getOtherModScreens(){
            return this.others;
        }

        @Override
        public Message openOtherModScreen(String modid){
            this.opened.add(modid);
            return null;
        }

        @Override
        public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
            return null;
        }
    }
}
