#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
SOURCE="$ROOT/app/src/main/java/com/tenda/w303guard/RouterBackgroundService.java"

# Regression guard for the v0.2.31 compile failure: router clock values must
# be passed into executeMacPolicyOperation and then into the rescue alarm.
grep -Fq 'executeMacPolicyOperation(policy, restore, operationDate, date, routerHour, routerMinute,' "$SOURCE"
grep -Fq 'String routerDate, int routerHour, int routerMinute,' "$SOURCE"
grep -Fq 'schedulePolicyEndRescueAlarm(original, date, routerDate, routerHour, routerMinute);' "$SOURCE"
printf '%s\n' 'Background rescue clock wiring: 3 checks passed.'
