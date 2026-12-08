package com.tenda.w303guard;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Pure scheduling rules for the Tenda MAC policy time-window helper. */
public final class MacScheduleLogic {
    private MacScheduleLogic() { }

    /**
     * Returns policy slot numbers once each, preserving router order.
     * Start time is deliberately NOT part of identity: two different policy
     * numbers remain two policies even when their start/end times are equal.
     */
    public static List<Integer> uniquePolicyNumbers(List<Integer> policyNumbers) {
        LinkedHashSet<Integer> unique = new LinkedHashSet<>();
        if (policyNumbers != null) {
            for (Integer number : policyNumbers) {
                if (number != null && number >= 1 && number <= 10) unique.add(number);
            }
        }
        return new ArrayList<>(unique);
    }

    public static final class PolicySlot {
        public final int number;
        public final int startMinuteOfDay;

        public PolicySlot(int number, int startMinuteOfDay) {
            this.number = number;
            this.startMinuteOfDay = startMinuteOfDay;
        }
    }

    /** Deduplicates only repeated router slot numbers. */
    public static List<PolicySlot> uniquePolicySlots(List<PolicySlot> slots) {
        java.util.LinkedHashMap<Integer, PolicySlot> byNumber = new java.util.LinkedHashMap<>();
        if (slots != null) {
            for (PolicySlot slot : slots) {
                if (slot != null && slot.number >= 1 && slot.number <= 10) {
                    if (!byNumber.containsKey(slot.number)) byNumber.put(slot.number, slot);
                }
            }
        }
        return new ArrayList<>(byNumber.values());
    }

    public static boolean isDayAllowed(int day, int startDay, int endDay) {
        if (day < 0 || day > 6 || startDay < 0 || startDay > 6 || endDay < 0 || endDay > 6) return false;
        if (startDay <= endDay) return day >= startDay && day <= endDay;
        return day >= startDay || day <= endDay;
    }

    /**
     * Returns true only while the policy's configured start/end window is active.
     * If end is earlier than (or equal to) start, the window crosses midnight.
     */
    public static boolean isWithinPolicyWindow(int nowHour, int nowMinute,
                                               int startHour, int startMinute,
                                               int endHour, int endMinute,
                                               int day, int startDay, int endDay) {
        if (!isValidClockTime(nowHour, nowMinute)
                || !isValidClockTime(startHour, startMinute)
                || !isValidClockTime(endHour, endMinute)
                || day < 0 || day > 6) return false;
        if (startHour == 0 && startMinute == 0) return false;

        int now = minutes(nowHour, nowMinute);
        int start = minutes(startHour, startMinute);
        int end = minutes(endHour, endMinute);
        if (end > start) {
            return now >= start && now < end && isDayAllowed(day, startDay, endDay);
        }
        if (now >= start) return isDayAllowed(day, startDay, endDay);
        if (now < end) return isDayAllowed((day + 6) % 7, startDay, endDay);
        return false;
    }

    /**
     * Determines whether a policy should be zeroed during its configured
     * start/end window, including a missed start from the previous eligible day.
     * lastZeroDate prevents repeating an occurrence already processed; trackingStartDate
     * prevents a newly-added policy from being applied retroactively.
     */
    public static String getDueOccurrenceDate(int nowHour, int nowMinute,
                                              int originalStartHour, int originalStartMinute,
                                              int originalEndHour, int originalEndMinute,
                                              int day, int startDay, int endDay,
                                              String currentDate) {
        if (!isValidClockTime(nowHour, nowMinute)
                || !isValidClockTime(originalStartHour, originalStartMinute)
                || !isValidClockTime(originalEndHour, originalEndMinute)) return null;
        if (originalStartHour == 0 && originalStartMinute == 0) return null;
        if (day < 0 || day > 6 || !isValidDate(currentDate)) return null;

        int now = minutes(nowHour, nowMinute);
        int start = minutes(originalStartHour, originalStartMinute);
        int end = minutes(originalEndHour, originalEndMinute);
        String occurrenceDate;
        int occurrenceDay;

        if (end > start) {
            if (now < start || now >= end) return null;
            occurrenceDate = currentDate;
            occurrenceDay = day;
        } else if (now >= start) {
            occurrenceDate = currentDate;
            occurrenceDay = day;
        } else if (now < end) {
            occurrenceDate = previousDate(currentDate);
            occurrenceDay = (day + 6) % 7;
            if (occurrenceDate == null) return null;
        } else {
            return null;
        }
        return isDayAllowed(occurrenceDay, startDay, endDay) ? occurrenceDate : null;
    }

