#!/usr/bin/env python3
"""Convert legacy SQL NPC and quest data into Lua script definitions.

This utility reads one or more MySQL dump files from the legacy data set
and generates Lua source files that follow the modern scripting layout
used by the StarLoco server.  The exported Lua files are grouped under
an output directory in two subfolders: ``npcs`` and ``quests``.

Example usage::

    python tools/sql_migration/sql_to_lua.py \
        --sql game.sql db-init/04-game.sql \
        --output generated \
        --npc-id 23 --npc-id 26 --quest-id 3

The tool strives to preserve as much structured information as
possible.  Dialog flows are translated into a compact data table that is
interpreted by the ``LegacyDialog`` helper on the Lua side.  Quest steps
and objectives are exported with modern quest API calls whenever the
mapping from the legacy schema is unambiguous.  Unsupported or
ambiguous pieces of data are still emitted as metadata inside
``GenericQuestObjective`` records so that manual follow-up can complete
any missing behaviour.
"""
from __future__ import annotations

import argparse
import collections
import re
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Tuple

# ---------------------------------------------------------------------------
# SQL parsing helpers
# ---------------------------------------------------------------------------

@dataclass
class SqlValue:
    """Represents a parsed SQL literal."""

    raw: str
    is_string: bool

    def as_python(self) -> Optional[str | int]:
        """Convert the stored value into a Python primitive."""
        token = self.raw.strip()
        if not self.is_string:
            upper = token.upper()
            if upper == "NULL":
                return None
            if token == "":
                return ""
            # Try to interpret as integer.
            try:
                return int(token)
            except ValueError:
                # Preserve the string form when conversion fails.
                return token

        # Handle common MySQL escape sequences (\n, \\n, \').
        value = token.replace("\\'", "'")
        value = value.replace('\\"', '"')
        value = value.replace("\\r", "\r")
        value = value.replace("\\n", "\n")
        value = value.replace("\\t", "\t")
        # Remaining double-backslashes represent a literal backslash.
        value = value.replace("\\\\", "\\")
        return value


def _split_sql_values(values_chunk: str) -> List[SqlValue]:
    """Split a ``(... )`` chunk into a list of :class:`SqlValue` objects."""
    values: List[SqlValue] = []
    current: List[str] = []
    in_string = False
    escaped = False
    is_string = False

    for ch in values_chunk:
        if in_string:
            if escaped:
                current.append(ch)
                escaped = False
            elif ch == "\\":
                escaped = True
            elif ch == "'":
                in_string = False
            else:
                current.append(ch)
        else:
            if ch == "'":
                in_string = True
                is_string = True
            elif ch == ",":
                values.append(SqlValue("".join(current).strip(), is_string))
                current = []
                is_string = False
            else:
                current.append(ch)
    # Append final token.
    values.append(SqlValue("".join(current).strip(), is_string))
    return values


def parse_insert_statements(sql_text: str, table: str, columns: Sequence[str]) -> List[Dict[str, Optional[str | int]]]:
    """Parse ``INSERT INTO`` statements for the requested table."""
    pattern = re.compile(rf"INSERT INTO `?{re.escape(table)}`? VALUES \((.*?)\);", re.DOTALL)
    records: List[Dict[str, Optional[str | int]]] = []
    for match in pattern.finditer(sql_text):
        chunk = match.group(1)
        values = _split_sql_values(chunk)
        if len(values) != len(columns):
            raise ValueError(
                f"Expected {len(columns)} values for table '{table}' but got {len(values)} in line: {chunk[:120]}..."
            )
        record: Dict[str, Optional[str | int]] = {}
        for col, sql_value in zip(columns, values):
            record[col] = sql_value.as_python()
        records.append(record)
    return records


# ---------------------------------------------------------------------------
# Utility formatting helpers
# ---------------------------------------------------------------------------

_identifier_re = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*$")


def lua_escape_string(value: str) -> str:
    escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
    escaped = escaped.replace("\n", "\\n").replace("\r", "\\r")
    return f'"{escaped}"'


def format_lua_inline_table(items: Dict[str, object]) -> str:
    if not items:
        return "{}"
    parts = []
    for key in sorted(items):
        parts.append(f"{key} = {format_lua_value(items[key])}")
    return "{ " + ", ".join(parts) + " }"


