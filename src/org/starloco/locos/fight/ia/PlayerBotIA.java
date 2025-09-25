package org.starloco.locos.fight.ia;

import org.starloco.locos.fight.Fight;
import org.starloco.locos.fight.Fighter;

/**
 * Very small behaviour tree that allows headless player bots to drive their
 * turns using the existing AI pipeline.
 */
public final class PlayerBotIA extends PlayerBotBaseIA {

    public PlayerBotIA(Fight fight, Fighter fighter) {
        super(fight, fighter, PlayerBotBehaviors.allOffensiveSpells(), PlayerBotBehaviors.defaultMovement());
    }
}
