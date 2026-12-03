package com.tenda.w303guard;

/**
 * Rules for distinguishing a manual schedule-time edit from the app's own
 * temporary 00:00 reset. The live router values are authoritative unless the
 * app still owns a verified/pending zero operation.
 */
public final class MacPolicyTimeOverrideLogic {
    private MacPolicyTimeOverrideLogic() { }

    public static boolean isValidTime(int hour, int minute) {
        return hour >= 0 && hour <= 23 && minute >= 0 && minute <= 59;
    }

    public static boolean isZero(int hour, int minute) {
        return hour == 0 && minute == 0;
    }

    /**
     * A live 00:00 is considered app-owned only while the app has an operation
     * recorded for that policy. Otherwise 00:00 is a legitimate manual edit.
     */
    public static boolean isAppOwnedZero(boolean modified, boolean pending,
                                         String pendingOperation,
                                         int currentHour, int currentMinute) {
        return isZero(currentHour, currentMinute) && (modified || pending);
    }

    /**
     * True when the router's current start time should replace the saved restore
     * time. An app-owned 00:00 must never replace the saved original time.
     */
    public static boolean shouldAdoptManualStart(boolean modified, boolean pending,
                                                 String pendingOperation,
                                                 int savedHour, int savedMinute,
                                                 int currentHour, int currentMinute) {
        if (!isValidTime(savedHour, savedMinute) || !isValidTime(currentHour, currentMinute)) return false;
        if (isAppOwnedZero(modified, pending, pendingOperation, currentHour, currentMinute)) return false;
        return savedHour != currentHour || savedMinute != currentMinute;
    }

    /** End time is never changed by the automation, so a valid live value wins. */
    public static boolean shouldAdoptManualEnd(int savedHour, int savedMinute,
                                               int currentHour, int currentMinute) {
        if (!isValidTime(savedHour, savedMinute) || !isValidTime(currentHour, currentMinute)) return false;
        return savedHour != currentHour || savedMinute != currentMinute;
    }
}
