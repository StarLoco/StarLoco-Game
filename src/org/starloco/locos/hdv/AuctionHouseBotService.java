package org.starloco.locos.hdv;

import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.AhBotData;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.ObjectTemplate;
import org.starloco.locos.util.TimerWaiter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public class AuctionHouseBotService {

    public static final int BOT_OWNER_ID = 0;
    public static final int RESTOCK_OWNER_ID = 1;
    private static final int SHARED_AH_MAP_ID = 4262;
    private static final long REFRESH_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(30);

    private static final AuctionHouseBotService INSTANCE = new AuctionHouseBotService();
    private static final Set<Integer> BOT_OWNER_IDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(BOT_OWNER_ID, RESTOCK_OWNER_ID)));

    private ScheduledFuture<?> refreshTask;

    private AuctionHouseBotService() {
    }

    public static AuctionHouseBotService getInstance() {
        return INSTANCE;
    }

    public static boolean isBotOwner(int ownerId) {
        return ownerId == BOT_OWNER_ID || ownerId == RESTOCK_OWNER_ID;
    }

    public synchronized void start() {
        if (refreshTask != null) {
            refreshTask.cancel(false);
        }
        scheduleNext(0);
    }

    private synchronized void scheduleNext(long delayMillis) {
        refreshTask = TimerWaiter.addNext(() -> {
            try {
                refreshAll();
            } catch (Exception e) {
                Main.logger.error("AH bot automatic refresh failed", e);
            } finally {
                scheduleNext(REFRESH_INTERVAL_MILLIS);
            }
        }, delayMillis, TimeUnit.MILLISECONDS);
    }

    public void refreshAll() {
        Main.logger.debug("Starting AH bot refresh cycle.");
        List<BigStore> targetStores = resolveTargetStores();
        if (targetStores.isEmpty()) {
            Main.logger.debug("No target stores resolved for AH bot refresh.");
            return;
        }

        Main.logger.debug("Refreshing AH bot listings for " + targetStores.size() + " stores.");
        List<AhBotData.AhBotEntry> entries = loadEntries();
        if (entries.isEmpty()) {
            Main.logger.debug("No AH bot entries available for refresh.");
            return;
        }

        int totalRemoved = 0;
        int totalCreated = 0;

        for (BigStore store : targetStores) {
            RefreshResult result = refreshStore(store, entries);
            Main.logger.debug("AH bot refresh result for store " + store.getHdvId() + ": removed " + result.getRemovedListings() + ", created " + result.getCreatedListings() + ".");
            totalRemoved += result.getRemovedListings();
            totalCreated += result.getCreatedListings();
        }

        Main.logger.debug(
                "AH bot refreshed " + targetStores.size() +
                        " stores, removed " + totalRemoved +
                        " and created " + totalCreated + " listings."
        );
    }

    public Optional<RefreshResult> refresh(BigStore store) {
        if (store == null) {
            return Optional.empty();
        }

        List<AhBotData.AhBotEntry> entries = loadEntries();
        if (entries.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(refreshStore(store, entries));
    }

    private List<BigStore> resolveTargetStores() {
        if (Config.auctionHousesShared) {
            BigStore sharedStore = World.world.getHdv(SHARED_AH_MAP_ID);
            if (sharedStore == null) {
                Main.logger.warn("Shared auction house map " + SHARED_AH_MAP_ID + " not found. Skipping AH bot refresh.");
                return Collections.emptyList();
            }
            return Collections.singletonList(sharedStore);
        }
        return new ArrayList<>(World.world.getHdvs());
    }

    private List<AhBotData.AhBotEntry> loadEntries() {
        AhBotData data = DatabaseManager.get(AhBotData.class);
        data.loadFully();
        return data.getEntries();
    }

    private RefreshResult refreshStore(BigStore store, List<AhBotData.AhBotEntry> entries) {
        int removed = 0;
        int created = 0;

        for (AhBotData.AhBotEntry entry : entries) {
            if (entry.getAveragePrice() <= 0) {
                Main.logger.debug("Skipping template " + entry.getTemplateId() + " due to non-positive average price " + entry.getAveragePrice() + ".");
                continue;
            }

            ObjectTemplate template = World.world.getObjTemplate(entry.getTemplateId());
            if (template == null) {
                Main.logger.warn("Template " + entry.getTemplateId() + " referenced by AH bot does not exist. Skipping.");
                continue;
            }

            for (BigStoreListingLotSize lotSize : BigStoreListingLotSize.values()) {
                double baseChance = clampAhbotChance(getAhbotChance(lotSize));
                if (baseChance <= 0D) {
                    Main.logger.debug("Chance is zero for template " + entry.getTemplateId() + " lot " + lotSize + ". Skipping.");
                    continue;
                }

                int existingListings = store.countListingsForTemplate(entry.getTemplateId(), lotSize, BOT_OWNER_IDS);
                int softCap = getSoftCap(lotSize);
                int hardCap = getHardCap(lotSize);
                double throttle = computeThrottle(existingListings, softCap, hardCap);
                double effectiveChance = clampAhbotChance(baseChance * throttle);

                Main.logger.debug("AH bot throttle for template " + entry.getTemplateId() + " lot " + lotSize
                        + ": existing=" + existingListings
                        + ", softCap=" + softCap
                        + ", hardCap=" + hardCap
                        + ", baseChance=" + baseChance
                        + ", throttle=" + throttle
                        + ", effectiveChance=" + effectiveChance + ".");

                if (effectiveChance <= 0D) {
                    Main.logger.debug("Effective chance is zero after throttle for template " + entry.getTemplateId() + " lot " + lotSize + ". Skipping.");
                    continue;
                }

                if (effectiveChance < 1D && ThreadLocalRandom.current().nextDouble() >= effectiveChance) {
                    Main.logger.trace("Random roll prevented listing for template " + entry.getTemplateId() + " lot " + lotSize + ".");
                    continue;
                }

                GameObject item = template.createNewItem(lotSize.amount, false);
                if (item == null) {
                    Main.logger.warn("Failed to create game object for template " + entry.getTemplateId() + " lot " + lotSize + ".");
                    continue;
                }

                World.world.addGameObject(item);

                long price = Math.round(entry.getAveragePrice() * Config.ahbotPriceRate * lotSize.amount);
                if (price <= 0 || price > Integer.MAX_VALUE) {
                    World.world.removeGameObject(item.getGuid());
                    Main.logger.warn("Calculated price " + price + " out of range for template " + entry.getTemplateId() + " lot " + lotSize + ".");
                    continue;
                }

                BigStoreListing listing = new BigStoreListing((int) price, (byte) lotSize.value, BOT_OWNER_ID, item);
                if (store.addEntry(listing)) {
                    Main.logger.debug("Added AH bot listing for template " + entry.getTemplateId() + " lot " + lotSize + " at price " + price + " in store " + store.getHdvId() + ".");
                    created++;
                } else {
                    World.world.removeGameObject(item.getGuid());
                    Main.logger.warn("Failed to add AH bot listing for template " + entry.getTemplateId() + " lot " + lotSize + " in store " + store.getHdvId() + ".");
                }
            }
        }

        return new RefreshResult(removed, created);
    }

    private double getAhbotChance(BigStoreListingLotSize lotSize) {
        switch (lotSize) {
            case SingleItem:
                return Config.ahbotStackChanceSingle;
            case TenItems:
                return Config.ahbotStackChanceTen;
            case HundredItems:
                return Config.ahbotStackChanceHundred;
            default:
                return 0D;
        }
    }

    private int getSoftCap(BigStoreListingLotSize lotSize) {
        switch (lotSize) {
            case SingleItem:
                return Config.ahbotStackSoftCapSingle;
            case TenItems:
                return Config.ahbotStackSoftCapTen;
            case HundredItems:
                return Config.ahbotStackSoftCapHundred;
            default:
                return Integer.MAX_VALUE;
        }
    }

    private int getHardCap(BigStoreListingLotSize lotSize) {
        switch (lotSize) {
            case SingleItem:
                return Config.ahbotStackHardCapSingle;
            case TenItems:
                return Config.ahbotStackHardCapTen;
            case HundredItems:
                return Config.ahbotStackHardCapHundred;
            default:
                return Integer.MAX_VALUE;
        }
    }

    private double computeThrottle(int existing, int softCap, int hardCap) {
        if (hardCap <= softCap) {
            return existing >= hardCap ? 0D : 1D;
        }
        if (existing <= softCap) {
            return 1D;
        }
        if (existing >= hardCap) {
            return 0D;
        }
        double range = hardCap - softCap;
        double remaining = hardCap - existing;
        return remaining / range;
    }

    private double clampAhbotChance(double chance) {
        if (Double.isNaN(chance) || chance <= 0D) {
            return 0D;
        }
        if (chance >= 1D) {
            return 1D;
        }
        return chance;
    }

    public static class RefreshResult {
        private final int removedListings;
        private final int createdListings;

        public RefreshResult(int removedListings, int createdListings) {
            this.removedListings = removedListings;
            this.createdListings = createdListings;
        }

        public int getRemovedListings() {
            return removedListings;
        }

        public int getCreatedListings() {
            return createdListings;
        }
    }
}
