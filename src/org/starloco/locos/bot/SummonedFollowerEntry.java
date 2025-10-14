package org.starloco.locos.bot;

/**
 * Stores the credentials and character linkage for a follower that can be
 * summoned on demand by a player.
 */
public record SummonedFollowerEntry(
        int id,
        int masterPlayerId,
        String accountName,
        String accountPassword,
        String characterName) {
}
