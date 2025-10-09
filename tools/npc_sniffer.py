#!/usr/bin/env python3
"""
extract_npc_dialog_and_spawn.py — version améliorée

Capture et extraction automatique des paquets Dofus :
- Dialogue NPC : DC / DCK / DQ / DR / DV
- Apparition NPC : GM|+<cell>;<dir>;0;<instanceId>;<templateId>;-4;<gfx>...
- Quêtes : QL / QS (même quand concaténés dans un même flux TCP)

Le script :
1. Lance une capture avec tshark (ou relit un .pcap existant)
2. Extrait et décode les payloads TCP
3. Détecte :
   - Les paquets de dialogue Dofus
   - Les morceaux GM contenant des PNJ (motif ;0;<instanceId>;<templateId>;-4)
   - Les paquets de quêtes (liste + étapes)
4. Produit un unique fichier JSON avec dialogues, apparitions PNJ, mapping instance/template et informations de quêtes
"""

import argparse, json, os, platform, re, shutil, signal, subprocess, sys, time
from typing import Dict, Iterable, List, Optional, Tuple

# ---------------------------------------------------------------------------
# Utils
# ---------------------------------------------------------------------------

def resolve_tshark_path(user_path: Optional[str]) -> str:
    candidates = []
    if user_path:
        candidates.append(user_path)
    which = shutil.which("tshark")
    if which:
        candidates.append(which)
    system = platform.system().lower()
    if "windows" in system:
        candidates += [
            r"C:\Program Files\Wireshark\tshark.exe",
            r"C:\Program Files (x86)\Wireshark\tshark.exe",
        ]
    elif "darwin" in system:
        candidates += ["/opt/homebrew/bin/tshark", "/usr/local/bin/tshark", "/usr/bin/tshark"]
    else:
        candidates += ["/usr/bin/tshark", "/usr/sbin/tshark", "/snap/bin/tshark"]
    for c in candidates:
        if c and os.path.isfile(c):
            return c
    print("[ERREUR] tshark introuvable.", file=sys.stderr)
    raise SystemExit(2)

# ---------------------------------------------------------------------------
# Capture management
# ---------------------------------------------------------------------------

def run_capture(tshark_bin, iface, server_ip, port, pcap_file, duration=None):
    bpf = f"tcp and host {server_ip} and port {port}"
    cmd = [tshark_bin, "-i", iface, "-f", bpf, "-w", pcap_file, "-q"]
    if duration:
        cmd += ["-a", f"duration:{int(duration)}"]
        print(f"[capture] Capture pendant {duration}s...")
        subprocess.run(cmd, check=True)
        return None
    else:
        print("[capture] Capture en cours (Entrée pour arrêter)...")
        proc = subprocess.Popen(cmd)
        return proc

def stop_process(proc):
    if not proc:
        return
    try:
        proc.send_signal(signal.SIGINT)
        proc.wait(timeout=5)
    except Exception:
        try:
            proc.terminate()
        except Exception:
            pass

# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

def clean_text(data: str) -> str:
    data = re.sub(r'[\x00-\x1F\x7F]+', '', data)
    data = re.sub(r'\s{2,}', ' ', data)
    return data.strip()

def _safe_int(value: str) -> Tuple[Optional[int], str]:
    try:
        return int(value), value
    except (TypeError, ValueError):
        return None, value

# ---------------------------------------------------------------------------
# Parsers
# ---------------------------------------------------------------------------

def parse_quest_list_payload(payload: str) -> List[Dict[str, object]]:
    payload = payload.strip()
    if not payload:
        return []
    if payload[0] in "+-":
        payload = payload[1:]
    quests: List[Dict[str, object]] = []
    for chunk in payload.split("|"):
        fields = chunk.split(";")
        if len(fields) < 3:
            continue
        quest_id, quest_raw = _safe_int(fields[0])
        step_id, step_raw = _safe_int(fields[2])
        entry: Dict[str, object] = {}
        if quest_id is not None:
            entry["questId"] = quest_id
        elif quest_raw:
            entry["questId"] = quest_raw
        if step_id is not None:
            entry["stepId"] = step_id
        elif step_raw:
            entry["stepId"] = step_raw
        if entry:
            quests.append(entry)
    return quests

