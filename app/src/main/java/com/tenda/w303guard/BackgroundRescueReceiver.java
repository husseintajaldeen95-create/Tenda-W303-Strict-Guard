package com.tenda.w303guard;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.os.Build;

/** Periodic recovery hook for a user-enabled router service that Android/OEM software stopped. */
public class BackgroundRescueReceiver extends BroadcastReceiver {
    public static final String ACTION_RESCUE = "com.tenda.w303guard.action.BACKGROUND_RESCUE";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_RESCUE.equals(intent.getAction())) return;
        SharedPreferences prefs = context.getSharedPreferences(
                RouterBackgroundService.PREFS_NAME, Context.MODE_PRIVATE);

        String rawState = prefs.getString(RouterBackgroundService.PREF_MAC_AUTO_STATE, "");
        boolean pendingRestore = hasPendingMacRestore(rawState);
        boolean macEnabled = prefs.getBoolean(RouterBackgroundService.PREF_MAC_AUTO_ENABLED, false);
        boolean enabled = prefs.getBoolean(RouterBackgroundService.PREF_ENABLED, false)
                || macEnabled
                || prefs.getBoolean(RouterBackgroundService.PREF_MAC_AUTO_STOPPING, false)
                || pendingRestore;
        if (!enabled) return;

        if (pendingRestore && !macEnabled) {
            prefs.edit().putBoolean(RouterBackgroundService.PREF_MAC_AUTO_STOPPING, true).apply();
        }

        // Re-arm before attempting to start the service. If Android rejects this
        // particular background start, the next rescue attempt is still queued.
        scheduleNextRescue(context);

        Intent service = new Intent(context, RouterBackgroundService.class)
                .setAction(RouterBackgroundService.ACTION_RECOVER);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (Exception ignored) {
            // The next rescue alarm or an explicit app launch can retry.
        }
    }

    private void scheduleNextRescue(Context context) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;
            Intent intent = new Intent(context, BackgroundRescueReceiver.class)
                    .setAction(ACTION_RESCUE);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pendingIntent = PendingIntent.getBroadcast(context, 30329, intent, flags);
            long triggerAt = System.currentTimeMillis() + 15L * 60L * 1000L;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
            }
        } catch (Exception ignored) { }
    }

    private boolean hasPendingMacRestore(String raw) {
        if (raw == null || raw.trim().isEmpty()) return false;
        try {
            org.json.JSONObject state = new org.json.JSONObject(raw);
            org.json.JSONArray policies = state.optJSONArray("policies");
            if (policies == null) return false;
            for (int i = 0; i < policies.length(); i++) {
                org.json.JSONObject policy = policies.optJSONObject(i);
                if (policy != null && !policy.optBoolean("conflict", false)
                        && (policy.optBoolean("modified", false) || policy.optBoolean("pending", false))) {
                    return true;
                }
            }
        } catch (Exception ignored) { }
        return false;
    }
}
