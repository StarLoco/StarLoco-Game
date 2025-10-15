#!/usr/bin/env python3
"""Interactively choose preferred subareas for overlapping coordinate pools."""
from __future__ import annotations

import argparse
import ast
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterable, List, Sequence, Tuple

REPO_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_GAME_SQL = REPO_ROOT / "db-init" / "game.sql"
DEFAULT_LOGIN_SQL = REPO_ROOT / "db-init" / "login.sql"


@dataclass(frozen=True)
class Subarea:
    id: int
    name: str
    area_id: int
    area_name: str


@dataclass(frozen=True)
class CoordinateOption:
    subarea_id: int
    map_ids: Tuple[int, ...]


@dataclass(frozen=True)
class CoordinateEntry:
    x: int
    y: int
    options: Tuple[CoordinateOption, ...]


@dataclass(frozen=True)
class Pool:
    index: int
    subareas: Tuple[Subarea, ...]
    coordinates: Tuple[CoordinateEntry, ...]


def parse_world_base_areas(login_sql: Path) -> Dict[int, str]:
    areas: Dict[int, str] = {}
    with login_sql.open("r", encoding="utf-8") as handle:
        for line in handle:
            if line.startswith("INSERT INTO `world_base_areas`"):
                rec = ast.literal_eval(line.split("VALUES", 1)[1].strip().rstrip(";"))
                area_id, _, area_name = rec
                areas[int(area_id)] = area_name
    return areas


def parse_world_base_subareas(login_sql: Path, area_names: Dict[int, str]) -> Dict[int, Subarea]:
    subareas: Dict[int, Subarea] = {}
    with login_sql.open("r", encoding="utf-8") as handle:
        for line in handle:
            if line.startswith("INSERT INTO `world_base_sub_areas`"):
                rec = ast.literal_eval(line.split("VALUES", 1)[1].strip().rstrip(";"))
                sub_id, area_id, name, _ = rec
                subareas[int(sub_id)] = Subarea(
                    id=int(sub_id),
                    name=name,
                    area_id=int(area_id),
                    area_name=area_names.get(int(area_id), "Unknown area"),
                )
    return subareas


def iter_maps(game_sql: Path) -> Iterable[Tuple[int, int, int, int]]:
    with game_sql.open("r", encoding="utf-8") as handle:
        for line in handle:
            if not line.startswith("INSERT INTO `maps`"):
                continue
            rec = ast.literal_eval(line.split("VALUES", 1)[1].strip().rstrip(";"))
            map_id = int(rec[0])
            mappos = rec[9]
            try:
                x_str, y_str, subarea_str = mappos.split(",")
                x, y, subarea_id = int(x_str), int(y_str), int(subarea_str)
            except ValueError:
                continue
            if subarea_id <= 0:
                continue
            yield map_id, x, y, subarea_id


def build_pools(game_sql: Path, login_sql: Path) -> List[Pool]:
    area_names = parse_world_base_areas(login_sql)
    subareas = parse_world_base_subareas(login_sql, area_names)

    coord_index: Dict[Tuple[int, int], Dict[int, set]] = defaultdict(lambda: defaultdict(set))
    for map_id, x, y, subarea_id in iter_maps(game_sql):
        coord_index[(x, y)][subarea_id].add(map_id)

    grouped_coordinates: Dict[Tuple[int, ...], List[CoordinateEntry]] = defaultdict(list)
    for (x, y), options in coord_index.items():
        if len(options) < 2:
            continue
        sorted_ids = tuple(sorted(options))
        coord_options = tuple(
            CoordinateOption(subarea_id=sid, map_ids=tuple(sorted(map_ids)))
            for sid, map_ids in sorted(options.items())
        )
        grouped_coordinates[sorted_ids].append(
            CoordinateEntry(x=x, y=y, options=coord_options)
        )

    if not grouped_coordinates:
        return []

    pools: List[Pool] = []
    for index, (subarea_ids, entries) in enumerate(
        sorted(grouped_coordinates.items()), start=1
    ):
        subarea_entries: List[Subarea] = []
        for sid in subarea_ids:
            info = subareas.get(sid)
            if info is None:
                info = Subarea(sid, f"Unknown subarea {sid}", -1, "Unknown area")
            subarea_entries.append(info)
        coordinate_entries = sorted(entries, key=lambda entry: (entry.x, entry.y))
        pools.append(
            Pool(
                index=index,
                subareas=tuple(subarea_entries),
                coordinates=tuple(coordinate_entries),
            )
        )
    return pools


