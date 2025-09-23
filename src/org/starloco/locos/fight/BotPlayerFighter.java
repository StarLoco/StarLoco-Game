package org.starloco.locos.fight;

import org.starloco.locos.client.Player;

/**
 * {@link PlayerFighter} variant that enables AI control for headless player bots.
 */
public final class BotPlayerFighter extends PlayerFighter {

    public BotPlayerFighter(Fight f, Player player) {
        super(f, player);
    }

    @Override
    public boolean aiControlled() {
        return true;
    }
}
