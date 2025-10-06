package org.starloco.locos.client.other;

import org.starloco.locos.kernel.Constant;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Represents a rapid equipment preset (a "Custom Set" slot).
 */
public class EquipmentPreset {

    public static final int[] EQUIPMENT_POSITIONS = {
            Constant.ITEM_POS_FAMILIER,
            Constant.ITEM_POS_COIFFE,
            Constant.ITEM_POS_CAPE,
            Constant.ITEM_POS_AMULETTE,
            Constant.ITEM_POS_ARME,
            Constant.ITEM_POS_BOUCLIER,
            Constant.ITEM_POS_ANNEAU1,
            Constant.ITEM_POS_ANNEAU2,
            Constant.ITEM_POS_CEINTURE,
            Constant.ITEM_POS_BOTTES,
            Constant.ITEM_POS_DOFUS1,
            Constant.ITEM_POS_DOFUS2,
            Constant.ITEM_POS_DOFUS3,
            Constant.ITEM_POS_DOFUS4,
            Constant.ITEM_POS_DOFUS5,
            Constant.ITEM_POS_DOFUS6
    };

    private final int slotId;
    private int iconId;
    private String name;
    private final LinkedHashMap<Integer, Integer> items;

    public EquipmentPreset(int slotId, int iconId, String name) {
        this(slotId, iconId, name, new LinkedHashMap<>());
    }

    public EquipmentPreset(int slotId, int iconId, String name, Map<Integer, Integer> items) {
        this.slotId = slotId;
        this.iconId = iconId;
        this.name = name == null ? "" : name;
        this.items = new LinkedHashMap<>();
        if (items != null) {
            items.entrySet().stream()
                    .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                    .forEach(entry -> this.items.put(entry.getKey(), entry.getValue()));
        }
    }

    public static EquipmentPreset empty(int slotId) {
        return new EquipmentPreset(slotId, 0, "");
    }

    public static EquipmentPreset fromDatabase(int slotId, int iconId, String name, String encodedItems) {
        Map<Integer, Integer> parsed = decodeItems(encodedItems);
        return new EquipmentPreset(slotId, iconId, name, parsed);
    }

    private static Map<Integer, Integer> decodeItems(String encodedItems) {
        LinkedHashMap<Integer, Integer> map = new LinkedHashMap<>();
        if (encodedItems == null || encodedItems.isEmpty()) {
            return map;
        }
        String[] entries = encodedItems.split(";");
        for (String entry : entries) {
            if (entry.isEmpty()) {
                continue;
            }
            String[] parts = entry.split(",");
            if (parts.length != 2) {
                continue;
            }
            try {
                int guid = Integer.parseInt(parts[0]);
                int position = Integer.parseInt(parts[1]);
                if (guid > 0) {
                    map.put(position, guid);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return map;
    }

    public int getSlotId() {
        return slotId;
    }

    public int getIconId() {
        return iconId;
    }

    public void setIconId(int iconId) {
        this.iconId = iconId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public Map<Integer, Integer> getItems() {
        return Collections.unmodifiableMap(items);
    }

    public void setItems(Map<Integer, Integer> newItems) {
        this.items.clear();
        if (newItems != null) {
            newItems.entrySet().stream()
                    .filter(entry -> entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0)
                    .forEach(entry -> this.items.put(entry.getKey(), entry.getValue()));
        }
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public boolean containsGuid(int guid) {
        return items.containsValue(guid);
    }

    public String encode() {
        return slotId + "|" + iconId + "|" + name + "|" + encodeItems();
    }

    public String encodeItems() {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (Map.Entry<Integer, Integer> entry : items.entrySet()) {
            Integer position = entry.getKey();
            Integer guid = entry.getValue();
            if (position == null || guid == null || guid <= 0) {
                continue;
            }
            if (!first) {
                builder.append(";");
            }
            builder.append(guid).append(",").append(position);
            first = false;
        }
        return builder.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof EquipmentPreset)) {
            return false;
        }
        EquipmentPreset that = (EquipmentPreset) o;
        return slotId == that.slotId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(slotId);
    }
}
