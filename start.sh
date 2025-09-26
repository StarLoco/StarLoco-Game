#!/usr/bin/env bash
set -euo pipefail

SESSION_NAME="game"
RESTART_DELAY=10
GAME_DIR="/home/debian/game"
JAR_PATH="${GAME_DIR}/game.jar"

if [[ ! -d "${GAME_DIR}" ]]; then
  echo "Game directory ${GAME_DIR} does not exist." >&2
  exit 1
fi

if [[ ! -f "${JAR_PATH}" ]]; then
  echo "Could not find game.jar at ${JAR_PATH}." >&2
  exit 1
fi

if ! command -v screen >/dev/null 2>&1; then
  echo "screen is not installed. Install it with 'sudo apt install screen'." >&2
  exit 1
fi

if screen -list | grep -q "\\.${SESSION_NAME}[[:space:]]"; then
  echo "A screen session named '${SESSION_NAME}' is already running." >&2
  exit 1
fi

screen -dmS "${SESSION_NAME}" bash -lc "cd \"${GAME_DIR}\"; while true; do echo \"Starting game server...\"; java -jar \"${JAR_PATH}\"; EXIT_CODE=\$?; echo \"Game server exited with code \\$EXIT_CODE. Restarting in ${RESTART_DELAY}s...\"; sleep ${RESTART_DELAY}; done"
echo "Launched screen session '${SESSION_NAME}' running ${JAR_PATH} with auto-restart."
