package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.core.config.FileLayer;

import java.util.List;

/**
 * What saving did, for the exit dialog.
 *
 * @param failedFiles   files that couldn't be written; their values didn't change
 * @param gameRestart   the saved values that apply after a game restart
 * @param rejoin        the saved values that apply after rejoining the world
 * @param serverRestart the values saved on the server the player is connected to that apply after it restarts
 * @param remoteProblem why that server didn't save its values; null when it did. Nothing else was saved then either, unless the
 *                      player may not edit the server's values at all
 */
public record SaveResult(List<FileLayer> failedFiles, List<ValueEdit<?>> gameRestart, List<ValueEdit<?>> rejoin, List<ValueEdit<?>> serverRestart,
                         RemoteProblem remoteProblem) {

    static SaveResult of(RemoteProblem remoteProblem){
        return new SaveResult(List.of(), List.of(), List.of(), List.of(), remoteProblem);
    }

    SaveResult withRemoteProblem(RemoteProblem remoteProblem){
        return new SaveResult(this.failedFiles, this.gameRestart, this.rejoin, this.serverRestart, remoteProblem);
    }

    public boolean isSuccess(){
        return this.failedFiles.isEmpty() && this.remoteProblem == null;
    }

    /**
     * Whether the exit dialog has something to say: a restart, of the game or the server, or rejoining is needed.
     */
    public boolean needsExitMessage(){
        return !this.gameRestart.isEmpty() || !this.rejoin.isEmpty() || !this.serverRestart.isEmpty();
    }
}
