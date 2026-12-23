package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.screen.FakeDrawContext;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.model.ConfigTab;
import com.supermartijn642.papyrus.core.screen.model.SectionNode;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Opens the config screen in a singleplayer world.
 */
public class WorldPageTest extends CoreTestBase {

    private static final String NOTE = "Everything here is saved for all worlds";

    private final FakeScreenPlatform screenPlatform = new FakeScreenPlatform();
    private long millis = 1000;
    private ConfigValue<Integer> radius;

    @BeforeEach
    public void build() throws Exception{
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").range(1, 6).defaultValue(2).live().perWorld();
        common.intValue("height").defaultValue(3).live().perWorld();
        common.intValue("plain").defaultValue(1).live();
        common.build();
        Path world = this.gameDirectory.resolve("saves").resolve("world");
        this.writeFile(world.resolve("serverconfig").resolve("testmod-common.toml"), "radius = 5\n");
        ConfigManager.onServerStarting(world);
        this.screenPlatform.worldState = WorldState.SINGLEPLAYER;
    }

    @AfterEach
    public void stopServer(){
        ConfigManager.onServerStopped();
    }

    private List<String> render(ScreenRoot root){
        FakeDrawContext context = null;
        for(int i = 0; i < 30; i++){
            this.millis += 50;
            context = new FakeDrawContext(this.screenPlatform.getText(), root.getClock(), 640, 360);
            root.tick();
            root.render(context, 0, 0, 0, this.millis);
            context.assertClosed();
        }
        return context.texts;
    }

    private ScreenRoot open(){
        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(640, 360);
        return root;
    }

    private static ConfigScreenPage page(ScreenRoot root){
        return (ConfigScreenPage)root.getBase();
    }

    @SuppressWarnings("unchecked")
    private ValueEdit<Integer> radius(ScreenRoot root){
        return page(root).getSession().getEdit((ValueImpl<Integer,?>)this.radius);
    }

    @Test
    public void theWorldTabHasAllValues(){
        ScreenRoot root = this.open();
        List<String> texts = this.render(root);
        assertEquals("World", page(root).getTabName().getText());
        assertTrue(texts.contains("Radius") && texts.contains("Height") && texts.contains("Plain"), texts.toString());
        // The globe is on the only value that is for all worlds
        for(ValueEdit<?> edit : page(root).getSession().getEdits())
            assertEquals(edit.getName().getText().equals("Plain"), RowText.isMarkedForAllWorlds(edit));
        assertFalse(texts.contains(NOTE) || texts.contains("This world"), texts.toString());
        root.removed();
    }

    @Test
    public void resettingShowsTheDefaultForAllWorlds(){
        ScreenRoot root = this.open();
        assertTrue(this.render(root).contains("5"));
        page(root).resetValue(this.radius(root));
        List<String> texts = this.render(root);
        assertTrue(texts.contains("2"), texts.toString());
        assertFalse(texts.contains("5"), texts.toString());
        root.removed();
    }

    @Test
    public void openEditorsShowTheDefaultTheyFollow(){
        ScreenRoot root = this.open();
        this.render(root);
        page(root).getSession().useAsDefaults(List.of(this.radius(root)));
        page(root).resetValue(this.radius(root));
        assertTrue(this.render(root).contains("5"));
        // Not through the page, as when another player changes it
        this.radius(root).getDefaultEdit().setValue(4);
        List<String> texts = this.render(root);
        assertTrue(texts.contains("4"), texts.toString());
        assertFalse(texts.contains("5"), texts.toString());
        root.removed();
    }

    @Test
    public void savingShowsWhatTheFileHasNow() throws Exception{
        ScreenRoot root = this.open();
        this.render(root);
        this.writeConfig("testmod-common.toml", "plain = 8\n");
        ConfigManager.reloadFile(ConfigManager.getConfig("testmod-common").getFile());
        this.radius(root).setValue(6);
        root.keyPressed(new KeyInput('S', 0, Keys.MOD_CONTROL));
        List<String> texts = this.render(root);
        assertFalse(page(root).getSession().hasChanges());
        assertTrue(texts.contains("8"), texts.toString());
        root.removed();
    }

