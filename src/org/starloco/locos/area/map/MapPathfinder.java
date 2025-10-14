package org.starloco.locos.area.map;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.Formulas;
import org.starloco.locos.common.PathFinding;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.util.Pair;

import java.util.*;

public final class MapPathfinder {
    private static final int TELEPORT_WEIGHT = 1;
    private static final int ZAAP_WEIGHT = 1;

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
        private final SearchNode previous;
        private final MapTransition transition;

        private SearchNode(int mapId, int entryCellId, int cost, int estimatedTotal, SearchNode previous, MapTransition transition) {
            this.mapId = mapId;
            this.entryCellId = entryCellId;
            this.cost = cost;
            this.estimatedTotal = estimatedTotal;
            this.previous = previous;
            this.transition = transition;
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
                .thenComparingInt(node -> node.cost));

        Map<Long, Integer> bestCosts = new HashMap<>();
        int startMapId = currentMap.getId();
        GameCase startCell = player.getCurCell();
        if (startCell == null) {
            return Optional.empty();
        }

        SearchNode start = new SearchNode(startMapId, startCell.getId(), 0, heuristic(startMapId, targetMapId), null, null);
        open.add(start);
        bestCosts.put(stateKey(startMapId, start.entryCellId), 0);

        while (!open.isEmpty()) {
            SearchNode node = open.poll();
            if (node.mapId == targetMapId) {
                return Optional.of(buildPath(node));
            }

            long nodeKey = stateKey(node.mapId, node.entryCellId);
            if (node.cost > bestCosts.getOrDefault(nodeKey, Integer.MAX_VALUE)) {
                continue;
            }

            GameMap map = World.world.getMap(node.mapId);
            if (map == null) {
                continue;
            }

            for (MapTransition transition : neighbors(node.mapId, knownZaaps)) {
                if (!isTransitionReachable(map, node.entryCellId, transition)) {
                    continue;
                }
                int newCost = node.cost + transition.getWeight();
                long key = stateKey(transition.getDestinationMapId(), transition.getDestinationCellId());
                int currentBest = bestCosts.getOrDefault(key, Integer.MAX_VALUE);
                if (newCost >= currentBest) {
                    continue;
                }

                bestCosts.put(key, newCost);
                int estimate = newCost + heuristic(transition.getDestinationMapId(), targetMapId);
                open.add(new SearchNode(transition.getDestinationMapId(), transition.getDestinationCellId(), newCost, estimate, node, transition));
            }
        }

        return Optional.empty();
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
        int cost = node.cost;
        SearchNode cursor = node;
        while (cursor != null && cursor.transition != null) {
            reversed.add(cursor.transition);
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

    public static boolean executePath(Player player, MapPath path) {
        if (player == null || path == null || path.isEmpty()) {
            return true;
        }

        if (player.getCurMap() == null) {
            return false;
        }

        for (MapTransition transition : path.getSteps()) {
            if (player.getFight() != null || player.cantTP()) {
                return false;
            }

            GameMap current = player.getCurMap();
            if (current == null || current.getId() != transition.getSourceMapId()) {
                return false;
            }

            if (!walkPlayerToCell(player, transition)) {
                return false;
            }

            if (transition.isZaap()) {
                GameMap updated = player.getCurMap();
                if (updated == null || updated.getId() != transition.getSourceMapId()) {
                    player.sendMessage("Failed to stay on map " + transition.getSourceMapId() + " to use the Zaap.");
                    return false;
                }

                GameMap destination = World.world.getMap(transition.getDestinationMapId());
                if (destination == null) {
                    player.sendMessage("Unable to load destination map " + transition.getDestinationMapId() + ".");
                    return false;
                }
                int cost = Formulas.calculZaapCost(player, updated, destination);
                if (!player.addKamas(-cost)) {
                    player.sendMessage("You do not have enough kamas to use the required Zaap.");
                    return false;
                }
                SocketManager.GAME_SEND_STATS_PACKET(player);
                if (destination.getCase(transition.getDestinationCellId()) == null) {
                    player.sendMessage("Destination Zaap cell is invalid on map " + transition.getDestinationMapId() + ".");
                    return false;
                }
                player.teleport(destination, transition.getDestinationCellId());
            }

            GameMap updated = player.getCurMap();
            if (updated == null || updated.getId() != transition.getDestinationMapId()) {
                player.sendMessage("Failed to reach map " + transition.getDestinationMapId() + ".");
                return false;
            }
            if (updated.getCase(transition.getDestinationCellId()) == null) {
                player.sendMessage("Destination cell " + transition.getDestinationCellId() + " is invalid on map " + transition.getDestinationMapId() + ".");
                return false;
            }

            GameCase finalCell = player.getCurCell();
            if (finalCell == null || finalCell.getId() != transition.getDestinationCellId()) {
                player.sendMessage("Failed to stand on destination cell " + transition.getDestinationCellId() + " after transition.");
                return false;
            }
        }

        return true;
    }

    private static boolean walkPlayerToCell(Player player, MapTransition transition) {
        GameMap map = player.getCurMap();
        if (map == null) {
            return false;
        }
        GameCase currentCase = player.getCurCell();
        if (currentCase == null) {
            return false;
        }

        GameCase targetCase = map.getCase(transition.getSourceCellId());
        if (targetCase == null) {
            player.sendMessage("Trigger cell " + transition.getSourceCellId() + " is invalid on map " + transition.getSourceMapId() + ".");
            return false;
        }

        if (currentCase.getId() == targetCase.getId()) {
            map.onPlayerArriveOnCell(player, targetCase.getId());
            return true;
        }

        String path = PathFinding.getShortestStringPathBetween(map, currentCase.getId(), targetCase.getId(), 0);
        if (path == null) {
            player.sendMessage("Unable to find a path to trigger cell " + targetCase.getId() + ".");
            return false;
        }

        if (player.getGameClient() == null) {
            return false;
        }

        return player.getGameClient().performServerDrivenWalk(path);
    }
}
