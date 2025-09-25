package org.starloco.locos.fight.ia;

import java.util.Collections;
import java.util.List;

import org.starloco.locos.client.Player;
import org.starloco.locos.fight.BotPlayerFighter;
import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.fight.ia.util.Function;
import org.starloco.locos.fight.spells.Spell;

/**
 * Shared behaviour tree used by player bot AI implementations.
 */
class PlayerBotBaseIA extends AbstractIA {

    protected static final int STEP_DELAY_MS = 600;

    private static final SpellSelector EMPTY_SPELL_SELECTOR = player -> Collections.emptyList();

    private final SpellSelector offensiveSpellSelector;
    private final MovementBehavior movementBehavior;

    PlayerBotBaseIA(Fight fight, Fighter fighter, SpellSelector offensiveSpellSelector,
            MovementBehavior movementBehavior) {
        super(fight, fighter, (byte) 5);
        this.offensiveSpellSelector = offensiveSpellSelector == null ? EMPTY_SPELL_SELECTOR : offensiveSpellSelector;
        this.movementBehavior = movementBehavior;
    }

    @Override
    public void apply() {
        if (stop) {
            endTurn();
            return;
        }

        if (!(fighter instanceof BotPlayerFighter) || fighter.isDead() || fighter.getCell() == null) {
            stop = true;
            endTurn();
            return;
        }

        if (fighter.getCurPa(fight) <= 0 && fighter.getCurPm(fight) <= 0) {
            stop = true;
            endTurn();
            return;
        }

        Fighter target = Function.getInstance().getNearestEnnemy(fight, fighter, false);
        if (target == null || target.getCell() == null) {
            stop = true;
            endTurn();
            return;
        }

        Player player = ((BotPlayerFighter) fighter).getPlayer();
        if (player == null) {
            stop = true;
            endTurn();
            return;
        }

        List<Spell.SortStats> offensive = selectOffensiveSpells(player);

        for (Spell.SortStats spell : offensive) {
            if (fight.canLaunchSpell(fighter, spell, target.getCell())
                    && fight.tryCastSpell(fighter, spell, target.getCell().getId()) == 0) {
                addNext(this::decrementCount, STEP_DELAY_MS);
                return;
            }
        }

        if (movementBehavior != null) {
            for (Spell.SortStats spell : offensive) {
                if (movementBehavior.tryApproach(fight, fighter, target, spell)) {
                    addNext(this::decrementCount, STEP_DELAY_MS);
                    return;
                }
            }

            if (movementBehavior.fallback(fight, fighter, target)) {
                addNext(this::decrementCount, STEP_DELAY_MS);
                return;
            }
        }

        stop = true;
        endTurn();
    }

    private List<Spell.SortStats> selectOffensiveSpells(Player player) {
        List<Spell.SortStats> spells = offensiveSpellSelector.select(player);
        return spells == null ? Collections.emptyList() : spells;
    }

    @FunctionalInterface
    interface SpellSelector {
        List<Spell.SortStats> select(Player player);
    }

    interface MovementBehavior {
        boolean tryApproach(Fight fight, Fighter fighter, Fighter target, Spell.SortStats spell);

        boolean fallback(Fight fight, Fighter fighter, Fighter target);
    }
}
