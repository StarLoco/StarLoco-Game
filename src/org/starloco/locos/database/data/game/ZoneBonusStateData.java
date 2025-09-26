package org.starloco.locos.database.data.game;

import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.lang.NotImplementedException;
import org.starloco.locos.database.data.FunctionDAO;
import org.starloco.locos.game.world.ZoneXpBonusManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

public class ZoneBonusStateData extends FunctionDAO<ZoneXpBonusManager.ZoneXpBonus> {

    public ZoneBonusStateData(HikariDataSource dataSource) {
        super(dataSource, "zone_bonus_state");
    }

    @Override
    public void loadFully() {
        throw new NotImplementedException();
    }

    @Override
    public ZoneXpBonusManager.ZoneXpBonus load(int id) {
        throw new NotImplementedException();
    }

    @Override
    public boolean insert(ZoneXpBonusManager.ZoneXpBonus entity) {
        throw new NotImplementedException();
    }

    @Override
    public void delete(ZoneXpBonusManager.ZoneXpBonus entity) {
        throw new NotImplementedException();
    }

    @Override
    public void update(ZoneXpBonusManager.ZoneXpBonus entity) {
        throw new NotImplementedException();
    }

    @Override
    public Class<?> getReferencedClass() {
        return ZoneBonusStateData.class;
    }

    public void replaceBonuses(Collection<ZoneXpBonusManager.ZoneXpBonus> bonuses) {
        try (Connection connection = getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement delete = connection.prepareStatement("DELETE FROM " + getTableName())) {
                    delete.executeUpdate();
                }

                if (!bonuses.isEmpty()) {
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO " + getTableName() + " (`sub_area_id`, `multiplier`, `expires_at`) VALUES (?, ?, ?)")
                    ) {
                        for (ZoneXpBonusManager.ZoneXpBonus bonus : bonuses) {
                            insert.setInt(1, bonus.getSubAreaId());
                            insert.setDouble(2, bonus.getMultiplier());
                            insert.setLong(3, bonus.getExpiresAt());
                            insert.addBatch();
                        }
                        insert.executeBatch();
                    }
                }

                connection.commit();
            } catch (SQLException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            super.sendError(e);
        }
    }

    public List<ZoneXpBonusManager.ZoneXpBonus> loadBonuses() {
        List<ZoneXpBonusManager.ZoneXpBonus> bonuses = new ArrayList<>();
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT `sub_area_id`, `multiplier`, `expires_at` FROM " + getTableName());
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                bonuses.add(ZoneXpBonusManager.ZoneXpBonus.restored(
                        resultSet.getInt("sub_area_id"),
                        resultSet.getDouble("multiplier"),
                        resultSet.getLong("expires_at")));
            }
        } catch (SQLException e) {
            super.sendError(e);
        }
        return bonuses;
    }
}
