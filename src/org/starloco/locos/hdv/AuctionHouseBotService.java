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
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

public class AuctionHouseBotService {

    public static final int BOT_OWNER_ID = 0;
    public static final int RESTOCK_OWNER_ID = 1;
    private static final int SHARED_AH_MAP_ID = 4262;
    private static final long REFRESH_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(30);

    private static final AuctionHouseBotService INSTANCE = new AuctionHouseBotService();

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
        List<BigStore> targetStores = resolveTargetStores();
        if (targetStores.isEmpty()) {
            return;
        }

        List<AhBotData.AhBotEntry> entries = loadEntries();
        if (entries.isEmpty()) {
            return;
        }

        int totalRemoved = 0;
        int totalCreated = 0;

        for (BigStore store : targetStores) {
            RefreshResult result = refreshStore(store, entries);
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
                Main.logger.warn("Shared auction house map {} not found. Skipping AH bot refresh.", SHARED_AH_MAP_ID);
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
        long cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
        int removed = store.removeBotListingsOlderThan(cutoff, BOT_OWNER_ID);
        int created = 0;

        for (AhBotData.AhBotEntry entry : entries) {
            if (entry.getAveragePrice() <= 0) {
                continue;
            }

            ObjectTemplate template = World.world.getObjTemplate(entry.getTemplateId());
            if (template == null) {
                continue;
            }

            for (BigStoreListingLotSize lotSize : BigStoreListingLotSize.values()) {
                double chance = clampAhbotChance(getAhbotChance(lotSize));
                if (chance <= 0D) {
                    continue;
                }

                if (chance < 1D && ThreadLocalRandom.current().nextDouble() >= chance) {
                    continue;
                }

                GameObject item = template.createNewItem(lotSize.amount, false);
                if (item == null) {
                    continue;
                }

                World.world.addGameObject(item);

                long price = Math.round(entry.getAveragePrice() * Config.ahbotPriceRate * lotSize.amount);
                if (price <= 0 || price > Integer.MAX_VALUE) {
                    World.world.removeGameObject(item.getGuid());
                    continue;
                }

                BigStoreListing listing = new BigStoreListing((int) price, (byte) lotSize.value, BOT_OWNER_ID, item);
                if (store.addEntry(listing)) {
                    created++;
                } else {
                    World.world.removeGameObject(item.getGuid());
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
