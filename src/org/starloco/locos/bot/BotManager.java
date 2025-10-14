package org.starloco.locos.bot;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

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
import org.starloco.locos.game.GameClient;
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

    public enum FollowerSummonStatus {
        SUCCESS,
        ACCOUNT_NOT_FOUND,
        CHARACTER_NOT_FOUND,
        CHARACTER_IN_FIGHT,
        INVALID_MASTER_STATE,
        CHARACTER_ALREADY_ONLINE
    }

    public static final class FollowerSummonResult {
        private final FollowerSummonStatus status;
        private final Player follower;

        private FollowerSummonResult(FollowerSummonStatus status, Player follower) {
            this.status = status;
            this.follower = follower;
        }

        public FollowerSummonStatus getStatus() {
            return status;
        }

        public Player getFollower() {
            return follower;
        }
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

        BotDefinition definition = definitionsByPlayerId.get(player.getId());
        if (definition != null) {
            spawnPlayer(player, definition);
            return;
        }

        int masterId = player.getBotMasterId();
        Player master = masterId > 0 ? World.world.getPlayer(masterId) : null;

        if (master != null && moveFollowerToMaster(player, master)) {
            return;
        }

        spawnPlayer(player, null);
    }

    public static FollowerSummonResult summonFollower(String accountName, String characterName, Player master) {
        if (master == null || master.getCurMap() == null || master.getCurCell() == null) {
            return new FollowerSummonResult(FollowerSummonStatus.INVALID_MASTER_STATE, null);
        }

        if (accountName == null || accountName.isEmpty()) {
            return new FollowerSummonResult(FollowerSummonStatus.ACCOUNT_NOT_FOUND, null);
        }

        if (characterName == null || characterName.isEmpty()) {
            return new FollowerSummonResult(FollowerSummonStatus.CHARACTER_NOT_FOUND, null);
        }

        Account account = World.world.getAccountByName(accountName);
        if (account == null) {
            account = DatabaseManager.get(AccountData.class).loadByName(accountName);
        }

        if (account == null) {
            logger.warn("Follower summon failed: unknown account '{}'.", accountName);
            return new FollowerSummonResult(FollowerSummonStatus.ACCOUNT_NOT_FOUND, null);
        }

        DatabaseManager.get(PlayerData.class).loadByAccountId(account.getId());
        Player follower = World.world.getPlayerByName(characterName);

        if (follower == null || follower.getAccID() != account.getId()) {
            logger.warn("Follower summon failed: unable to find character '{}' on account '{}'.", characterName, accountName);
            return new FollowerSummonResult(FollowerSummonStatus.CHARACTER_NOT_FOUND, null);
        }

        if (isFollowerAlreadyOnline(follower)) {
            logger.warn("Follower summon failed: character '{}' is already online.", characterName);
            return new FollowerSummonResult(FollowerSummonStatus.CHARACTER_ALREADY_ONLINE, follower);
        }

        if (follower.getFight() != null) {
            logger.warn("Follower summon failed: character '{}' is currently in a fight.", characterName);
            return new FollowerSummonResult(FollowerSummonStatus.CHARACTER_IN_FIGHT, follower);
        }

        attachBotClient(account, follower, definitionsByPlayerId.get(follower.getId()));
        follower.setBotAiProfile("blank");

        if (!moveFollowerToMaster(follower, master)) {
            return new FollowerSummonResult(FollowerSummonStatus.INVALID_MASTER_STATE, follower);
        }

        follower.assignBotMaster(master);
        logger.info("Follower '{}' successfully summoned next to '{}'.", follower.getName(), master.getName());
        return new FollowerSummonResult(FollowerSummonStatus.SUCCESS, follower);
    }

    private static boolean isFollowerAlreadyOnline(Player follower) {
        if (follower == null) {
            return false;
        }

        if (follower.isBotControlled()) {
            return false;
        }

        if (!follower.isOnline()) {
            return false;
        }

        if (follower.getAccount() == null) {
            return true;
        }

        return !(follower.getAccount().getGameClient() instanceof BotGameClient);
    }

    private static void attachBotClient(Account account, Player player, BotDefinition definition) {
        if (!(account.getGameClient() instanceof BotGameClient)) {
            BotGameClient client = new BotGameClient(account);
            account.setGameClient(client);
        }

        GameClient client = account.getGameClient();
        if (client != null) {
            client.attachPlayer(player);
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

        placeBotOnMap(player, map, cell);

        logger.info("Bot character '{}' spawned at map {} cell {} using profile '{}'.", player.getName(), mapId, cellId, player.getBotAiProfile());
    }

    private static boolean moveFollowerToMaster(Player follower, Player master) {
        if (follower == null || master == null) {
            return false;
        }

        GameMap map = master.getCurMap();
        GameCase masterCell = master.getCurCell();

        if (map == null || masterCell == null) {
            logger.warn("Unable to move follower '{}' because the master '{}' is not on a valid map.",
                    follower != null ? follower.getName() : "unknown",
                    master != null ? master.getName() : "unknown");
            return false;
        }

        GameCase targetCell = masterCell;
        if (!targetCell.isWalkable(false)) {
            int fallbackId = map.getRandomFreeCellId();
            if (fallbackId < 0) {
                logger.warn("Unable to find a valid cell on map {} for follower '{}'.", map.getId(), follower.getName());
                return false;
            }
            targetCell = map.getCase(fallbackId);
        }

        if (targetCell == null) {
            logger.warn("Unable to resolve a spawn cell for follower '{}'.", follower.getName());
            return false;
        }

        placeBotOnMap(follower, map, targetCell);
        return true;
    }

    private static void placeBotOnMap(Player player, GameMap map, GameCase cell) {
        if (player == null || map == null || cell == null) {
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
    }

    public static void disconnectFollowersOf(Player master) {
        if (master == null) {
            return;
        }

        List<Player> followers = World.world.getOnlinePlayers().stream()
                .filter(player -> player != null && player.isBotFollowerOf(master))
                .collect(Collectors.toList());

        for (Player follower : followers) {
            follower.clearBotMaster();
            if (follower.getAccount() != null) {
                follower.getAccount().disconnect(follower);
            }
        }
    }
}
