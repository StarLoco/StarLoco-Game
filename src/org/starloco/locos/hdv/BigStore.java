package org.starloco.locos.hdv;

import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.BigStoreListingData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.entity.monster.Monster;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Main;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.object.entity.SoulStone;
import org.starloco.locos.util.Pair;

import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class BigStore {

    /**
     * TODO:
     *  - If items are sold at a too lower price, the server directly buy it for the milice
     *  - Remove items after X days if not bought
     */

    private interface CategoryFilter {
        boolean apply(int categoryId, BigStoreListing listing);
    }

    public static class CheapestListings {
        public final int lineId;
        public final int itemTemplateId;
        public final String stats;
        public final int[] minPrices;

        public CheapestListings(int lineId, int itemTemplateId, String stats, int[] minPrices) {
            this.lineId = lineId;
            this.itemTemplateId = itemTemplateId;
            this.stats = stats;
            this.minPrices = minPrices;
        }
    }

    private static class ListingEntry {
        private final BigStore store;
        private final BigStoreListing listing;

        private ListingEntry(BigStore store, BigStoreListing listing) {
            this.store = store;
            this.listing = listing;
        }
    }

    private static final DecimalFormat pattern = new DecimalFormat("0.0");
    // defaultCategoryFilter returns true if categoryId == template.type
    private static final CategoryFilter defaultCategoryFilter = (c, e) -> c == e.getGameObject().getTemplate().getType();

    private final int hdvId;
    private final float taxe;
    private final short duration;
    private final short maxAccountItem;
    private final List<Integer> categories;
    private final short lvlMax;
    private final AtomicInteger nextLineID = new AtomicInteger(1);
    // K: LineID, V: Pair<TemplateID, Stats>
    private final HashMap<Integer, Pair<Integer, String>> lineIDToItemDesc = new HashMap<>();
    private final HashMap<Pair<Integer, String>, Integer> statHashToLineID = new HashMap<>();
    private final LinkedList<BigStoreListing> listings = new LinkedList<>();
    private final Object listingsLock = new Object();

    public BigStore(int hdvID, float taxe, short duration, short maxItemCompte, short lvlMax, String strCategory) {
        this.hdvId = hdvID;
        this.taxe = taxe;
        this.maxAccountItem = maxItemCompte;
        this.duration = duration;
        this.categories = Arrays.stream(strCategory.split(",")).map(Integer::parseInt).collect(Collectors.toList());
        this.lvlMax = lvlMax;
    }

    public int getHdvId() {
        return hdvId;
    }

    public float getTaxe() {
        return taxe;
    }

    public short getDuration() {
        return duration;
    }

    public short getMaxAccountItem() {
        return maxAccountItem;
    }

    private List<Integer> getEffectiveCategories() {
        if (!Config.auctionHousesShared) {
            return categories;
        }
        return World.world.getHdvs().stream()
                .flatMap(store -> store.categories.stream())
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    public String getStrCategory() {
        return getEffectiveCategories().stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public short getLvlMax() {
        return lvlMax;
    }

    public int countListingsForTemplate(int templateId, BigStoreListingLotSize lotSize, Set<Integer> ownerIds) {
        if (ownerIds == null || ownerIds.isEmpty()) {
            return 0;
        }

        if (!Config.auctionHousesShared) {
            synchronized (listingsLock) {
                return (int) listings.stream()
                        .filter(listing -> ownerIds.contains(listing.getOwner()))
                        .filter(listing -> listing.getLotSize() == lotSize)
                        .filter(listing -> {
                            GameObject object = listing.getGameObject();
                            return object != null && object.getTemplate() != null
                                    && object.getTemplate().getId() == templateId;
                        })
                        .count();
            }
        }

        int total = 0;
        for (BigStore store : World.world.getHdvs()) {
            synchronized (store.listingsLock) {
                total += (int) store.listings.stream()
                        .filter(listing -> ownerIds.contains(listing.getOwner()))
                        .filter(listing -> listing.getLotSize() == lotSize)
                        .filter(listing -> {
                            GameObject object = listing.getGameObject();
                            return object != null && object.getTemplate() != null
                                    && object.getTemplate().getId() == templateId;
                        })
                        .count();
            }
        }
        return total;
    }

    private List<ListingEntry> snapshotListings() {
        if (!Config.auctionHousesShared) {
            synchronized (listingsLock) {
                return listings.stream().map(listing -> new ListingEntry(this, listing)).collect(Collectors.toList());
            }
        }

        List<ListingEntry> entries = new ArrayList<>();
        for (BigStore store : World.world.getHdvs()) {
            synchronized (store.listingsLock) {
                store.listings.stream().map(listing -> new ListingEntry(store, listing)).forEach(entries::add);
            }
        }
        return entries;
    }

    private Stream<ListingEntry> getEntriesByTemplateEntries(int categoryId, int template) {
        CategoryFilter filter = categoryFilters(categoryId);
        Function<BigStoreListing, Stream<Integer>> templateMapper = categoryTemplateMapper(categoryId);
        return snapshotListings().stream()
                .filter(entry -> filter.apply(categoryId, entry.listing))
                .filter(entry -> templateMapper.apply(entry.listing).anyMatch(i -> i == template));
    }

    private Stream<BigStoreListing> getEntriesByTemplate(int categoryId, int template) {
        return getEntriesByTemplateEntries(categoryId, template).map(entry -> entry.listing);
    }

    private int encodeLineId(BigStore store, BigStoreListing listing) {
        if (!Config.auctionHousesShared) {
            return listing.getLineId();
        }
        return (store.getHdvId() << 16) | (listing.getLineId() & 0xFFFF);
    }

    public List<CheapestListings> linesForTemplate(int category, int templateId) {
        return getEntriesByTemplateEntries(category, templateId)
                .collect(Collectors.groupingBy(entry -> encodeLineId(entry.store, entry.listing)))
                .entrySet().stream()
                .map(lineEntries -> {
                    ListingEntry sample = lineEntries.getValue().get(0);
                    Pair<Integer, String> desc = sample.store.lineIDToItemDesc.get(sample.listing.getLineId());
                    if (desc == null) {
                        return null;
                    }

                    Map<BigStoreListingLotSize, Optional<ListingEntry>> cheapestByQuantity = lineEntries.getValue().stream()
                            .collect(Collectors.groupingBy(entry -> entry.listing.getLotSize(),
                                    Collectors.minBy(Comparator.comparingInt(e -> e.listing.getPrice()))));

                    int[] cheapest = Arrays.stream(BigStoreListingLotSize.values())
                            .mapToInt(size -> cheapestByQuantity.getOrDefault(size, Optional.empty())
                                    .map(e -> e.listing.getPrice()).orElse(0))
                            .toArray();

                    return new CheapestListings(lineEntries.getKey(), desc.first, desc.second, cheapest);
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    private Optional<ListingEntry> cheapestListing(int category, int templateId, int ligneId, BigStoreListingLotSize amount) {
        return getEntriesByTemplateEntries(category, templateId)
            .filter(entry -> encodeLineId(entry.store, entry.listing) == ligneId)
            .filter(entry -> entry.listing.getLotSize() == amount)
            .min(Comparator.comparingInt(entry -> entry.listing.getPrice()));
    }

    private CategoryFilter categoryFilters(int category) {
        switch (category) {
            // Normal soul stone: List if it contains at least one monster that is not a boss nor an ArchMonster
            case 85:
                return (c, e) -> SoulStone.safeCast(e.getGameObject())
                        .map(SoulStone::getMonsterIDs).orElse(Stream.empty()).map(World.world::getMonstre)
                        .filter(Objects::nonNull)
                        .anyMatch(m -> !m.isBoss() && !m.isArchMonster());
            // Dungeon soul stone: List if it contains at least one monster that is a boss
            case 124:
                return (c, e) -> SoulStone.safeCast(e.getGameObject())
                        .map(SoulStone::getMonsterIDs).orElse(Stream.empty()).map(World.world::getMonstre)
                        .filter(Objects::nonNull)
                        .anyMatch(Monster::isBoss);
            // ArchMonster soul stone: List if it contains at least one monster that is a boss
            case 125:
                return (c, e) -> SoulStone.safeCast(e.getGameObject())
                        .map(SoulStone::getMonsterIDs).orElse(Stream.empty()).map(World.world::getMonstre)
                        .filter(Objects::nonNull)
                        .anyMatch(Monster::isArchMonster);
        }
        return defaultCategoryFilter;
    }

    private Function<BigStoreListing, Stream<Integer>> categoryTemplateMapper(int category) {
        switch (category) {
            case 85:
            case 124:
            case 125:
                return (BigStoreListing e) -> SoulStone.safeCast(e.getGameObject()).map(SoulStone::getMonsterIDs).orElse(Stream.empty());
            default:
                return (BigStoreListing e) -> Stream.of(e.getGameObject().getTemplate().getId());
        }

    }

    public boolean addEntry(BigStoreListing toAdd) {
        toAdd.setHdvId(this.getHdvId());
        GameObject obj = Objects.requireNonNull(toAdd.getGameObject());
        synchronized (listingsLock) {
            // If it doesn't have a guid yet, save it and get one
            if(toAdd.getId() == -1) {
                boolean saved = DatabaseManager.get(BigStoreListingData.class).insert(toAdd);
                if(!saved) {
                    // We failed to save, the listing didn't get a guid.
                    return false;
                }
            }

            Pair<Integer, String> key = new Pair<>(obj.getTemplate().getId(), obj.encodeStats());
            int lineId = statHashToLineID.computeIfAbsent(key, (ignored) -> {
                int id = nextLineID.getAndIncrement();
                lineIDToItemDesc.put(id, key);
                return id;
            });
            toAdd.setLineId(lineId);
            if (lineId == 0) throw new IllegalStateException("LineID should not be 0");
            listings.add(toAdd);

        }
        World.world.addHdvItem(toAdd.getOwner(), this.getHdvId(), toAdd);
        return true;
    }

    public boolean removeListing(Account account, int listingId) {
        Player player = account.getCurrentPlayer();
        if (player == null) return false;

        List<BigStoreListing> accountListings = Config.auctionHousesShared
                ? account.getAllHdvEntries()
                : account.getHdvEntries(this.hdvId);
        if (accountListings.isEmpty()) return false;

        Optional<BigStoreListing> listingOpt = accountListings.stream()
                .filter(e -> e.getId() == listingId)
                .findFirst();
        if (!listingOpt.isPresent()) return false;

        BigStoreListing listing = listingOpt.get();
        BigStore ownerStore = Config.auctionHousesShared ? World.world.getHdv(listing.getHdvId()) : this;
        if (ownerStore == null) {
            return false;
        }

        synchronized (ownerStore.listingsLock) {
            if (!ownerStore.listings.contains(listing)) {
                return false;
            }
            if (!ownerStore.deleteListing(listing)) {
                return false;
            }
        }

        GameObject obj = listing.getGameObject();
        if (account.getCurrentPlayer().addObjetSimiler(obj, true, -1)) {
            World.world.removeGameObject(obj.getGuid());
        } else {
            account.getCurrentPlayer().addItem(obj, true);
        }

        DatabaseManager.get(PlayerData.class).update(player);
        return true;
    }

    private boolean deleteListing(BigStoreListing listing) {
        if(!this.listings.remove(listing)) return false;

        World.world.removeHdvItem(listing.getOwner(), listing.getHdvId(), listing);
        DatabaseManager.get(BigStoreListingData.class).delete(listing);
        return true;
    }

    public Optional<CheapestListings> getCheapestListings(int categoryId, int templateId, int lineId) {
        return linesForTemplate(categoryId, templateId).stream().filter(c -> c.lineId == lineId).findFirst();
    }

    public Optional<BigStoreListing> buyItem(int category, int templateId, int lineID, BigStoreListingLotSize amount, int price, Player newOwner) {
        String buyerName = newOwner != null ? newOwner.getName() : "Unknown";
        Main.logger.debug(buyerName + " requested to buy template " + templateId + " line " + lineID +
                " lot " + amount + " in category " + category + " for " + price + " kamas.");

        Optional<ListingEntry> entryOpt = cheapestListing(category, templateId, lineID, amount);
        if (!entryOpt.isPresent()) {
            Main.logger.debug("No listing found for template " + templateId + " line " + lineID + " lot " + amount +
                    " in category " + category + ".");
            return Optional.empty();
        }

        ListingEntry entry = entryOpt.get();
        BigStore store = entry.store;
        BigStoreListing listing = entry.listing;

        boolean soldByBot = false;
        synchronized (store.listingsLock) {
            if (!store.listings.contains(listing)) {
                Main.logger.debug("Listing " + listing.getId() + " is no longer available in store " + store.getHdvId() + ".");
                return Optional.empty();
            }

            if (listing.getGameObject() == null) {
                Main.logger.warn("Listing " + listing.getId() + " in store " + store.getHdvId() + " has no associated game object. Skipping purchase.");
                return Optional.empty();
            }

            if (listing.getPrice() != price) {
                Main.logger.debug("Price mismatch for listing " + listing.getId() + " (expected " + listing.getPrice() + ", provided " + price + ").");
                return Optional.empty();
            }

            if(!newOwner.modKamasDisplay(-price)) {
                Main.logger.debug("Player " + newOwner.getName() + " does not have enough kamas to buy listing " + listing.getId() + " costing " + price + ".");
                return Optional.empty();
            }

            Optional<Account> prevOwner = Optional.ofNullable(World.world.ensureAccountLoaded(listing.getOwner()));
            prevOwner.ifPresent(p -> p.setBankKamas(p.getBankKamas() + price));

            GameObject obj = listing.getGameObject();
            newOwner.addItem(obj, true, false);
            obj.setPosition(Constant.ITEM_POS_NO_EQUIPED);
            obj.getTemplate().newSold(listing.getLotSize().amount, price);

            soldByBot = AuctionHouseBotService.isBotOwner(listing.getOwner());
            if (!store.deleteListing(listing)) {
                Main.logger.warn("Failed to delete listing " + listing.getId() + " after purchase. Refunding player " + newOwner.getName() + ".");
                newOwner.modKamasDisplay(price);
                return Optional.empty();
            }
        }

        AhBotBuyBackScoreService.getInstance().recordPurchase(listing);

        Main.logger.debug("Listing " + listing.getId() + " sold to " + newOwner.getName() + " for " + price + " kamas (bot seller: " + soldByBot + ").");

        if (soldByBot) {
            Main.logger.debug("Listing " + listing.getId() + " was sold by the AH bot. Checking for player listings to buy back.");
            store.restockFromPlayerListingIfPossible(price);
        }

        return Optional.of(listing);
    }

    private void restockFromPlayerListingIfPossible(int soldPrice) {
        if (soldPrice <= 0) {
            Main.logger.debug("Skipping AH bot restock because sold price " + soldPrice + " is not positive.");
            return;
        }

        Main.logger.debug("Attempting AH bot restock for store " + this.hdvId + " after sale worth " + soldPrice + " kamas.");

        BigStoreListing candidate;
        GameObject restockItem;
        BigStoreListingLotSize lotSize;
        int purchasePrice;
        int sellerId;
        int templateId;

        AhBotBuyBackScoreService buyBackService = AhBotBuyBackScoreService.getInstance();

        synchronized (listingsLock) {
            Optional<BigStoreListing> candidateOpt = listings.stream()
                    .filter(listing -> !AuctionHouseBotService.isBotOwner(listing.getOwner()))
                    .filter(listing -> listing.getPrice() < soldPrice)
                    .filter(listing -> listing.getGameObject() != null)
                    .filter(listing -> buyBackService.hasAvailableScore(listing.getGameObject().getTemplate().getId()))
                    .max(Comparator.comparingInt(BigStoreListing::getPrice));

            if (!candidateOpt.isPresent()) {
                Main.logger.debug("No eligible player listing found for AH bot buy-back in store " + this.hdvId + ".");
                return;
            }

            candidate = candidateOpt.get();
            restockItem = candidate.getGameObject();
            if (restockItem == null) {
                Main.logger.warn("Candidate listing " + candidate.getId() + " in store " + this.hdvId + " has no game object. Skipping buy-back.");
                return;
            }

            lotSize = candidate.getLotSize();
            purchasePrice = candidate.getPrice();
            sellerId = candidate.getOwner();
            templateId = restockItem.getTemplate().getId();

            if (!buyBackService.consumeScore(templateId)) {
                Main.logger.debug("Buy-back score exhausted for template " + templateId + ". Cannot restock from listing " + candidate.getId() + ".");
                return;
            }

            if (!deleteListing(candidate)) {
                Main.logger.warn("Failed to delete candidate listing " + candidate.getId() + " for AH bot buy-back in store " + this.hdvId + ". Restoring consumed score.");
                buyBackService.restoreScore(templateId, 1);
                return;
            }
        }

        Main.logger.debug("AH bot purchased listing " + candidate.getId() + " from player " + sellerId + " for " + purchasePrice + " kamas to restock template " + templateId + " (lot " + lotSize + ").");

        Optional<Account> sellerAccount = Optional.ofNullable(World.world.ensureAccountLoaded(sellerId));
        sellerAccount.ifPresent(account -> {
            account.setBankKamas(account.getBankKamas() + purchasePrice);
            Player onlineSeller = account.getCurrentPlayer();
            if (onlineSeller != null) {
                SocketManager.GAME_SEND_Im_PACKET(onlineSeller, "065;"
                        + purchasePrice
                        + "~"
                        + restockItem.getTemplate().getId()
                        + "~"
                        + restockItem.getTemplate().getId()
                        + "~1");
                DatabaseManager.get(PlayerData.class).update(onlineSeller);
            }
        });

        double multiplier = 1D + Config.ahbotRestockPriceIncrease;
        if (Double.isNaN(multiplier) || multiplier <= 0D) {
            multiplier = 1D;
        }

        long relistPriceLong = Math.round(purchasePrice * multiplier);
        if (relistPriceLong <= 0L || relistPriceLong > Integer.MAX_VALUE) {
            Main.logger.warn("Calculated relist price " + relistPriceLong + " is invalid for template " + templateId + " (lot " + lotSize + ").");
            return;
        }

        BigStoreListing relisted = new BigStoreListing((int) relistPriceLong, (byte) lotSize.value,
                AuctionHouseBotService.RESTOCK_OWNER_ID, restockItem);

        if (!addEntry(relisted)) {
            World.world.removeGameObject(restockItem.getGuid());
            buyBackService.restoreScore(templateId, 1);
            Main.logger.warn("Failed to add restocked listing for template " + templateId + " (lot " + lotSize + "). Restored buy-back score.");
        } else {
            Main.logger.debug("Restocked template " + templateId + " (lot " + lotSize + ") at price " + relistPriceLong + " after AH bot purchase.");
        }
    }

    public String parseTaxe() {
        return pattern.format(this.getTaxe()).replace(",", ".");
    }

    public List<Integer> getCategoryContent(int category) {
        CategoryFilter filter = categoryFilters(category);
        Function<BigStoreListing, Stream<Integer>> templateMapper = categoryTemplateMapper(category);
        return snapshotListings().stream()
                .filter(entry -> filter.apply(category, entry.listing))
                .flatMap(entry -> templateMapper.apply(entry.listing))
                .distinct()
                .collect(Collectors.toList());
    }
}
