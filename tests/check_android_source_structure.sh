#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
PKG="$ROOT/app/src/main/java/com/tenda/w303guard"
SERVICE="$PKG/RouterBackgroundService.java"
RESCUE="$PKG/BackgroundRescueReceiver.java"
MANIFEST="$ROOT/app/src/main/AndroidManifest.xml"
BUILD="$ROOT/app/build.gradle"

[ "$(grep -Ec '^public class RouterBackgroundService extends Service' "$SERVICE")" -eq 1 ]
grep -Fq 'public class BackgroundRescueReceiver extends BroadcastReceiver' "$RESCUE"
if grep -Fq 'public class RouterBackgroundService' "$RESCUE"; then
  echo 'ERROR: RouterBackgroundService was copied into BackgroundRescueReceiver.java' >&2
  exit 1
fi
if grep -Fq 'public class BackgroundRescueReceiver' "$SERVICE"; then
  echo 'ERROR: BackgroundRescueReceiver was copied into RouterBackgroundService.java' >&2
  exit 1
fi
[ "$(grep -Fc 'catch (JSONException ignored)' "$SERVICE")" -ge 2 ]
grep -Fq 'android:name=".BackgroundRescueReceiver"' "$MANIFEST"
grep -Fq 'versionCode 32' "$BUILD"
grep -Fq "versionName '0.2.32-json-rescue-fix'" "$BUILD"
printf '%s\n' 'Android source structure: 7 checks passed.'