def format_lua_table(table: Dict[object, object] | List[object], indent: int = 0) -> str:
    indent_str = "    " * indent
    next_indent_str = "    " * (indent + 1)

    if isinstance(table, list):
        if not table:
            return "{}"
        lines = ["{"]
        for value in table:
            lines.append(f"{next_indent_str}{format_lua_value(value, indent + 1)},")
        lines.append(f"{indent_str}" + "}")
        return "\n".join(lines)

    if not table:
        return "{}"
    lines = ["{"]
    for key in sorted(table, key=lambda v: (isinstance(v, str), v)):
        value = table[key]
        key_repr: str
        if isinstance(key, str) and _identifier_re.match(key):
            key_repr = key
        else:
            key_repr = f"[{format_lua_value(key)}]"
        formatted = format_lua_value(value, indent + 1)
        lines.append(f"{next_indent_str}{key_repr} = {formatted},")
    lines.append(f"{indent_str}" + "}")
    return "\n".join(lines)


def format_lua_value(value: object, indent: int = 0) -> str:
    if value is None:
        return "nil"
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, (int, float)):
        return str(value)
    if isinstance(value, str):
        return lua_escape_string(value)
    if isinstance(value, list):
        return format_lua_table(value, indent)
    if isinstance(value, dict):
        return format_lua_table(value, indent)
    raise TypeError(f"Unsupported value type for Lua conversion: {type(value)!r}")


# ---------------------------------------------------------------------------
# Legacy NPC conversion
# ---------------------------------------------------------------------------

@dataclass
class NpcTemplate:
    id: int
    gfx_id: int
    scale_x: int
    scale_y: int
    gender: int
    color1: int
    color2: int
    color3: int
    accessories: str
    extra_clip: int
    custom_artwork: int
    init_question: str
    sales: str
    quests: str
    exchanges: str
    informations: int


@dataclass
class NpcQuestion:
    id: int
    responses: str
    params: str
    condition: str
    if_false: str
    description: str


@dataclass
class NpcResponseAction:
    response_id: int
    action_type: int
    args: str
    label: str


def parse_int_list(raw: Optional[str]) -> List[int]:
    if not raw:
        return []
    return [int(token) for token in re.findall(r"-?\d+", str(raw))]


def parse_accessories(raw: str) -> List[int]:
    if not raw:
        return []
    values = []
    for token in raw.split(","):
        token = token.strip()
        if not token or token in {"-1", "0"}:
            continue
        try:
            values.append(int(token))
        except ValueError:
            try:
                values.append(int(token, 16))
            except ValueError:
                pass
    return values


def parse_sales(raw: str) -> List[Dict[str, int]]:
    if not raw or raw in {"", "-1"}:
        return []
    items = []
    for token in raw.split(","):
        token = token.strip()
        if not token:
            continue
        try:
            item_id = int(token)
        except ValueError:
            continue
        items.append({"item": item_id})
    return items


def parse_barters(raw: str) -> List[Dict[str, object]]:
    if not raw or raw in {"", "-1"}:
        return []
    barters: List[Dict[str, object]] = []
    for recipe in raw.split("~"):
        recipe = recipe.strip()
        if not recipe:
            continue
        parts = recipe.split("|")
        if len(parts) != 2:
            continue
        source_raw, target_raw = parts
        from_items = []
        for entry in source_raw.split(","):
            entry = entry.strip()
            if not entry:
                continue
            try:
                item_id, quantity = (int(bit) for bit in entry.split(":"))
            except ValueError:
                continue
            from_items.append({"itemID": item_id, "quantity": quantity})
        try:
            target_item_id, target_quantity = (int(bit) for bit in target_raw.split(":"))
        except ValueError:
            continue
        barters.append(
            {
                "to": {"itemID": target_item_id, "quantity": target_quantity},
                "from": from_items,
            }
        )
    return barters


def gather_dialog_questions(start_ids: Iterable[int], questions: Dict[int, NpcQuestion], responses: Dict[int, List[NpcResponseAction]]) -> Dict[int, NpcQuestion]:
    visited: Dict[int, NpcQuestion] = {}
    queue: collections.deque[int] = collections.deque(start_ids)
    while queue:
        qid = queue.popleft()
        if qid in visited or qid <= 0:
            continue
        question = questions.get(qid)
        if not question:
            continue
        visited[qid] = question
        for response_id in parse_int_list(question.responses):
            for action in responses.get(response_id, []):
                for target in parse_int_list(action.args):
                    if target not in visited:
                        queue.append(target)
    return visited


