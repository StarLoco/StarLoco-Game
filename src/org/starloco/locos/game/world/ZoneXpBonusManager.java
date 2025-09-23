package org.starloco.locos.game.world;

import ch.qos.logback.classic.Logger;
import org.slf4j.LoggerFactory;
import org.starloco.locos.area.SubArea;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.kernel.Config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles rotating zone based experience multipliers.
 */
public class ZoneXpBonusManager {

    private final Logger logger = (Logger) LoggerFactory.getLogger(ZoneXpBonusManager.class);
    private final World world;
    private final Map<Integer, ZoneXpBonus> activeBonuses = new ConcurrentHashMap<>();

    private volatile long rotationEndsAt;
    private ScheduledFuture<?> rotationTask;

    ZoneXpBonusManager(World world) {
        this.world = world;
    }

    public void start() {
        if (!Config.zoneXpBonusEnabled) {
            logger.info("Zone XP bonus system disabled via configuration.");
            return;
        }
        if (Config.zoneXpBonusRotationMinutes <= 0) {
            logger.warn("Zone XP bonus rotation is enabled but the configured rotation duration ({} minutes) is invalid.",
                    Config.zoneXpBonusRotationMinutes);
            return;
        }
        logger.debug("Starting zone XP bonus manager (rotation every {} minutes).", Config.zoneXpBonusRotationMinutes);
        refreshBonuses();
        long rotationMs = TimeUnit.MINUTES.toMillis(Config.zoneXpBonusRotationMinutes);
        if (rotationTask != null) {
            rotationTask.cancel(false);
        }
        rotationTask = world.scheduler.scheduleAtFixedRate(this::safeRefresh, rotationMs, rotationMs, TimeUnit.MILLISECONDS);
    }

    private void safeRefresh() {
        try {
            refreshBonuses();
        } catch (Exception e) {
            logger.error("Unable to refresh zone XP bonuses", e);
        }
    }

    public void refreshBonuses() {
        long rotationMs = TimeUnit.MINUTES.toMillis(Math.max(1, Config.zoneXpBonusRotationMinutes));
        rotationEndsAt = System.currentTimeMillis() + rotationMs;

        if (Config.zoneXpBonusCount <= 0) {
            logger.info("Zone XP bonus rotation skipped: the configured number of zones per rotation is {}.",
                    Config.zoneXpBonusCount);
            activeBonuses.clear();
            announceNoBonus();
            return;
        }

        List<SubArea> candidates = new ArrayList<>(world.getSubAreas().values());
        candidates.removeIf(subArea -> subArea == null || subArea.getMaps().isEmpty());
        Set<Integer> whitelist = Config.zoneXpBonusWhitelist;
        if (!whitelist.isEmpty()) {
            int eligibleBeforeFilter = candidates.size();
            candidates.removeIf(subArea -> !whitelist.contains(subArea.getId()));
            if (candidates.isEmpty()) {
                logger.warn("Zone XP bonus rotation skipped: whitelist {} removed all {} eligible sub-areas.",
                        whitelist, eligibleBeforeFilter);
                activeBonuses.clear();
                announceNoBonus();
                return;
            }
            if (logger.isDebugEnabled()) {
                logger.debug("Zone XP bonus whitelist active: {} sub-areas allowed ({} filtered out).", candidates.size(),
                        eligibleBeforeFilter - candidates.size());
            }
        }
        if (candidates.isEmpty()) {
            logger.warn("Zone XP bonus rotation skipped: no eligible sub-areas were found.");
            activeBonuses.clear();
            announceNoBonus();
            return;
        }

        Collections.shuffle(candidates, ThreadLocalRandom.current());
        int selectionSize = Math.min(Config.zoneXpBonusCount, candidates.size());
        activeBonuses.clear();
        for (int i = 0; i < selectionSize; i++) {
            SubArea subArea = candidates.get(i);
            double multiplier = rollMultiplier();
            activeBonuses.put(subArea.getId(), new ZoneXpBonus(subArea.getId(), multiplier, rotationEndsAt));
        }

        announceBonuses();
    }

    public double getMultiplier(GameMap map) {
        if (map == null || map.getSubArea() == null) {
            return 1.0d;
        }
        ZoneXpBonus bonus = activeBonuses.get(map.getSubArea().getId());
        if (bonus == null || bonus.isExpired()) {
            return 1.0d;
        }
        return bonus.getMultiplier();
    }

    public Map<Integer, ZoneXpBonus> getActiveBonuses() {
        return Collections.unmodifiableMap(activeBonuses);
    }

    public long getRotationEndsAt() {
        return rotationEndsAt;
    }

    private double rollMultiplier() {
        double min = Config.zoneXpBonusMinMultiplier;
        double max = Config.zoneXpBonusMaxMultiplier;
        if (min <= 0) {
            min = 1.0d;
        }
        if (max < min) {
            max = min;
        }
        if (min == max) {
            return min;
        }
        return ThreadLocalRandom.current().nextDouble(min, max);
    }

    private void announceBonuses() {
        if (activeBonuses.isEmpty()) {
            announceNoBonus();
            return;
        }
        world.sendMessageToAll("world.zoneXpBonus.rotation.start", Config.zoneXpBonusRotationMinutes);
        activeBonuses.values().forEach(bonus -> {
            SubArea subArea = world.getSubArea(bonus.getSubAreaId());
            if (subArea != null) {
                int percent = (int) Math.round((bonus.getMultiplier() - 1d) * 100d);
                world.sendMessageToAll("world.zoneXpBonus.rotation.entry", subArea.getName(), percent,
                        Config.zoneXpBonusRotationMinutes);
            }
        });
    }

    private void announceNoBonus() {
        world.sendMessageToAll("world.zoneXpBonus.rotation.none", Config.zoneXpBonusRotationMinutes);
    }

    private String formatMultiplier(double multiplier) {
        return String.format(Locale.US, "%.2f", multiplier);
    }

    public static final class ZoneXpBonus {
        private final int subAreaId;
        private final double multiplier;
        private final long expiresAt;

        private ZoneXpBonus(int subAreaId, double multiplier, long expiresAt) {
            this.subAreaId = subAreaId;
            this.multiplier = multiplier;
            this.expiresAt = expiresAt;
        }

        public int getSubAreaId() {
            return subAreaId;
        }

        public double getMultiplier() {
            return multiplier;
        }

        public boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
