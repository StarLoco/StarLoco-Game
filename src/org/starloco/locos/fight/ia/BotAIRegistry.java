package org.starloco.locos.fight.ia;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.fight.ia.type.Blank;

/**
 * Central registry that maps database AI profile names to runtime {@link IA}
 * implementations for player-controlled bots.
 */
public final class BotAIRegistry {

    private static final String DEFAULT_PROFILE = "default";
    private static final Map<String, BiFunction<Fight, Fighter, IA>> FACTORIES = new ConcurrentHashMap<>();

    static {
        register(DEFAULT_PROFILE, PlayerBotIA::new);
        register("blank", Blank::new);
    }

    private BotAIRegistry() {
        // Utility class
    }

    public static IA create(String profile, Fight fight, Fighter fighter) {
        String trimmed = profile == null ? "" : profile.trim();

        IA composite = parseCompositeProfile(trimmed, fight, fighter);
        if (composite != null) {
            return composite;
        }

        String normalized = normalize(trimmed);
        BiFunction<Fight, Fighter, IA> factory = FACTORIES.get(normalized);
        if (factory == null) {
            factory = FACTORIES.get(DEFAULT_PROFILE);
        }
        return factory.apply(fight, fighter);
    }

    public static void register(String profile, BiFunction<Fight, Fighter, IA> factory) {
        if (profile == null || factory == null) {
            return;
        }
        FACTORIES.put(normalize(profile), factory);
    }

    private static String normalize(String profile) {
        if (profile == null) {
            return DEFAULT_PROFILE;
        }

        String trimmed = profile.trim();
        if (trimmed.isEmpty()) {
            return DEFAULT_PROFILE;
        }

        return trimmed.toLowerCase(Locale.ROOT);
    }

    private static Set<Integer> parseSpellIds(String csv) {
        if (csv == null || csv.isEmpty()) {
            return Collections.emptySet();
        }

        Set<Integer> ids = new LinkedHashSet<>();
        for (String token : csv.split(",")) {
            String value = token.trim();
            if (value.isEmpty()) {
                continue;
            }
            try {
                ids.add(Integer.parseInt(value));
            } catch (NumberFormatException e) {
                // Ignore invalid entries
            }
        }
        return ids;
    }

    private static IA parseCompositeProfile(String rawProfile, Fight fight, Fighter fighter) {
        if (rawProfile == null || rawProfile.isEmpty()) {
            return null;
        }

        Set<Integer> spellWhitelist = null;
        boolean hasWhitelist = false;
        PlayerBotBaseIA.MovementBehavior movement = null;
        boolean hasMovement = false;

        for (String token : rawProfile.split("\\|")) {
            String trimmed = token == null ? "" : token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            String lower = trimmed.toLowerCase(Locale.ROOT);

            if (lower.startsWith("spells:")) {
                Set<Integer> parsed = parseSpellIds(trimmed.substring(trimmed.indexOf(':') + 1));
                if (!parsed.isEmpty()) {
                    if (spellWhitelist == null) {
                        spellWhitelist = new LinkedHashSet<>();
                    }
                    spellWhitelist.addAll(parsed);
                    hasWhitelist = true;
                }
                continue;
            }

            String movementKeyword = null;
            if (lower.startsWith("behavior:")) {
                movementKeyword = trimmed.substring(trimmed.indexOf(':') + 1);
            } else if (lower.startsWith("behaviour:")) {
                movementKeyword = trimmed.substring(trimmed.indexOf(':') + 1);
            } else if (lower.startsWith("movement:")) {
                movementKeyword = trimmed.substring(trimmed.indexOf(':') + 1);
            } else {
                movementKeyword = trimmed;
            }

            PlayerBotBaseIA.MovementBehavior candidate = PlayerBotBehaviors.lookupMovement(movementKeyword);
            if (candidate != null) {
                movement = candidate;
                hasMovement = true;
            }
        }

        if (!hasWhitelist && !hasMovement) {
            return null;
        }

        PlayerBotBaseIA.SpellSelector selector = hasWhitelist
                ? PlayerBotBehaviors.whitelist(spellWhitelist)
                : PlayerBotBehaviors.allOffensiveSpells();
        PlayerBotBaseIA.MovementBehavior movementBehavior = hasMovement
                ? movement
                : PlayerBotBehaviors.defaultMovement();

        return new PlayerBotConfiguredIA(fight, fighter, selector, movementBehavior);
    }
}
