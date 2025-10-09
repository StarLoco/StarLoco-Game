import ast
import argparse
import re
from pathlib import Path

DEFAULT_DB_PATH = Path('db-init/game.sql')
NPC_ROOT = Path('scripts/data/npcs')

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


FROM_PATTERN = re.compile(r"itemID\s*=\s*(\d+),\s*quantity\s*=\s*(\d+)")


def iter_top_level_tables(body: str):
    depth = 0
    start = None
    for idx, char in enumerate(body):
        if char == '{':
            if depth == 0:
                start = idx
            depth += 1
        elif char == '}':
            depth -= 1
            if depth == 0 and start is not None:
                yield body[start + 1:idx]
                start = None


def parse_existing_trades(body: str):
    trades = []
    for chunk in iter_top_level_tables(body):
        to_match = re.search(r"to\s*=\s*\{(.*?)\}", chunk, re.S)
        from_match = re.search(r"from\s*=\s*\{(.*)\}\s*,?\s*$", chunk, re.S)
        if not to_match or not from_match:
            continue

        to_body = to_match.group(1)
        item_id_match = re.search(r"itemID\s*=\s*(\d+)", to_body)
        qty_match = re.search(r"quantity\s*=\s*(\d+)", to_body)
        if not item_id_match or not qty_match:
            continue

        to = {'itemID': int(item_id_match.group(1)), 'quantity': int(qty_match.group(1))}
        from_body = from_match.group(1)
        from_items = [
            {'itemID': int(item_id), 'quantity': int(qty)}
            for item_id, qty in FROM_PATTERN.findall(from_body)
        ]
        if from_items:
            trades.append({'to': to, 'from': from_items})
    return trades


def merge_trades(existing, new):
    merged = []
    seen = set()

    def key(trade):
        return (
            trade['to']['itemID'],
            trade['to']['quantity'],
            tuple((item['itemID'], item['quantity']) for item in trade['from']),
        )

    def add(trade_list):
        for trade in trade_list:
            k = key(trade)
            if k not in seen:
                seen.add(k)
                merged.append(trade)

    add(new)
    add(existing)
    return merged


def format_trade_block(trades, indent=''):
    lines = [f"{indent}npc.barters = {{"]
    for index, trade in enumerate(trades):
        suffix = ',' if index < len(trades) - 1 else ''
        lines.append(
            f"{indent}    {{to = {{itemID = {trade['to']['itemID']}, quantity = {trade['to']['quantity']}}}, from = {{"
        )
        for inner_index, item in enumerate(trade['from']):
            inner_suffix = ',' if inner_index < len(trade['from']) - 1 else ''
            lines.append(
                f"{indent}        {{itemID = {item['itemID']}, quantity = {item['quantity']}}}{inner_suffix}"
            )
        lines.append(f"{indent}    }}}}{suffix}")
    lines.append(f"{indent}}}")
    return '\n'.join(lines) + '\n'


def parse_values(chunk: str):
    text = '(' + chunk + ')'
    try:
        return ast.literal_eval(text)
    except (SyntaxError, ValueError):
        return None


def extract_trades(db_path: Path):
    data = {}
    sql = db_path.read_text(encoding='utf-8')
    for match in values_pattern.finditer(sql):
        values = parse_values(match.group(1))
        if not values:
            continue
        npc_id = int(values[0])
        exchanges = values[15]
        if not isinstance(exchanges, str):
            continue
        exchanges = exchanges.strip()
        if not exchanges or exchanges == '-1':
            continue
        trades = []
        for raw in exchanges.split('~'):
            raw = raw.strip()
            if not raw or '|' not in raw:
                continue
            left, right = raw.split('|', 1)
            left = left.strip()
            right = right.strip()
            if not left or not right:
                continue

            to_item = None
            try:
                item_id_str, qty_str = right.split(':', 1)
                to_item = {
                    'itemID': int(item_id_str),
                    'quantity': int(qty_str)
                }
            except ValueError:
                pass

            from_items = []
            for token in left.split(','):
                token = token.strip()
                if not token:
                    continue
                try:
                    item_id_str, qty_str = token.split(':', 1)
                    from_items.append({
                        'itemID': int(item_id_str),
                        'quantity': int(qty_str)
                    })
                except ValueError:
                    continue

            if to_item and from_items:
                trades.append({'to': to_item, 'from': from_items})
        if trades:
            data[npc_id] = trades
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


def inject_trades(text: str, trades):
    block_info = find_block(text, 'npc.barters')

    if block_info:
        start, end, body = block_info
        existing_trades = parse_existing_trades(body)
        merged_trades = merge_trades(existing_trades, trades)
        if merged_trades == existing_trades:
            return None

        indent_start = text.rfind('\n', 0, start) + 1
        indent = text[indent_start:start]
        block = format_trade_block(merged_trades, indent)
        return text[:indent_start] + block + text[end:]

    block = format_trade_block(trades)

    anchors = ['\n---@param p Player', '\nfunction npc:onTalk', '\nRegisterNPCDef(npc)']
    for anchor in anchors:
        idx = text.find(anchor)
        if idx != -1:
            return text[:idx] + '\n' + block + text[idx:]

    return text.rstrip() + '\n\n' + block


def main():
    parser = argparse.ArgumentParser(
        description='Import NPC trade data from a legacy SQL dump into Lua files.'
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

    trades_map = extract_trades(args.sql_file)
    npc_files = find_npc_files()
    updated = []
    for npc_id, paths in npc_files.items():
        trades = trades_map.get(npc_id)
        if not trades:
            continue
        for path in paths:
            text = path.read_text(encoding='utf-8')
            new_text = inject_trades(text, trades)
            if new_text and new_text != text:
                path.write_text(new_text, encoding='utf-8')
                updated.append(path)
    if updated:
        print('Updated', len(updated), 'files')
    else:
        print('No files updated')


if __name__ == '__main__':
    main()