def format_pool_heading(pool: Pool, max_length: int = 120) -> List[str]:
    entries = [f"{sub.id} – {sub.name}" for sub in pool.subareas]
    if not entries:
        return ["### Pool: <empty>"]
    prefix = "### Pool: "
    lines: List[str] = []
    current = prefix
    for idx, entry in enumerate(entries):
        suffix = ", " if idx < len(entries) - 1 else ""
        piece = entry + suffix
        if len(current) + len(piece) <= max_length or current == prefix:
            current += piece
        else:
            lines.append(current.rstrip())
            current = " " * len(prefix) + piece
    lines.append(current.rstrip())
    return lines


def write_markdown(path: Path, pools: Sequence[Pool]) -> None:
    lines: List[str] = [
        "# Overlapping Subarea Pools",
        "",
        "Each section lists the subareas that share at least one coordinate.",
        "Use `tools/subarea_pool_selector.py` to choose the preferred subarea per pool",
        "and emit the coordinate → map mapping used by the emulator.",
        "",
    ]
    for pool in pools:
        lines.extend(format_pool_heading(pool))
        lines.append("")
    path.write_text("\n".join(lines).rstrip() + "\n", encoding="utf-8")


def prompt_for_choice(pool: Pool) -> int:
    print("\n".join(format_pool_heading(pool)))
    print(f"Coordinates in pool: {len(pool.coordinates)}")
    print("Available subareas:")
    choices = {}
    for sub in pool.subareas:
        label = f"[{sub.id}] {sub.name} (Area {sub.area_id}: {sub.area_name})"
        print("  " + label)
        choices[str(sub.id)] = sub
    default_choice = next(iter(choices))
    prompt = f"Select subarea id [{default_choice}] (q to abort): "
    while True:
        response = input(prompt).strip()
        if not response:
            response = default_choice
        lowered = response.lower()
        if lowered in {"q", "quit", "exit"}:
            raise SystemExit("Aborted by user.")
        if response in choices:
            return int(response)
        print(f"Unknown subarea id '{response}'. Options: {', '.join(sorted(choices))}.")


def build_mapping(pool: Pool, chosen_subarea_id: int) -> List[Tuple[int, int, int]]:
    triples: List[Tuple[int, int, int]] = []
    for coord in pool.coordinates:
        match = next(
            (opt for opt in coord.options if opt.subarea_id == chosen_subarea_id),
            None,
        )
        if match is None or not match.map_ids:
            raise SystemExit(
                f"No map available for subarea {chosen_subarea_id} at ({coord.x}, {coord.y})."
            )
        triples.append((coord.x, coord.y, min(match.map_ids)))
    return triples


def run_interactive(pools: Sequence[Pool]) -> None:
    print(
        "This tool walks every overlapping subarea pool and lets you pick"
        " the subarea to prioritise.\n"
        "Enter 'q' at any prompt to cancel.\n"
    )
    selections: Dict[int, int] = {}
    results: List[Tuple[int, int, int]] = []
    for pool in pools:
        choice = prompt_for_choice(pool)
        selections[pool.index] = choice
        results.extend(build_mapping(pool, choice))
    deduped = sorted(set(results))
    selected_labels = [
        f"{choice}"
        for choice in (selections[index] for index in sorted(selections))
    ]
    print("\nChosen subareas (by pool order):")
    print("[" + ", ".join(selected_labels) + "]")
    print("\nCoordinate → map_id list:")
    print("[")
    for x, y, map_id in deduped:
        print(f"  ({x}, {y}, {map_id}),")
    print("]")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--write-doc",
        type=Path,
        help="Write the markdown summary of pools to the given path and exit.",
    )
    parser.add_argument(
        "--game-sql",
        type=Path,
        default=DEFAULT_GAME_SQL,
        help="Path to game.sql (maps data).",
    )
    parser.add_argument(
        "--login-sql",
        type=Path,
        default=DEFAULT_LOGIN_SQL,
        help="Path to login.sql (subarea metadata).",
    )
    args = parser.parse_args()

    pools = build_pools(args.game_sql, args.login_sql)
    if args.write_doc:
        write_markdown(args.write_doc, pools)
        return
    if not pools:
        print("No overlapping subareas detected.")
        return
    run_interactive(pools)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        raise SystemExit("\nInterrupted.")
