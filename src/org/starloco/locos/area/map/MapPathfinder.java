package org.starloco.locos.area.map;

import org.starloco.locos.common.Formulas;
import org.starloco.locos.common.PathFinding;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.client.Player;
import org.starloco.locos.game.GameClient;
import org.starloco.locos.game.action.GameAction;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.util.Pair;
import org.starloco.locos.util.TimerWaiter;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class MapPathfinder {
    private static final int TELEPORT_WEIGHT = 1;
    private static final int ZAAP_WEIGHT = 1;
    private static final int LOCKED_MAP_PENALTY = 1000;

    private MapPathfinder() {
    }

    private enum TransitionType {
        TELEPORT,
        ZAAP
    }

    public static final class MapTransition {
        private final int sourceMapId;
        private final int sourceCellId;
        private final int destinationMapId;
        private final int destinationCellId;
        private final TransitionType type;
        private final int weight;

        private MapTransition(int sourceMapId, int sourceCellId, int destinationMapId, int destinationCellId, TransitionType type, int weight) {
            this.sourceMapId = sourceMapId;
            this.sourceCellId = sourceCellId;
            this.destinationMapId = destinationMapId;
            this.destinationCellId = destinationCellId;
            this.type = type;
            this.weight = weight;
        }

        public int getSourceMapId() {
            return sourceMapId;
        }

        public int getSourceCellId() {
            return sourceCellId;
        }

        public int getDestinationMapId() {
            return destinationMapId;
        }

        public int getDestinationCellId() {
            return destinationCellId;
        }

        public TransitionType getType() {
            return type;
        }

        public int getWeight() {
            return weight;
        }

        public boolean isZaap() {
            return type == TransitionType.ZAAP;
        }

        public String getTypeToken() {
            return type.name();
        }
    }

    public static final class MapPath {
        private final List<MapTransition> steps;
        private final int totalCost;

        private MapPath(List<MapTransition> steps, int totalCost) {
            this.steps = Collections.unmodifiableList(new ArrayList<>(steps));
            this.totalCost = totalCost;
        }

        public List<MapTransition> getSteps() {
            return steps;
        }

        public int getTotalCost() {
            return totalCost;
        }

        public boolean isEmpty() {
            return steps.isEmpty();
        }

        public int getZaapStepCount() {
            int count = 0;
            for (MapTransition transition : steps) {
                if (transition.isZaap()) {
                    count++;
                }
            }
            return count;
        }

        public long estimateZaapCost(Player player) {
            if (steps.isEmpty() || player == null) {
                return 0L;
            }

            GameMap currentMap = player.getCurMap();
            long total = 0L;

            for (MapTransition transition : steps) {
                if (transition.isZaap()) {
                    if (currentMap == null || currentMap.getId() != transition.getSourceMapId()) {
                        currentMap = World.world.getMap(transition.getSourceMapId());
                    }
                    GameMap destination = World.world.getMap(transition.getDestinationMapId());
                    if (currentMap != null && destination != null) {
                        total += Formulas.calculZaapCost(player, currentMap, destination);
                    }
                    currentMap = destination;
                } else {
                    currentMap = World.world.getMap(transition.getDestinationMapId());
                }
            }

            return total;
        }
    }

    private static final class SearchNode {
        private final int mapId;
        private final int entryCellId;
        private final int cost;
        private final int estimatedTotal;
        private final int lockedSteps;
        private final SearchNode previous;
        private final MapTransition transition;

        private SearchNode(int mapId, int entryCellId, int cost, int estimatedTotal, int lockedSteps, SearchNode previous, MapTransition transition) {
            this.mapId = mapId;
            this.entryCellId = entryCellId;
            this.cost = cost;
            this.estimatedTotal = estimatedTotal;
            this.lockedSteps = lockedSteps;
            this.previous = previous;
            this.transition = transition;
        }
    }

    private static final class StateVisit {
        private final int cost;
        private final int lockedSteps;

        private StateVisit(int cost, int lockedSteps) {
            this.cost = cost;
            this.lockedSteps = lockedSteps;
        }
    }

    private static class TeleportGraphHolder {
        private static final Map<Integer, List<MapTransition>> GRAPH = buildTeleportGraph();
    }

    private static Map<Integer, List<MapTransition>> teleportGraph() {
        return TeleportGraphHolder.GRAPH;
    }

    private static Map<Integer, List<MapTransition>> buildTeleportGraph() {
        Map<Integer, List<MapTransition>> graph = new HashMap<>();

        for (ScriptMapData data : World.world.getAllMapData()) {
            Map<Integer, Pair<Integer, Integer>> teleports = data.getTilemanTeleportCells();
            if (teleports.isEmpty()) {
                continue;
            }

            List<MapTransition> transitions = graph.computeIfAbsent(data.id, id -> new ArrayList<>());
            for (Map.Entry<Integer, Pair<Integer, Integer>> entry : teleports.entrySet()) {
                Pair<Integer, Integer> destination = entry.getValue();
                if (destination == null) {
                    continue;
                }
                int destinationMapId = destination.first;
                int destinationCellId = destination.second;
                if (destinationMapId <= 0) {
                    continue;
                }
                if (!World.world.getMapData(destinationMapId).isPresent()) {
                    continue;
                }
                transitions.add(new MapTransition(data.id, entry.getKey(), destinationMapId, destinationCellId, TransitionType.TELEPORT, TELEPORT_WEIGHT));
            }
        }

        graph.replaceAll((id, list) -> Collections.unmodifiableList(list));
        return Collections.unmodifiableMap(graph);
    }

    public static Optional<MapPath> findPath(Player player, int targetMapId) {
        if (player == null) {
            return Optional.empty();
        }

        GameMap currentMap = player.getCurMap();
        if (currentMap == null) {
            return Optional.empty();
        }

        if (currentMap.getId() == targetMapId) {
            return Optional.of(new MapPath(Collections.emptyList(), 0));
        }

        if (!World.world.getMapData(targetMapId).isPresent()) {
            return Optional.empty();
        }

        Set<Integer> knownZaaps = player.getKnownZaapMaps();

        PriorityQueue<SearchNode> open = new PriorityQueue<>(Comparator
                .comparingInt((SearchNode node) -> node.estimatedTotal)
                .thenComparingInt(node -> node.cost)
                .thenComparingInt(node -> node.lockedSteps));

        Map<Long, StateVisit> bestStates = new HashMap<>();
        int startMapId = currentMap.getId();
        GameCase startCell = player.getCurCell();
        if (startCell == null) {
            return Optional.empty();
        }

        SearchNode start = new SearchNode(startMapId, startCell.getId(), 0, heuristic(startMapId, targetMapId), 0, null, null);
        open.add(start);
        bestStates.put(stateKey(startMapId, start.entryCellId), new StateVisit(0, 0));

        while (!open.isEmpty()) {
            SearchNode node = open.poll();
            if (node.mapId == targetMapId) {
                return Optional.of(buildPath(node));
            }

            long nodeKey = stateKey(node.mapId, node.entryCellId);
            StateVisit visit = bestStates.get(nodeKey);
            if (visit != null) {
                if (node.cost > visit.cost) {
                    continue;
                }
                if (node.cost == visit.cost && node.lockedSteps > visit.lockedSteps) {
                    continue;
                }
            }

            if (!World.world.getMapData(node.mapId).isPresent()) {
                continue;
            }

            GameMap map;
            try {
                map = World.world.getMap(node.mapId);
            } catch (IllegalStateException e) {
                continue;
            }

            for (MapTransition transition : neighbors(node.mapId, knownZaaps)) {
                if (!isTransitionReachable(map, node.entryCellId, transition)) {
                    continue;
                }
                boolean unlocked = isMapUnlockedFor(player, transition.getDestinationMapId());
                int penalty = unlocked ? 0 : LOCKED_MAP_PENALTY;
                int lockedSteps = node.lockedSteps + (unlocked ? 0 : 1);
                int newCost = node.cost + transition.getWeight() + penalty;
                long key = stateKey(transition.getDestinationMapId(), transition.getDestinationCellId());
                StateVisit currentBest = bestStates.get(key);
                if (currentBest != null) {
                    if (newCost > currentBest.cost) {
                        continue;
                    }
                    if (newCost == currentBest.cost && lockedSteps >= currentBest.lockedSteps) {
                        continue;
                    }
                }

                bestStates.put(key, new StateVisit(newCost, lockedSteps));
                int estimate = newCost + heuristic(transition.getDestinationMapId(), targetMapId);
                open.add(new SearchNode(transition.getDestinationMapId(), transition.getDestinationCellId(), newCost, estimate, lockedSteps, node, transition));
            }
        }

        return Optional.empty();
    }

    private static boolean isMapUnlockedFor(Player player, int mapId) {
        if (player == null) {
            return true;
        }
        if (!Config.modeTileman) {
            return true;
        }
        return player.hasUnlocked(mapId);
    }

    private static List<MapTransition> neighbors(int mapId, Set<Integer> knownZaaps) {
        List<MapTransition> transitions = new ArrayList<>(teleportGraph().getOrDefault(mapId, Collections.emptyList()));

        if (knownZaaps.isEmpty()) {
            return transitions;
        }

        Optional<ScriptMapData> dataOpt = World.world.getMapData(mapId);
        if (!dataOpt.isPresent()) {
            return transitions;
        }

        ScriptMapData data = dataOpt.get();
        Integer sourceCell = Constant.ZAAPS.getOrDefault(mapId, data.zaapCell);
        if (sourceCell == null || sourceCell < 0) {
            return transitions;
        }

        if (!knownZaaps.contains(mapId)) {
            return transitions;
        }

        for (Integer destinationMapId : knownZaaps) {
            if (destinationMapId == mapId) {
                continue;
            }
            Optional<ScriptMapData> destinationData = World.world.getMapData(destinationMapId);
            if (!destinationData.isPresent()) {
                continue;
            }
            Integer destinationCell = Constant.ZAAPS.getOrDefault(destinationMapId, destinationData.get().zaapCell);
            if (destinationCell == null || destinationCell < 0) {
                continue;
            }
            transitions.add(new MapTransition(mapId, sourceCell, destinationMapId, destinationCell, TransitionType.ZAAP, ZAAP_WEIGHT));
        }

        return transitions;
    }

    private static int heuristic(int mapId, int targetMapId) {
        Optional<ScriptMapData> fromData = World.world.getMapData(mapId);
        Optional<ScriptMapData> toData = World.world.getMapData(targetMapId);
        if (!fromData.isPresent() || !toData.isPresent()) {
            return 0;
        }
        ScriptMapData from = fromData.get();
        ScriptMapData to = toData.get();
        return Math.abs(from.x - to.x) + Math.abs(from.y - to.y);
    }

    private static MapPath buildPath(SearchNode node) {
        List<MapTransition> reversed = new ArrayList<>();
        int cost = 0;
        SearchNode cursor = node;
        while (cursor != null && cursor.transition != null) {
            reversed.add(cursor.transition);
            cost += cursor.transition.getWeight();
            cursor = cursor.previous;
        }
        Collections.reverse(reversed);
        return new MapPath(reversed, cost);
    }

    private static long stateKey(int mapId, int entryCellId) {
        return (((long) mapId) << 32) | (entryCellId & 0xFFFFFFFFL);
    }

    private static boolean isTransitionReachable(GameMap map, int fromCellId, MapTransition transition) {
        if (fromCellId < 0 || map.getCase(fromCellId) == null) {
            return false;
        }

        GameCase targetCase = map.getCase(transition.getSourceCellId());
        if (targetCase == null) {
            return false;
        }

        if (fromCellId == targetCase.getId()) {
            return true;
        }

        String path = PathFinding.getShortestStringPathBetween(map, fromCellId, targetCase.getId(), 0);
        return path != null;
    }

    public static CompletableFuture<Boolean> executePath(Player player, MapPath path) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        if (player == null || path == null) {
            result.complete(false);
            return result;
        }

        if (path.isEmpty()) {
            result.complete(true);
            return result;
        }

        if (player.getCurMap() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.error.currentmap"));
            result.complete(false);
            return result;
        }

        GameClient client = player.getGameClient();
        if (client == null || client.getSession() == null || client.getSession().isClosing()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.error.connection"));
            result.complete(false);
            return result;
        }

        int sessionId = client.reserveClientTravelSessionId();
        ClientMovementSession session = new ClientMovementSession(player, client, sessionId, path, result);
        session.start();
        return result;
    }

    public static final class ClientMovementSession {
        private static final long ACK_TIMEOUT_MS = 15000L;
        private static final long TRIGGER_POLL_DELAY_MS = 250L;
        private static final int TRIGGER_MAX_ATTEMPTS = 40;

        private final Player player;
        private final GameClient client;
        private final Iterator<MapTransition> iterator;
        private final CompletableFuture<Boolean> result;
        private final int sessionId;

        private MapTransition currentTransition;
        private int stepId = 0;
        private boolean waitingForAck = false;
        private boolean triggerResolved = false;
        private ScheduledFuture<?> ackTimeoutTask;
        private ScheduledFuture<?> triggerMonitorTask;

        private ClientMovementSession(Player player, GameClient client, int sessionId, MapPath path, CompletableFuture<Boolean> result) {
            this.player = player;
            this.client = client;
            this.sessionId = sessionId;
            this.iterator = path.getSteps().iterator();
            this.result = result;
        }

        private void start() {
            if (!client.registerClientTravelSession(sessionId, this)) {
                player.sendMessage(tr("command.commandplayer.moveto.error.init"));
                result.complete(false);
                return;
            }
            proceedToNextStep();
        }

        public void onClientAcknowledge(int acknowledgedStepId, int mapId, int cellId) {
            if (result.isDone()) {
                return;
            }

            if (!waitingForAck || acknowledgedStepId != stepId) {
                return;
            }

            waitingForAck = false;
            cancelAckTimeout();
            cancelTriggerMonitor();

            MapTransition transition = currentTransition;
            if (transition == null) {
                fail(tr("command.commandplayer.moveto.error.unexpectedack"));
                return;
            }

            GameMap updated = player.getCurMap();
            GameCase finalCell = player.getCurCell();

            if (updated == null || finalCell == null) {
                fail(tr("command.commandplayer.moveto.error.position"));
                return;
            }

            if (updated.getId() != transition.getDestinationMapId() || finalCell.getId() != transition.getDestinationCellId()) {
                fail(tr("command.commandplayer.moveto.error.arrival", String.valueOf(transition.getDestinationMapId())));
                return;
            }

            if (mapId != transition.getDestinationMapId() || cellId != transition.getDestinationCellId()) {
                player.sendMessage(tr("command.commandplayer.moveto.warning.coordinates"));
            }

            currentTransition = null;
            triggerResolved = false;
            TimerWaiter.addNext(this::proceedToNextStep, TRIGGER_POLL_DELAY_MS, TimeUnit.MILLISECONDS);
        }

        public void cancel(String reason) {
            if (result.isDone()) {
                return;
            }
            if (reason != null && !reason.isEmpty()) {
                fail(tr("command.commandplayer.moveto.error.cancelled.reason", reason));
            } else {
                fail(tr("command.commandplayer.moveto.error.cancelled"));
            }
        }

        private void proceedToNextStep() {
            if (result.isDone()) {
                return;
            }

            if (!iterator.hasNext()) {
                complete(true);
                return;
            }

            if (!canContinue()) {
                fail(tr("command.commandplayer.moveto.error.interrupted"));
                return;
            }

            currentTransition = iterator.next();
            triggerResolved = false;

            GameMap current = player.getCurMap();
            if (current == null || current.getId() != currentTransition.getSourceMapId()) {
                fail(tr("command.commandplayer.moveto.error.reachmap", String.valueOf(currentTransition.getSourceMapId())));
                return;
            }

            GameCase currentCase = player.getCurCell();
            if (currentCase == null) {
                fail(tr("command.commandplayer.moveto.error.position"));
                return;
            }

            GameCase targetCase = current.getCase(currentTransition.getSourceCellId());
            if (targetCase == null) {
                fail(tr("command.commandplayer.moveto.error.trigger.invalid",
                        String.valueOf(currentTransition.getSourceCellId()),
                        String.valueOf(currentTransition.getSourceMapId())));
                return;
            }

            if (client.getSession() == null || client.getSession().isClosing()) {
                fail(tr("command.commandplayer.moveto.error.connection.closing"));
                return;
            }

            stepId++;
            waitingForAck = true;

            boolean requiresWalk = currentCase.getId() != targetCase.getId();
            // When a walk is required we no longer pre-compute the compressed GA001 path; the
            // client derives the movement locally and streams the resulting GA packets back.
            String path = requiresWalk ? null : "";
            SocketManager.GAME_SEND_MOVETO_STEP(client, sessionId, currentTransition, stepId, path);

            if (!requiresWalk) {
                current.onPlayerArriveOnCell(player, targetCase.getId());
                onTriggerReached();
            } else {
                monitorTriggerCell(0);
            }

            scheduleAckTimeout(stepId);
        }

        private void monitorTriggerCell(int attempt) {
            cancelTriggerMonitor();
            triggerMonitorTask = TimerWaiter.addNext(() -> {
                if (result.isDone() || currentTransition == null || !waitingForAck) {
                    return;
                }

                GameCase currentCase = player.getCurCell();
                if (currentCase != null && currentCase.getId() == currentTransition.getSourceCellId()) {
                    onTriggerReached();
                    return;
                }

                if (attempt >= TRIGGER_MAX_ATTEMPTS) {
                    fail(tr("command.commandplayer.moveto.error.trigger.unreachable",
                            String.valueOf(currentTransition.getSourceCellId())));
                    return;
                }

                monitorTriggerCell(attempt + 1);
            }, TRIGGER_POLL_DELAY_MS, TimeUnit.MILLISECONDS);
        }

        private void onTriggerReached() {
            if (triggerResolved) {
                return;
            }
            triggerResolved = true;
            cancelTriggerMonitor();

            if (currentTransition != null && currentTransition.isZaap()) {
                if (!handleZaapTeleport(currentTransition)) {
                    fail(tr("command.commandplayer.moveto.error.zaap.failed"));
                }
            }
        }

        private boolean handleZaapTeleport(MapTransition transition) {
            GameMap updated = player.getCurMap();
            if (updated == null || updated.getId() != transition.getSourceMapId()) {
                player.sendMessage(tr("command.commandplayer.moveto.error.zaap.source", String.valueOf(transition.getSourceMapId())));
                return false;
            }

            GameMap destination = World.world.getMap(transition.getDestinationMapId());
            if (destination == null) {
                player.sendMessage(tr("command.commandplayer.moveto.error.zaap.destination", String.valueOf(transition.getDestinationMapId())));
                return false;
            }

            int cost = Formulas.calculZaapCost(player, updated, destination);
            if (!player.addKamas(-cost)) {
                player.sendMessage(tr("command.commandplayer.moveto.error.zaap.kamas"));
                return false;
            }

            SocketManager.GAME_SEND_STATS_PACKET(player);
            if (destination.getCase(transition.getDestinationCellId()) == null) {
                player.sendMessage(tr("command.commandplayer.moveto.error.zaap.cell", String.valueOf(transition.getDestinationMapId())));
                return false;
            }

            player.teleport(destination, transition.getDestinationCellId());
            return true;
        }

        private void scheduleAckTimeout(int expectedStepId) {
            cancelAckTimeout();
            ackTimeoutTask = TimerWaiter.addNext(() -> onAckTimeout(expectedStepId), ACK_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        }

        private void onAckTimeout(int expectedStepId) {
            if (result.isDone() || !waitingForAck || expectedStepId != stepId) {
                return;
            }
            fail(tr("command.commandplayer.moveto.error.timeout"));
        }

        private void cancelAckTimeout() {
            if (ackTimeoutTask != null) {
                ackTimeoutTask.cancel(false);
                ackTimeoutTask = null;
            }
        }

        private void cancelTriggerMonitor() {
            if (triggerMonitorTask != null) {
                triggerMonitorTask.cancel(false);
                triggerMonitorTask = null;
            }
        }

        private boolean canContinue() {
            return player != null
                    && player.getFight() == null
                    && !player.cantTP()
                    && player.getGameClient() == client
                    && client.getSession() != null
                    && !client.getSession().isClosing()
                    && client.getSession().isConnected();
        }

        private void fail(String message) {
            if (message != null && player != null) {
                player.sendMessage(message);
            }
            complete(false);
        }

        private void complete(boolean success) {
            if (result.isDone()) {
                return;
            }

            cleanup();
            result.complete(success);
        }

        private void cleanup() {
            cancelAckTimeout();
            cancelTriggerMonitor();
            if (client != null) {
                client.unregisterClientTravelSession(sessionId, this);
            }
        }

        private String tr(String key, String... args) {
            if (player == null) {
                return key;
            }
            return player.getLang().trans(key, args);
        }

    }
}
