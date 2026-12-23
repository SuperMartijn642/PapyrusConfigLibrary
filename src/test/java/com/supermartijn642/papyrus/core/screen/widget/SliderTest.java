package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.KeyInput;
import com.supermartijn642.papyrus.api.screen.Keys;
import com.supermartijn642.papyrus.api.screen.MouseInput;
import com.supermartijn642.papyrus.api.screen.Rect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SliderTest {

    private static final double EPSILON = 1e-9;

    private static KeyInput key(int key){
        return new KeyInput(key, 0, 0);
    }

    private static MouseInput mouse(double x, int button){
        return new MouseInput(x, 10, button, 0);
    }

    private static Slider slider(double min, double max, double step, double value, List<Double> changes){
        Slider slider = new Slider(min, max, step, value, changes::add, v -> Message.literal(Double.toString(v)));
        slider.attach(new FakeScreenContext());
        slider.setBounds(new Rect(0, 0, 108, 20));
        return slider;
    }

    @Test
    void fractionMapsOntoTheRange(){
        assertEquals(5, Slider.toValue(0.5, 0, 10, 0), EPSILON);
        assertEquals(0, Slider.toValue(0, 0, 10, 0), EPSILON);
        assertEquals(10, Slider.toValue(1, 0, 10, 0), EPSILON);
        assertEquals(-5, Slider.toValue(0.25, -10, 10, 0), EPSILON);
    }

    @Test
    void fractionIsClamped(){
        assertEquals(0, Slider.toValue(-3, 0, 10, 0), EPSILON);
        assertEquals(10, Slider.toValue(7, 0, 10, 0), EPSILON);
        assertEquals(0, Slider.toValue(Double.NaN, 0, 10, 0), EPSILON);
    }

    @Test
    void valuesSnapToTheStep(){
        assertEquals(6, Slider.toValue(0.55, 0, 10, 1), EPSILON);
        assertEquals(5, Slider.toValue(0.54, 0, 10, 1), EPSILON);
        assertEquals(0.3, Slider.toValue(0.3333, 0, 1, 0.1), EPSILON);
        assertEquals(5, Slider.toValue(0.5, 1, 10, 2), EPSILON, "steps count from the minimum");
        assertEquals(9, Slider.toValue(1, 1, 10, 2), EPSILON, "the last step stays inside the range");
    }

    @Test
    void endsHaveNoTrailingZeros(){
        assertEquals("2", Slider.withoutTrailingZeros("2.00"));
        assertEquals("0.1", Slider.withoutTrailingZeros("0.10"));
        assertEquals("-1.25", Slider.withoutTrailingZeros("-1.25"));
        assertEquals("100", Slider.withoutTrailingZeros("100"));
        assertEquals("1.50 s", Slider.withoutTrailingZeros("1.50 s"));
    }

    @Test
    void anEmptyRangeGivesTheMinimum(){
        assertEquals(3, Slider.toValue(0.7, 3, 3, 0), EPSILON);
        assertEquals(3, Slider.toValue(0.7, 3, 1, 1), EPSILON);
        assertEquals(0, Slider.toFraction(3, 3, 3), EPSILON);
    }

    @Test
    void valueMapsBackToAFraction(){
        assertEquals(0.5, Slider.toFraction(5, 0, 10), EPSILON);
        assertEquals(0, Slider.toFraction(-4, 0, 10), EPSILON);
        assertEquals(1, Slider.toFraction(40, 0, 10), EPSILON);
        assertEquals(0.25, Slider.toFraction(-5, -10, 10), EPSILON);
    }

    @Test
    void theStartValueIsClamped(){
        assertEquals(10, slider(0, 10, 1, 50, new ArrayList<>()).getValue(), EPSILON);
        assertEquals(0, slider(0, 10, 1, -50, new ArrayList<>()).getValue(), EPSILON);
    }

    @Test
    void setValueClampsWithoutTheListener(){
        List<Double> changes = new ArrayList<>();
        Slider slider = slider(0, 10, 1, 5, changes);
        slider.setValue(30);
        assertEquals(10, slider.getValue(), EPSILON);
        slider.setValue(2);
        assertEquals(2, slider.getValue(), EPSILON);
        assertTrue(changes.isEmpty());
    }

    @Test
    void arrowKeysMoveOneStep(){
        List<Double> changes = new ArrayList<>();
        Slider slider = slider(0, 10, 1, 5, changes);
        slider.setFocused(true);
        assertTrue(slider.keyPressed(key(Keys.RIGHT)));
        assertTrue(slider.keyPressed(key(Keys.RIGHT)));
        assertTrue(slider.keyPressed(key(Keys.LEFT)));
        assertEquals(6, slider.getValue(), EPSILON);
        assertEquals(List.of(6.0, 7.0, 6.0), changes);
    }

    @Test
    void withoutAStepArrowKeysMoveOnePercent(){
        Slider slider = slider(0, 100, 0, 50, new ArrayList<>());
        slider.setFocused(true);
        slider.keyPressed(key(Keys.RIGHT));
        assertEquals(51, slider.getValue(), EPSILON);
    }

    @Test
    void pageKeysMoveTenSteps(){
        Slider slider = slider(0, 100, 1, 50, new ArrayList<>());
        slider.setFocused(true);
        slider.keyPressed(key(Keys.PAGE_DOWN));
        assertEquals(40, slider.getValue(), EPSILON);
        slider.keyPressed(key(Keys.PAGE_UP));
        slider.keyPressed(key(Keys.PAGE_UP));
        assertEquals(60, slider.getValue(), EPSILON);
    }

    @Test
    void homeAndEndJumpToTheEnds(){
        Slider slider = slider(-5, 5, 1, 0, new ArrayList<>());
        slider.setFocused(true);
        slider.keyPressed(key(Keys.END));
        assertEquals(5, slider.getValue(), EPSILON);
        slider.keyPressed(key(Keys.HOME));
        assertEquals(-5, slider.getValue(), EPSILON);
    }

    @Test
    void theListenerOnlyHearsRealChanges(){
        List<Double> changes = new ArrayList<>();
        Slider slider = slider(0, 10, 1, 10, changes);
        slider.setFocused(true);
        assertTrue(slider.keyPressed(key(Keys.RIGHT)), "the key is still used at the end");
        assertTrue(changes.isEmpty());
    }

    @Test
    void keysNeedFocusAndAnEnabledSlider(){
        List<Double> changes = new ArrayList<>();
        Slider slider = slider(0, 10, 1, 5, changes);
        assertFalse(slider.keyPressed(key(Keys.RIGHT)), "not focused");
        slider.setFocused(true);
        slider.setEnabled(false);
        assertFalse(slider.keyPressed(key(Keys.RIGHT)), "disabled");
        slider.setEnabled(true);
        assertFalse(slider.keyPressed(key(Keys.TAB)), "other keys are left alone");
        assertTrue(changes.isEmpty());
    }

    @Test
    void clickingSetsTheValueAndFocuses(){
        List<Double> changes = new ArrayList<>();
        FakeScreenContext context = new FakeScreenContext();
        Slider slider = new Slider(0, 10, 0, 0, changes::add, v -> Message.literal("v"));
        slider.attach(context);
        slider.setBounds(new Rect(0, 0, 108, 20));
        // The value text takes 48 of the 108 pixels, the knob's middle moves from 4 to 56
        assertTrue(slider.mouseClicked(mouse(30,Keys.MOUSE_LEFT), false));
        assertEquals(5, slider.getValue(), EPSILON);
        assertSame(slider, context.focus);
        assertEquals(List.of(5.0), changes);
    }

    @Test
    void clickingTheValueAsksForTyping(){
        List<Double> changes = new ArrayList<>();
        List<String> edits = new ArrayList<>();
        Slider slider = slider(0, 10, 0, 5, changes);
        slider.editListener(() -> edits.add("edit"));
        assertTrue(slider.mouseClicked(mouse(90, Keys.MOUSE_LEFT), false));
        assertEquals(List.of("edit"), edits);
        assertTrue(changes.isEmpty());
    }

    @Test
    void draggingFollowsTheMouseAndReportsTheDrag(){
        List<Boolean> drags = new ArrayList<>();
        Slider slider = slider(0, 10, 0, 0, new ArrayList<>());
        slider.dragListener(drags::add);
        slider.mouseClicked(mouse(4, Keys.MOUSE_LEFT), false);
        assertEquals(0, slider.getValue(), EPSILON);
        assertTrue(slider.mouseDragged(mouse(60, Keys.MOUSE_LEFT), 56, 0));
        assertEquals(10, slider.getValue(), EPSILON);
        assertTrue(slider.mouseDragged(mouse(500, Keys.MOUSE_LEFT), 100, 0));
        assertEquals(10, slider.getValue(), EPSILON, "past the end stays at the end");
        assertTrue(slider.mouseDragged(mouse(-50, Keys.MOUSE_LEFT), 100, 0));
        assertEquals(0, slider.getValue(), EPSILON);
        assertEquals(List.of(true), drags);
        assertTrue(slider.mouseReleased(mouse(0, Keys.MOUSE_LEFT)));
        assertEquals(List.of(true, false), drags);
        assertFalse(slider.mouseDragged(mouse(54, Keys.MOUSE_LEFT), 10, 0), "no drag after release");
        assertFalse(slider.mouseReleased(mouse(0, Keys.MOUSE_LEFT)));
    }

    @Test
    void otherButtonsAndOutsideClicksDoNothing(){
        List<Double> changes = new ArrayList<>();
        List<Boolean> drags = new ArrayList<>();
        Slider slider = slider(0, 10, 0, 0, changes);
        slider.dragListener(drags::add);
        assertFalse(slider.mouseClicked(mouse(54, Keys.MOUSE_RIGHT), false));
        assertFalse(slider.mouseClicked(mouse(500, Keys.MOUSE_LEFT), false));
        assertTrue(changes.isEmpty());
        assertTrue(drags.isEmpty());
    }

    @Test
    void aDisabledSliderConsumesClicksButStaysPut(){
        List<Double> changes = new ArrayList<>();
        Slider slider = slider(0, 10, 0, 0, changes);
        slider.setEnabled(false);
        assertTrue(slider.mouseClicked(mouse(54, Keys.MOUSE_LEFT), false));
        assertEquals(0, slider.getValue(), EPSILON);
        assertTrue(changes.isEmpty());
    }

    @Test
    void detachingMidDragEndsTheDrag(){
        List<Boolean> drags = new ArrayList<>();
        Slider slider = slider(0, 10, 0, 0, new ArrayList<>());
        slider.dragListener(drags::add);
        slider.mouseClicked(mouse(54, Keys.MOUSE_LEFT), false);
        slider.detach();
        assertEquals(List.of(true, false), drags);
    }
}
