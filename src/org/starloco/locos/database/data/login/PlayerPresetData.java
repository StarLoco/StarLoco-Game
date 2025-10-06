package org.starloco.locos.database.data.login;

import com.zaxxer.hikari.HikariDataSource;
import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.EquipmentPreset;
import org.starloco.locos.database.data.FunctionDAO;
import org.starloco.locos.kernel.Config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * DAO responsible for persisting equipment presets (custom sets).
 */
public class PlayerPresetData extends FunctionDAO<EquipmentPreset> {

    public PlayerPresetData(HikariDataSource dataSource) {
        super(dataSource, "world_player_presets");
    }

    @Override
    public void loadFully() {
        // No global preload
    }

    @Override
    public EquipmentPreset load(int id) {
        // Not used: presets are loaded per player
        return null;
    }

    @Override
    public boolean insert(EquipmentPreset entity) {
        // Not used directly
        return false;
    }

    @Override
    public void delete(EquipmentPreset entity) {
        // Not used directly
    }

    @Override
    public void update(EquipmentPreset entity) {
        // Not used directly
    }

    @Override
    public Class<?> getReferencedClass() {
        return PlayerPresetData.class;
    }

    public List<EquipmentPreset> getPresets(int playerId) {
        List<EquipmentPreset> presets = new ArrayList<>();
        try {
            getData("SELECT `slot_id`, `icon_id`, `name`, `items` FROM " + getTableName()
                    + " WHERE `player_id` = " + playerId + " AND `server` = " + Config.gameServerId + ";",
                    result -> {
                        while (result.next()) {
                            int slot = result.getInt("slot_id");
                            int icon = result.getInt("icon_id");
                            String name = result.getString("name");
                            String items = result.getString("items");
                            presets.add(EquipmentPreset.fromDatabase(slot, icon, name, items));
                        }
                    });
        } catch (SQLException e) {
            super.sendError(e);
        }
        return presets;
    }

    public void savePreset(Player player, EquipmentPreset preset) {
        if (player == null || preset == null) {
            return;
        }
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "REPLACE INTO " + getTableName()
                             + " (`player_id`, `slot_id`, `icon_id`, `name`, `items`, `server`) VALUES (?,?,?,?,?,?);")) {
            statement.setInt(1, player.getId());
            statement.setInt(2, preset.getSlotId());
            statement.setInt(3, preset.getIconId());
            statement.setString(4, preset.getName());
            statement.setString(5, preset.encodeItems());
            statement.setInt(6, Config.gameServerId);
            execute(statement);
        } catch (SQLException e) {
            super.sendError(e);
        }
    }

    public void deletePreset(Player player, int slotId) {
        if (player == null) {
            return;
        }
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM " + getTableName() + " WHERE `player_id` = ? AND `slot_id` = ? AND `server` = ?;")) {
            statement.setInt(1, player.getId());
            statement.setInt(2, slotId);
            statement.setInt(3, Config.gameServerId);
            execute(statement);
        } catch (SQLException e) {
            super.sendError(e);
        }
    }

    public void deleteAll(int playerId) {
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM " + getTableName() + " WHERE `player_id` = ? AND `server` = ?;")) {
            statement.setInt(1, playerId);
            statement.setInt(2, Config.gameServerId);
            execute(statement);
        } catch (SQLException e) {
            super.sendError(e);
        }
    }

    public void savePresets(Player player, Collection<EquipmentPreset> presets) {
        if (player == null || presets == null) {
            return;
        }
        presets.forEach(preset -> savePreset(player, preset));
    }
}
