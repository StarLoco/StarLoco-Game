package org.starloco.locos.database.data.game;

import com.zaxxer.hikari.HikariDataSource;
import org.starloco.locos.bot.SummonedFollowerEntry;
import org.starloco.locos.database.data.FunctionDAO;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FollowerData extends FunctionDAO<SummonedFollowerEntry> {

    public FollowerData(HikariDataSource dataSource) {
        super(dataSource, "player_followers");
    }

    @Override
    public void loadFully() {
        // Followers are loaded on demand per master character.
    }

    @Override
    public SummonedFollowerEntry load(int id) {
        try {
            return getData("SELECT * FROM " + getTableName() + " WHERE id = " + id, result ->
                    result.next() ? mapEntry(result) : null);
        } catch (SQLException e) {
            sendError(e);
            return null;
        }
    }

    public List<SummonedFollowerEntry> loadByMasterId(int masterPlayerId) {
        PreparedStatement statement = null;
        try {
            statement = getPreparedStatement("SELECT * FROM " + getTableName() +
                    " WHERE master_player_id = ? ORDER BY id ASC");
            if (statement == null) {
                return Collections.emptyList();
            }
            statement.setInt(1, masterPlayerId);
            try (ResultSet result = statement.executeQuery()) {
                List<SummonedFollowerEntry> entries = new ArrayList<>();
                while (result.next()) {
                    entries.add(mapEntry(result));
                }
                return entries;
            }
        } catch (SQLException e) {
            sendError(e);
            return Collections.emptyList();
        } finally {
            close(statement);
        }
    }

    public SummonedFollowerEntry loadByMasterAndAccount(int masterPlayerId, String accountName) {
        if (accountName == null || accountName.isEmpty()) {
            return null;
        }

        PreparedStatement statement = null;
        try {
            statement = getPreparedStatement("SELECT * FROM " + getTableName() +
                    " WHERE master_player_id = ? AND account_name = ?");
            if (statement == null) {
                return null;
            }
            statement.setInt(1, masterPlayerId);
            statement.setString(2, accountName);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapEntry(result);
                }
            }
        } catch (SQLException e) {
            sendError(e);
        } finally {
            close(statement);
        }
        return null;
    }

    @Override
    public boolean insert(SummonedFollowerEntry entity) {
        if (entity == null) {
            return false;
        }

        PreparedStatement statement = null;
        try {
            statement = getPreparedStatement("INSERT INTO " + getTableName() +
                    " (master_player_id, account_name, account_password, character_name) VALUES (?, ?, ?, ?)");
            if (statement == null) {
                return false;
            }
            statement.setInt(1, entity.masterPlayerId());
            statement.setString(2, entity.accountName());
            statement.setString(3, entity.accountPassword());
            statement.setString(4, entity.characterName());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            sendError(e);
        } finally {
            close(statement);
        }
        return false;
    }

    public boolean deleteById(int id) {
        PreparedStatement statement = null;
        try {
            statement = getPreparedStatement("DELETE FROM " + getTableName() + " WHERE id = ?");
            if (statement == null) {
                return false;
            }
            statement.setInt(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            sendError(e);
        } finally {
            close(statement);
        }
        return false;
    }

    @Override
    public void delete(SummonedFollowerEntry entity) {
        if (entity != null) {
            deleteById(entity.id());
        }
    }

    @Override
    public void update(SummonedFollowerEntry entity) {
        throw new UnsupportedOperationException("Follower entries cannot be updated through this DAO");
    }

    @Override
    public Class<?> getReferencedClass() {
        return FollowerData.class;
    }

    private SummonedFollowerEntry mapEntry(ResultSet result) throws SQLException {
        return new SummonedFollowerEntry(
                result.getInt("id"),
                result.getInt("master_player_id"),
                result.getString("account_name"),
                result.getString("account_password"),
                result.getString("character_name"));
    }
}
