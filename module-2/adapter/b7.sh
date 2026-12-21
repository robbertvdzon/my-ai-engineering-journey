#!/bin/sh
# B7p: start de server per configuratie, draait de proeven en stopt hem weer. Uitvoeren vanaf de repo-root.
# Volgorde: basis, checkpoint 75, checkpoint 75 na herstart, terug naar basis.
set -eu
REV=989aa7980e4cf806f80c7fef2b1adb7bc71aa306
MODEL="$HOME/.cache/huggingface/hub/models--Qwen--Qwen2.5-1.5B-Instruct/snapshots/$REV"
PID=""
trap '[ -n "$PID" ] && kill "$PID" 2>/dev/null || true' EXIT

for conf in 1-basis 2-ck75 3-ck75-herstart 4-terugrol; do
  case $conf in *ck75*) set -- --adapter-path module-2/adapter/adapters/gekozen ;; *) set -- ;; esac
  if curl -fs http://127.0.0.1:8090/health >/dev/null 2>&1; then echo "Poort 8090 is al bezet" >&2; exit 1; fi
  HF_HUB_OFFLINE=1 module-2/adapter/.venv/bin/mlx_lm.server --model "$MODEL" "$@" --host 127.0.0.1 --port 8090 \
    >"module-2/adapter/adapters/server-$conf.log" 2>&1 &
  PID=$!
  i=0
  until curl -fs http://127.0.0.1:8090/health >/dev/null 2>&1; do
    i=$((i + 1)); [ $i -lt 120 ] || { echo "server start niet" >&2; exit 1; }; sleep 0.5
  done
  echo "=== $conf (server PID $PID) $*"
  mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args="b7 $conf" 2>&1 | grep -v '^WARNING'
  kill "$PID"; wait "$PID" 2>/dev/null || true; PID=""
done
