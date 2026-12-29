package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.ContainerWidget;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Layouts;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.core.screen.FakeDrawContext;
import com.supermartijn642.papyrus.core.screen.FakeScreenPlatform;
import com.supermartijn642.papyrus.core.screen.root.ScreenRoot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class CycleButtonTest {

    private final FakeScreenPlatform platform = new FakeScreenPlatform();
    private long millis = 1000;

    private void render(ScreenRoot root, int mouseX, int mouseY){
        this.millis += 50;
        root.render(new FakeDrawContext(this.platform.getText(), root.getClock(), 200, 100), mouseX, mouseY, 0, this.millis);
    }

    private static void press(ScreenRoot root, int key){
        root.keyPressed(new KeyInput(key, 0, 0));
    }

    @Test
    public void theListOpensNextToAButtonInAScrolledPanel(){
        ContainerWidget content = new ContainerWidget(Layouts.column(0));
        CycleButton<String> button = null;
        for(int i = 0; i < 20; i++){
            CycleButton<String> added = new CycleButton<>(List.of(new Choice<>("a", Message.literal("A")), new Choice<>("b", Message.literal("B")),
                new Choice<>("c", Message.literal("C"))), "a", value -> {
            });
            content.add(added);
            if(i == 10)
                button = added;
        }
        ScrollPanel panel = new ScrollPanel(content);
        ScreenRoot root = new ScreenRoot(this.platform, Message.literal("Test"), panel);
        root.init(200, 100);
        int scrolled = button.getBounds().y() - 10;
        panel.getScroll().jumpTo(scrolled);
        Rect onScreen = root.getBoundsOnScreen(button);
        assertEquals(10, onScreen.y());
        assertEquals(button.getBounds().height(), onScreen.height());

        MouseInput open = new MouseInput(onScreen.x() + onScreen.width() / 2, onScreen.y() + 5, Keys.MOUSE_LEFT, 0);
        root.mouseClicked(open, false);
        root.mouseReleased(open);
        assertEquals(1, root.getLayers().size());
        this.render(root, 0, 0);
        // The list's second row, with the list just below the button
        MouseInput pick = new MouseInput(onScreen.right() - 10, onScreen.bottom() + 26, Keys.MOUSE_LEFT, 0);
        root.mouseClicked(pick, false);
        root.mouseReleased(pick);
        assertEquals("b", button.getValue());
        root.removed();
    }

    @Test
    public void aRestingMouseDoesntMoveTheListsHighlight(){
        CycleButton<String> button = new CycleButton<>(List.of(new Choice<>("a", Message.literal("A")), new Choice<>("b", Message.literal("B")),
            new Choice<>("c", Message.literal("C"))), "a", value -> {
        });
        ScreenRoot root = new ScreenRoot(this.platform, Message.literal("Test"), button);
        root.init(200, 100);
        press(root, Keys.TAB);

        // The list opens with its last row under the mouse
        press(root, Keys.ENTER);
        assertEquals(1, root.getLayers().size());
        this.render(root, 100, 85);
        this.render(root, 100, 85);
        press(root, Keys.ENTER);
        assertEquals("a", button.getValue());

        press(root, Keys.ENTER);
        this.render(root, 100, 85);
        this.render(root, 100, 86);
        press(root, Keys.ENTER);
        assertEquals("c", button.getValue());
        root.removed();
    }
}
