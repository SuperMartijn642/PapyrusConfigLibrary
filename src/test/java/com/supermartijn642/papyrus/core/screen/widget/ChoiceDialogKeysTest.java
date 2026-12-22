package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.editor.Choice;
import com.supermartijn642.papyrus.core.screen.editor.ChoiceDialog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The keys of a picker's search field: Up and Down move the list's highlight and Enter picks.
 */
class ChoiceDialogKeysTest {

    private final FakeScreenContext context = new FakeScreenContext();
    private final List<String> picked = new ArrayList<>();
    private final SelectionList<String> list = new SelectionList<>(List.of(
        new Choice<>("a", Message.literal("Apple"), null),
        new Choice<>("b", Message.literal("Banana"), null),
        new Choice<>("c", Message.literal("Cherry"), null)), this.picked::add);
    private final TextField field = ChoiceDialog.createFilterField(this.list);

    ChoiceDialogKeysTest(){
        this.list.attach(this.context);
        this.list.setBounds(new Rect(0, 30, 200, 60));
        this.field.attach(this.context);
        this.field.setBounds(new Rect(0, 0, 200, 20));
        this.field.responder(this.list::setFilter);
        this.field.submitListener(() -> ChoiceDialog.pickCurrent(this.list, this.picked::add));
        this.context.setFocus(this.field);
    }

    private boolean press(int key){
        return this.field.keyPressed(new KeyInput(key, 0, 0));
    }

    @Test
    void upAndDownReachTheList(){
        this.list.setHighlighted("a");
        assertTrue(this.press(Keys.DOWN));
        assertEquals("b", this.list.getHighlightedValue());
        assertTrue(this.press(Keys.DOWN));
        assertEquals("c", this.list.getHighlightedValue());
        assertTrue(this.press(Keys.UP));
        assertEquals("b", this.list.getHighlightedValue());
        assertTrue(this.press(Keys.PAGE_DOWN));
        assertEquals("c", this.list.getHighlightedValue());
        assertTrue(this.press(Keys.PAGE_UP));
        assertEquals("a", this.list.getHighlightedValue());
    }

    @Test
    void enterPicksTheHighlightedChoice(){
        this.list.setHighlighted("b");
        assertTrue(this.press(Keys.ENTER));
        assertEquals(List.of("b"), this.picked);
    }

    @Test
    void enterPicksTheOnlyMatch(){
        this.field.setText("cher");
        this.list.setFilter("cher");
        assertEquals(1, this.list.getShown().size());
        assertTrue(this.press(Keys.ENTER));
        assertEquals(List.of("c"), this.picked);
    }

    @Test
    void enterWithNothingToPickDoesNothing(){
        this.list.setFilter("zzz");
        assertTrue(this.press(Keys.ENTER));
        assertTrue(this.picked.isEmpty());
    }
}
