package com.supermartijn642.papyrus.api.value;

/**
 * The unit a duration value is given in to the mod.
 */
public enum DurationUnit {

    /**
     * Game ticks, 20 per second.
     */
    TICKS(50),
    MILLISECONDS(1);

    private final long milliseconds;

    DurationUnit(long milliseconds){
        this.milliseconds = milliseconds;
    }

    /**
     * How many milliseconds one unit lasts.
     */
    public long getMilliseconds(){
        return this.milliseconds;
    }
}
