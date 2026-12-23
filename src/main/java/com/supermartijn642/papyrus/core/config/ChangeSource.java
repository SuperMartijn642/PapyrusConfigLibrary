package com.supermartijn642.papyrus.core.config;

import com.supermartijn642.papyrus.api.ChangeCause;

/**
 * Where a batch of changes comes from: for the log, the cause given to config listeners, and whether synced changes
 * are sent to players.
 */
public enum ChangeSource {
    FILE(ChangeCause.FILE, true),
    SCREEN(ChangeCause.SCREEN, true),
    REMOTE(ChangeCause.REMOTE, true),
    COMMAND(ChangeCause.COMMAND, true),
    CODE(ChangeCause.CODE, true),
    SYNC(ChangeCause.SERVER, false),
    WORLD(ChangeCause.WORLD, true),
    CONNECTION(ChangeCause.WORLD, false);

    private final ChangeCause cause;
    private final boolean sendsSync;

    ChangeSource(ChangeCause cause, boolean sendsSync){
        this.cause = cause;
        this.sendsSync = sendsSync;
    }

    public ChangeCause getCause(){
        return this.cause;
    }

    /**
     * Whether changed synced values are sent to players. False for changes that came from the server or from joining
     * or leaving it.
     */
    public boolean sendsSync(){
        return this.sendsSync;
    }
}