def build_legacy_dialog_block(
    npc_id: int,
    template: NpcTemplate,
    questions: Dict[int, NpcQuestion],
    responses: Dict[int, List[NpcResponseAction]],
) -> Optional[str]:
    start_ids = parse_int_list(template.init_question)
    if not start_ids:
        return None
    reachable_questions = gather_dialog_questions(start_ids, questions, responses)
    if not reachable_questions:
        return None

    lua_questions: Dict[int, Dict[str, object]] = {}
    lua_response_actions: Dict[int, List[Dict[str, object]]] = {}

    for qid, question in sorted(reachable_questions.items()):
        q_data: Dict[str, object] = {"responses": parse_int_list(question.responses)}
        if question.description:
            q_data["text"] = question.description
        if question.params:
            q_data["params"] = question.params
        if question.condition:
            q_data["condition"] = question.condition
        if question.if_false:
            q_data["ifFalse"] = question.if_false
        lua_questions[qid] = q_data

        for response_id in parse_int_list(question.responses):
            actions = responses.get(response_id)
            if not actions:
                continue
            converted: List[Dict[str, object]] = []
            for action in actions:
                entry: Dict[str, object] = {"type": action.action_type}
                targets = parse_int_list(action.args)
                if targets:
                    entry["targets"] = targets
                if action.label:
                    entry["label"] = action.label
                if action.args and not targets:
                    entry["rawArgs"] = action.args
                converted.append(entry)
            if converted:
                lua_response_actions[response_id] = converted

    dialog_table = format_lua_table(
        {
            "id": npc_id,
            "startQuestions": start_ids,
            "questions": lua_questions,
            "responseActions": lua_response_actions,
        }
    )
    return "local legacyDialog = LegacyDialog(" + dialog_table + ")"


def build_npc_lua(
    template: NpcTemplate,
    questions: Dict[int, NpcQuestion],
    responses: Dict[int, List[NpcResponseAction]],
    source_files: Sequence[Path],
) -> str:
    header = "-- Generated from legacy SQL: " + ", ".join(str(path) for path in source_files)
    lines = [header, "local LegacyDialog = require(\"lib/LegacyDialog\")", f"local npc = Npc({template.id}, {template.gfx_id})", ""]

    if template.gender:
        lines.append(f"npc.gender = {template.gender}")
    if template.scale_x != 100:
        lines.append(f"npc.scaleX = {template.scale_x}")
    if template.scale_y != 100:
        lines.append(f"npc.scaleY = {template.scale_y}")

    colors = [template.color1, template.color2, template.color3]
    if any(color not in (-1, None) for color in colors):
        lines.append(f"npc.colors = {{ {colors[0]}, {colors[1]}, {colors[2]} }}")

    accessories = parse_accessories(template.accessories)
    if accessories:
        accessory_str = ", ".join(str(a) for a in accessories)
        lines.append(f"npc.accessories = {{ {accessory_str} }}")

    if template.custom_artwork:
        lines.append(f"npc.customArtwork = {template.custom_artwork}")
    if template.extra_clip not in (-1, None):
        lines.append(f"npc.flags = {template.extra_clip}")
    elif template.informations:
        lines.append(f"npc.flags = {template.informations}")

    sales = parse_sales(template.sales)
    if sales:
        lines.append("npc.sales = " + format_lua_table(sales))

    barters = parse_barters(template.exchanges)
    if barters:
        lines.append("npc.barters = " + format_lua_table(barters))

    quest_ids = parse_int_list(template.quests)
    if quest_ids:
        lines.append("npc.quests = " + format_lua_table(quest_ids))

    dialog_block = build_legacy_dialog_block(template.id, template, questions, responses)
    if dialog_block:
        lines.append("")
        lines.append(dialog_block)
        lines.append("")
        lines.append("---@param p Player")
        lines.append("---@param answer number")
        lines.append("function npc:onTalk(p, answer)")
        lines.append("    legacyDialog:onTalk(self, p, answer or 0)")
        lines.append("end")
    else:
        lines.append("")
        lines.append("---@param p Player")
        lines.append("---@param answer number")
        lines.append("function npc:onTalk(p, answer)")
        lines.append("    if answer == 0 then p:ask() end")
        lines.append("end")

    lines.append("")
    lines.append("RegisterNPCDef(npc)")
    lines.append("")
    return "\n".join(lines)


