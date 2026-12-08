#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
sh "$ROOT/tests/check_background_rescue_clock_wiring.sh"
sh "$ROOT/tests/check_android_source_structure.sh"
OUT="${TMPDIR:-/tmp}/tenda-w303-guard-tests"
rm -rf "$OUT"
mkdir -p "$OUT"
javac -d "$OUT" \
  "$ROOT/app/src/main/java/com/tenda/w303guard/MacAddress.java" \
  "$ROOT/app/src/main/java/com/tenda/w303guard/IpReservationValidator.java" \
  "$ROOT/app/src/main/java/com/tenda/w303guard/MacScheduleLogic.java" \
  "$ROOT/app/src/main/java/com/tenda/w303guard/MacPolicyReconciliationLogic.java" \
  "$ROOT/app/src/main/java/com/tenda/w303guard/MacPolicyTimeOverrideLogic.java" \
  "$ROOT/app/src/main/java/com/tenda/w303guard/RouterClockReadLogic.java" \
  "$ROOT/tests/java/IpReservationValidatorTest.java" \
  "$ROOT/tests/java/MacScheduleLogicTest.java" \
  "$ROOT/tests/java/RouterClockReadLogicTest.java" \
  "$ROOT/tests/java/MacPolicyTimeOverrideLogicTest.java"
java -cp "$OUT" com.tenda.w303guard.IpReservationValidatorTest
java -cp "$OUT" com.tenda.w303guard.MacScheduleLogicTest
java -cp "$OUT" com.tenda.w303guard.RouterClockReadLogicTest
java -cp "$OUT" com.tenda.w303guard.MacPolicyTimeOverrideLogicTest
