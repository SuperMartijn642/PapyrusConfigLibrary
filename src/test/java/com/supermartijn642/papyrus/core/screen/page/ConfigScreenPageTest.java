package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Narration;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.ShowcaseTestBase;
import com.supermartijn642.papyrus.core.screen.FakeDrawContext;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.model.ConfigTab;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.IconButton;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Opens the whole config screen on a config with every kind of value and uses all of it, at every layout.
 */
public class ConfigScreenPageTest extends ShowcaseTestBase {

    private static final int[][] SIZES = {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}};

    private final FakeScreenPlatform screenPlatform = new FakeScreenPlatform();
    private long millis = 1000;

    /**
     * Draws a frame with the mouse at the position and returns its texts.
     */
    private List<String> render(ScreenRoot root, int[] size, int mouseX, int mouseY){
        this.millis += 50;
        FakeDrawContext context = new FakeDrawContext(this.screenPlatform.getText(), root.getClock(), size[0], size[1]);
        root.tick();
        root.render(context, mouseX, mouseY, 0, this.millis);
        context.assertClosed();
        return context.texts;
    }

    private static void press(ScreenRoot root, int key, int modifiers){
        root.keyPressed(new KeyInput(key, 0, modifiers));
    }

    private void closeLayers(ScreenRoot root, int[] size){
        // A dialog may ask something on closing, so this stops after a few tries
        for(int i = 0; i < 5 && !root.getLayers().isEmpty(); i++){
            press(root, Keys.ESCAPE, 0);
            this.render(root, size, 0, 0);
        }
        assertTrue(root.getLayers().isEmpty(), "a dialog that Escape doesn't close");
    }

    private String narratedTitle(ScreenRoot root){
        Message[] title = new Message[1];
        root.narrate(new Narration() {
            @Override
            public void title(Message message){
                title[0] = message;
            }

            @Override
            public void position(Message message){
            }

            @Override
            public void hint(Message message){
            }

            @Override
            public void usage(Message message){
            }
        }, 0, 0);
        return title[0] == null ? "" : title[0].getText();
    }

    private static IconButton findButton(Widget parent, String name){
        for(Widget child : parent.getChildren()){
            IconButton button = child instanceof IconButton icon ? icon.getName().getText().equals(name) ? icon : null : findButton(child, name);
            if(button != null)
                return button;
        }
        return null;
    }

    private static void assertAdvancedButton(IconButton button, boolean enabled, boolean active, String tooltip){
        assertEquals(enabled, button.isEnabled());
        assertEquals(active, button.isActive());
        assertEquals(List.of("Advanced", tooltip), button.getTooltip().stream().map(Message::getText).toList());
    }

    @Test
    public void advancedIsGrayedOutWithoutAdvancedValues(){
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        client.booleanValue("glow").defaultValue(true);
        client.build();
        int[] size = {640, 360};
        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(size[0], size[1]);
        this.render(root, size, 0, 0);
        IconButton button = findButton(root.getBase(), "Advanced");
        assertAdvancedButton(button, false, false, "This mod has no advanced values");
        Rect bounds = button.getBounds();
        root.mouseClicked(new MouseInput(bounds.x() + 2, bounds.y() + 2, 0, 0), false);
        assertAdvancedButton(button, false, false, "This mod has no advanced values");
        root.removed();
    }

    @Test
    public void advancedIsOnlyAvailableOnTabsWithAdvancedValues(){
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        client.booleanValue("glow").defaultValue(true);
        client.booleanValue("debug").defaultValue(false).advanced();
        client.build();
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        common.intValue("speed").defaultValue(3);
        common.build();
        int[] size = {640, 360};
        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(size[0], size[1]);
        ConfigScreenPage page = (ConfigScreenPage)root.getBase();
        page.showTab(ConfigTab.CLIENT);
        this.render(root, size, 0, 0);
        IconButton button = findButton(page, "Advanced");
        assertAdvancedButton(button, true, false, "Show advanced values");
        Rect bounds = button.getBounds();
        root.mouseClicked(new MouseInput(bounds.x() + 2, bounds.y() + 2, 0, 0), false);
        assertAdvancedButton(button, true, true, "Show advanced values");

        // It stays on for the tabs that have advanced values
        page.showTab(ConfigTab.SERVER);
        this.render(root, size, 0, 0);
        assertAdvancedButton(button, false, false, "This tab has no advanced values");
        page.showTab(ConfigTab.CLIENT);
        this.render(root, size, 0, 0);
        assertAdvancedButton(button, true, true, "Show advanced values");
        root.removed();
    }

    @Test
    public void tabGoesFromAValueIntoItsPreviewAndBack(){
        int[] size = {640, 360};
        ScreenRoot root = ConfigScreenPage.createRoot(Papyrus.MODID, this.screenPlatform);
        root.init(size[0], size[1]);
        this.render(root, size, 0, 0);

        // Tab on until the narrator says the focus is in a preview
        Widget before = null;
        String title = "";
        for(int i = 0; i < 30 && !title.startsWith("Preview of"); i++){
            before = root.getFocus();
            press(root, Keys.TAB, 0);
            this.render(root, size, 0, 0);
            title = this.narratedTitle(root);
        }
        assertTrue(title.startsWith("Preview of"), "no preview is reached by Tab");
        Widget preview = root.getFocus();

        // The pane keeps showing it, also with the mouse over another row
        this.render(root, size, 250, 200);
        assertSame(preview, root.getFocus());
        press(root, Keys.ESCAPE, 0);
        assertSame(before, root.getFocus());
        assertTrue(this.screenPlatform.closed.isEmpty());

        press(root, Keys.TAB, 0);
        assertSame(preview, root.getFocus());
        press(root, Keys.TAB, Keys.MOD_SHIFT);
        assertSame(before, root.getFocus());
        root.removed();
    }

    @Test
    public void opensForAModWithoutValues(){
        for(int[] size : SIZES){
            ScreenRoot root = ConfigScreenPage.createRoot("othermod", this.screenPlatform);
            root.init(size[0], size[1]);
            assertFalse(this.render(root, size, 0, 0).isEmpty());
        }
    }

    @Test
    public void rowsStayWhileTheirSectionSlidesShut(){
        int[] size = {640, 360};
        ScreenRoot root = ConfigScreenPage.createRoot(Papyrus.MODID, this.screenPlatform);
        root.init(size[0], size[1]);
        for(int i = 0; i < 10; i++)
            this.render(root, size, 0, 0);
        // The first section's header
        MouseInput input = new MouseInput(250, 62, Keys.MOUSE_LEFT, 0);
        assertTrue(this.render(root, size, 0, 0).contains("Enabled"));
        root.mouseClicked(input, false);
        root.mouseReleased(input);
        assertTrue(this.render(root, size, 0, 0).contains("Enabled"), "the section slides shut");
        for(int i = 0; i < 10; i++)
            this.render(root, size, 0, 0);
        assertFalse(this.render(root, size, 0, 0).contains("Enabled"), "the section is shut");
        root.mouseClicked(input, false);
        root.mouseReleased(input);
        for(int i = 0; i < 10; i++)
            this.render(root, size, 0, 0);
        assertTrue(this.render(root, size, 0, 0).contains("Enabled"), "the section is open again");
        root.removed();
    }

    @Test
    public void everythingOnTheScreenWorksAtEverySize(){
        for(int[] size : SIZES){
            ScreenRoot root = ConfigScreenPage.createRoot(Papyrus.MODID, this.screenPlatform);
            root.init(size[0], size[1]);
            assertTrue(this.render(root, size, 0, 0).contains("Search"), "the toolbar is drawn");

            // Every widget by keyboard: Tab to it, Enter, then close what opened
            for(int i = 0; i < 150; i++){
                press(root, Keys.TAB, 0);
                press(root, Keys.ENTER, 0);
                this.render(root, size, 0, 0);
                this.closeLayers(root, size);
            }

            // The mouse over and on everything in view
            for(int y = 4; y < size[1]; y += 12){
                for(int x = 4; x < size[0]; x += 24){
                    this.render(root, size, x, y);
                    MouseInput input = new MouseInput(x, y, Keys.MOUSE_LEFT, 0);
                    root.mouseClicked(input, false);
                    root.mouseReleased(input);
                    this.render(root, size, x, y);
                    this.closeLayers(root, size);
                }
            }

            // Scrolling and searching
            root.mouseScrolled(size[0] / 2.0, size[1] / 2.0, 0, -20);
            this.render(root, size, size[0] / 2, size[1] / 2);
            press(root, Keys.F, Keys.MOD_CONTROL);
            for(char character : "speed".toCharArray())
                root.charTyped(new CharInput(character, 0));
            assertFalse(this.render(root, size, 0, 0).isEmpty());
            press(root, Keys.ESCAPE, 0);

            // Resizing while open
            for(int[] other : SIZES){
                root.init(other[0], other[1]);
                this.render(root, other, other[0] / 2, other[1] / 2);
            }
            root.removed();
        }
    }
}
