package org.starloco.locos.fight.ia;

import java.util.Locale;
import java.util.Map;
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
        BiFunction<Fight, Fighter, IA> factory = FACTORIES.get(normalize(profile));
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
}