# ---------------------------------------------------------------------------
# Quest conversion helpers
# ---------------------------------------------------------------------------

@dataclass
class QuestRow:
    id: int
    name: str
    steps: str
    action: str
    args: str
    delete_finish: int
    npc: int
    condition: str


@dataclass
class QuestStepRow:
    id: int
    name: str
    description: str
    xp: int
    kamas: int
    item: str
    action: str


@dataclass
class QuestObjectiveRow:
    id: int
    description: str
    type: int
    quest_data: int
    quest_step: str
    npc: int
    item: str
    monster: str
    conditions: str
    validation_type: int


def parse_item_field(raw: str) -> Optional[Tuple[int, int]]:
    if not raw or raw in {"0", "", None}:
        return None
    tokens = [token.strip() for token in re.split(r"[;,]", raw) if token.strip()]
    if len(tokens) < 2:
        return None
    try:
        return int(tokens[0]), int(tokens[1])
    except ValueError:
        return None


def parse_monster_field(raw: str) -> Optional[Tuple[int, int]]:
    if not raw or raw in {"0", "", None}:
        return None
    tokens = [token.strip() for token in re.split(r"[;,]", raw) if token.strip()]
    if len(tokens) < 1:
        return None
    try:
        monster_id = int(tokens[0])
        amount = int(tokens[1]) if len(tokens) > 1 else 1
        return monster_id, amount
    except ValueError:
        return None


def build_objective_line(obj: QuestObjectiveRow) -> Tuple[str, Optional[str]]:
    objective_type = obj.type
    comment_parts: List[str] = []
    if obj.description:
        comment_parts.append(obj.description.replace("\n", " "))
    if obj.conditions and obj.conditions not in {"0", ""}:
        comment_parts.append(f"cond={obj.conditions}")

    comment = "; ".join(comment_parts) if comment_parts else None
    if objective_type == 0:
        return f"GenericQuestObjective({obj.id})", comment
    if objective_type == 1 and obj.npc:
        return f"TalkWithQuestObjective({obj.id}, {obj.npc})", comment
    if objective_type == 3 and obj.npc:
        item_info = parse_item_field(obj.item)
        if item_info:
            item_id, quantity = item_info
            return f"BringItemObjective({obj.id}, {obj.npc}, {item_id}, {quantity})", comment
    if objective_type == 6:
        monster_info = parse_monster_field(obj.monster)
        if monster_info:
            monster_id, amount = monster_info
            return f"KillMonsterSingleFightObjective({obj.id}, {monster_id}, {amount})", comment
    if objective_type == 9 and obj.npc:
        return f"TalkAgainToObjective({obj.id}, {obj.npc})", comment

    legacy_params: Dict[str, object] = {"legacyType": objective_type}
    if obj.npc:
        legacy_params["legacyNpc"] = obj.npc
    if obj.item and obj.item not in {"0", ""}:
        legacy_params["legacyItem"] = obj.item
    if obj.monster and obj.monster not in {"0", ""}:
        legacy_params["legacyMonster"] = obj.monster
    if obj.validation_type:
        legacy_params["legacyValidation"] = obj.validation_type
    if comment:
        legacy_params["legacyNote"] = comment
        comment = None
    param_str = format_lua_inline_table(legacy_params)
    return f"GenericQuestObjective({obj.id}, {param_str})", comment


