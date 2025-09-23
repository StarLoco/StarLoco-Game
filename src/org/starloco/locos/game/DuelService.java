package org.starloco.locos.game;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.fight.Fight;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.game.world.World;

/**
 * Shared duel utilities so both real clients and headless bots can follow the
 * same acceptance/cleanup flow.
 */
public final class DuelService {

    private static final Logger logger = LoggerFactory.getLogger(DuelService.class);

    private DuelService() {
    }

    /**
     * Clears trade panels and duel invitations for the provided player.
     */
    public static void clearPendingInteractions(Player player) {
        if (player == null) {
            return;
        }

        if (player.getExchangeAction() != null) {
            player.setExchangeAction(null);
            player.send("EV");
        }

        if (player.getDuelId() == -1) {
            return;
        }

        int opponentId = player.getDuelId();
        Player opponent = World.world.getPlayer(opponentId);

        if (opponent != null) {
            opponent.setAway(false);
            opponent.setDuelId(-1);
            GameMap opponentMap = opponent.getCurMap();
            if (opponentMap != null) {
                SocketManager.GAME_SEND_CANCEL_DUEL_TO_MAP(opponentMap, player.getId(), opponentId);
            }
        }

        player.setAway(false);
        player.setDuelId(-1);
        GameMap map = player.getCurMap();
        if (map != null) {
            SocketManager.GAME_SEND_CANCEL_DUEL_TO_MAP(map, opponentId, player.getId());
        }
    }

    /**
     * Accept an outstanding duel invitation and create the corresponding fight.
     */
    public static boolean acceptChallenge(Player defender, Player challenger) {
        if (defender == null || challenger == null) {
            return false;
        }

        if (defender.cantDefie() || defender.getDuelId() == -1 || defender.getDuelId() != challenger.getId() || defender.isDead() == 1) {
            return false;
        }

        GameMap map = defender.getCurMap();
        if (map == null) {
            logger.warn("Unable to start duel: defender '{}' is not on a map.", defender.getName());
            return false;
        }

        SocketManager.GAME_SEND_MAP_START_DUEL_TO_MAP(map, challenger.getId(), defender.getId());
        clearPendingInteractions(challenger);

        Fight fight = map.newFight(challenger, defender, Constant.FIGHT_TYPE_CHALLENGE);
        if (fight == null) {
            logger.warn("Unable to start duel between '{}' and '{}': fight creation failed.", challenger.getName(), defender.getName());
            return false;
        }
        defender.setFight(fight);
        defender.setAway(false);
        defender.setDuelId(-1);
        challenger.setFight(fight);
        challenger.setAway(false);
        challenger.setDuelId(-1);

        defender.setReady(true);
        SocketManager.GAME_SEND_FIGHT_PLAYER_READY_TO_FIGHT(fight, 3, defender.getId(), true);
        fight.verifIfAllReady();
        return true;
    }
}
