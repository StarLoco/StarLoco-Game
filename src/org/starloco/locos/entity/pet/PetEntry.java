package org.starloco.locos.entity.pet;

import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.login.ObjectData;
import org.starloco.locos.database.data.login.PetData;
import org.starloco.locos.game.world.World;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.object.GameObject;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Map;
import java.util.Map.Entry;

public class PetEntry {

    private static final byte RATIO_FEED = 1;//3 official
    private static final long MILLIS_PER_HOUR = 3_600_000L;

    private static final int STAT_ID_VITALITY = Integer.parseInt("320", 16);
    private static final int STAT_ID_WEIGHT = Integer.parseInt("326", 16);
    private static final int STAT_ID_DATE = Integer.parseInt("328", 16);
    private static final int STAT_ID_PERCENT_DAMAGE = Integer.parseInt("8a", 16);
    private static final int STAT_ID_WISDOM = Integer.parseInt("7c", 16);
    private static final int STAT_ID_HEAL = Integer.parseInt("b2", 16);
    private static final int STAT_ID_DAMAGE = Integer.parseInt("70", 16);
    private static final int[] STAT_IDS_RESIST = {
            Integer.parseInt("d2", 16),
            Integer.parseInt("d3", 16),
            Integer.parseInt("d4", 16),
            Integer.parseInt("d5", 16),
            Integer.parseInt("d6", 16)
    };

    private final int objectId;
    private final int template;
    private long lastEatDate;
    private int mealsSinceGain;
    private int pdv;
    private int corpulence;
    private boolean isEupeoh;

    public PetEntry(int objectId, int template, long lastEatDate, int mealsSinceGain,
                    int pdv, int corpulence, boolean isEPO) {
        this.objectId = objectId;
        this.template = template;
        this.lastEatDate = lastEatDate;
        this.mealsSinceGain = mealsSinceGain;
        this.pdv = pdv;
        this.corpulence = corpulence;
        getCurrentStatsPoids();
        this.isEupeoh = isEPO;
    }

    public int getObjectId() {
        return this.objectId;
    }

    public int getTemplate() {
        return template;
    }

    public long getLastEatDate() {
        return this.lastEatDate;
    }

    public int getQuaEat() {
        return this.mealsSinceGain;
    }

    public int getPdv() {
        return this.pdv;
    }

    public int getCorpulence() {
        return this.corpulence;
    }

    public boolean getIsEupeoh() {
        return this.isEupeoh;
    }

    public String parseLastEatDate() {
        String hexDate = "#";
        DateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String date = formatter.format(this.lastEatDate);

        String[] split = date.split("\\s");

        String[] split0 = split[0].split("-");
        hexDate += Integer.toHexString(Integer.parseInt(split0[0])) + "#";
        int mois = Integer.parseInt(split0[1]) - 1;
        int jour = Integer.parseInt(split0[2]);
        hexDate += Integer.toHexString(Integer.parseInt((mois < 10 ? "0" + mois : mois)
                + "" + (jour < 10 ? "0" + jour : jour)))
                + "#";

        String[] split1 = split[1].split(":");
        String heure = split1[0] + split1[1];
        hexDate += Integer.toHexString(Integer.parseInt(heure));

        return hexDate;
    }

    public int parseCorpulence() {
        return this.corpulence != 0 ? 7 : 0;
    }

    public int getCurrentStatsPoids() {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return 0;
        int cumul = 0;
        for (Entry<Integer, Integer> entry : obj.getStats().getEffects().entrySet()) {
            cumul += calculateWeightContribution(entry.getKey(), entry.getValue());
        }
        return cumul;
    }

    public int getMaxStat() {
        Pet pet = World.world.getPets(this.template);
        return pet == null ? 0 : pet.getMax();
    }

