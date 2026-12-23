#!/usr/bin/env bash
# Boots a real NeoForge dedicated server in SERVER_DIR until it reports "Done (" (or fails to
# start), then sends "stop" and waits for it to exit. Writes the console to LOG. Exits non-zero if
# the server never reached "Done (". Used by CI's existing-world-upgrade job.
set -uo pipefail
server_dir=$1
log=$2
cd "$server_dir"
rm -f stdin.pipe
mkfifo stdin.pipe
exec 9<>stdin.pipe
timeout 300 ./run.sh --nogui < stdin.pipe > "$log" 2>&1 &
pid=$!
for _ in $(seq 1 120); do
  if grep -qE 'Done \(|FAILED TO START|ModLoadingException|Failed to start|Crash report saved' "$log" 2>/dev/null; then
    break
  fi
  if ! kill -0 "$pid" 2>/dev/null; then
    break
  fi
  sleep 2
done
sleep 5
echo "stop" > stdin.pipe
for _ in $(seq 1 60); do
  kill -0 "$pid" 2>/dev/null || break
  sleep 1
done
if kill -0 "$pid" 2>/dev/null; then
  echo "::warning::server did not exit within 60s of 'stop'; killing it"
  kill -9 "$pid" 2>/dev/null || true
fi
exec 9>&-
rm -f stdin.pipe
cat "$log"
grep -q 'Done (' "$log" || { echo "::error::server in $server_dir never reached 'Done ('"; exit 1; }
