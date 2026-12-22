package com.supermartijn642.papyrus.core.remote;

import java.util.UUID;

/**
 * Who changes a value on the server.
 *
 * @param player the player's id, or null for the console and other sources that aren't players
 * @param name   the name for the log and the notices
 */
public record RemoteActor(UUID player, String name) {
}
