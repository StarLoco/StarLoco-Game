#!/usr/bin/env python3
"""Extract a single quest and every linked record from ``game.sql``.

Given a quest identifier, the helper walks the SQL dump that ships with
the project and gathers the quest entry, its steps and objectives, as well
as any NPC data that references the quest. The resulting bundle is written
to JSON so old Lua quests can be ported without the need for a live
database.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any, Dict, Iterable, Iterator, List, Optional, Sequence, Set

Row = Dict[str, Any]

DEFAULT_SQL_PATH = Path("db-init/game.sql")
DEFAULT_OUTPUT_PATH = Path("quest_data.json")


class SqlParseError(RuntimeError):
    """Raised when the SQL dump cannot be parsed."""


def parse_arguments() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description=(
            "Export a quest and all linked records from the bundled "
            "game.sql dump to a JSON file."
        )
    )
    parser.add_argument(
        "quest_id",
        type=int,
        help="Identifier of the quest to extract.",
    )
    parser.add_argument(
        "--sql",
        type=Path,
        default=DEFAULT_SQL_PATH,
        help=(
            "Path to the SQL dump that contains quest data. Defaults to "
            f"{DEFAULT_SQL_PATH!s}"
        ),
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT_PATH,
        help=(
            "Destination file for the exported data. Defaults to "
            f"{DEFAULT_OUTPUT_PATH!s}"
        ),
    )
    parser.add_argument(
        "--indent",
        type=int,
        default=2,
        help="Number of spaces used to indent the JSON output (default: 2).",
    )
    return parser.parse_args()


def normalise_value(token: str) -> Any:
    upper = token.upper()
    if upper == "NULL":
        return None

    if token.startswith("'") and token.endswith("'"):
        return parse_sql_string(token[1:-1])

    if token.startswith('"') and token.endswith('"'):
        return parse_sql_string(token[1:-1])

    if upper in {"TRUE", "FALSE"}:
        return upper == "TRUE"

    try:
        if any(ch in token for ch in ".eE"):
            return float(token)
        return int(token)
    except ValueError:
        return token


def parse_sql_string(value: str) -> str:
    result: List[str] = []
    escape = False
    for char in value:
        if escape:
            result.append(_SQL_ESCAPES.get(char, char))
            escape = False
            continue
        if char == "\\":
            escape = True
            continue
        result.append(char)
    if escape:
        result.append("\\")
    return "".join(result)


_SQL_ESCAPES = {
    "0": "\0",
    "b": "\b",
    "n": "\n",
    "r": "\r",
    "t": "\t",
    "Z": "\x1a",
    "\\": "\\",
    "'": "'",
    '"': '"',
}


def parse_columns(sql_text: str, table_names: Iterable[str]) -> Dict[str, List[str]]:
    column_map: Dict[str, List[str]] = {}
    table_set = set(table_names)
    create_pattern = re.compile(
        r"CREATE TABLE `(?P<table>[^`]+)`\s*\((?P<body>.*?)\)\s*ENGINE",
        re.IGNORECASE | re.DOTALL,
    )

    for match in create_pattern.finditer(sql_text):
        table = match.group("table")
        if table not in table_set:
            continue

        body = match.group("body")
        columns: List[str] = []
        for line in body.splitlines():
            stripped = line.strip()
            if not stripped.startswith("`"):
                continue
            column = stripped.split("`", 2)[1]
            columns.append(column)

        if not columns:
            raise SqlParseError(f"Could not parse columns for table '{table}'")
        column_map[table] = columns

    return column_map


INSERT_HEADER_PATTERN = re.compile(
    r"INSERT INTO `(?P<table>[^`]+)`(?:\s*\((?P<columns>[^)]+)\))?\s+VALUES\s*",
    re.IGNORECASE,
)


def parse_insert_values(value_blob: str) -> List[List[str]]:
    rows: List[List[str]] = []
    for raw_row in split_rows(value_blob):
        tokens = split_values(raw_row)
        rows.append(tokens)
    return rows


def split_rows(value_blob: str) -> Iterator[str]:
    depth = 0
    start = None
    in_string = False
    escape = False
    quote = ""
    for index, char in enumerate(value_blob):
        if in_string:
            if escape:
                escape = False
            elif char == "\\":
                escape = True
            elif char == quote:
                in_string = False
        else:
            if char in {'"', "'"}:
                in_string = True
                quote = char
            elif char == "(":
                if depth == 0:
                    start = index + 1
                depth += 1
            elif char == ")":
                depth -= 1
                if depth == 0 and start is not None:
                    yield value_blob[start:index]
        # commas outside parentheses are ignored by design


def split_values(row_blob: str) -> List[str]:
    values: List[str] = []
    current: List[str] = []
    in_string = False
    escape = False
    quote = ""
    for char in row_blob:
        if in_string:
            current.append(char)
            if escape:
                escape = False
            elif char == "\\":
                escape = True
            elif char == quote:
                in_string = False
        else:
            if char in {'"', "'"}:
                in_string = True
                quote = char
                current.append(char)
            elif char == ",":
                values.append("".join(current).strip())
                current = []
            else:
                current.append(char)

    if current:
        values.append("".join(current).strip())

    return values


def parse_int_tokens(value: Any, *, min_value: int = 1) -> List[int]:
    if value is None:
        return []

    if isinstance(value, int):
        return [value] if value >= min_value else []

    text = str(value).strip()
    if not text or text == "-1":
        return []

    numbers: List[int] = []
    for token in re.findall(r"-?\d+", text):
        number = int(token)
        if number >= min_value:
            numbers.append(number)
    return numbers


def parse_int_set(value: Any, *, min_value: int = 1) -> Set[int]:
    return set(parse_int_tokens(value, min_value=min_value))


def npc_template_mentions_quest(row: Row, quest_id: int) -> bool:
    quests_field = str(row.get("quests") or "")
    if not quests_field:
        return False

    for match in re.finditer(r"(\d+):", quests_field):
        if int(match.group(1)) == quest_id:
            return True
    return False


def extract_values_blob(sql_text: str, start: int) -> tuple[str, int]:
    depth = 0
    in_string = False
    escape = False
    quote = ""
    start_blob: Optional[int] = None

    index = start
    length = len(sql_text)
    while index < length:
        char = sql_text[index]
        if in_string:
            if escape:
                escape = False
            elif char == "\\":
                escape = True
            elif char == quote:
                in_string = False
        else:
            if char in {'"', "'"}:
                in_string = True
                quote = char
            elif char == "(":
                if depth == 0:
                    start_blob = index
                depth += 1
            elif char == ")":
                depth -= 1
            elif char == ";" and depth == 0:
                if start_blob is None:
                    raise SqlParseError("INSERT statement without values block")
                return sql_text[start_blob:index], index + 1
        index += 1

    raise SqlParseError("Unterminated INSERT statement")


def collect_from_sql(sql_text: str, tables: Sequence[str]) -> Dict[str, List[Row]]:
    requested = list(dict.fromkeys(tables))
    column_map = parse_columns(sql_text, requested)

    data: Dict[str, List[Row]] = {table: [] for table in requested}

    search_position = 0
    while True:
        match = INSERT_HEADER_PATTERN.search(sql_text, search_position)
        if not match:
            break

        table = match.group("table")
        if table not in data:
            search_position = match.end()
            continue

        column_list_text = match.group("columns")
        if column_list_text:
            columns = [
                column.strip().strip("`")
                for column in column_list_text.split(",")
            ]
        else:
            columns = column_map.get(table)
            if not columns:
                raise SqlParseError(
                    f"Missing column definitions for table '{table}'"
                )

        values_blob, search_position = extract_values_blob(sql_text, match.end())

        for row_values in parse_insert_values(values_blob):
            if len(row_values) != len(columns):
                raise SqlParseError(
                    f"Column/value mismatch in table '{table}': "
                    f"{len(columns)} columns vs {len(row_values)} values"
                )

            record = {
                column: normalise_value(value)
                for column, value in zip(columns, row_values)
            }
            data[table].append(record)

    return data


def build_quest_bundle(quest_id: int, table_data: Dict[str, List[Row]]) -> Dict[str, Any]:
    quest_rows = [row for row in table_data.get("quest", []) if row.get("id") == quest_id]
    if not quest_rows:
        raise KeyError(quest_id)

    quest_row = quest_rows[0]

    declared_objectives = parse_int_set(quest_row.get("objectives", ""))
    objectives: Dict[int, Row] = {}
    for row in table_data.get("quest_objective", []):
        obj_id = row.get("id")
        if not isinstance(obj_id, int):
            continue
        if obj_id in declared_objectives or row.get("quest_data") == quest_id:
            objectives[obj_id] = row

    declared_steps = parse_int_set(quest_row.get("steps", ""))
    for objective in objectives.values():
        declared_steps.update(parse_int_set(objective.get("quest_step", "")))

    steps: Dict[int, Row] = {}
    for row in table_data.get("quest_step", []):
        step_id = row.get("id")
        if isinstance(step_id, int) and step_id in declared_steps:
            steps[step_id] = row

    npc_template_ids: Set[int] = set()
    quest_npc = quest_row.get("npc")
    if isinstance(quest_npc, int) and quest_npc > 0:
        npc_template_ids.add(quest_npc)

    for objective in objectives.values():
        npc_id = objective.get("npc")
        if isinstance(npc_id, int) and npc_id > 0:
            npc_template_ids.add(npc_id)

    npc_templates: Dict[int, Row] = {}
    for row in table_data.get("npc_template", []):
        template_id = row.get("id")
        if not isinstance(template_id, int):
            continue
        if template_id in npc_template_ids or npc_template_mentions_quest(row, quest_id):
            npc_templates[template_id] = row
            npc_template_ids.add(template_id)

    npc_spawns = [
        row
        for row in table_data.get("npcs", [])
        if isinstance(row.get("npcid"), int) and row["npcid"] in npc_template_ids
    ]
    npc_spawns.sort(key=lambda row: (row.get("npcid"), row.get("mapid"), row.get("cellid")))

    question_ids: Set[int] = set()
    for template in npc_templates.values():
        question_ids.update(parse_int_set(template.get("initQuestion", "")))

    npc_questions: Dict[int, Row] = {}
    for row in table_data.get("npc_questions", []):
        question_id = row.get("ID")
        if isinstance(question_id, int) and question_id in question_ids:
            npc_questions[question_id] = row

    response_ids: Set[int] = set()
    for question in npc_questions.values():
        response_ids.update(parse_int_set(question.get("responses", ""), min_value=0))

    npc_responses: Dict[int, Row] = {}
    for row in table_data.get("npc_reponses_actions", []):
        response_id = row.get("ID")
        if isinstance(response_id, int) and response_id in response_ids:
            npc_responses[response_id] = row

    selected_step_ids = set(steps)
    selected_objective_ids = set(objectives)

    bundle: Dict[str, Any] = {
        "quest_id": quest_id,
        "quest": quest_row,
        "quest_steps": sorted(steps.values(), key=lambda row: row.get("id", 0)),
        "quest_objectives": sorted(
            objectives.values(), key=lambda row: row.get("id", 0)
        ),
        "npc_templates": sorted(
            npc_templates.values(), key=lambda row: row.get("id", 0)
        ),
        "npc_questions": sorted(
            npc_questions.values(), key=lambda row: row.get("ID", 0)
        ),
        "npc_reponses_actions": sorted(
            npc_responses.values(), key=lambda row: row.get("ID", 0)
        ),
        "npcs": npc_spawns,
        "related_ids": {
            "step_ids": sorted(declared_steps),
            "missing_step_ids": sorted(declared_steps - selected_step_ids),
            "objective_ids": sorted(selected_objective_ids),
            "missing_objective_ids": sorted(
                declared_objectives - selected_objective_ids
            ),
            "npc_template_ids": sorted(npc_template_ids),
            "npc_question_ids": sorted(question_ids),
            "missing_npc_question_ids": sorted(
                question_ids - set(npc_questions)
            ),
            "npc_response_action_ids": sorted(response_ids),
            "missing_npc_response_action_ids": sorted(
                response_ids - set(npc_responses)
            ),
        },
    }

    return bundle


def main() -> int:
    args = parse_arguments()

    if not args.sql.exists():
        print(f"SQL dump '{args.sql}' does not exist", file=sys.stderr)
        return 1

    try:
        sql_text = args.sql.read_text(encoding="utf-8")
    except OSError as exc:
        print(f"Failed to read SQL dump: {exc}", file=sys.stderr)
        return 1

    tables = [
        "quest",
        "quest_step",
        "quest_objective",
        "npc_template",
        "npc_questions",
        "npc_reponses_actions",
        "npcs",
    ]

    try:
        data = collect_from_sql(sql_text, tables)
    except SqlParseError as exc:
        print(f"SQL parse error: {exc}", file=sys.stderr)
        return 2

    try:
        bundle = build_quest_bundle(args.quest_id, data)
    except KeyError:
        print(
            f"Quest with id {args.quest_id} was not found in the SQL dump.",
            file=sys.stderr,
        )
        return 3

    bundle_with_source = dict(bundle)
    bundle_with_source["source"] = str(args.sql)

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8") as handle:
        json.dump(bundle_with_source, handle, ensure_ascii=False, indent=args.indent)
        handle.write("\n")

    print(
        "Exported quest {quest_id} with {steps} steps, {objectives} objectives, "
        "{npcs} NPC templates to {path}".format(
            quest_id=args.quest_id,
            steps=len(bundle["quest_steps"]),
            objectives=len(bundle["quest_objectives"]),
            npcs=len(bundle["npc_templates"]),
            path=args.output,
        )
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
