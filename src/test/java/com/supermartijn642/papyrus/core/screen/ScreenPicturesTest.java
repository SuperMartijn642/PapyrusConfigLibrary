package com.supermartijn642.papyrus.core.screen;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.TextMetrics;
import com.supermartijn642.papyrus.core.FakePlatform;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.ShowcaseConfig;
import com.supermartijn642.papyrus.core.ShowcaseTestBase;
import com.supermartijn642.papyrus.core.config.ApplyBatch;
import com.supermartijn642.papyrus.core.config.ChangeSource;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteActor;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import com.supermartijn642.papyrus.core.screen.model.ConfigTab;
import com.supermartijn642.papyrus.core.screen.model.EditSession;
import com.supermartijn642.papyrus.core.screen.model.RemoteProblem;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.page.ConfigScreenPage;
import com.supermartijn642.papyrus.core.screen.page.ModListModel;
import com.supermartijn642.papyrus.core.screen.page.ModListPage;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.Theme;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Draws the screens into PNG files in the folder {@code screens} of the test's working directory, to look at their
 * layout and colours without the game. Fails only when drawing does.
 */
public class ScreenPicturesTest extends ShowcaseTestBase {

    private static final Map<String,String> NAMES = Map.of(
        Papyrus.MODID, "Papyrus", "wormhole", "Wormhole", "rechiseled", "Rechiseled", "trashcans", "Trash Cans",
        "movingelevators", "Moving Elevators", "jei", "Just Enough Items", "sodium", "Sodium", "jade", "Jade"
    );

