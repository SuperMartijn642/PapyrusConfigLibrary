package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.ValueLayer;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.screen.CharInput;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.Widget;
import com.supermartijn642.papyrus.core.CoreTestBase;
import com.supermartijn642.papyrus.core.config.ConfigManager;
import com.supermartijn642.papyrus.core.config.ValueImpl;
import com.supermartijn642.papyrus.core.remote.RemoteActor;
import com.supermartijn642.papyrus.core.remote.RemoteEditing;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import com.supermartijn642.papyrus.core.screen.FakeDrawContext;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.WorldState;
import com.supermartijn642.papyrus.core.screen.model.Editability;
import com.supermartijn642.papyrus.core.screen.model.ValueEdit;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import com.supermartijn642.papyrus.core.screen.widget.Stepper;
import com.supermartijn642.papyrus.core.screen.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Opens the config screen on a server. The server's configs are those of this game.
 */
public class RemotePageTest extends CoreTestBase {

    private static final String NOTE = "Changes here are saved on the server";

    private final FakeScreenPlatform screenPlatform = new FakeScreenPlatform();
    private long millis = 1000;
    private ConfigValue<Integer> zoom;
    private ConfigValue<Integer> radius;

    @BeforeEach
    public void build(){
        ConfigBuilder client = Papyrus.builder("testmod", ConfigSide.CLIENT);
        this.zoom = client.intValue("zoom").defaultValue(1).live();
        client.build();
        ConfigBuilder common = Papyrus.builder("testmod", ConfigSide.COMMON);
        this.radius = common.intValue("radius").range(1, 6).defaultValue(2).live().perWorld();
        common.build();
        this.platform.editors = (player, modid) -> true;
        this.screenPlatform.worldState = WorldState.REMOTE;
    }

    @AfterEach
    public void stopServer(){
        ConfigManager.onServerStopped();
    }

    private ScreenRoot open(){
        ScreenRoot root = ConfigScreenPage.createRoot("testmod", this.screenPlatform);
        root.init(640, 360);
        return root;
    }

    private List<String> render(ScreenRoot root){
        FakeDrawContext context = null;
        for(int i = 0; i < 10; i++){
            this.millis += 50;
            context = new FakeDrawContext(this.screenPlatform.getText(), root.getClock(), 640, 360);
            root.tick();
            root.render(context, 0, 0, 0, this.millis);
            context.assertClosed();
        }
        return context.texts;
    }

    private static void press(ScreenRoot root, int key, int modifiers){
        root.keyPressed(new KeyInput(key, 0, modifiers));
    }

    private static ConfigScreenPage page(ScreenRoot root){
        return (ConfigScreenPage)root.getBase();
    }

    @SuppressWarnings("unchecked")
    private static ValueEdit<Integer> edit(ScreenRoot root, ConfigValue<Integer> value){
        return page(root).getSession().getEdit((ValueImpl<Integer,?>)value);
    }

    private void changeRadius(int from, int to){
        this.changeRadius(false, from, to);
    }

    @SuppressWarnings("unchecked")
    private void changeRadius(boolean world, Integer from, Integer to){
        ValueImpl<Integer,?> value = (ValueImpl<Integer,?>)this.radius;
        RemoteEditing.handleRequest(new RemoteActor(new UUID(0, 2), "Steve"), RemoteProtocol.writeRequest(new RemoteProtocol.Request(1, "testmod", List.of(
            new RemoteProtocol.Edit("testmod-common", "radius", world, true, from == null ? null : RemoteEditing.encode(value, from),
                to == null ? null : RemoteEditing.encode(value, to))
        ))));
        if(to != null)
            assertEquals(to, this.radius.get());
    }

    @Test
    public void staysAsItIsWhileTheServerAnswers(){
        ScreenRoot root = this.open();
        ConfigScreenPage before = page(root);
        press(root, Keys.F, Keys.MOD_CONTROL);
        root.charTyped(new CharInput('r', 0));
        edit(root, this.zoom).setValue(3);
        assertNotEquals(Editability.EDITABLE, edit(root, this.radius).getEditability());
        this.render(root);
        assertSame(before, page(root));

        this.platform.answer(this.platform.remoteRequests.getFirst());
        this.render(root);
        assertNotSame(before, page(root));
        assertEquals(Editability.EDITABLE, edit(root, this.radius).getEditability());
        assertEquals(3, edit(root, this.zoom).getValue());
        // Still typing in the search field
        root.charTyped(new CharInput('a', 0));
        assertTrue(this.render(root).contains("ra"));
        root.removed();
    }

    @Test
    public void readOnlyWithoutPermission(){
        this.platform.answersRemoteRequests = true;
        this.platform.editors = (player, modid) -> false;
        ScreenRoot root = this.open();
        ConfigScreenPage before = page(root);
        assertFalse(this.render(root).contains(NOTE));
        assertSame(before, page(root));
        root.removed();

        this.platform.serverHasRemoteEditing = false;
        root = this.open();
        assertFalse(this.render(root).contains(NOTE));
        root.removed();
    }

    @Test
    @SuppressWarnings("unchecked")
    public void saysWhetherTheServerSentAValue(){
        this.platform.serverHasRemoteEditing = false;
        ScreenRoot root = this.open();
        assertEquals(Editability.REMOTE, edit(root, this.radius).getEditability());
        assertEquals("The server didn't send this value", RowText.setByServer(edit(root, this.radius)).getText());
        ((ValueImpl<Integer,?>)this.radius).setLayer(ValueLayer.SERVER, 4);
        assertEquals("Set by the server", RowText.setByServer(edit(root, this.radius)).getText());
        root.removed();
    }

