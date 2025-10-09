# Tooling

This folder contains helpers that synchronize NPC data between the legacy SQL dump and the Lua scripts used by the game server.

## `import_npc_sales.py`

Reads the `ventes` column from the `npc_template` records in `db-init/game.sql` and injects or refreshes the `npc.sales` block in every NPC Lua script that references the corresponding NPC ID. When a script already defines a sales table the importer compares the legacy data with the Lua entries, adds any missing items, and keeps custom additions intact.

Example invocation from the project root:

```bash
python tools/import_npc_sales.py
python tools/import_npc_sales.py [path/to/custom/game.sql]
```

If you omit the optional path the script falls back to `db-init/game.sql`.

## `import_npc_trades.py`

Parses the `exchanges` column from `npc_template` in `db-init/game.sql` and injects or merges a `npc.barters` definition into each matching NPC Lua file. Existing barter tables are compared against the legacy dump so the importer can append missing exchanges without discarding bespoke trades.

Run it with:

```bash
python tools/import_npc_trades.py
python tools/import_npc_trades.py [path/to/custom/game.sql]
```

When the argument is left out the importer reads from the default `db-init/game.sql` dump.


Both scripts rely on the legacy SQL dump being up to date and will report how many files were touched once the import completes.

## `export_quest_data.py`

Reads `db-init/game.sql` locally and extracts everything tied to a single
quest ID: the quest row itself, all referenced `quest_step` and
`quest_objective` entries, and the NPC templates, questions, responses, and
spawn points that reference the quest. The result is written as a JSON
bundle so you can audit or port the Lua implementation without combing
through SQL by hand or connecting to MySQL.

Example usage:

```bash
python tools/export_quest_data.py 3 --output quest-3.json
```

The JSON document includes the quest record plus arrays named
`quest_steps`, `quest_objectives`, `npc_templates`, `npc_questions`,
`npc_reponses_actions`, and `npcs`, along with a `related_ids` summary to
see which identifiers were discovered in the dump.

## `npc_sniffer.py`

extract_npc_dialog_and_spawn.py

Capture et extraction automatique des paquets Dofus :
- Dialogue NPC : DC / DCK / DQ / DR / DV
- Apparition NPC : GM|+<cell>;<dir>;0;<instanceId>;<templateId>;-4;<gfx>...
- Quêtes : QL (liste) / QS (étapes)

Le script :
1. Lance une capture avec tshark (ou relit un .pcap existant)
2. Extrait et décode les payloads TCP
3. Détecte :
   - Les paquets de dialogue Dofus
   - Les morceaux GM contenant des PNJ (motif ;0;<instanceId>;<templateId>;-4)
   - Les paquets de quêtes pour récupérer listes et étapes
4. Produit un unique fichier JSON (`npc_capture.json` par défaut) contenant un journal ordonné (`events`) qui ne conserve que les informations nécessaires pour corriger les scripts Lua :
   - `npcSpawn` recense chaque apparition de PNJ avec son identifiant d'instance (`npcId`) et son template (`npcTemplateId`)
   - Les évènements `dialogRequest`, `dialogOpen`, `dialogQuestion`, `dialogResponse` et `dialogClose` suivent les paquets `DC/DCK/DQ/DR/DV` et exposent l'`npcId`, le `npcTemplateId` lorsqu'il est connu, ainsi que les identifiants de question et de réponse
   - `questList` et `questStep` conservent uniquement les couples `questId`/`stepId` observés pendant le dialogue actif afin de relier quêtes et étapes au PNJ concerné
   - `npcMappings` centralise le mapping instance/template détecté pour un accès direct lors de la correction des scripts Lua

Example usage:

```bash
py npc_sniffer.py --iface "Ethernet" --server-ip 34.253.140.241 --port 443
```

Filters example for WireShark software : ip.addr == 34.253.140.242 && tcp.port == 443 && (tcp contains "GM|" || tcp contains "GM")


