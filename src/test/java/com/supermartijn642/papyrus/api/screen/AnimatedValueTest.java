package com.supermartijn642.papyrus.api.screen;

import com.supermartijn642.papyrus.core.screen.root.ScreenClock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class AnimatedValueTest {

    private static ScreenClock clock(AnimationMode mode, long millis){
        ScreenClock clock = new ScreenClock();
        clock.setMode(mode);
        clock.update(0, millis);
        return clock;
    }

    @Test
    public void startsAtTheInitialValue(){
        AnimatedValue value = new AnimatedValue(3, 100, false);
        ScreenClock clock = clock(AnimationMode.ON, 0);
        assertEquals(3, value.get(clock));
        assertEquals(3, value.getTarget());
        assertFalse(value.isMoving(clock));
    }

    @Test
    public void easesOutWhenAnimationsAreOn(){
        AnimatedValue value = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.ON, 1000);
        value.set(10, clock);
        assertEquals(0, value.get(clock), 0.0001);
        assertTrue(value.isMoving(clock));
        clock.update(0, 1050);
        assertEquals(8.75f, value.get(clock), 0.0001);
        assertTrue(value.isMoving(clock));
        clock.update(0, 1100);
        assertEquals(10, value.get(clock), 0.0001);
        assertFalse(value.isMoving(clock));
        clock.update(0, 5000);
        assertEquals(10, value.get(clock), 0.0001);
    }

    @Test
    public void jumpsWhenAnimationsAreOff(){
        AnimatedValue value = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.OFF, 1000);
        value.set(10, clock);
        assertEquals(10, value.get(clock));
        assertFalse(value.isMoving(clock));
    }

    @Test
    public void jumpsFadesToo(){
        AnimatedValue fade = new AnimatedValue(0, 100, true);
        ScreenClock clock = clock(AnimationMode.OFF, 1000);
        fade.set(1, clock);
        assertEquals(1, fade.get(clock));
        assertFalse(fade.isMoving(clock));
    }

    @Test
    public void reducedAnimationsJumpMovement(){
        AnimatedValue movement = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.REDUCED, 1000);
        movement.set(10, clock);
        assertEquals(10, movement.get(clock));
        assertFalse(movement.isMoving(clock));
    }

    @Test
    public void reducedAnimationsStillPlayFades(){
        AnimatedValue fade = new AnimatedValue(0, 100, true);
        ScreenClock clock = clock(AnimationMode.REDUCED, 1000);
        fade.set(1, clock);
        assertEquals(0, fade.get(clock), 0.0001);
        assertTrue(fade.isMoving(clock));
        clock.update(0, 1050);
        assertEquals(0.875f, fade.get(clock), 0.0001);
        clock.update(0, 1100);
        assertEquals(1, fade.get(clock), 0.0001);
        assertFalse(fade.isMoving(clock));
    }

    @Test
    public void jumpsWhenTheDurationIsZero(){
        AnimatedValue value = new AnimatedValue(0, 0, false);
        ScreenClock clock = clock(AnimationMode.ON, 1000);
        value.set(10, clock);
        assertEquals(10, value.get(clock));
        assertFalse(value.isMoving(clock));
    }

    @Test
    public void changingTheTargetStartsFromTheCurrentValue(){
        AnimatedValue value = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.ON, 1000);
        value.set(10, clock);
        clock.update(0, 1050);
        value.set(0, clock);
        assertEquals(8.75f, value.get(clock), 0.0001);
        clock.update(0, 1100);
        float expected = 8.75f - 8.75f * 0.875f;
        assertEquals(expected, value.get(clock), 0.0001);
        clock.update(0, 1150);
        assertEquals(0, value.get(clock), 0.0001);
    }

    @Test
    public void settingTheSameTargetDoesNotRestart(){
        AnimatedValue value = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.ON, 1000);
        value.set(10, clock);
        clock.update(0, 1050);
        value.set(10, clock);
        assertEquals(8.75f, value.get(clock), 0.0001);
    }

    @Test
    public void followsTheModeWhileMoving(){
        AnimatedValue value = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.ON, 1000);
        value.set(10, clock);
        clock.update(0, 1010);
        clock.setMode(AnimationMode.OFF);
        assertEquals(10, value.get(clock));
        assertFalse(value.isMoving(clock));
    }

    @Test
    public void jumpMovesWithoutAnimation(){
        AnimatedValue value = new AnimatedValue(0, 100, false);
        ScreenClock clock = clock(AnimationMode.ON, 1000);
        value.set(10, clock);
        value.jump(4);
        assertEquals(4, value.get(clock));
        assertEquals(4, value.getTarget());
        assertFalse(value.isMoving(clock));
    }
}
