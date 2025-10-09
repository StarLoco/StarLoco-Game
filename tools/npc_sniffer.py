#!/usr/bin/env python3
"""
extract_npc_dialog_and_spawn.py

Capture et extraction automatique des paquets Dofus :
- Dialogue NPC : DC / DCK / DQ / DR / DV
- Apparition NPC : GM|+<cell>;<dir>;0;<instanceId>;<templateId>;-4;<gfx>...

Le script :
1. Lance une capture avec tshark (ou relit un .pcap existant)
2. Extrait et décode les payloads TCP
3. Détecte :
   - Les paquets de dialogue Dofus
   - Les morceaux GM contenant des PNJ (motif ;0;<instanceId>;<templateId>;-4)
4. Écrit un résumé clair dans npc_dialog.txt
5. Enregistre le mapping des NPC dans npc_mapping.txt
"""

import argparse
import subprocess
import sys
import time
import os
import signal
import re
import shutil
import platform
from typing import Optional


# ---------------------------------------------------------------------------
# Utils
# ---------------------------------------------------------------------------

def resolve_tshark_path(user_path: Optional[str]) -> str:
    """Trouve le chemin complet vers tshark."""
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
        candidates += [
            "/opt/homebrew/bin/tshark",
            "/usr/local/bin/tshark",
            "/usr/bin/tshark",
        ]
    else:
        candidates += [
            "/usr/bin/tshark",
            "/usr/sbin/tshark",
            "/snap/bin/tshark",
        ]
    for c in candidates:
        if c and os.path.isfile(c):
            return c
    print("[ERREUR] tshark introuvable, spécifiez --tshark-path.", file=sys.stderr)
    raise SystemExit(2)


# ---------------------------------------------------------------------------
# Capture management
# ---------------------------------------------------------------------------

def run_capture(tshark_bin, iface, server_ip, port, pcap_file, duration=None):
    """Lance tshark en capture live."""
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
# Parsing helpers
# ---------------------------------------------------------------------------

def shorten_time(ts_raw: str) -> str:
    m = re.search(r"(\d{2}:\d{2}:\d{2})\.(\d{2})", ts_raw)
    return f"{m.group(1)}.{m.group(2)}" if m else ts_raw


def clean_text(data: str) -> str:
    data = re.sub(r'[\x00-\x1F\x7F]+', '', data)
    data = re.sub(r'\s{2,}', ' ', data)
    return data.strip()


def explain_packet(data: str, src: str, dst: str, server_ip: str) -> str:
    direction = "Client→Serveur" if dst == server_ip else "Serveur→Client"
    opcode = "?"
    if data.startswith("DC"): opcode = "DC (Ouverture)"
    elif data.startswith("DCK"): opcode = "DCK (Ack)"
    elif data.startswith("DQ"): opcode = "DQ (Question)"
    elif data.startswith("DR"): opcode = "DR (Réponse)"
    elif data.startswith("DV"): opcode = "DV (Fin)"
    return f"[{direction}] {opcode}"


# ---------------------------------------------------------------------------
# Extraction and formatting
# ---------------------------------------------------------------------------

def extract_and_format(tshark_bin, pcap_file, server_ip, out_txt, mapping_file):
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

    mappings = {}

    with open(out_txt, "w", encoding="utf-8") as fout:
        for line in proc.stdout:
            parts = line.strip().split("\t")
            if len(parts) < 4:
                continue
            ts, src, dst, payload_hex = parts[:4]
            ts_short = shorten_time(ts)
            raw_hex = payload_hex.replace(":", "").strip()
            if not raw_hex:
                continue
            try:
                data = bytes.fromhex(raw_hex).decode("utf-8", errors="replace")
            except Exception:
                continue

            # nettoyer
            if 'ù' in data:
                data = data.split('ù')[-1]
            data = clean_text(data)
            if not data:
                continue

            # ---------- 🔍 Analyse des paquets GM ----------
            if "GM|+" in data:
                # Extraire tous les sous-blocs GM
                gm_segments = re.split(r'(?=GM\|\+)', data)
                for gm_block in gm_segments:
                    if not gm_block.strip().startswith("GM|+"):
                        continue

                    # Couper par |+ ou | car plusieurs entités peuvent être dans un même bloc
                    parts_gm = re.split(r'\|(?:\+)?', gm_block)
                    for segment in parts_gm:
                        # motif simple : ;0;<instanceId>;<templateId>;-4
                        match = re.search(r";0;(-?\d+);(\d+);-4", segment)
                        if match:
                            instance_id, template_id = match.groups()
                            try:
                                instance_id = int(instance_id)
                                template_id = int(template_id)
                            except ValueError:
                                continue

                            fout.write(
                                f"{ts_short}  [Serveur→Client] NPC_SPAWN  →  "
                                f"npcInstanceId={instance_id}  templateId={template_id}  raw={segment[:100]}...\n"
                            )
                            mappings[instance_id] = template_id

            # ---------- 💬 Paquets de dialogue ----------
            if any(data.startswith(x) for x in ["DC", "DCK", "DQ", "DR", "DV"]):
                exp = explain_packet(data, src, dst, server_ip)
                fout.write(f"{ts_short}  {exp}  →  {data}\n")

    proc.wait()
    stderr = proc.stderr.read()
    if stderr:
        print(stderr, file=sys.stderr)

    # écrire le mapping
    if mappings:
        with open(mapping_file, "w", encoding="utf-8") as mf:
            for k, v in sorted(mappings.items()):
                mf.write(f"{k} -> {v}\n")
        print(f"[mapping] {len(mappings)} NPC enregistrés dans {mapping_file}")

    print(f"[extract] Résumé écrit dans {out_txt}")


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

def main():
    parser = argparse.ArgumentParser(description="Capture et extraction des paquets Dofus (NPC dialogues + spawns)")
    parser.add_argument("--iface", required=True)
    parser.add_argument("--server-ip", required=True)
    parser.add_argument("--port", default=443, type=int)
    parser.add_argument("--duration", type=int, default=None)
    parser.add_argument("--output-pcap", default="capture.pcap")
    parser.add_argument("--output-txt", default="npc_dialog.txt")
    parser.add_argument("--mapping-file", default="npc_mapping.txt")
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

        extract_and_format(tshark_bin, args.output_pcap, args.server_ip, args.output_txt, args.mapping_file)

    except KeyboardInterrupt:
        stop_process(proc)
    except subprocess.CalledProcessError as e:
        print(e, file=sys.stderr)
    finally:
        stop_process(proc)


if __name__ == "__main__":
    main()
