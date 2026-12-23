package com.supermartijn642.papyrus.core.screen.widget;

import com.supermartijn642.papyrus.api.screen.AnimationMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScrollStateTest {

    private static ScrollState state(double maximum){
        ScrollState state = new ScrollState();
        state.setMaximum(maximum);
        return state;
    }

    @Test
    void positionStaysWithinTheRange(){
        ScrollState state = state(100);
        state.jumpTo(150);
        assertEquals(100, state.getTarget());
        assertEquals(100, state.getPosition(0));
        state.jumpTo(-5);
        assertEquals(0, state.getTarget());
        state.scrollBy(500, 0, AnimationMode.OFF);
        assertEquals(100, state.getTarget());
        state.scrollBy(-500, 0, AnimationMode.OFF);
        assertEquals(0, state.getTarget());
    }

    @Test
    void negativeMaximumMeansNoScrolling(){
        ScrollState state = state(-20);
        assertEquals(0, state.getMaximum());
        state.scrollBy(30, 0, AnimationMode.ON);
        assertEquals(0, state.getPosition(1000));
    }

    @Test
    void shrinkingTheMaximumPullsTheTargetIn(){
        ScrollState state = state(100);
        state.jumpTo(80);
        state.setMaximum(50);
        assertEquals(50, state.getTarget());
        assertEquals(50, state.getPosition(0));
    }

    @Test
    void jumpsWithAnimationsOff(){
        ScrollState state = state(100);
        state.scrollBy(30, 1000, AnimationMode.OFF);
        assertEquals(30, state.getPosition(1000));
        assertFalse(state.isMoving(1000));
    }

    @Test
    void jumpsWithReducedAnimations(){
        ScrollState state = state(100);
        state.scrollBy(30, 1000, AnimationMode.REDUCED);
        assertEquals(30, state.getPosition(1000), "reduced animations keep only fades");
        assertFalse(state.isMoving(1000));
    }

    @Test
    void glidesWithAnimationsOn(){
        ScrollState state = state(100);
        state.scrollBy(30, 1000, AnimationMode.ON);
        assertEquals(30, state.getTarget());
        assertEquals(0, state.getPosition(1000));
        assertTrue(state.isMoving(1075));
        double middle = state.getPosition(1075);
        assertTrue(middle > 0 && middle < 30, "between the start and the target, was " + middle);
        assertTrue(middle > 15, "eased out, so more than half way after half the time, was " + middle);
        assertEquals(30, state.getPosition(1000 + ScrollState.GLIDE_MILLIS));
        assertFalse(state.isMoving(1000 + ScrollState.GLIDE_MILLIS));
        assertEquals(30, state.getPosition(5000));
    }

    @Test
    void glideNeverLeavesTheRange(){
        ScrollState state = state(100);
        state.jumpTo(100);
        state.scrollBy(500, 0, AnimationMode.ON);
        assertFalse(state.isMoving(10), "already at the end, nothing to glide");
        state.scrollBy(-60, 1000, AnimationMode.ON);
        for(long millis = 1000; millis <= 1200; millis += 10){
            double position = state.getPosition(millis);
            assertTrue(position >= 40 && position <= 100, "position " + position + " at " + millis);
        }
    }

    @Test
    void anotherScrollGlidesFromWhereTheFirstWas(){
        ScrollState state = state(100);
        state.scrollBy(40, 1000, AnimationMode.ON);
        double before = state.getPosition(1075);
        state.scrollBy(10, 1075, AnimationMode.ON);
        assertEquals(50, state.getTarget());
        assertEquals(before, state.getPosition(1075), 1e-9, "no jump when the scroll changes mid-glide");
        assertEquals(50, state.getPosition(1075 + ScrollState.GLIDE_MILLIS));
    }

    @Test
    void jumpToStopsAGlide(){
        ScrollState state = state(100);
        state.scrollBy(40, 1000, AnimationMode.ON);
        state.jumpTo(10);
        assertEquals(10, state.getPosition(1010));
        assertFalse(state.isMoving(1010));
    }

    @Test
    void ensureVisibleScrollsTheLeast(){
        ScrollState state = state(1000);
        state.ensureVisible(300, 320, 100, 0, AnimationMode.OFF);
        assertEquals(220, state.getTarget(), "a range below the view lines up with the bottom");
        state.ensureVisible(230, 250, 100, 0, AnimationMode.OFF);
        assertEquals(220, state.getTarget(), "a range in view doesn't scroll");
        state.ensureVisible(100, 120, 100, 0, AnimationMode.OFF);
        assertEquals(100, state.getTarget(), "a range above the view lines up with the top");
    }

    @Test
    void ensureVisibleAlignsATallRangeToItsTop(){
        ScrollState state = state(1000);
        state.ensureVisible(500, 700, 100, 0, AnimationMode.OFF);
        assertEquals(500, state.getTarget());
        state.ensureVisible(500, 700, 100, 0, AnimationMode.OFF);
        assertEquals(500, state.getTarget());
    }

    @Test
    void ensureVisibleGlidesWithAnimationsOn(){
        ScrollState state = state(1000);
        state.ensureVisible(300, 320, 100, 2000, AnimationMode.ON);
        assertEquals(220, state.getTarget());
        assertEquals(0, state.getPosition(2000));
        assertTrue(state.isMoving(2050));
        assertEquals(220, state.getPosition(2000 + ScrollState.GLIDE_MILLIS));
    }

    @Test
    void ensureVisibleStaysInTheRange(){
        ScrollState state = state(50);
        state.ensureVisible(300, 320, 100, 0, AnimationMode.OFF);
        assertEquals(50, state.getTarget());
    }
}