    @Test
    public void theMainMenuEditsAllWorlds(){
        ConfigManager.onServerStopped();
        this.screenPlatform.worldState = WorldState.NONE;
        ScreenRoot root = this.open();
        List<String> texts = this.render(root);
        assertEquals("All worlds", page(root).getTabName().getText());
        assertFalse(texts.contains(NOTE) || texts.contains("5"), texts.toString());
        root.removed();
    }

    @Test
    public void aModWithoutWorldValuesSaysSoOnce(){
        ConfigBuilder common = Papyrus.builder("othermod", ConfigSide.COMMON);
        common.intValue("plain").defaultValue(1).live();
        common.build();
        ScreenRoot root = ConfigScreenPage.createRoot("othermod", this.screenPlatform);
        root.init(640, 360);
        List<String> texts = this.render(root);
        assertTrue(texts.contains(NOTE), texts.toString());
        for(ValueEdit<?> edit : page(root).getSession().getEdits())
            assertFalse(RowText.isMarkedForAllWorlds(edit));
        root.removed();
    }

    @Test
    public void worldValuesCanBeChosenAsDefaults(){
        ScreenRoot root = this.open();
        this.render(root);
        page(root).openDefaultsDialog();
        List<String> texts = this.render(root);
        assertTrue(texts.contains("Use as defaults") && texts.contains("2") && texts.contains("5"), texts.toString());
        root.keyPressed(new KeyInput(Keys.ENTER, 0, 0));
        this.render(root);
        assertEquals(5, this.radius(root).getDefault());
        // Still its own value, but no longer a different one
        assertTrue(this.radius(root).isSetForWorld() && this.radius(root).isResettable());
        assertFalse(this.radius(root).isNotDefault());
        assertTrue(new SessionTree().isNotDefault(this.radius(root)));
        assertEquals(1, page(root).getSession().getChangesForAllWorlds().size());
        root.removed();
    }

    @Test
    public void onlyTheCollapsedConfigStaysCollapsedWhenTheServerAnswers(){
        ConfigBuilder extra = Papyrus.builder("testmod", "extra", ConfigSide.COMMON);
        extra.intValue("amount").defaultValue(1).live();
        extra.build();
        this.platform.dedicatedServer = true;
        this.platform.editors = (player, modid) -> true;
        this.screenPlatform.worldState = WorldState.REMOTE;
        ScreenRoot root = this.open();
        this.render(root);
        ConfigScreenPage before = page(root);
        before.toggleSection(before.getSession().getRoot(ConfigTab.SERVER).getChildren().getFirst());
        this.platform.answer(this.platform.remoteRequests.getLast());
        this.render(root);
        assertNotSame(before, page(root));
        List<SectionNode> configs = page(root).getSession().getRoot(ConfigTab.SERVER).getChildren();
        assertEquals(2, configs.size());
        assertTrue(page(root).isCollapsed(configs.getFirst()));
        assertFalse(page(root).isCollapsed(configs.getLast()));
        root.removed();
    }

    @Test
    public void aDedicatedServersTabLabelsWhatItsWorldSets(){
        this.platform.dedicatedServer = true;
        this.platform.editors = (player, modid) -> true;
        this.screenPlatform.worldState = WorldState.REMOTE;
        ScreenRoot root = this.open();
        this.render(root);
        this.platform.answer(this.platform.remoteRequests.getLast());
        List<String> texts = this.render(root);
        assertEquals("Server", page(root).getTabName().getText());
        assertEquals(1, texts.stream().filter("This world"::equals).count(), texts.toString());
        assertFalse(texts.contains(NOTE), texts.toString());

        // Its own value is gone after a save, so the page shows the one in the config file
        this.radius(root).resetToDefault();
        root.keyPressed(new KeyInput('S', 0, Keys.MOD_CONTROL));
        this.platform.answer(this.platform.remoteRequests.getLast());
        assertFalse(this.render(root).contains("This world"));
        root.removed();
    }
}
