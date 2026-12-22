package com.supermartijn642.papyrus.core.screen.page;

import com.supermartijn642.papyrus.core.screen.WorldState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What the exit dialog after a save lists: the saved values that apply after a restart, those that apply after
 * rejoining and those that apply after a restart of the server the player is connected to, and whether it offers "Save and quit to title".
 * <ul>
 *     <li>nothing when the {@code exitMessage} option is off;</li>
 *     <li>rejoin values only while a world is loaded: from the main menu they apply when the next world loads;</li>
 *     <li>a value in both groups only under restart;</li>
 *     <li>"Save and quit to title" only in singleplayer with rejoin values.</li>
 * </ul>
 */
public record ExitGrouping<T>(List<T> restart, List<T> rejoin, List<T> serverRestart, boolean offerQuitToTitle) {

    public static <T> ExitGrouping<T> of(List<? extends T> restart, List<? extends T> rejoin, WorldState worldState, boolean exitMessage){
        return of(restart, rejoin, List.of(), worldState, exitMessage);
    }

    public static <T> ExitGrouping<T> of(List<? extends T> restart, List<? extends T> rejoin, List<? extends T> serverRestart, WorldState worldState, boolean exitMessage){
        if(!exitMessage)
            return new ExitGrouping<>(List.of(), List.of(), List.of(), false);
        Set<T> restartSet = new LinkedHashSet<>(restart);
        List<T> rejoinList = new ArrayList<>();
        if(worldState != WorldState.NONE){
            for(T value : new LinkedHashSet<>(rejoin)){
                if(!restartSet.contains(value))
                    rejoinList.add(value);
            }
        }
        boolean quit = worldState == WorldState.SINGLEPLAYER && !rejoinList.isEmpty();
        return new ExitGrouping<>(List.copyOf(restartSet), List.copyOf(rejoinList), List.copyOf(serverRestart), quit);
    }

    /**
     * Whether there is nothing to tell, so no dialog opens.
     */
    public boolean isEmpty(){
        return this.restart.isEmpty() && this.rejoin.isEmpty() && this.serverRestart.isEmpty();
    }
}
