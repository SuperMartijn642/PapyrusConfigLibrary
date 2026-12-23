package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.core.screen.WorldState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ExitGroupingTest {

    @Test
    public void nothingWhenTheOptionIsOff(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of("a"), List.of("b"), WorldState.SINGLEPLAYER, false);
        assertTrue(grouping.isEmpty());
        assertFalse(grouping.offerQuitToTitle());
    }

    @Test
    public void singleplayerListsBothGroupsAndOffersQuit(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of("a"), List.of("b", "c"), WorldState.SINGLEPLAYER, true);
        assertEquals(List.of("a"), grouping.restart());
        assertEquals(List.of("b", "c"), grouping.rejoin());
        assertTrue(grouping.offerQuitToTitle());
    }

    @Test
    public void remoteListsRejoinWithoutQuit(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of(), List.of("b"), WorldState.REMOTE, true);
        assertEquals(List.of("b"), grouping.rejoin());
        assertFalse(grouping.offerQuitToTitle());
        assertFalse(grouping.isEmpty());
    }

    @Test
    public void mainMenuLeavesRejoinOut(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of(), List.of("b"), WorldState.NONE, true);
        assertTrue(grouping.isEmpty());

        grouping = ExitGrouping.of(List.of("a"), List.of("b"), WorldState.NONE, true);
        assertEquals(List.of("a"), grouping.restart());
        assertEquals(List.of(), grouping.rejoin());
        assertFalse(grouping.offerQuitToTitle());
    }

    @Test
    public void restartOnlyNeedsNoQuit(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of("a"), List.of(), WorldState.SINGLEPLAYER, true);
        assertFalse(grouping.offerQuitToTitle());
        assertFalse(grouping.isEmpty());
    }

    @Test
    public void serverRestartIsListedApart(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of(), List.of(), List.of("c"), WorldState.REMOTE, true);
        assertEquals(List.of("c"), grouping.serverRestart());
        assertFalse(grouping.isEmpty());
        assertFalse(grouping.offerQuitToTitle());
        assertTrue(ExitGrouping.of(List.of(), List.of(), List.of("c"), WorldState.REMOTE, false).isEmpty());
    }

    @Test
    public void duplicatesAreDropped(){
        ExitGrouping<String> grouping = ExitGrouping.of(List.of("a", "a"), List.of("a", "b", "b"), WorldState.SINGLEPLAYER, true);
        assertEquals(List.of("a"), grouping.restart());
        assertEquals(List.of("b"), grouping.rejoin());
    }
}
