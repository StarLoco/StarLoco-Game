package org.starloco.locos.fight.ia;

import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;

/**
 * Concrete {@link PlayerBotBaseIA} that exposes the configurable constructor so
 * {@link BotAIRegistry} can build bespoke behaviour mixes at runtime.
 */
final class PlayerBotConfiguredIA extends PlayerBotBaseIA {

    PlayerBotConfiguredIA(Fight fight, Fighter fighter, SpellSelector offensiveSpellSelector,
            MovementBehavior movementBehavior) {
        super(fight, fighter, offensiveSpellSelector, movementBehavior);
    }
}
