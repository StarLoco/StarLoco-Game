package org.starloco.locos.database.data.game;

import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.lang.NotImplementedException;
import org.starloco.locos.bot.BotDefinition;
import org.starloco.locos.database.data.FunctionDAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BotData extends FunctionDAO<BotDefinition> {

    public BotData(HikariDataSource dataSource) {
        super(dataSource, "player_bots");
    }

    @Override
    public void loadFully() {
        // Player bots are loaded on-demand by the BotManager.
    }

    @Override
    public BotDefinition load(int id) {
        try {
            return getData("SELECT * FROM " + getTableName() + " WHERE id = " + id, result ->
                    result.next() ? mapDefinition(result) : null);
        } catch (SQLException e) {
            sendError(e);
            return null;
        }
    }

    public List<BotDefinition> loadAll() {
        return loadByQuery("SELECT * FROM " + getTableName());
    }

    public List<BotDefinition> loadEnabled() {
        return loadByQuery("SELECT * FROM " + getTableName() + " WHERE enabled = 1");
    }

    private List<BotDefinition> loadByQuery(String query) {
        try {
            return getData(query, result -> {
                List<BotDefinition> definitions = new ArrayList<>();
                while (result.next()) {
                    definitions.add(mapDefinition(result));
                }
                return definitions;
            });
        } catch (SQLException e) {
            sendError(e);
            return Collections.emptyList();
        }
    }

    private BotDefinition mapDefinition(ResultSet result) throws SQLException {
        int mapValue = result.getInt("spawn_map_id");
        Integer mapId = result.wasNull() ? null : mapValue;
        int cellValue = result.getInt("spawn_cell_id");
        Integer cellId = result.wasNull() ? null : cellValue;
        return new BotDefinition(
                result.getInt("id"),
                result.getBoolean("enabled"),
                result.getString("account_name"),
                result.getString("character_name"),
                mapId,
                cellId,
                result.getString("ai_profile"));
    }

    @Override
    public boolean insert(BotDefinition entity) {
        throw new NotImplementedException("Bot definitions must be managed directly in the database");
    }

    @Override
    public void delete(BotDefinition entity) {
        throw new NotImplementedException("Bot definitions must be managed directly in the database");
    }

    @Override
    public void update(BotDefinition entity) {
        throw new NotImplementedException("Bot definitions must be managed directly in the database");
    }

    @Override
    public Class<?> getReferencedClass() {
        return BotData.class;
    }
}