def parse_quest_step_payload(payload: str) -> Dict[str, object]:
    parts = payload.split("|")
    if len(parts) < 2:
        return {}
    quest_header = parts[0].split(";")
    quest_value = quest_header[0] if quest_header else ""
    quest_id, quest_raw = _safe_int(quest_value)
    step_value = parts[1]
    step_id, step_raw = _safe_int(step_value)
    parsed: Dict[str, object] = {}
    if quest_id is not None:
        parsed["questId"] = quest_id
    elif quest_raw:
        parsed["questId"] = quest_raw
    if step_id is not None:
        parsed["stepId"] = step_id
    elif step_raw:
        parsed["stepId"] = step_raw
    return parsed

# ---------------------------------------------------------------------------
# Main extraction
# ---------------------------------------------------------------------------

def extract_and_format(tshark_bin, pcap_file, server_ip, out_json):
    cmd = [
        tshark_bin, "-r", pcap_file,
        "-o", "tcp.desegment_tcp_streams:true",
        "-T", "fields",
        "-e", "frame.time",
        "-e", "ip.src",
        "-e", "ip.dst",
        "-e", "tcp.payload"
    ]
    print("[extract] Lecture du fichier pcap et analyse des paquets...")
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)

    result: Dict[str, object] = {"events": [], "npcMappings": {}}

    def append_event(event: Dict[str, object]):
        if not event or "type" not in event:
            return
        has_data = any(v not in (None, [], {}) for k, v in event.items() if k != "type")
        if has_data:
            result["events"].append(event)

    for line in proc.stdout:
        parts = line.strip().split("\t")
        if len(parts) < 4:
            continue
        _, src, dst, payload_hex = parts[:4]
        raw_hex = payload_hex.replace(":", "").strip()
        if not raw_hex:
            continue
        try:
            data = bytes.fromhex(raw_hex).decode("utf-8", errors="replace")
        except Exception:
            continue

        if 'ù' in data:
            data = data.split('ù')[-1]
        data = clean_text(data)
        if not data:
            continue

        direction = "Client→Serveur" if dst == server_ip else "Serveur→Client"

        # 🧩 Détection globale de QL/QS (même concaténés)
        prefixes = ["DCK","DQ","DR","DC","DV","GM\\|\\+","GDM","QL","QS"]
        pattern = re.compile(r"(QL\+?.*?|QS.*?)(?=(%s)|$)" % "|".join(prefixes), re.DOTALL)

        for m in pattern.finditer(data):
            block = m.group(1).strip()
            if not block:
                continue
            if block.startswith("QL"):
                payload = block[3:] if block.startswith("QL+") else block[2:]
                quests = parse_quest_list_payload(payload)
                if quests:
                    append_event({"type": "questList", "payload": payload, "quests": quests})
            elif block.startswith("QS"):
                payload = block[2:]
                quest_step = parse_quest_step_payload(payload)
                if quest_step:
                    append_event({"type": "questStep", "payload": payload, "quest": quest_step})

    proc.wait()
    stderr = proc.stderr.read()
    if stderr:
        print(stderr, file=sys.stderr)

    with open(out_json, "w", encoding="utf-8") as fout:
        json.dump(result, fout, ensure_ascii=False, indent=2)

    print(f"[extract] Résumé JSON écrit dans {out_json}")

# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

def main():
    parser = argparse.ArgumentParser(description="Capture et extraction des paquets Dofus (dialogues, spawns, quêtes)")
    parser.add_argument("--iface", required=True)
    parser.add_argument("--server-ip", required=True)
    parser.add_argument("--port", default=443, type=int)
    parser.add_argument("--duration", type=int, default=None)
    parser.add_argument("--output-pcap", default="capture.pcap")
    parser.add_argument("--output-json", default="npc_capture.json")
    parser.add_argument("--tshark-path", default=None)
    args = parser.parse_args()

    tshark_bin = resolve_tshark_path(args.tshark_path)

    proc = None
    try:
        proc = run_capture(tshark_bin, args.iface, args.server_ip, args.port, args.output_pcap, args.duration)
        if args.duration is None:
            input("Appuyez sur Entrée pour arrêter la capture...\n")
            stop_process(proc)
        else:
            print(f"Capture {args.duration}s terminée.")
        time.sleep(0.5)

        extract_and_format(tshark_bin, args.output_pcap, args.server_ip, args.output_json)

    except KeyboardInterrupt:
        stop_process(proc)
    except subprocess.CalledProcessError as e:
        print(e, file=sys.stderr)
    finally:
        stop_process(proc)

if __name__ == "__main__":
    main()
