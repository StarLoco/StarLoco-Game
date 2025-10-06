package org.starloco.locos.database.data.game;

import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.lang.NotImplementedException;
import org.starloco.locos.database.data.FunctionDAO;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AhBotBuyBackScoreData extends FunctionDAO<AhBotBuyBackScoreData.BuyBackScoreEntry> {

    private final List<BuyBackScoreEntry> entries = new ArrayList<>();

    public AhBotBuyBackScoreData(HikariDataSource dataSource) {
        super(dataSource, "ahbot_bbs");
    }

    @Override
    public void loadFully() {
        entries.clear();
        try {
            getData("SELECT * FROM " + getTableName() + ";", result -> {
                while (result.next()) {
                    entries.add(new BuyBackScoreEntry(
                            result.getInt("templateId"),
                            result.getInt("score")
                    ));
                }
            });
        } catch (SQLException e) {
            super.sendError(e);
        }
    }

    @Override
    public BuyBackScoreEntry load(int id) {
        return entries.stream().filter(entry -> entry.getTemplateId() == id).findFirst().orElse(null);
    }

    @Override
    public boolean insert(BuyBackScoreEntry entity) {
        throw new NotImplementedException();
    }

    @Override
    public void delete(BuyBackScoreEntry entity) {
        throw new NotImplementedException();
    }

    @Override
    public void update(BuyBackScoreEntry entity) {
        throw new NotImplementedException();
    }

    public void incrementScore(int templateId, int delta) {
        PreparedStatement statement = null;
        try {
            statement = getPreparedStatement(
                    "INSERT INTO " + getTableName() +
                            " (`templateId`, `score`) VALUES (?, GREATEST(?, 0)) " +
                            "ON DUPLICATE KEY UPDATE `score` = GREATEST(`score` + ?, 0);"
            );
            if (statement == null) {
                return;
            }
            statement.setInt(1, templateId);
            statement.setInt(2, delta);
            statement.setInt(3, delta);
            execute(statement);
        } catch (SQLException e) {
            super.sendError(e);
        } finally {
            close(statement);
        }
    }

    public List<BuyBackScoreEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    @Override
    public Class<?> getReferencedClass() {
        return AhBotBuyBackScoreData.class;
    }

    public static class BuyBackScoreEntry {
        private final int templateId;
        private final int score;

        public BuyBackScoreEntry(int templateId, int score) {
            this.templateId = templateId;
            this.score = score;
        }

        public int getTemplateId() {
            return templateId;
        }

        public int getScore() {
            return score;
        }
    }
}