def build_quest_lua(
    quest: QuestRow,
    steps: Dict[int, QuestStepRow],
    objectives_by_step: Dict[int, List[QuestObjectiveRow]],
    source_files: Sequence[Path],
) -> str:
    header = "-- Generated from legacy SQL: " + ", ".join(str(path) for path in source_files)
    lines: List[str] = [header, ""]

    ordered_steps = [int(step_id) for step_id in parse_int_list(quest.steps)]
    seen_steps: List[str] = []
    for step_id in ordered_steps:
        step = steps.get(step_id)
        if not step:
            continue
        var_name = f"qs{step_id}"
        seen_steps.append(var_name)
        local_comments: List[str] = []
        if step.name:
            local_comments.append(f"Step: {step.name}")
        if step.description:
            local_comments.append(step.description.replace("\n", " "))
        for comment in local_comments:
            lines.append(f"-- {comment}")
        lines.append(f"local {var_name} = QuestStep({step_id})")
        lines.append(f"{var_name}.rewardFn = QuestBasicReward({step.xp}, {step.kamas})")
        if step.item and step.item not in {"0", ""}:
            lines.append(f"-- legacy reward items: {step.item}")
        objectives = objectives_by_step.get(step_id, [])
        if objectives:
            lines.append(f"{var_name}.objectives = {{")
            for objective in objectives:
                line, comment = build_objective_line(objective)
                if comment:
                    lines.append(f"    -- {comment}")
                lines.append(f"    {line},")
            lines.append("}")
        else:
            lines.append(f"{var_name}.objectives = {{}}")
        lines.append("")

    quest_steps_literal = ", ".join(seen_steps)
    lines.append(f"local quest = Quest({quest.id}, {{{quest_steps_literal}}})")
    if quest.delete_finish:
        lines.append("quest.isRepeatable = false")
    if quest.condition:
        lines.append(f"-- legacy condition: {quest.condition}")
    if quest.action:
        lines.append(f"-- legacy action: {quest.action} :: {quest.args}")
    if quest.npc:
        lines.append(f"-- legacy starting NPC id: {quest.npc}")
    lines.append("")
    lines.append("return quest")
    lines.append("")
    return "\n".join(lines)


# ---------------------------------------------------------------------------
# Main orchestration
# ---------------------------------------------------------------------------


def load_sql_sources(paths: Sequence[Path]) -> str:
    contents = []
    for path in paths:
        contents.append(path.read_text(encoding="utf-8"))
    return "\n".join(contents)