    @Test
    public void saysWhereTheServerTabSaves(){
        this.platform.answersRemoteRequests = true;
        ScreenRoot root = this.open();
        assertFalse(this.render(root).contains(NOTE), "the Client tab");
        press(root, Keys.TAB, Keys.MOD_CONTROL);
        assertTrue(this.render(root).contains(NOTE), "the Server tab");
        root.removed();
    }

    @Test
    public void conflictsAskWhichValueToKeep(){
        this.platform.answersRemoteRequests = true;
        for(boolean mine : new boolean[]{false, true}){
            int before = this.radius.get();
            ScreenRoot root = this.open();
            this.render(root);
            edit(root, this.radius).setValue(6);
            this.changeRadius(before, before + 1);
            press(root, 'S', Keys.MOD_CONTROL);
            assertTrue(this.render(root).contains("Changed by someone else"));
            assertEquals(1, root.getLayers().size());
            // From Cancel to the other buttons
            for(int i = 0; i < (mine ? 2 : 1); i++)
                press(root, Keys.TAB, 0);
            press(root, Keys.ENTER, 0);
            this.render(root);
            assertTrue(root.getLayers().isEmpty());
            assertEquals(mine ? 6 : before + 1, this.radius.get());
            assertEquals(mine ? 6 : before + 1, edit(root, this.radius).getValue());
            assertFalse(page(root).getSession().hasChanges());
            root.removed();
        }
    }

    @Test
    public void aWorldValueSomeoneElseAddedAsksToo(){
        this.platform.answersRemoteRequests = true;
        this.platform.dedicatedServer = true;
        ConfigManager.onServerStarting(this.gameDirectory.resolve("world"));
        for(boolean mine : new boolean[]{false, true}){
            ScreenRoot root = this.open();
            this.render(root);
            assertFalse(edit(root, this.radius).isWorld());
            edit(root, this.radius).setValue(6);
            this.changeRadius(true, null, 4);
            press(root, 'S', Keys.MOD_CONTROL);
            assertTrue(this.render(root).contains("Changed by someone else"));
            for(int i = 0; i < (mine ? 2 : 1); i++)
                press(root, Keys.TAB, 0);
            press(root, Keys.ENTER, 0);
            this.render(root);
            assertTrue(root.getLayers().isEmpty());
            assertEquals(mine ? 6 : 4, this.radius.get());
            assertTrue(edit(root, this.radius).isWorld());
            assertEquals(mine ? 6 : 4, edit(root, this.radius).getValue());
            assertFalse(page(root).getSession().hasChanges());
            this.changeRadius(true, mine ? 6 : 4, null);
            root.removed();
        }
    }

    @Test
    public void failedSavesKeepTheScreenOpen(){
        this.platform.answersRemoteRequests = true;
        ScreenRoot root = this.open();
        this.render(root);
        edit(root, this.radius).setValue(5);
        this.platform.editors = (player, modid) -> false;
        press(root, 'S', Keys.MOD_CONTROL);
        assertTrue(this.render(root).contains("Not saved on the server"));
        press(root, Keys.ESCAPE, 0);
        this.render(root);
        assertTrue(root.getLayers().isEmpty());
        assertEquals(5, edit(root, this.radius).getValue());
        assertEquals(List.of(), this.screenPlatform.closed);
        root.removed();
    }

    @Test
    public void closesOnceTheRunningSaveIsDone(){
        this.platform.answersRemoteRequests = true;
        ScreenRoot root = this.open();
        this.render(root);
        this.platform.answersRemoteRequests = false;
        this.platform.remoteRequests.clear();
        edit(root, this.radius).setValue(5);
        press(root, 'S', Keys.MOD_CONTROL);
        press(root, Keys.ESCAPE, 0);
        this.render(root);
        assertEquals(List.of(), this.screenPlatform.closed);
        this.platform.answer(this.platform.remoteRequests.getFirst());
        this.render(root);
        assertEquals(List.of(root), this.screenPlatform.closed);
        assertEquals(5, this.radius.get());
        root.removed();
    }

    private static Widget focusValueField(ScreenRoot root){
        for(int i = 0; i < 60; i++){
            press(root, Keys.TAB, 0);
            if(root.getFocus() instanceof Stepper){
                // Starts typing the number
                press(root, Keys.ENTER, 0);
                assertInstanceOf(TextField.class, root.getFocus());
                return root.getFocus();
            }
        }
        return fail("No number in the list");
    }

    @Test
    public void theServersValuesWaitForTypingAndDragging(){
        ScreenRoot root = this.open();
        this.render(root);
        ConfigScreenPage before = page(root);
        Widget field = focusValueField(root);
        press(root, 'A', Keys.MOD_CONTROL);
        root.charTyped(new CharInput('7', 0));
        this.platform.answer(this.platform.remoteRequests.getFirst());
        this.render(root);
        assertSame(before, page(root));
        assertSame(field, root.getFocus());

        Rect bounds = field.getBounds();
        assertTrue(root.mouseClicked(new MouseInput(bounds.x() + bounds.width() / 2d, bounds.y() + bounds.height() / 2d, 0, 0), false));
        root.setFocus(null);
        this.render(root);
        assertSame(before, page(root));
        root.mouseReleased(new MouseInput(0, 0, 0, 0));
        this.render(root);
        assertNotSame(before, page(root));
        assertEquals(7, edit(root, this.zoom).getValue());
        page(root).getSession().undo();
        assertEquals(1, edit(root, this.zoom).getValue());
        root.removed();
    }
}
