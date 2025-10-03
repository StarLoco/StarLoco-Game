package org.starloco.locos.database.data.game;

import com.zaxxer.hikari.HikariDataSource;
import org.apache.commons.lang.NotImplementedException;
import org.starloco.locos.database.data.FunctionDAO;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AhBotData extends FunctionDAO<AhBotData.AhBotEntry> {

    private final List<AhBotEntry> entries = new ArrayList<>();

    public AhBotData(HikariDataSource dataSource) {
        super(dataSource, "ahbot");
    }

    @Override
    public void loadFully() {
        entries.clear();
        try {
            getData("SELECT * FROM " + getTableName() + ";", result -> {
                while (result.next()) {
                    entries.add(new AhBotEntry(result.getInt("id"), result.getLong("avgPrice")));
                }
            });
        } catch (SQLException e) {
            super.sendError(e);
        }
    }

    public List<AhBotEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    @Override
    public AhBotEntry load(int id) {
        return entries.stream().filter(entry -> entry.getTemplateId() == id).findFirst().orElse(null);
    }

    @Override
    public boolean insert(AhBotEntry entity) {
        throw new NotImplementedException();
    }

    @Override
    public void delete(AhBotEntry entity) {
        throw new NotImplementedException();
    }

    @Override
    public void update(AhBotEntry entity) {
        throw new NotImplementedException();
    }

    @Override
    public Class<?> getReferencedClass() {
        return AhBotData.class;
    }

    public static class AhBotEntry {
        private final int templateId;
        private final long averagePrice;

        public AhBotEntry(int templateId, long averagePrice) {
            this.templateId = templateId;
            this.averagePrice = averagePrice;
        }

        public int getTemplateId() {
            return templateId;
        }

        public long getAveragePrice() {
            return averagePrice;
        }
    }
}
