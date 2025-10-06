package org.starloco.locos.hdv;

import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.AhBotBuyBackScoreData;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Main;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

public class AhBotBuyBackScoreService {

    private static final AhBotBuyBackScoreService INSTANCE = new AhBotBuyBackScoreService();

    private final ConcurrentMap<Integer, AtomicInteger> scores = new ConcurrentHashMap<>();

    private AhBotBuyBackScoreService() {
    }

    public static AhBotBuyBackScoreService getInstance() {
        return INSTANCE;
    }

    public void initialize(List<AhBotBuyBackScoreData.BuyBackScoreEntry> entries) {
        scores.clear();
        entries.stream()
                .filter(Objects::nonNull)
                .filter(entry -> entry.getScore() > 0)
                .forEach(entry -> scores.put(entry.getTemplateId(), new AtomicInteger(entry.getScore())));

        Main.logger.debug("AH bot buy-back score service initialized with " + scores.size() + " active entries.");
    }

    public void recordPurchase(BigStoreListing listing) {
        if (listing == null || listing.getGameObject() == null) {
            return;
        }

        BigStoreListingLotSize lotSize = listing.getLotSize();
        int points = getPointsForLotSize(lotSize);
        if (points <= 0) {
            Main.logger.debug("No buy-back points configured for lot size " + lotSize + ". Skipping purchase recording for template " + listing.getGameObject().getTemplate().getId() + ".");
            return;
        }

        int templateId = listing.getGameObject().getTemplate().getId();
        int newValue = addPointsInternal(templateId, points);
        Main.logger.debug("Added " + points + " buy-back points for template " + templateId + " after sale of lot " + lotSize + ". New score: " + newValue + ".");
    }

    public boolean hasAvailableScore(int templateId) {
        AtomicInteger counter = scores.get(templateId);
        return counter != null && counter.get() > 0;
    }

    public boolean consumeScore(int templateId) {
        AtomicInteger counter = scores.get(templateId);
        if (counter == null) {
            return false;
        }

        while (true) {
            int current = counter.get();
            if (current <= 0) {
                return false;
            }
            if (counter.compareAndSet(current, current - 1)) {
                if (current - 1 <= 0) {
                    scores.remove(templateId, counter);
                }
                persistDelta(templateId, -1);
                Main.logger.debug("Consumed one buy-back point for template " + templateId + ". Remaining score: " + Math.max(current - 1, 0) + ".");
                return true;
            }
        }
    }

    public void restoreScore(int templateId, int amount) {
        if (amount <= 0) {
            return;
        }
        int newValue = addPointsInternal(templateId, amount);
        Main.logger.debug("Restored " + amount + " buy-back points for template " + templateId + ". New score: " + newValue + ".");
    }

    private int addPointsInternal(int templateId, int points) {
        if (points <= 0) {
            return getCurrentScore(templateId);
        }

        AtomicInteger counter = scores.computeIfAbsent(templateId, k -> new AtomicInteger());
        int updated = counter.addAndGet(points);
        persistDelta(templateId, points);
        return updated;
    }

    private int getCurrentScore(int templateId) {
        AtomicInteger counter = scores.get(templateId);
        return counter == null ? 0 : counter.get();
    }

    private int getPointsForLotSize(BigStoreListingLotSize lotSize) {
        if (lotSize == null) {
            return 0;
        }
        int base;
        switch (lotSize) {
            case SingleItem:
                base = Config.ahbotBuyBackPointsSingle;
                break;
            case TenItems:
                base = Config.ahbotBuyBackPointsTen;
                break;
            case HundredItems:
                base = Config.ahbotBuyBackPointsHundred;
                break;
            default:
                base = 0;
                break;
        }
        if (base <= 0) {
            return 0;
        }
        return base * lotSize.amount;
    }

    private void persistDelta(int templateId, int delta) {
        DatabaseManager.get(AhBotBuyBackScoreData.class).incrementScore(templateId, delta);
    }
}
