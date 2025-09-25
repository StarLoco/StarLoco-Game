package org.starloco.locos.fight.ia;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.starloco.locos.client.Player;
import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.fight.ia.util.Function;
import org.starloco.locos.fight.spells.Spell;

/**
 * Catalog of reusable behaviours that can be composed to build player bot AI
 * profiles.
 */
final class PlayerBotBehaviors {

    private static final PlayerBotBaseIA.SpellSelector ALL_OFFENSIVE = player -> defaultSpellOrder(player,
            player.getSpells());

    private static final Map<String, PlayerBotBaseIA.MovementBehavior> MOVEMENT_KEYWORDS = buildMovementKeywordMap();

    private PlayerBotBehaviors() {
        // Utility class
    }

    static PlayerBotBaseIA.SpellSelector allOffensiveSpells() {
        return ALL_OFFENSIVE;
    }

    static PlayerBotBaseIA.SpellSelector whitelist(Set<Integer> allowedSpellIds) {
        final Set<Integer> allowed = allowedSpellIds == null ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(allowedSpellIds));

        if (allowed.isEmpty()) {
            return player -> Collections.emptyList();
        }

        return player -> {
            List<Spell.SortStats> spells = new ArrayList<>();
            for (Spell.SortStats sort : player.getSpells()) {
                if (sort != null && sort.getSpell() != null && allowed.contains(sort.getSpellID())) {
                    spells.add(sort);
                }
            }
            spells.sort(Comparator.comparingInt(Spell.SortStats::getPACost));
            return spells;
        };
    }

    static PlayerBotBaseIA.MovementBehavior defaultMovement() {
        return AggressiveMovement.INSTANCE;
    }

    static PlayerBotBaseIA.MovementBehavior lookupMovement(String keyword) {
        if (keyword == null) {
            return null;
        }

        return MOVEMENT_KEYWORDS.get(keyword.toLowerCase(Locale.ROOT));
    }

    private static List<Spell.SortStats> defaultSpellOrder(Player player, List<Spell.SortStats> spells) {
        if (player == null || spells == null || spells.isEmpty()) {
            return Collections.emptyList();
        }

        List<Spell.SortStats> result = new ArrayList<>();
        for (Spell.SortStats sort : spells) {
            if (sort != null && sort.getSpell() != null && (sort.getSpell().getType() == 0 || sort.getSpellID() == 0)) {
                result.add(sort);
            }
        }
        result.sort(Comparator.comparingInt(Spell.SortStats::getPACost));
        return result;
    }

    private static Map<String, PlayerBotBaseIA.MovementBehavior> buildMovementKeywordMap() {
        Map<String, PlayerBotBaseIA.MovementBehavior> map = new ConcurrentHashMap<>();

        PlayerBotBaseIA.MovementBehavior aggressive = AggressiveMovement.INSTANCE;
        map.put("aggressive", aggressive);
        map.put("default", aggressive);
        map.put("melee", aggressive);
        map.put("close", aggressive);
        map.put("closecombat", aggressive);

        PlayerBotBaseIA.MovementBehavior fleeing = FleeingMovement.INSTANCE;
        map.put("flee", fleeing);
        map.put("fleeing", fleeing);
        map.put("kite", fleeing);
        map.put("kiting", fleeing);
        map.put("ranged", fleeing);

        return map;
    }

    private enum AggressiveMovement implements PlayerBotBaseIA.MovementBehavior {
        INSTANCE;

        @Override
        public boolean tryApproach(Fight fight, Fighter fighter, Fighter target, Spell.SortStats spell) {
            return Function.getInstance().moveToAttack(fight, fighter, target, spell);
        }

        @Override
        public boolean fallback(Fight fight, Fighter fighter, Fighter target) {
            return Function.getInstance().moveNearIfPossible(fight, fighter, target);
        }
    }

    private enum FleeingMovement implements PlayerBotBaseIA.MovementBehavior {
        INSTANCE;

        @Override
        public boolean tryApproach(Fight fight, Fighter fighter, Fighter target, Spell.SortStats spell) {
            return Function.getInstance().moveToAttack(fight, fighter, target, spell);
        }

        @Override
        public boolean fallback(Fight fight, Fighter fighter, Fighter target) {
            return Function.getInstance().moveFarIfPossible(fight, fighter) > 0;
        }
    }
}
