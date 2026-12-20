#!/bin/sh
# Schrijft elke 0,5 s: gebruikt geheugen van de hele Mac in GiB, swap in MB en drukniveau (1 normaal, 2 waarschuwing, 4 kritiek).
# Gebruikt geheugen = app-geheugen + vast (wired) + gecomprimeerd, berekend uit vm_stat,
# een benadering van 'Gebruikt geheugen' in Activiteitenweergave. Stop met Ctrl-C.
while :; do
  gebruikt=$(vm_stat | awk '
    /page size of/ {p=$8}
    /^Anonymous pages/ {a=$3}
    /^Pages purgeable/ {u=$3}
    /^Pages wired down/ {w=$4}
    /^Pages occupied by compressor/ {c=$5}
    END {printf "%.2f", (a-u+w+c)*p/1073741824}')
  swap=$(sysctl -n vm.swapusage | awk '{sub(/M$/,"",$6); print $6}')
  echo "$gebruikt $swap $(sysctl -n kern.memorystatus_vm_pressure_level)"
  sleep 0.5
done
