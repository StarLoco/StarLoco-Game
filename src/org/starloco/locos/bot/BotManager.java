package org.starloco.locos.bot;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.starloco.locos.area.map.GameCase;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.BotData;
import org.starloco.locos.database.data.login.AccountData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.game.BotGameClient;
import org.starloco.locos.game.DuelService;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.util.Pair;

public final class BotManager {

    private static final Logger logger = LoggerFactory.getLogger(BotManager.class);
    private static final Map<Integer, BotDefinition> definitionsByPlayerId = new ConcurrentHashMap<>();

    private BotManager() {
        // Static utility class
    }

    public static void initialize() {
        definitionsByPlayerId.clear();

        if (!Config.botEnabled) {
            logger.debug("Bot player disabled by configuration.");
            return;
        }

        BotData botData = DatabaseManager.get(BotData.class);
        if (botData == null) {
            logger.warn("Bot player is enabled but bot data access is unavailable.");
            return;
        }

        List<BotDefinition> definitions = botData.loadEnabled();
        if (definitions.isEmpty()) {
            logger.info("Bot player support is enabled but no active entries exist in the database.");
            return;
        }

        for (BotDefinition definition : definitions) {
            if (definition == null || !definition.enabled()) {
                continue;
            }
            registerBot(definition);
        }
    }

    private static void registerBot(BotDefinition definition) {
        String accountName = definition.accountName();
        String characterName = definition.characterName();

        if (accountName.isEmpty()) {
            logger.warn("Skipping bot definition {} because the account name is empty.", definition.id());
            return;
        }

        if (characterName.isEmpty()) {
            logger.warn("Skipping bot definition {} because the character name is empty.", definition.id());
            return;
        }

        Account account = World.world.getAccountByName(accountName);
        if (account == null) {
            account = DatabaseManager.get(AccountData.class).loadByName(accountName);
        }

        if (account == null) {
            logger.warn("Unable to find bot account '{}' for definition {}.", accountName, definition.id());
            return;
        }

        DatabaseManager.get(PlayerData.class).loadByAccountId(account.getId());
        Player player = World.world.getPlayerByName(characterName);
        if (player == null) {
            logger.warn("Unable to find bot character '{}' for account '{}' (definition {}).", characterName, accountName, definition.id());
            return;
        }

        definitionsByPlayerId.put(player.getId(), definition);
        attachBotClient(account, player, definition);
        spawnPlayer(player, definition);
    }

    public static void respawn(Player player) {
        if (player == null || !player.isBotControlled()) {
            return;
        }

        spawnPlayer(player, definitionsByPlayerId.get(player.getId()));
    }

    private static void attachBotClient(Account account, Player player, BotDefinition definition) {
        if (!(account.getGameClient() instanceof BotGameClient)) {
            BotGameClient client = new BotGameClient(account);
            account.setGameClient(client);
        }

        account.setCurrentPlayer(player);
        player.setBotControlled(true);
        String profile = definition != null ? definition.aiProfile() : "";
        if (profile.isEmpty()) {
            profile = "default";
        }
        player.setBotAiProfile(profile);
        DuelService.clearPendingInteractions(player);
    }

    private static void spawnPlayer(Player player, BotDefinition definition) {
        int fallbackMap = -1;
        if (player.getCurMap() != null) {
            fallbackMap = player.getCurMap().getId();
        } else {
            Pair<Integer, Integer> saved = player.getSavePosition();
            if (saved != null && saved.getFirst() != null) {
                fallbackMap = saved.getFirst();
            }
        }

        int mapId = definition != null ? definition.spawnMapIdOrDefault(fallbackMap) : fallbackMap;
        if (mapId <= 0) {
            logger.warn("No valid map id configured or stored for bot character '{}'.", player.getName());
            return;
        }

        GameMap map;
        try {
            map = World.world.getMap(mapId);
        } catch (Exception e) {
            logger.warn("Unable to load map {} for bot character '{}'.", mapId, player.getName(), e);
            return;
        }

        int fallbackCell = -1;
        if (player.getCurCell() != null) {
            fallbackCell = player.getCurCell().getId();
        } else {
            Pair<Integer, Integer> saved = player.getSavePosition();
            if (saved != null && saved.getSecond() != null) {
                fallbackCell = saved.getSecond();
            }
        }

        int cellId = definition != null ? definition.spawnCellIdOrDefault(fallbackCell) : fallbackCell;
        if (cellId < 0) {
            logger.warn("No valid cell id configured or stored for bot character '{}'.", player.getName());
            return;
        }

        GameCase cell = map.getCase(cellId);
        if (cell == null) {
            logger.warn("Unable to find cell {} on map {} for bot character '{}'.", cellId, mapId, player.getName());
            return;
        }

        if (player.getCurCell() != null) {
            player.getCurCell().removePlayer(player);
        }

        player.setCurMap(map);
        player.setCurCell(cell);
        player.setOnline(true);
        player.setAway(false);
        player.setDuelId(-1);
        player.setReady(false);
        map.addPlayer(player);

        logger.info("Bot character '{}' spawned at map {} cell {} using profile '{}'.", player.getName(), mapId, cellId, player.getBotAiProfile());
    }
}
