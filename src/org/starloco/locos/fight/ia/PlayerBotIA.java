package org.starloco.locos.fight.ia;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.starloco.locos.client.Player;
import org.starloco.locos.fight.BotPlayerFighter;
import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;
import org.starloco.locos.fight.ia.util.Function;
import org.starloco.locos.fight.spells.Spell;

/**
 * Very small behaviour tree that allows headless player bots to drive their
 * turns using the existing AI pipeline.
 */
public final class PlayerBotIA extends AbstractIA {

    private static final int STEP_DELAY_MS = 600;

    public PlayerBotIA(Fight fight, Fighter fighter) {
        super(fight, fighter, (byte) 5);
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

        List<Spell.SortStats> offensive = offensiveSpells(((BotPlayerFighter) fighter).getPlayer());

        for (Spell.SortStats spell : offensive) {
            if (fight.canLaunchSpell(fighter, spell, target.getCell())
                    && fight.tryCastSpell(fighter, spell, target.getCell().getId()) == 0) {
                addNext(this::decrementCount, STEP_DELAY_MS);
                return;
            }
        }

        for (Spell.SortStats spell : offensive) {
            if (Function.getInstance().moveToAttack(fight, fighter, target, spell)) {
                addNext(this::decrementCount, STEP_DELAY_MS);
                return;
            }
        }

        if (Function.getInstance().moveNearIfPossible(fight, fighter, target)) {
            addNext(this::decrementCount, STEP_DELAY_MS);
            return;
        }

        stop = true;
        endTurn();
    }

    private List<Spell.SortStats> offensiveSpells(Player player) {
        return player.getSpells().stream()
                .filter(sort -> sort != null && sort.getSpell() != null)
                .filter(sort -> sort.getSpell().getType() == 0 || sort.getSpellID() == 0)
                .sorted(Comparator.comparingInt(Spell.SortStats::getPACost))
                .collect(Collectors.toList());
    }
}