def main(argv: Optional[Sequence[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="Convert legacy SQL dumps to Lua NPC/Quest scripts.")
    parser.add_argument("--sql", nargs="+", type=Path, required=True, help="One or more SQL dump files to parse.")
    parser.add_argument("--output", type=Path, required=True, help="Destination directory for generated Lua files.")
    parser.add_argument("--npc-id", action="append", type=int, dest="npc_ids", help="Restrict export to specific NPC ids (repeatable).")
    parser.add_argument("--quest-id", action="append", type=int, dest="quest_ids", help="Restrict export to specific quest ids (repeatable).")
    parser.add_argument("--no-npcs", action="store_true", help="Skip NPC generation.")
    parser.add_argument("--no-quests", action="store_true", help="Skip quest generation.")
    args = parser.parse_args(argv)

    sql_paths = [path for path in args.sql]
    for path in sql_paths:
        if not path.exists():
            parser.error(f"SQL file not found: {path}")

    sql_text = load_sql_sources(sql_paths)
    output_dir: Path = args.output
    output_dir.mkdir(parents=True, exist_ok=True)

    npc_templates: List[NpcTemplate] = []
    npc_questions: Dict[int, NpcQuestion] = {}
    npc_responses: Dict[int, List[NpcResponseAction]] = collections.defaultdict(list)

    quest_rows: Dict[int, QuestRow] = {}
    quest_steps: Dict[int, QuestStepRow] = {}
    quest_objectives: Dict[int, List[QuestObjectiveRow]] = collections.defaultdict(list)

    if not args.no_npcs:
        records = parse_insert_statements(
            sql_text,
            "npc_template",
            [
                "id",
                "bonusValue",
                "gfxID",
                "scaleX",
                "scaleY",
                "sex",
                "color1",
                "color2",
                "color3",
                "accessories",
                "extraClip",
                "customArtWork",
                "initQuestion",
                "ventes",
                "quests",
                "exchanges",
                "path",
                "informations",
            ],
        )
        for record in records:
            npc_templates.append(
                NpcTemplate(
                    id=int(record["id"]),
                    gfx_id=int(record["gfxID"]),
                    scale_x=int(record["scaleX"]),
                    scale_y=int(record["scaleY"]),
                    gender=int(record["sex"]),
                    color1=int(record["color1"]),
                    color2=int(record["color2"]),
                    color3=int(record["color3"]),
                    accessories=str(record["accessories"] or ""),
                    extra_clip=int(record["extraClip"]),
                    custom_artwork=int(record["customArtWork"]),
                    init_question=str(record["initQuestion"] or ""),
                    sales=str(record["ventes"] or ""),
                    quests=str(record["quests"] or ""),
                    exchanges=str(record["exchanges"] or ""),
                    informations=int(record["informations"]),
                )
            )

        question_records = parse_insert_statements(
            sql_text,
            "npc_questions",
            ["ID", "responses", "params", "cond", "ifFalse", "description"],
        )
        for record in question_records:
            question = NpcQuestion(
                id=int(record["ID"]),
                responses=str(record["responses"] or ""),
                params=str(record["params"] or ""),
                condition=str(record["cond"] or ""),
                if_false=str(record["ifFalse"] or ""),
                description=str(record["description"] or ""),
            )
            npc_questions[question.id] = question

        response_records = parse_insert_statements(
            sql_text,
            "npc_reponses_actions",
            ["ID", "type", "args", "nom"],
        )
        for record in response_records:
            action = NpcResponseAction(
                response_id=int(record["ID"]),
                action_type=int(record["type"]),
                args=str(record["args"] or ""),
                label=str(record["nom"] or ""),
            )
            npc_responses[action.response_id].append(action)

    if not args.no_quests:
        quest_records = parse_insert_statements(
            sql_text,
            "quest",
            ["id", "nom", "objectives", "steps", "npc", "action", "args", "deleteFinish", "condition"],
        )
        for record in quest_records:
            quest_rows[int(record["id"])] = QuestRow(
                id=int(record["id"]),
                name=str(record["nom"] or ""),
                steps=str(record["steps"] or ""),
                action=str(record["action"] or ""),
                args=str(record["args"] or ""),
                delete_finish=int(record["deleteFinish"] or 0),
                npc=int(record["npc"] or 0),
                condition=str(record["condition"] or ""),
            )

        step_records = parse_insert_statements(
            sql_text,
            "quest_step",
            ["id", "name", "description", "xp", "kamas", "item", "action", "asitem"],
        )
        for record in step_records:
            quest_steps[int(record["id"])] = QuestStepRow(
                id=int(record["id"]),
                name=str(record["name"] or ""),
                description=str(record["description"] or ""),
                xp=int(record["xp"] or 0),
                kamas=int(record["kamas"] or 0),
                item=str(record["item"] or ""),
                action=str(record["action"] or ""),
            )

        objective_records = parse_insert_statements(
            sql_text,
            "quest_objective",
            [
                "id",
                "description",
                "type",
                "quest_data",
                "quest_step",
                "npc",
                "item",
                "monster",
                "conditions",
                "validationType",
            ],
        )
        for record in objective_records:
            step_ids = [int(token) for token in re.findall(r"-?\d+", str(record["quest_step"]))]
            objective = QuestObjectiveRow(
                id=int(record["id"]),
                description=str(record["description"] or ""),
                type=int(record["type"] or 0),
                quest_data=int(record["quest_data"] or 0),
                quest_step=str(record["quest_step"] or ""),
                npc=int(record["npc"] or 0),
                item=str(record["item"] or ""),
                monster=str(record["monster"] or ""),
                conditions=str(record["conditions"] or ""),
                validation_type=int(record["validationType"] or 0),
            )
            for step_id in step_ids:
                quest_objectives[step_id].append(objective)

    # ------------------------------------------------------------------
    # Emit Lua files
    # ------------------------------------------------------------------

    if not args.no_npcs:
        npc_dir = output_dir / "npcs"
        npc_dir.mkdir(parents=True, exist_ok=True)
        selected_npc_ids = set(args.npc_ids or [])
        for template in npc_templates:
            if selected_npc_ids and template.id not in selected_npc_ids:
                continue
            lua_code = build_npc_lua(template, npc_questions, npc_responses, sql_paths)
            output_path = npc_dir / f"{template.id}.lua"
            output_path.write_text(lua_code, encoding="utf-8")

    if not args.no_quests:
        quest_dir = output_dir / "quests"
        quest_dir.mkdir(parents=True, exist_ok=True)
        selected_quest_ids = set(args.quest_ids or [])
        for quest_id, quest in quest_rows.items():
            if selected_quest_ids and quest_id not in selected_quest_ids:
                continue
            lua_code = build_quest_lua(quest, quest_steps, quest_objectives, sql_paths)
            output_path = quest_dir / f"{quest_id}.lua"
            output_path.write_text(lua_code, encoding="utf-8")

    return 0


if __name__ == "__main__":  # pragma: no cover - CLI entry point
    sys.exit(main())
