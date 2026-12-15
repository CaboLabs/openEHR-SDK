#!/usr/bin/env bash
# Validates every coverage OPT with the openEHR CLI (XSD), then generates instances from it.
# Usage: ingen.sh [amount]   env: OPENEHR_CLI=path to the openehr launcher
cd "$(dirname "$0")/.." || exit 1
CLI=${OPENEHR_CLI:-../../openEHR-CLI/app/build/install/openehr/bin/openehr}
AMOUNT=${1:-5}
OUT=fixtures/ingen
rm -rf "$OUT" build/ingen-logs; mkdir -p "$OUT" build/ingen-logs
export CLI AMOUNT OUT
ls opts/*.opt | xargs -P 8 -I{} bash -c '
  n=$(basename "{}" .opt); log=build/ingen-logs/$n.log
  "$CLI" optval -s "{}" > $log 2>&1
  grep -q "Schema VALID\|is valid\|VALID" $log && ! grep -q "NOT VALID" $log || { echo "INVALID OPT $n"; exit; }
  extra=""; case $n in compo_*) extra="--with-participations";; esac
  mkdir -p "$OUT/$n"
  "$CLI" ingen -s "{}" -d "$OUT/$n" -n "$AMOUNT" $extra >> $log 2>&1 || echo "INGEN FAILED $n"
  case $n in compo_*) mkdir -p "$OUT/$n-version"
    "$CLI" ingen -s "{}" -d "$OUT/$n-version" -n 1 -t version >> $log 2>&1 || echo "INGEN VERSION FAILED $n";;
  esac'
