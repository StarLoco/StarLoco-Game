package org.starloco.locos.dungeons;

import org.classdump.luna.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.starloco.locos.script.DataScriptVM;
import org.starloco.locos.script.ScriptVM;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Provides a view of the dungeon definitions loaded from the Lua data engine.
 *
 * <p>
 * Each dungeon definition exposes at least the key item identifier that is used by the
 * dungeon keychain.  The registry extracts those definitions from the Lua table populated
 * in {@code data/Dungeons.lua} and exposes them to the Java side of the server.
 * </p>
 */
public final class DungeonRegistry {
    private static final Logger logger = LoggerFactory.getLogger(DungeonRegistry.class);
    private static final DungeonRegistry instance = new DungeonRegistry();

    public static DungeonRegistry getInstance() {
        return instance;
    }

    private final Map<Integer, DungeonDefinition> dungeons = new ConcurrentHashMap<>();

    private DungeonRegistry() {
    }

    public Collection<DungeonDefinition> getDungeons() {
        return Collections.unmodifiableCollection(new ArrayList<>(dungeons.values()));
    }

    public Collection<Integer> getDungeonKeyIds() {
        return Collections.unmodifiableSet(dungeons.keySet());
    }

    public Optional<DungeonDefinition> findByKeyId(int keyId) {
        return Optional.ofNullable(dungeons.get(keyId));
    }

    public void reloadFromScripts() {
        dungeons.clear();

        DataScriptVM vm = DataScriptVM.getInstance();
        if (vm == null) {
            logger.warn("Unable to load dungeon definitions: DataScriptVM not initialized");
            return;
        }

        Object raw = ScriptVM.recursiveGet(vm.getEnv(), "DUNGEONS");
        if (!(raw instanceof Table table)) {
            logger.warn("Unable to locate DUNGEONS table in script environment");
            return;
        }

        long len = table.rawlen();
        for (long i = 1; i <= len; i++) {
            Object entry = table.rawget(i);
            if (!(entry instanceof Table dungeonTable)) {
                continue;
            }

            try {
                int keyId = ScriptVM.rawInt(dungeonTable, "keyID");
                int questionId = ScriptVM.rawInt(dungeonTable, "questionID");
                int keychainResponseId = ScriptVM.rawInt(dungeonTable, "keychainResponseID");
                int keyResponseId = ScriptVM.rawInt(dungeonTable, "keyResponseID");

                List<Integer> tpDest = ScriptVM.intsFromLuaTable((Table) dungeonTable.rawget("tpDest"));
                int mapId = tpDest.size() > 0 ? tpDest.get(0) : -1;
                int cellId = tpDest.size() > 1 ? tpDest.get(1) : -1;

                DungeonDefinition definition = new DungeonDefinition(keyId, questionId, keychainResponseId, keyResponseId, mapId, cellId);
                DungeonDefinition previous = dungeons.put(keyId, definition);
                if (previous != null) {
                    logger.warn("Duplicate dungeon definition for key {} (overwriting previous entry)", keyId);
                }
            } catch (Exception e) {
                logger.error("Failed to parse dungeon entry at index {}", i, e);
            }
        }

        logger.info("Loaded {} dungeon definitions from scripts", dungeons.size());
    }

    public record DungeonDefinition(int keyId, int questionId, int keychainResponseId, int keyResponseId,
                                    int destinationMapId, int destinationCellId) {
    }
}
