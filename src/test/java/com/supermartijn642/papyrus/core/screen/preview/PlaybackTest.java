package com.supermartijn642.papyrus.core.screen.preview;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PlaybackTest {

    private static Playback playback(long length){
        Playback playback = new Playback();
        playback.setLength(length);
        playback.update(0);
        return playback;
    }

    @Test
    public void restsAtTheEndAndStartsAgain(){
        Playback playback = playback(1000);
        playback.update(400);
        assertEquals(400, playback.getTime());
        assertEquals(0.4f, playback.getProgress());
        playback.update(1000 + Playback.HOLD_MILLIS / 2);
        assertEquals(1000, playback.getTime());
        assertEquals(1, playback.getProgress());
        playback.update(1000 + Playback.HOLD_MILLIS + 100);
        assertEquals(100, playback.getTime());
    }

    @Test
    public void standsWhilePausedOrHeld(){
        Playback playback = playback(1000);
        playback.update(300);
        playback.toggle();
        playback.update(800);
        assertEquals(300, playback.getTime());
        playback.toggle();
        playback.hold();
        playback.seek(600);
        playback.update(900);
        assertEquals(600, playback.getTime());
        playback.release();
        playback.update(1000);
        assertEquals(700, playback.getTime());
    }

    @Test
    public void seekingStaysWithinTheLengthAndPlayingFromTheEndStartsOver(){
        Playback playback = playback(1000);
        playback.toggle();
        playback.seek(5000);
        assertEquals(1000, playback.getTime());
        playback.toggle();
        assertEquals(0, playback.getTime());
        playback.seek(-50);
        assertEquals(0, playback.getTime());
    }

    @Test
    public void standsAtTheStillMomentWithoutAnimationsUntilThePlayerTakesOver(){
        Playback playback = playback(1000);
        playback.follow(true, 650);
        assertTrue(playback.isPaused());
        assertEquals(650, playback.getTime());
        playback.update(500);
        assertEquals(650, playback.getTime());
        // Turning animations on plays from the start
        playback.follow(false, 650);
        assertFalse(playback.isPaused());
        assertEquals(0, playback.getTime());
        // Once the player did something, the setting no longer changes it
        playback.seek(200);
        playback.follow(true, 650);
        assertFalse(playback.isPaused());
        assertEquals(200, playback.getTime());
    }

    @Test
    public void aPausedAnimationStaysWhereItIsWhenShownAgain(){
        Playback playback = playback(1000);
        playback.update(500);
        playback.restart();
        assertEquals(0, playback.getTime());
        playback.seek(400);
        playback.toggle();
        playback.restart();
        assertEquals(400, playback.getTime());
    }

    @Test
    public void aShorterLengthKeepsItWithinTheAnimation(){
        Playback playback = playback(1000);
        playback.update(800);
        playback.setLength(500);
        assertEquals(500, playback.getTime());
        playback.setLength(0);
        assertEquals(1, playback.getLength());
    }
}
