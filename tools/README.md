# Tooling

This folder contains helpers that synchronize NPC data between the legacy SQL dump and the Lua scripts used by the game server.

## `import_npc_sales.py`

Reads the `ventes` column from the `npc_template` records in `db-init/game.sql` and injects or refreshes the `npc.sales` block in every NPC Lua script that references the corresponding NPC ID. When a script already defines a sales table the importer compares the legacy data with the Lua entries, adds any missing items, and keeps custom additions intact.

Example invocation from the project root:

```bash
python tools/import_npc_sales.py
```

## `import_npc_trades.py`

Parses the `exchanges` column from `npc_template` in `db-init/game.sql` and injects or merges a `npc.barters` definition into each matching NPC Lua file. Existing barter tables are compared against the legacy dump so the importer can append missing exchanges without discarding bespoke trades.

Run it with:

```bash
python tools/import_npc_trades.py
```

Both scripts rely on the legacy SQL dump being up to date and will report how many files were touched once the import completes.
