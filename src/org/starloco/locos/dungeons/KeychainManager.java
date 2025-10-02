package org.starloco.locos.dungeons;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalLong;
import java.util.stream.Collectors;

public final class KeychainManager {
    private static final Logger logger = LoggerFactory.getLogger(KeychainManager.class);
    private static final long RESET_INTERVAL_MS = 4L * 24L * 60L * 60L * 1000L; // Four days

    private KeychainManager() {
    }

    public static Map<Integer, String> createStatsBundle() {
        Map<Integer, String> txtStats = new HashMap<>();
        String keyList = buildKeyList();
        if (keyList.isEmpty()) {
            logger.warn("Dungeon keychain generated with an empty key list");
        }
        txtStats.put(Constant.STATS_NAME_DJ, keyList);
        txtStats.put(Constant.STATS_DATE, Long.toString(System.currentTimeMillis()));
        return txtStats;
    }

    private static String buildKeyList() {
        return DungeonRegistry.getInstance().getDungeonKeyIds().stream()
                .sorted(Comparator.naturalOrder())
                .map(Integer::toHexString)
                .collect(Collectors.joining(","));
    }

    public static boolean refreshKeychain(Player player, GameObject keychain) {
        if (keychain == null) {
            return false;
        }

        boolean changed = false;

        if (!keychain.getTxtStat().containsKey(Constant.STATS_NAME_DJ) ||
                keychain.getTxtStat().get(Constant.STATS_NAME_DJ).isEmpty()) {
            changed = true;
        }

        long now = System.currentTimeMillis();
        OptionalLong issuedAt = parseTimestamp(keychain.getTxtStat().get(Constant.STATS_DATE));
        if (issuedAt.isEmpty() || now - issuedAt.getAsLong() >= RESET_INTERVAL_MS) {
            changed = true;
        }

        if (!changed) {
            return false;
        }

        keychain.getTxtStat().clear();
        keychain.getTxtStat().putAll(createStatsBundle());

        DatabaseManager.get(ObjectData.class).update(keychain);
        SocketManager.GAME_SEND_UPDATE_ITEM(player, keychain);

        if (player != null) {
            try {
                player.sendServerMessage(player.getLang().trans("game.keychain.reset"));
            } catch (Exception e) {
                logger.warn("Failed to send keychain reset message to player {}", player.getName(), e);
            }
        }

        return true;
    }

    private static OptionalLong parseTimestamp(String raw) {
        if (raw == null || raw.isEmpty()) {
            return OptionalLong.empty();
        }
        String toParse = raw;
        if (raw.contains("#")) {
            String[] parts = raw.split("#");
            if (parts.length >= 4) {
                toParse = parts[3];
            }
        }
        try {
            return OptionalLong.of(Long.parseLong(toParse));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }
}
