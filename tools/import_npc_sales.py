import ast
import argparse
import re
from pathlib import Path

DEFAULT_DB_PATH = Path('db-init/game.sql')
NPC_ROOT = Path('scripts/data/npcs')

# Build mapping of npc id -> sales items from legacy db
values_pattern = re.compile(r"INSERT INTO `npc_template` VALUES \((.*?)\);", re.S)


def find_block(text: str, assignment: str):
    idx = text.find(assignment)
    if idx == -1:
        return None

    brace_start = text.find('{', idx)
    if brace_start == -1:
        return None

    depth = 0
    for pos in range(brace_start, len(text)):
        char = text[pos]
        if char == '{':
            depth += 1
        elif char == '}':
            depth -= 1
            if depth == 0:
                block_end = pos + 1
                return idx, block_end, text[brace_start + 1:block_end - 1]
    return None


def parse_existing_sales(body: str):
    return [int(match) for match in re.findall(r"item\s*=\s*(\d+)", body)]


def merge_sales(existing, new):
    merged = []

    def add_items(items):
        for item in items:
            if item not in merged:
                merged.append(item)

    add_items(new)
    add_items(existing)
    return merged


def format_sales_block(items, indent=''):
    block_lines = [f"{indent}npc.sales = {{"]
    for index, item in enumerate(items):
        comma = ',' if index < len(items) - 1 else ''
        block_lines.append(f"{indent}    {{item = {item}}}{comma}")
    block_lines.append(f"{indent}}}")
    return '\n'.join(block_lines) + '\n'

def parse_values(chunk: str):
    """Parse the comma separated SQL values using Python's literal_eval."""
    text = "(" + chunk + ")"
    try:
        return ast.literal_eval(text)
    except (SyntaxError, ValueError):
        return None

def extract_sales(db_path: Path):
    data = {}
    sql = db_path.read_text(encoding='utf-8')
    for match in values_pattern.finditer(sql):
        values = parse_values(match.group(1))
        if not values:
            continue
        npc_id = int(values[0])
        ventes = values[13]
        if not isinstance(ventes, str):
            continue
        ventes = ventes.strip()
        if not ventes or ventes == '-1':
            continue
        items = []
        for raw in ventes.split(','):
            raw = raw.strip()
            if not raw or raw == '-1':
                continue
            try:
                items.append(int(raw))
            except ValueError:
                pass
        if items:
            data[npc_id] = items
    return data

def find_npc_files():
    files = {}
    for path in NPC_ROOT.rglob('*.lua'):
        text = path.read_text(encoding='utf-8')
        m = re.search(r"Npc\((\d+),", text)
        if not m:
            continue
        npc_id = int(m.group(1))
        files.setdefault(npc_id, []).append(path)
    return files

def inject_sales(text: str, items):
    block_info = find_block(text, 'npc.sales')

    if block_info:
        start, end, body = block_info
        existing_items = parse_existing_sales(body)
        merged_items = merge_sales(existing_items, items)
        if merged_items == existing_items:
            return None

        indent_start = text.rfind('\n', 0, start) + 1
        indent = text[indent_start:start]
        block = format_sales_block(merged_items, indent)
        return text[:indent_start] + block + text[end:]

    block = format_sales_block(items)

    anchor = '\n---@param p Player'
    idx = text.find(anchor)
    if idx != -1:
        return text[:idx] + '\n' + block + text[idx:]

    anchor = '\nfunction npc:onTalk'
    idx = text.find(anchor)
    if idx != -1:
        return text[:idx] + '\n' + block + text[idx:]

    anchor = '\nRegisterNPCDef(npc)'
    idx = text.find(anchor)
    if idx != -1:
        return text[:idx] + '\n' + block + text[idx:]

    return text.rstrip() + '\n\n' + block

def main():
    parser = argparse.ArgumentParser(
        description='Import NPC sales data from a legacy SQL dump into Lua files.'
    )
    parser.add_argument(
        'sql_file',
        nargs='?',
        default=DEFAULT_DB_PATH,
        type=Path,
        help='Path to the SQL file containing npc_template data (default: %(default)s)',
    )
    args = parser.parse_args()

    if not args.sql_file.exists():
        parser.error(f'SQL file not found: {args.sql_file}')

    sales_map = extract_sales(args.sql_file)
    npc_files = find_npc_files()
    updated = []
    for npc_id, paths in npc_files.items():
        items = sales_map.get(npc_id)
        if not items:
            continue
        for path in paths:
            text = path.read_text(encoding='utf-8')
            new_text = inject_sales(text, items)
            if new_text and new_text != text:
                path.write_text(new_text, encoding='utf-8')
                updated.append(path)
    if updated:
        print('Updated', len(updated), 'files')
    else:
        print('No files updated')

if __name__ == '__main__':
    main()
