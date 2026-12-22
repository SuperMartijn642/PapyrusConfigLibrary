package com.supermartijn642.papyrus.core.screen.model;

import com.supermartijn642.papyrus.core.remote.RemoteProtocol.Status;

import java.util.List;

/**
 * Why the server didn't save the edits.
 *
 * @param status      what went wrong; never {@link Status#OK}
 * @param conflicts   the values someone else changed meanwhile, for {@link Status#CONFLICT}
 * @param refused     the values the server didn't accept, for {@link Status#INVALID}
 * @param failedFiles the server's config files that couldn't be written, for {@link Status#FAILED}
 */
public record RemoteProblem(Status status, List<Conflict> conflicts, List<Refused> refused, List<String> failedFiles) {

    static RemoteProblem of(Status status){
        return new RemoteProblem(status, List.of(), List.of(), List.of());
    }

    /**
     * A value that changed on the server after the screen read it.
     *
     * @param world     whether the world's own value changed, which it can also have got while the edit is for the config file
     * @param changedBy who changed it, or null when the server doesn't know
     * @param current   the server's value now, as it sent it; null when its world has no value of its own anymore
     */
    public record Conflict(ValueEdit<?> edit, boolean world, String changedBy, byte[] current) {
    }

    /**
     * A value the server didn't accept, and why.
     */
    public record Refused(ValueEdit<?> edit, String reason) {
    }
}