    public void loseFight(Player player) {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;
        Pet pets = World.world.getPets(obj.getTemplate().getId());
        if (pets == null)
            return;

        this.pdv--;
        updateLifeStat(obj);

        if (this.pdv <= 0) {
            handlePetDeath(player, obj, pets);
        }
        SocketManager.GAME_SEND_UPDATE_OBJECT_DISPLAY_PACKET(player, obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    public void looseFight(Player player) {
        loseFight(player);
    }

    public void eat(Player player, int minHoursBetweenMeals, int maxHoursBetweenMeals, int statsID, GameObject feed) {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;
        Pet pets = World.world.getPets(obj.getTemplate().getId());
        if (pets == null)
            return;

        boolean shouldContinue = true;
        if (this.corpulence < 0) {
            shouldContinue = handleUnderweightFeed(player, obj);
        } else if (hasBeenFedTooSoon(minHoursBetweenMeals)) {
            shouldContinue = handleEarlyFeed(player);
        } else if (this.corpulence >= 0) {
            shouldContinue = handleTimelyFeed(player, obj, pets, statsID);
        }

        if (!shouldContinue)
            return;

        if (this.pdv <= 0) {
            handlePetDeath(player, obj, pets);
        }
        updateLastMeal(feed, obj);
        SocketManager.GAME_SEND_UPDATE_OBJECT_DISPLAY_PACKET(player, obj);
        ((ObjectData) DatabaseManager.get(ObjectData.class)).update(obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    public void eatSouls(Player player, Map<Integer, Integer> souls) {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;
        Pet pet = World.world.getPets(obj.getTemplate().getId());
        if (pet == null || pet.getType() != 1)
            return;
        try {
            if (!accumulateSoulStats(obj, pet, souls)) {
                return;
            }
            recalculateSoulStats(obj, pet);
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("Error : " + e.getMessage());
        }
        SocketManager.GAME_SEND_UPDATE_OBJECT_DISPLAY_PACKET(player, obj);
        ((ObjectData) DatabaseManager.get(ObjectData.class)).update(obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    public void updatePets(Player player, int maxHoursBetweenMeals) {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;
        Pet pets = World.world.getPets(obj.getTemplate().getId());
        if (pets == null)
            return;
        if (this.pdv <= 0 && obj.getTemplate().getId() == pets.getDeadTemplate())
            return;

        if (isForgotten(maxHoursBetweenMeals)) {
            applyForgottenMealPenalty(player, obj, maxHoursBetweenMeals);
        } else if (this.pdv > 0) {
            SocketManager.GAME_SEND_Im_PACKET(player, "025");
        }

        if (this.pdv <= 0) {
            handlePetDeath(player, obj, pets);
        }
        SocketManager.GAME_SEND_UPDATE_OBJECT_DISPLAY_PACKET(player, obj);
        ((ObjectData) DatabaseManager.get(ObjectData.class)).update(obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    public void resurrection() {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;

        obj.setTemplate(this.template);

        this.pdv = 1;
        this.corpulence = 0;
        this.mealsSinceGain = 0;
        this.lastEatDate = System.currentTimeMillis();

        obj.getTxtStat().remove(Constant.STATS_PETS_PDV);
        obj.getTxtStat().put(Constant.STATS_PETS_PDV, Integer.toHexString(this.pdv));
        ((ObjectData) DatabaseManager.get(ObjectData.class)).update(obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    public void restoreLife(Player player) {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;
        Pet pets = World.world.getPets(obj.getTemplate().getId());
        if (pets == null)
            return;

        if (this.pdv >= 10) {
            SocketManager.GAME_SEND_Im_PACKET(player, "032");
        } else if (this.pdv > 0) {
            this.pdv++;
            updateLifeStat(obj);
            SocketManager.GAME_SEND_Im_PACKET(player, "032");
        } else {
            return;
        }
        ((ObjectData) DatabaseManager.get(ObjectData.class)).update(obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    public void giveEpo(Player player) {
        GameObject obj = World.world.getGameObject(this.objectId);
        if (obj == null)
            return;
        Pet pets = World.world.getPets(obj.getTemplate().getId());
        if (pets == null)
            return;
        if (this.isEupeoh)
            return;
        this.isEupeoh = true;
        obj.getTxtStat().put(Constant.STATS_PETS_EPO, Integer.toHexString(1));
        SocketManager.GAME_SEND_Im_PACKET(player, "032");
        SocketManager.GAME_SEND_UPDATE_OBJECT_DISPLAY_PACKET(player, obj);
        ((PetData) DatabaseManager.get(PetData.class)).update(this);
    }

    private int calculateWeightContribution(int statId, int value) {
        if (statId == STAT_ID_VITALITY || statId == STAT_ID_WEIGHT || statId == STAT_ID_DATE) {
            return 0;
        }
        if (statId == STAT_ID_PERCENT_DAMAGE) {
            return 2 * value;
        }
        if (statId == STAT_ID_WISDOM) {
            return 3 * value;
        }
        if (statId == STAT_ID_HEAL || statId == STAT_ID_DAMAGE) {
            return 8 * value;
        }
        if (isResistanceStat(statId)) {
            return 4 * value;
        }
        return value;
    }

    private boolean isResistanceStat(int statId) {
        for (int resistanceId : STAT_IDS_RESIST) {
            if (resistanceId == statId) {
                return true;
            }
        }
        return false;
    }

    private boolean hasBeenFedTooSoon(int minHoursBetweenMeals) {
        return this.corpulence >= 0 && (this.lastEatDate + (minHoursBetweenMeals * MILLIS_PER_HOUR)) > System.currentTimeMillis();
    }

    private boolean handleUnderweightFeed(Player player, GameObject obj) {
        this.lastEatDate = System.currentTimeMillis();
        this.corpulence = 0;
        this.mealsSinceGain = 0;
        updateCorpulenceStat(obj);
        SocketManager.GAME_SEND_Im_PACKET(player, "029");
        return true;
    }

    private boolean handleEarlyFeed(Player player) {
        SocketManager.GAME_SEND_Im_PACKET(player, "026");
        return false;
    }

    private boolean handleTimelyFeed(Player player, GameObject obj, Pet pet, int statsID) {
        this.lastEatDate = System.currentTimeMillis();
        if (statsID == 0) {
            return false;
        }
        this.mealsSinceGain++;
        applyGainIfNeeded(obj, pet, statsID);
        SocketManager.GAME_SEND_Im_PACKET(player, "032");
        return true;
    }

    private void applyGainIfNeeded(GameObject obj, Pet pet, int statsID) {
        if (statsID == 0) {
            this.mealsSinceGain = 0;
            return;
        }
        if (this.mealsSinceGain < RATIO_FEED) {
            return;
        }
        if (!canGainMoreStats(pet)) {
            this.mealsSinceGain = 0;
            return;
        }
        int currentValue = obj.getStats().getEffects().getOrDefault(statsID, 0);
        int newValue = currentValue + pet.getGain();
        int maxValue = this.getMaxStat();
        if (newValue > maxValue) {
            newValue = maxValue;
        }
        obj.getStats().getEffects().put(statsID, newValue);
        this.mealsSinceGain = 0;
    }

    private boolean canGainMoreStats(Pet pet) {
        int currentWeight = getCurrentStatsPoids();
        double maxWeight = this.getIsEupeoh() ? pet.getMax() * 1.1 : pet.getMax();
        return currentWeight < maxWeight;
    }

    private void handlePetDeath(Player player, GameObject obj, Pet pets) {
        this.pdv = 0;
        updateLifeStat(obj);
        if (pets.getDeadTemplate() == 0 || World.world.getObjTemplate(pets.getDeadTemplate()) == null) {
            World.world.removeGameObject(obj.getGuid());
            player.removeItem(obj.getGuid());
            SocketManager.GAME_SEND_REMOVE_ITEM_PACKET(player, obj.getGuid());
            if (player.addItem(obj, true, false))
                World.world.addGameObject(obj);
        } else {
            obj.setTemplate(pets.getDeadTemplate());
            if (obj.getPosition() == Constant.ITEM_POS_FAMILIER) {
                obj.setPosition(Constant.ITEM_POS_NO_EQUIPED);
                SocketManager.GAME_SEND_OBJET_MOVE_PACKET(player, obj);
            }
        }
        SocketManager.GAME_SEND_Im_PACKET(player, "154");
    }

    private void updateCorpulenceStat(GameObject obj) {
        obj.getTxtStat().put(Constant.STATS_PETS_POIDS, Integer.toString(this.corpulence));
    }

    private void updateLifeStat(GameObject obj) {
        obj.getTxtStat().put(Constant.STATS_PETS_PDV, Integer.toHexString(Math.max(this.pdv, 0)));
    }

    private void updateLastMeal(GameObject feed, GameObject obj) {
        obj.getTxtStat().put(Constant.STATS_PETS_REPAS, Integer.toHexString(feed.getTemplate().getId()));
    }

    private boolean isForgotten(int maxHoursBetweenMeals) {
        return this.lastEatDate + (maxHoursBetweenMeals * MILLIS_PER_HOUR) < System.currentTimeMillis();
    }

    private void applyForgottenMealPenalty(Player player, GameObject obj, int maxHoursBetweenMeals) {
        int duration = Math.max(1, maxHoursBetweenMeals);
        long elapsed = System.currentTimeMillis() - this.lastEatDate;
        int missedMeals = (int) Math.floor(elapsed / (double) (duration * MILLIS_PER_HOUR));
        if (missedMeals <= 0) {
            missedMeals = 1;
        }
        this.corpulence -= missedMeals;
        updateCorpulenceStat(obj);
        this.lastEatDate = System.currentTimeMillis();
        SocketManager.GAME_SEND_Im_PACKET(player, "025");
    }

    private boolean accumulateSoulStats(GameObject obj, Pet pet, Map<Integer, Integer> souls) {
        boolean updated = false;
        for (Entry<Integer, Integer> entry : souls.entrySet()) {
            int soulId = entry.getKey();
            int count = entry.getValue();
            if (!pet.canEat(-1, -1, soulId)) {
                continue;
            }
            int soulCount = obj.getSoulStat().getOrDefault(soulId, 0);
            obj.getSoulStat().put(soulId, soulCount + count);
            updated = true;
        }
        return updated;
    }

    private void recalculateSoulStats(GameObject obj, Pet pet) {
        for (Entry<Integer, ArrayList<Map<Integer, Integer>>> statEntry : pet.getMonsters().entrySet()) {
            int statId = statEntry.getKey();
            int gainedPoints = calculateSoulPoints(obj, pet, statEntry.getValue());
            if (gainedPoints <= 0) {
                continue;
            }
            int maxStat = getMaxStat();
            if (gainedPoints > maxStat) {
                gainedPoints = maxStat;
            }
            int previous = obj.getStats().getEffects().getOrDefault(statId, 0);
            if (previous > gainedPoints) {
                gainedPoints = previous;
            }
            obj.getStats().getEffects().put(statId, gainedPoints);
        }
    }

    private int calculateSoulPoints(GameObject obj, Pet pet, ArrayList<Map<Integer, Integer>> monsters) {
        int total = 0;
        for (Map<Integer, Integer> monsterRequirement : monsters) {
            for (Entry<Integer, Integer> requirement : monsterRequirement.entrySet()) {
                int monsterId = requirement.getKey();
                int requiredCount = requirement.getValue();
                if (requiredCount <= 0) {
                    continue;
                }
                int available = obj.getSoulStat().getOrDefault(monsterId, 0);
                if (available <= 0) {
                    continue;
                }
                total += (available / requiredCount) * pet.getGain();
            }
        }
        return total;
    }
}
