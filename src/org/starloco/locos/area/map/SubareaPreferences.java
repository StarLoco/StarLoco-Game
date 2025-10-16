package org.starloco.locos.area.map;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Provides a configurable ordering of preferred sub-areas.
 */
public final class SubareaPreferences {

    private static final String RESOURCE_NAME = "/subarea_preference_order.txt";

    private static final Map<Integer, Integer> RANK_BY_SUBAREA = loadRanks();

    private SubareaPreferences() {
    }

    private static Map<Integer, Integer> loadRanks() {
        InputStream stream = SubareaPreferences.class.getResourceAsStream(RESOURCE_NAME);
        if (stream == null) {
            System.err.println("Missing subarea preference resource: " + RESOURCE_NAME);
            return Collections.emptyMap();
        }

        List<Integer> orderedSubareas = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }

                int commentIndex = trimmed.indexOf('#');
                if (commentIndex >= 0) {
                    trimmed = trimmed.substring(0, commentIndex).trim();
                }

                if (trimmed.isEmpty()) {
                    continue;
                }

                try {
                    orderedSubareas.add(Integer.parseInt(trimmed));
                } catch (NumberFormatException e) {
                    System.err.println("Invalid subarea preference on line " + lineNumber + ": " + line);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read subarea preferences from " + RESOURCE_NAME, e);
        }

        Map<Integer, Integer> ranks = new HashMap<>();
        for (int index = 0; index < orderedSubareas.size(); index++) {
            Integer subarea = orderedSubareas.get(index);
            Integer previous = ranks.putIfAbsent(subarea, index);
            if (previous != null) {
                System.err.println("Duplicate subarea " + subarea + " encountered in preferences. Using first rank " + previous + ".");
            }
        }

        return Collections.unmodifiableMap(ranks);
    }

    public static Optional<ScriptMapData> choosePreferred(Collection<ScriptMapData> candidates, Comparator<ScriptMapData> tieBreaker) {
        if (candidates == null || candidates.isEmpty() || RANK_BY_SUBAREA.isEmpty()) {
            return Optional.empty();
        }

        List<ScriptMapData> rankedCandidates = new ArrayList<>();
        int bestRank = Integer.MAX_VALUE;
        for (ScriptMapData candidate : candidates) {
            Integer rank = RANK_BY_SUBAREA.get(candidate.subAreaID);
            if (rank == null) {
                continue;
            }
            if (rank < bestRank) {
                bestRank = rank;
                rankedCandidates.clear();
                rankedCandidates.add(candidate);
            } else if (rank == bestRank) {
                rankedCandidates.add(candidate);
            }
        }

        if (rankedCandidates.isEmpty()) {
            return Optional.empty();
        }

        if (tieBreaker == null || rankedCandidates.size() == 1) {
            return Optional.of(rankedCandidates.get(0));
        }

        return rankedCandidates.stream().min(tieBreaker);
    }
}
