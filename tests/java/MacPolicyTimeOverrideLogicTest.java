package com.tenda.w303guard;

public final class MacPolicyTimeOverrideLogicTest {
    private static int checks = 0;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        // The app's temporary 00:00 remains protected while a reset is owned.
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                true, false, "", 16, 0, 0, 0),
                "App-owned zero must not replace the saved restore time");
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                false, true, "zero", 16, 0, 0, 0),
                "Pending zero must not replace the saved restore time");
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                false, true, "restore", 16, 0, 0, 0),
                "A pending restore still owns the temporary zero value");

        // Manual start-time edits replace the old restore target.
        check(MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                true, false, "", 16, 0, 14, 0),
                "Manual 16:00 -> 14:00 must be accepted");
        check(MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                false, true, "restore", 16, 0, 14, 0),
                "Manual edit during pending restore must be accepted");
        check(MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                false, false, "", 16, 0, 0, 0),
                "Manual zero when no app operation owns it must be accepted");
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                true, false, "", 16, 0, 16, 0),
                "Unchanged original start time must not be treated as an override");

        // End-time changes always come from the live router because the app never writes them.
        check(MacPolicyTimeOverrideLogic.shouldAdoptManualEnd(22, 0, 21, 30),
                "Manual end-time change must be accepted");
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualEnd(22, 0, 22, 0),
                "Unchanged end time must not be reported as an override");

        // Any valid hour/minute is accepted; there is no 14:00 or 16:00 whitelist.
        check(MacPolicyTimeOverrideLogic.isValidTime(0, 0),
                "00:00 is a valid manually selected time");
        check(MacPolicyTimeOverrideLogic.isValidTime(23, 59),
                "23:59 is a valid manually selected time");
        check(!MacPolicyTimeOverrideLogic.isValidTime(24, 0),
                "hour 24 is rejected as an invalid time");

        // Invalid/incomplete reads must not become authoritative.
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualStart(
                false, false, "", 16, 0, -1, -1),
                "Invalid live start time must not be adopted");
        check(!MacPolicyTimeOverrideLogic.shouldAdoptManualEnd(22, 0, 25, 0),
                "Invalid live end time must not be adopted");

        System.out.println("MacPolicyTimeOverrideLogicTest: " + checks + " checks passed.");
    }
}