    private final ImageTextMetrics text = new ImageTextMetrics();
    private final FakeScreenPlatform platform = new FakeScreenPlatform() {
        @Override
        public TextMetrics getText(){
            return ScreenPicturesTest.this.text;
        }

        @Override
        public boolean hasTranslation(String key){
            return ScreenPicturesTest.this.text.hasTranslation(key);
        }

        @Override
        public String getModName(String modid){
            return NAMES.getOrDefault(modid, modid);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <R> Registry<R> getRegistry(ResourceKey<? extends Registry<R>> registry){
            return (Registry<R>)BuiltInRegistries.REGISTRY.getValue(registry.identifier());
        }
    };
    private long millis = 1000;

    public ScreenPicturesTest() throws IOException{
    }

    /**
     * A screen that is open at a size, with the mouse at a place.
     */
    private class Scene {

        private final ScreenRoot root;
        private final int width, height, scale;
        private int mouseX, mouseY;

        private Scene(ScreenRoot root, int width, int height, int scale){
            this.root = root;
            this.width = width;
            this.height = height;
            this.scale = scale;
            root.init(width, height);
            this.pass(600);
        }

        private ImageDrawContext frame(int millis){
            ScreenPicturesTest.this.millis += millis;
            ImageDrawContext context = new ImageDrawContext(ScreenPicturesTest.this.text, this.root.getClock(), this.width, this.height, this.scale);
            this.root.tick();
            this.root.render(context, this.mouseX, this.mouseY, 0, ScreenPicturesTest.this.millis);
            return context;
        }

        private Scene pass(int millis){
            for(int passed = 0; passed < millis; passed += 50)
                this.frame(50);
            return this;
        }

        private Scene hover(int x, int y){
            this.mouseX = x;
            this.mouseY = y;
            return this.pass(1000);
        }

        private Scene click(int x, int y){
            this.hover(x, y);
            MouseInput input = new MouseInput(x, y, Keys.MOUSE_LEFT, 0);
            this.root.mouseClicked(input, false);
            this.root.mouseReleased(input);
            return this.pass(500);
        }

        /**
         * Clicks and only lets a short time pass, to see what moves.
         */
        private Scene tap(int x, int y){
            this.hover(x, y);
            MouseInput input = new MouseInput(x, y, Keys.MOUSE_LEFT, 0);
            this.root.mouseClicked(input, false);
            this.root.mouseReleased(input);
            return this;
        }

        private Scene hold(int x, int y){
            this.hover(x, y);
            this.root.mouseClicked(new MouseInput(x, y, Keys.MOUSE_LEFT, 0), false);
            return this.pass(500);
        }

        private Scene scroll(double amount){
            this.root.mouseScrolled(this.width / 2.0, this.height / 2.0, 0, amount);
            return this.pass(500);
        }

        private Scene press(int key, int modifiers){
            this.root.keyPressed(new KeyInput(key, 0, modifiers));
            return this.pass(500);
        }

        private Scene type(String text){
            for(char character : text.toCharArray())
                this.root.charTyped(new CharInput(character, 0));
            return this.pass(500);
        }

        private Scene save(String name) throws IOException{
            File folder = new File("screens");
            folder.mkdirs();
            ImageIO.write(this.frame(50).finish(), "png", new File(folder, name + ".png"));
            return this;
        }
    }

    private Scene config(int width, int height, int scale){
        return new Scene(ConfigScreenPage.createRoot(Papyrus.MODID, this.platform), width, height, scale);
    }

    private Scene mods(int width, int height, int scale){
        ModListModel model = new ModListModel(
            List.of(Papyrus.MODID, "wormhole", "rechiseled", "trashcans", "movingelevators"),
            List.of(new OtherModScreen("jei", "Just Enough Items"), new OtherModScreen("sodium", "Sodium"), new OtherModScreen("jade", "Jade")),
            true, this.platform::getModName, modid -> modid.length() % 4
        );
        ModListPage page = new ModListPage(model, this.platform);
        return new Scene(new ScreenRoot(this.platform, Message.literal("Mods"), page), width, height, scale);
    }

    @Test
    public void modList() throws IOException{
        this.mods(640, 360, 3).hover(200, 120).save("mods-medium");
        this.mods(427, 240, 3).save("mods-small");
        this.mods(960, 540, 2).save("mods-large");
    }

    @Test
    public void config() throws IOException{
        this.config(640, 360, 3).save("config-medium").hover(300, 150).save("config-medium-hover")
            .scroll(-6).save("config-medium-scrolled").scroll(-14).save("config-medium-scrolled-far");
        this.config(427, 240, 3).save("config-small").hover(200, 150).save("config-small-hover");
        this.config(960, 540, 2).hover(400, 200).save("config-large");
        this.search("co").save("config-search");
    }

    private Scene search(String text){
        return this.config(640, 360, 3).press(Keys.F, Keys.MOD_CONTROL).type(text);
    }

    @Test
    public void previews() throws IOException{
        this.config(640, 360, 3).save("preview-section").hover(300, 108).save("preview-value").hover(620, 20).save("preview-stays");
        this.search("gridSize").hover(300, 82).save("preview-slots");
        this.search("tint").hover(300, 82).save("preview-colour");
        this.search("reward").hover(300, 82).save("preview-item");
        this.search("allowed").hover(300, 82).save("preview-filter");
        this.search("mob").hover(300, 82).save("preview-entity");
        this.search("spawnHeight").hover(300, 82).save("preview-tooltip");
        this.search("cooldown").hover(300, 82).save("preview-animated");
        this.search("overlay").hover(300, 82).save("preview-swatch");
        this.search("sound").hover(300, 82).save("preview-sound");
        this.search("greeting").hover(300, 82).save("preview-caption");
        this.config(480, 270, 3).save("preview-list").scroll(-2).save("preview-list-pinned").scroll(-6).save("preview-list-leaving");
        this.config(480, 270, 3).click(393, 54).save("preview-list-hidden");
        this.config(480, 270, 3).click(311, 199).save("preview-info");
        this.config(427, 240, 3).save("preview-list-low");
        this.config(360, 240, 3).save("preview-list-narrow");
    }

    private static <T> void set(ConfigValue<T> value, T newValue){
        ValueImpl<T,?> impl = (ValueImpl<T,?>)value;
        impl.setLayer(ValueLayer.CONFIG_FILE, newValue);
        impl.refresh(new ApplyBatch(ChangeSource.FILE), true);
    }

    @Test
    public void colours() throws IOException{
        try{
            set(PapyrusConfig.ACCENT_COLOUR, 0xFFE8874A);
            set(PapyrusConfig.BACKGROUND_COLOUR, 0xFF2B2230);
            this.config(640, 360, 3).hover(300, 108).save("colours-orange");
            assertEquals(0xFFE8874A, Theme.ACCENT);
            set(PapyrusConfig.ACCENT_COLOUR, 0xFF2F6FE0);
            set(PapyrusConfig.BACKGROUND_COLOUR, 0xFFFFFFFF);
            this.config(640, 360, 3).hover(300, 108).save("colours-white");
            set(PapyrusConfig.ACCENT_COLOUR, null);
            set(PapyrusConfig.BACKGROUND_COLOUR, null);
            set(PapyrusConfig.COLOURED_ICONS, false);
            this.config(640, 360, 3).click(427, 82).save("colours-off");
            assertFalse(Theme.isColourful());
        }finally{
            // The config is shared with the other tests
            set(PapyrusConfig.ACCENT_COLOUR, null);
            set(PapyrusConfig.BACKGROUND_COLOUR, null);
            set(PapyrusConfig.COLOURED_ICONS, null);
            Theme.reset();
        }
    }

    @Test
    public void sections() throws IOException{
        this.config(640, 360, 3).click(50, 220).save("sections-nested").click(50, 264).save("sections-nested-deep");
        this.config(640, 360, 3).tap(250, 62).save("sections-closing").pass(500).save("sections-closed").tap(250, 62).save("sections-opening")
            .pass(500).save("sections-opened");
        this.config(480, 270, 3).tap(250, 54).save("sections-closing-preview");
    }

    @Test
    public void remote() throws IOException{
        ConfigBuilder builder = Papyrus.builder("wormhole", ConfigSide.COMMON);
        ConfigValue<Integer> range = builder.intValue("range").range(1, 512).defaultValue(64).live();
        ConfigValue<Integer> targets = builder.intValue("targets").range(1, 10).defaultValue(4).gameRestart();
        builder.booleanValue("dimensions").defaultValue(true).live();
        builder.push("energy");
        builder.booleanValue("needed").defaultValue(true).live();
        builder.intValue("capacity").range(0, 100000).defaultValue(20000).live();
        builder.pop();
        builder.build();
        FakePlatform server = super.platform;
        server.editors = (player, modid) -> true;
        server.answersRemoteRequests = true;
        this.platform.worldState = WorldState.REMOTE;

        Scene scene = new Scene(ConfigScreenPage.createRoot("wormhole", this.platform), 640, 360, 3).pass(500).save("remote-opened");
        EditSession session = ((ConfigScreenPage)scene.root.getBase()).getSession();
        ValueEdit<Integer> rangeEdit = session.getEdit((ValueImpl<Integer,?>)range), targetsEdit = session.getEdit((ValueImpl<Integer,?>)targets);
        scene.click(348, 79).click(370, 107);
        assertTrue(rangeEdit.isChanged() && targetsEdit.isChanged());
        // Someone else is faster
        RemoteEditing.handleRequest(new RemoteActor(new UUID(0, 2), "Steve"), RemoteProtocol.writeRequest(new RemoteProtocol.Request(1, "wormhole", List.of(
            new RemoteProtocol.Edit("wormhole-common", "range", false, true, RemoteEditing.encode((ValueImpl<Integer,?>)range, 64), RemoteEditing.encode((ValueImpl<Integer,?>)range, 96))
        ))));
        scene.press('S', Keys.MOD_CONTROL).pass(500).save("remote-conflict").press(Keys.ESCAPE, 0);
        session.resolveConflicts(List.of(new RemoteProblem.Conflict(rangeEdit, false, "Steve", RemoteEditing.encode((ValueImpl<Integer,?>)range, 96))), true);
        scene.press('S', Keys.MOD_CONTROL).pass(500).save("remote-saved").press(Keys.ESCAPE, 0).pass(500).save("remote-pending");
        server.editors = (player, modid) -> false;
        scene.click(370, 79);
        scene.press('S', Keys.MOD_CONTROL).pass(500).save("remote-refused");
    }

    private static <T> void setForWorld(String path, T newValue){
        ValueImpl<T,?> impl = showcase(path);
        impl.setLayer(ValueLayer.WORLD_FILE, newValue);
        impl.refresh(new ApplyBatch(ChangeSource.FILE), true);
    }

    @SuppressWarnings("unchecked")
    private static <T> ValueImpl<T,?> showcase(String path){
        return (ValueImpl<T,?>)ConfigManager.getConfig("papyrus-showcase-common").getValue(path);
    }

    /**
     * A mod with both tabs, on the World tab with a change on the other.
     */
    @Test
    public void twoTabs() throws IOException{
        ConfigBuilder client = Papyrus.builder("wormhole", ConfigSide.CLIENT);
        ConfigValue<Boolean> particles = client.booleanValue("particles").defaultValue(true).live();
        client.build();
        ConfigBuilder common = Papyrus.builder("wormhole", ConfigSide.COMMON);
        ConfigValue<Integer> range = common.intValue("range").range(1, 256).defaultValue(64).live().perWorld();
        common.build();
        ConfigManager.onServerStarting(this.gameDirectory.resolve("saves").resolve("world"));
        try{
            this.platform.worldState = WorldState.SINGLEPLAYER;
            for(int[] size : new int[][]{{640, 360}, {427, 240}, {360, 240}}){
                Scene scene = new Scene(ConfigScreenPage.createRoot("wormhole", this.platform), size[0], size[1], 3).pass(500);
                ConfigScreenPage page = (ConfigScreenPage)scene.root.getBase();
                page.showTab(ConfigTab.SERVER);
                scene.pass(500).save("two-tabs-" + size[0]);
                page.getSession().getEdit((ValueImpl<Boolean,?>)particles).setValue(false);
                page.getSession().getEdit((ValueImpl<Integer,?>)range).setValue(32);
                scene.pass(500).save("two-tabs-changed-" + size[0]);
            }
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    /**
     * How values for all worlds are marked: in the main menu, in a world and on a dedicated server.
     */
    @Test
    public void allWorlds() throws IOException{
        ConfigBuilder common = Papyrus.builder("wormhole", ConfigSide.COMMON);
        ConfigValue<Integer> range = common.intValue("range").range(1, 256).defaultValue(64).live().perWorld();
        common.booleanValue("dimensions").defaultValue(true).live();
        common.build();
        ConfigBuilder plain = Papyrus.builder("trashcans", ConfigSide.COMMON);
        plain.intValue("capacity").range(1, 256).defaultValue(64).live();
        plain.booleanValue("fluids").defaultValue(true).live();
        plain.build();
        this.platform.worldState = WorldState.NONE;
        this.commonTab("wormhole").save("all-worlds-menu").hover(250, 79).save("all-worlds-menu-value");

        ConfigManager.onServerStarting(this.gameDirectory.resolve("saves").resolve("world"));
        try{
            this.platform.worldState = WorldState.SINGLEPLAYER;
            this.commonTab("trashcans").save("all-worlds-note");
            this.commonTab("wormhole").click(370, 63).click(430, 90).save("all-worlds-changed").hover(392, 325).save("all-worlds-save");

            ValueImpl<Integer,?> impl = (ValueImpl<Integer,?>)range;
            impl.setLayer(ValueLayer.WORLD_FILE, 32);
            impl.refresh(new ApplyBatch(ChangeSource.FILE), true);
            FakePlatform server = super.platform;
            server.dedicatedServer = true;
            server.editors = (player, modid) -> true;
            server.answersRemoteRequests = true;
            this.platform.worldState = WorldState.REMOTE;
            this.commonTab("wormhole").save("all-worlds-dedicated");
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    private Scene commonTab(String modid){
        Scene scene = new Scene(ConfigScreenPage.createRoot(modid, this.platform), 640, 360, 3).pass(500);
        ((ConfigScreenPage)scene.root.getBase()).showTab(ConfigTab.SERVER);
        return scene.pass(500);
    }

    private Scene world(int width, int height, int scale){
        Scene scene = this.config(width, height, scale);
        ((ConfigScreenPage)scene.root.getBase()).showTab(ConfigTab.SERVER);
        return scene.pass(500);
    }

    @Test
    public void world() throws IOException{
        ConfigManager.onServerStarting(this.gameDirectory.resolve("saves").resolve("world"));
        try{
            this.platform.worldState = WorldState.SINGLEPLAYER;
            setForWorld("basics.radius", 9);
            setForWorld("basics.shape", ShowcaseConfig.Shape.SQUARE);
            setForWorld("machines.elite.capacity", 128000);
            this.world(640, 360, 3).save("world-medium").hover(300, 98).save("world-value-1").hover(300, 126).save("world-value-2")
                .press(Keys.TAB, 0).scroll(-20).save("world-table");
            this.world(640, 360, 3).click(60, 328).save("world-reset-tab");
            this.world(640, 360, 3).click(80, 328).save("world-defaults").press(Keys.ENTER, 0).save("world-defaults-used");
            this.world(480, 270, 3).save("world-preview-list");
            this.world(427, 240, 3).save("world-small");
            this.world(360, 240, 3).save("world-narrow");
        }finally{
            ConfigManager.onServerStopped();
        }
    }

    @Test
    public void states() throws IOException{
        this.config(640, 360, 3).click(427, 82).save("state-dirty").press(Keys.ESCAPE, 0).save("state-unsaved");
        this.config(640, 360, 3).click(427, 82).click(60, 328).save("state-reset-tab");
        this.config(640, 360, 3).hold(375, 108).save("state-dragging");
        this.config(640, 360, 3).click(420, 264).save("state-choice");
        this.config(640, 360, 3).click(124, 328).save("state-about");
        this.config(640, 360, 3).click(50, 155).save("state-table");
        this.config(640, 360, 3).click(50, 198).save("state-inactive");
        this.search("tint").click(420, 82).save("state-colour");
        this.search("reward").click(400, 82).save("state-registry");
        this.search("code").click(400, 82).press(Keys.A, Keys.MOD_CONTROL).type("abc").save("state-invalid");
        this.search("nothing like this").save("state-empty");
    }
}
