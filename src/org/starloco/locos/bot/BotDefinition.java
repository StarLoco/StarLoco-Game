package org.starloco.locos.bot;

/**
 * Database-backed configuration entry describing a player-controlled bot.
 */
public record BotDefinition(
        int id,
        boolean enabled,
        String accountName,
        String characterName,
        Integer spawnMapId,
        Integer spawnCellId,
        String aiProfile) {

    public String accountName() {
        return accountName == null ? "" : accountName.trim();
    }

    public String characterName() {
        return characterName == null ? "" : characterName.trim();
    }

    public String aiProfile() {
        return aiProfile == null ? "" : aiProfile.trim();
    }

    public int spawnMapIdOrDefault(int fallback) {
        return spawnMapId == null ? fallback : spawnMapId;
    }

    public int spawnCellIdOrDefault(int fallback) {
        return spawnCellId == null ? fallback : spawnCellId;
    }
}