    /**
     * Determines whether a policy should be zeroed during its configured
     * start/end window, including a missed start from the previous eligible day.
     * lastZeroDate prevents repeating an occurrence already processed; trackingStartDate
     * prevents a newly-added policy from being applied retroactively.
     */
    public static boolean shouldZeroStartWithCatchUp(int nowHour, int nowMinute,
                                                     int originalStartHour, int originalStartMinute,
                                                     int originalEndHour, int originalEndMinute,
                                                     int day, int startDay, int endDay,
                                                     String currentDate, String lastZeroDate,
                                                     String trackingStartDate) {
        String dueOccurrenceDate = getDueOccurrenceDate(nowHour, nowMinute,
                originalStartHour, originalStartMinute, originalEndHour, originalEndMinute,
                day, startDay, endDay, currentDate);
        if (dueOccurrenceDate == null) return false;
        if (isValidDate(lastZeroDate)) return dueOccurrenceDate.compareTo(lastZeroDate) > 0;
        if (isValidDate(trackingStartDate)) return dueOccurrenceDate.compareTo(trackingStartDate) >= 0;
        return true;
    }

    /** Returns whether the configured end time for a saved zero occurrence has arrived. */
    public static boolean isPolicyRestoreDue(int nowHour, int nowMinute,
                                             int startHour, int startMinute,
                                             int endHour, int endMinute,
                                             String operationDate, String currentDate) {
        if (!isValidClockTime(nowHour, nowMinute)
                || !isValidClockTime(startHour, startMinute)
                || !isValidClockTime(endHour, endMinute)
                || !isValidDate(currentDate)) return false;

        // A missing legacy operation date must not leave an app-owned 00:00 value
        // in the router indefinitely. Restoring the saved start is the safe recovery.
        if (!isValidDate(operationDate)) return true;

        int start = minutes(startHour, startMinute);
        int end = minutes(endHour, endMinute);
        String expectedEndDate = end > start ? operationDate : nextDate(operationDate);
        if (expectedEndDate == null) return true;

        int dateComparison = currentDate.compareTo(expectedEndDate);
        if (dateComparison > 0) return true;
        if (dateComparison < 0) return false;
        return minutes(nowHour, nowMinute) >= end;
    }

    /** Returns whether this individual policy needs restoration now. */
    public static boolean shouldRestorePolicy(boolean modified, boolean pending,
                                              String pendingOperation, String modifiedDate,
                                              String currentDate, boolean policyRestoreDue) {
        if (!modified && !pending) return false;
        // Date rollover alone does not mean the window ended: an overnight policy
        // may still be active after midnight. policyRestoreDue already compares the
        // occurrence date with this policy's actual configured end date/time.
        boolean explicitRestorePending = pending && "restore".equals(pendingOperation);
        return policyRestoreDue || explicitRestorePending;
    }

    /** Includes same-day pending zero writes so an unconfirmed write is retried. */
    public static boolean shouldAttemptZeroPolicy(boolean modified, boolean pending,
                                                  String pendingOperation) {
        return (!modified && !pending) || (pending && "zero".equals(pendingOperation));
    }

    private static boolean isValidClockTime(int hour, int minute) {
        return hour >= 0 && hour <= 23 && minute >= 0 && minute <= 59;
    }

    private static boolean isValidDate(String value) {
        if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}")) return false;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        try {
            Date parsed = format.parse(value);
            return parsed != null && format.format(parsed).equals(value);
        } catch (Exception ignored) {
            return false;
        }
    }

    private static String previousDate(String value) {
        return shiftDate(value, -1);
    }

    private static String nextDate(String value) {
        return shiftDate(value, 1);
    }

    private static String shiftDate(String value, int amount) {
        if (!isValidDate(value)) return null;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        try {
            Date parsed = format.parse(value);
            if (parsed == null) return null;
            Calendar calendar = Calendar.getInstance(Locale.US);
            calendar.setTime(parsed);
            calendar.add(Calendar.DAY_OF_MONTH, amount);
            return format.format(calendar.getTime());
        } catch (Exception ignored) {
            return null;
        }
    }

    public static int minutes(int hour, int minute) {
        return hour * 60 + minute;
    }

    /** The background task remains active while the user enabled automation. */
    public static boolean shouldKeepAutomationTaskActive(boolean enabled, boolean stopping,
                                                          boolean hasPendingRestore) {
        return enabled || stopping || hasPendingRestore;
    }
}
