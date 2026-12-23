package com.supermartijn642.papyrus.api;

import java.util.List;

/**
 * What became of values a mod set with {@link ConfigValue#set}, {@link ConfigValue#reset} or a {@link ConfigEdit}.
 *
 * @param refusals    the values that can't be set, with why; empty when everything was set
 * @param corrections the values that were set to something else than asked for, because that wasn't valid
 */
public record EditResult(List<Refusal> refusals, List<Correction<?>> corrections) {

    public EditResult {
        refusals = List.copyOf(refusals);
        corrections = List.copyOf(corrections);
    }

    /**
     * Whether the values were set, some of them possibly corrected.
     */
    public boolean isAccepted(){
        return this.refusals.isEmpty();
    }

    /**
     * Whether a value was set to something else than asked for.
     */
    public boolean isCorrected(){
        return !this.corrections.isEmpty();
    }

    /**
     * The first problem to show the player: why a value was refused, else why one was corrected. Null when there is none.
     */
    public Message getMessage(){
        if(!this.refusals.isEmpty())
            return this.refusals.get(0).message();
        return this.corrections.isEmpty() ? null : this.corrections.get(0).message();
    }

    /**
     * A value that can't be set.
     *
     * @param message why, for the player
     */
    public record Refusal(ConfigValue<?> value, Reason reason, Message message) {
    }

    /**
     * A value that was set to the nearest valid one, such as the highest number of its range.
     *
     * @param requested what the mod asked for
     * @param used      what it was set to
     * @param message   what was wrong with the requested value, for the player
     */
    public record Correction<T>(ConfigValue<T> value, T requested, T used, Message message) {
    }

    /**
     * Why a value can't be set.
     */
    public enum Reason {

        /**
         * The value isn't valid and there is no nearest valid one.
         */
        INVALID,
        /**
         * The value doesn't go together with other values, by a check of the config.
         */
        CHECK_FAILED,
        /**
         * The player is on a server that decides the value.
         */
        SERVER_DECIDES,
        /**
         * The config file has mistakes or can't be read, so saving would lose what is in it.
         */
        FILE_UNREADABLE,
        /**
         * The value doesn't exist here: a client value on a dedicated server, or a value whose config isn't built.
         */
        NOT_AVAILABLE
    }
}
