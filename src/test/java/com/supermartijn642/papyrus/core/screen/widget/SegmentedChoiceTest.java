package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SegmentedChoiceTest {

    private final List<String> changes = new ArrayList<>();
    private FakeScreenContext context;

    @BeforeEach
    public void setUp(){
        this.context = new FakeScreenContext();
    }

    private SegmentedChoice<String> create(int width){
        SegmentedChoice<String> choice = new SegmentedChoice<>(List.of("A", "BB", "CCC"), Message::literal, "A", this.changes::add);
        choice.attach(this.context);
        choice.setBounds(new Rect(0, 0, width, 16));
        return choice;
    }

    private static KeyInput key(int key){
        return new KeyInput(key, 0, 0);
    }

    private static MouseInput click(int x){
        return new MouseInput(x, 8, Keys.MOUSE_LEFT, 0);
    }

    @Test
    public void thePreferredWidthIsThatOfAllOptions(){
        assertEquals(72, this.create(100).getPreferredWidth());
    }

    @Test
    public void leftAndRightStopAtTheEndsAndActivateWraps(){
        SegmentedChoice<String> choice = this.create(72);
        this.context.setFocus(choice);
        choice.keyPressed(key(Keys.LEFT));
        assertEquals("A", choice.getValue());
        assertTrue(this.changes.isEmpty());
        choice.keyPressed(key(Keys.RIGHT));
        choice.keyPressed(key(Keys.RIGHT));
        choice.keyPressed(key(Keys.RIGHT));
        assertEquals("CCC", choice.getValue());
        choice.keyPressed(key(Keys.ENTER));
        assertEquals("A", choice.getValue());
        assertEquals(List.of("BB", "CCC", "A"), this.changes);
        assertEquals(3, this.context.narrated.size());
    }

    @Test
    public void optionsSitAtTheRightAndAClickPicksOne(){
        SegmentedChoice<String> choice = this.create(100);
        assertTrue(!choice.mouseClicked(click(10), false));
        assertTrue(choice.mouseClicked(click(80), false));
        assertEquals("CCC", choice.getValue());
        assertEquals(List.of("CCC"), this.changes);
    }

    @Test
    public void optionsShrinkWhenTheyDoNotFit(){
        SegmentedChoice<String> choice = this.create(36);
        assertTrue(choice.mouseClicked(click(15), false));
        assertEquals("BB", choice.getValue());
    }

    @Test
    public void settingTheValueDoesNotCallTheListener(){
        SegmentedChoice<String> choice = this.create(72);
        choice.setValue("BB");
        assertEquals("BB", choice.getValue());
        assertTrue(this.changes.isEmpty());
    }
}
