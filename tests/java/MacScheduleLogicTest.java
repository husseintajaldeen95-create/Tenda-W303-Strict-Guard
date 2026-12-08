package com.tenda.w303guard;

/** Regression tests for per-policy start/end time zeroing and restoration. */
public final class MacScheduleLogicTest {
    private static int passed;

    public static void main(String[] args) {
        zerosEachPolicyOnlyInsideItsOwnWindow();
        catchesUpMissedSameDayStartOnlyBeforeItsEnd();
        catchesUpOvernightWindowsAcrossMidnight();
        preservesTheOriginalOccurrenceDateForOvernightZeroing();
        doesNotRepeatAnAlreadyProcessedOccurrence();
        respectsTrackingStartForNewPolicies();
        restoresAtEachPolicyConfiguredEndTime();
        restoresOvernightWindowsOnTheFollowingDate();
        restoresMissedWindowsAfterTheEndDate();
        retriesPendingZeroAndRestoresStalePoliciesIndependently();
        skipsAlwaysOnPolicies();
        respectsWeekdayRangesIncludingWraparound();
        countsSameTimePoliciesAsSeparateSlots();
        countsSameTimePolicySlotsByNumberNotByTime();
        countsAllTenPolicySlotsIndependently();
        keepsAutomationActiveWhenNoPolicyIsEligible();
        reconcilesSavedZeroFlagsAgainstTheLiveRouter();
        retriesPendingOperationsOnlyWhenLiveValuesAllowIt();
        refusesToClaimSuccessForUnverifiedOrChangedPolicies();
        System.out.println("MAC schedule logic tests: " + passed + " passed.");
    }

    private static void zerosEachPolicyOnlyInsideItsOwnWindow() {
        check(MacScheduleLogic.isWithinPolicyWindow(14, 0, 14, 0, 22, 0, 1, 0, 6),
                "14:00 policy window opens at 14:00");
        check(!MacScheduleLogic.isWithinPolicyWindow(13, 59, 14, 0, 22, 0, 1, 0, 6),
                "policy remains unchanged before its start");
        check(MacScheduleLogic.isWithinPolicyWindow(16, 0, 16, 0, 23, 59, 1, 0, 6),
                "16:00 policy window opens at 16:00");
        check(!MacScheduleLogic.isWithinPolicyWindow(23, 59, 16, 0, 23, 59, 1, 0, 6),
                "policy window is no longer active at its configured end");
        check(!MacScheduleLogic.isWithinPolicyWindow(19, 0, 14, 0, 18, 0, 1, 0, 6),
                "policy is not zeroed after its configured end");
    }

    private static void catchesUpMissedSameDayStartOnlyBeforeItsEnd() {
        check(MacScheduleLogic.shouldZeroStartWithCatchUp(18, 0, 16, 0, 22, 0, 1, 0, 6,
                "2026-11-24", "2026-11-23", "2026-11-20"),
                "missed 16:00 start is caught up while the same-day window remains open");
        check(!MacScheduleLogic.shouldZeroStartWithCatchUp(23, 0, 16, 0, 22, 0, 1, 0, 6,
                "2026-11-24", "2026-11-23", "2026-11-20"),
                "missed start is not applied after the configured end time");
    }

    private static void catchesUpOvernightWindowsAcrossMidnight() {
        check(MacScheduleLogic.shouldZeroStartWithCatchUp(2, 0, 22, 0, 6, 0, 3, 0, 6,
                "2026-11-25", "2026-11-23", "2026-11-20"),
                "overnight window remains active after midnight and belongs to the previous day");
        check(!MacScheduleLogic.shouldZeroStartWithCatchUp(8, 0, 22, 0, 6, 0, 3, 0, 6,
                "2026-11-25", "2026-11-23", "2026-11-20"),
                "overnight window is not caught up after its end time");
        check(!MacScheduleLogic.shouldZeroStartWithCatchUp(2, 0, 22, 0, 6, 0, 3, 3, 5,
                "2026-11-25", "2026-11-23", "2026-11-20"),
                "overnight catch-up requires the previous day to be allowed");
    }

    private static void preservesTheOriginalOccurrenceDateForOvernightZeroing() {
        check("2026-11-24".equals(MacScheduleLogic.getDueOccurrenceDate(2, 0,
                22, 0, 6, 0, 3, 0, 6, "2026-11-25")),
                "overnight zero after midnight is recorded against the previous day's start occurrence");
        check("2026-11-25".equals(MacScheduleLogic.getDueOccurrenceDate(22, 0,
                22, 0, 6, 0, 3, 0, 6, "2026-11-25")),
                "overnight zero at its start uses the current date as its occurrence date");
    }

    private static void doesNotRepeatAnAlreadyProcessedOccurrence() {
        check(!MacScheduleLogic.shouldZeroStartWithCatchUp(2, 0, 22, 0, 6, 0, 4, 0, 6,
                "2026-11-26", "2026-11-25", "2026-11-20"),
                "an overnight occurrence already zeroed yesterday is not repeated");
        check(MacScheduleLogic.shouldZeroStartWithCatchUp(22, 0, 22, 0, 6, 0, 4, 0, 6,
                "2026-11-26", "2026-11-25", "2026-11-20"),
                "a new overnight occurrence becomes due at its start time");
    }

    private static void respectsTrackingStartForNewPolicies() {
        check(!MacScheduleLogic.shouldZeroStartWithCatchUp(2, 0, 22, 0, 6, 0, 3, 0, 6,
                "2026-11-25", "", "2026-11-25"),
                "new policy is not retroactively zeroed for the previous night's occurrence");
        check(MacScheduleLogic.shouldZeroStartWithCatchUp(18, 0, 16, 0, 22, 0, 3, 0, 6,
                "2026-11-25", "", "2026-11-25"),
                "new policy is zeroed when its same-day window is active on its tracking date");
    }

    private static void restoresAtEachPolicyConfiguredEndTime() {
        check(!MacScheduleLogic.isPolicyRestoreDue(23, 58, 16, 0, 23, 59,
                "2026-11-26", "2026-11-26"), "16:00-23:59 policy is not restored before 23:59");
        check(MacScheduleLogic.isPolicyRestoreDue(23, 59, 16, 0, 23, 59,
                "2026-11-26", "2026-11-26"), "16:00-23:59 policy is restored at its configured end");
        check(MacScheduleLogic.isPolicyRestoreDue(0, 1, 16, 0, 23, 59,
                "2026-11-26", "2026-11-27"), "missed end-time restoration is recovered after midnight");
        check(!MacScheduleLogic.isPolicyRestoreDue(22, 59, 16, 0, 23, 0,
                "2026-11-26", "2026-11-26"), "policy with 23:00 end is not restored at 22:59");
        check(MacScheduleLogic.isPolicyRestoreDue(23, 0, 16, 0, 23, 0,
                "2026-11-26", "2026-11-26"), "policy with 23:00 end is restored at 23:00");
        check(!MacScheduleLogic.isPolicyRestoreDue(20, 14, 16, 0, 20, 15,
                "2026-11-26", "2026-11-26"), "manually changed 20:15 end is not restored at 20:14");
        check(MacScheduleLogic.isPolicyRestoreDue(20, 15, 16, 0, 20, 15,
                "2026-11-26", "2026-11-26"), "manually changed 20:15 end is accepted as the restore time");
    }

    private static void restoresOvernightWindowsOnTheFollowingDate() {
        check(!MacScheduleLogic.isPolicyRestoreDue(23, 59, 22, 0, 6, 0,
                "2026-11-26", "2026-11-26"), "22:00-06:00 window is not restored on its start date");
        check(!MacScheduleLogic.isPolicyRestoreDue(5, 59, 22, 0, 6, 0,
                "2026-11-26", "2026-11-27"), "overnight policy is not restored before 06:00");
        check(MacScheduleLogic.isPolicyRestoreDue(6, 0, 22, 0, 6, 0,
                "2026-11-26", "2026-11-27"), "overnight policy is restored at 06:00 next day");
        check(MacScheduleLogic.isPolicyRestoreDue(8, 0, 22, 0, 6, 0,
                "2026-11-26", "2026-11-27"), "missed overnight restoration is recovered later that day");
        check(MacScheduleLogic.isPolicyRestoreDue(0, 0, 16, 0, 0, 0,
                "2026-11-26", "2026-11-27"), "00:00 is accepted as a configurable end time");
    }

    private static void restoresMissedWindowsAfterTheEndDate() {
        check(MacScheduleLogic.isPolicyRestoreDue(8, 0, 16, 0, 22, 0,
                "2026-11-24", "2026-11-25"), "stale zeroed policy is restored after its end date");
        check(MacScheduleLogic.isPolicyRestoreDue(8, 0, 22, 0, 6, 0,
                "2026-11-24", "2026-11-26"), "stale overnight policy is restored after its end date");
        check(MacScheduleLogic.isPolicyRestoreDue(8, 0, 16, 0, 22, 0,
                "", "2026-11-25"), "legacy modified state without a date is safely restored");
    }

    private static void retriesPendingZeroAndRestoresStalePoliciesIndependently() {
        check(MacScheduleLogic.shouldAttemptZeroPolicy(false, true, "zero"),
                "same-day pending zero operation is retried");
        check(!MacScheduleLogic.shouldAttemptZeroPolicy(false, true, "restore"),
                "pending restore is not incorrectly queued as a zero operation");
        check(!MacScheduleLogic.shouldRestorePolicy(true, false, "", "2026-11-24", "2026-11-25", false),
                "date rollover alone does not restore an overnight policy before its end time");
        check(MacScheduleLogic.shouldRestorePolicy(true, false, "", "2026-11-24", "2026-11-25", true),
                "a stale modified policy is restored once its own end time is due");
        check(!MacScheduleLogic.shouldRestorePolicy(false, false, "", "", "2026-11-25", false),
                "a stale policy does not globally force unrelated policies into restore mode");
        check(MacScheduleLogic.shouldRestorePolicy(true, false, "", "2026-11-25", "2026-11-25", true),
                "configured end-time restoration applies to the modified policy");
    }

    private static void skipsAlwaysOnPolicies() {
        check(!MacScheduleLogic.shouldZeroStartWithCatchUp(17, 0, 0, 0, 23, 59, 1, 0, 6,
                "2026-11-26", "", "2026-11-20"), "start 00:00 needs no temporary zeroing");
    }

    private static void respectsWeekdayRangesIncludingWraparound() {
        check(MacScheduleLogic.isDayAllowed(2, 1, 4), "weekday inside normal range");
        check(!MacScheduleLogic.isDayAllowed(5, 1, 4), "weekday outside normal range");
        check(MacScheduleLogic.isDayAllowed(6, 5, 1), "Saturday inside wrapped range");
        check(MacScheduleLogic.isDayAllowed(0, 5, 1), "Sunday inside wrapped range");
        check(!MacScheduleLogic.isDayAllowed(3, 5, 1), "Wednesday outside wrapped range");
    }

    private static void countsSameTimePoliciesAsSeparateSlots() {
        java.util.List<Integer> slots = java.util.Arrays.asList(1, 2, 3, 4, 5, 6, 6);
        java.util.List<Integer> unique = MacScheduleLogic.uniquePolicyNumbers(slots);
        check(unique.size() == 6, "six distinct policy numbers remain six even when their times match");
        check(unique.get(0) == 1 && unique.get(5) == 6, "policy slot order is preserved");
    }

    private static void countsSameTimePolicySlotsByNumberNotByTime() {
        java.util.List<MacScheduleLogic.PolicySlot> slots = java.util.Arrays.asList(
                new MacScheduleLogic.PolicySlot(1, 16 * 60),
                new MacScheduleLogic.PolicySlot(2, 16 * 60),
                new MacScheduleLogic.PolicySlot(3, 16 * 60),
                new MacScheduleLogic.PolicySlot(4, 18 * 60),
                new MacScheduleLogic.PolicySlot(5, 18 * 60),
                new MacScheduleLogic.PolicySlot(6, 20 * 60),
                new MacScheduleLogic.PolicySlot(6, 21 * 60));
        java.util.List<MacScheduleLogic.PolicySlot> unique = MacScheduleLogic.uniquePolicySlots(slots);
        check(unique.size() == 6, "same-time policies are counted separately; duplicate slot number is not counted twice");
        check(unique.get(0).number == 1 && unique.get(1).number == 2 && unique.get(2).number == 3,
                "three policies at 16:00 remain three separate policies");
        check(unique.get(3).number == 4 && unique.get(4).number == 5,
                "two policies at 18:00 remain two separate policies");
    }

    private static void countsAllTenPolicySlotsIndependently() {
        java.util.List<MacScheduleLogic.PolicySlot> slots = new java.util.ArrayList<>();
        for (int number = 1; number <= 10; number++) slots.add(new MacScheduleLogic.PolicySlot(number, 16 * 60));
        java.util.List<MacScheduleLogic.PolicySlot> unique = MacScheduleLogic.uniquePolicySlots(slots);
        check(unique.size() == 10, "all ten policy slots remain ten even when every start time is identical");
        check(unique.get(9).number == 10, "the tenth policy slot is retained independently");
    }

    private static void keepsAutomationActiveWhenNoPolicyIsEligible() {
        check(MacScheduleLogic.shouldKeepAutomationTaskActive(true, false, false),
                "user-enabled automation remains active when the current scan has zero eligible policies");
        check(MacScheduleLogic.shouldKeepAutomationTaskActive(false, true, false),
                "the service remains active while an explicit stop/restore phase is pending");
        check(MacScheduleLogic.shouldKeepAutomationTaskActive(false, false, true),
                "the service remains active while a policy still needs restoration");
        check(!MacScheduleLogic.shouldKeepAutomationTaskActive(false, false, false),
                "the MAC task can stop when disabled and no restoration is pending");
    }

    private static void reconcilesSavedZeroFlagsAgainstTheLiveRouter() {
        check(MacPolicyReconciliationLogic.evaluate(true, true, true, false, "",
                18, 0, 0, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.ZERO_CONFIRMED,
                "saved modified flag is confirmed only when the live router shows 00:00");
        check(MacPolicyReconciliationLogic.evaluate(true, true, true, false, "",
                18, 0, 18, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.RETRY_ZERO,
                "saved modified flag with original live time is retried during the active window");
        check(MacPolicyReconciliationLogic.evaluate(true, true, true, false, "",
                22, 0, 22, 0, "2026-11-25", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.RETRY_ZERO,
                "an overnight policy with original live time retries during the window after midnight");
        check(MacPolicyReconciliationLogic.evaluate(true, true, true, false, "",
                22, 0, 22, 0, "2026-11-25", "2026-11-26", true)
                == MacPolicyReconciliationLogic.Decision.RESTORE_CONFIRMED,
                "an overnight policy clears stale ownership after its configured end time");
        check(MacPolicyReconciliationLogic.evaluate(true, true, true, false, "",
                18, 0, 0, 0, "2026-11-25", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.ZERO_CONFIRMED,
                "a zeroed policy from an earlier date remains owned until its configured end is handled");
    }

    private static void retriesPendingOperationsOnlyWhenLiveValuesAllowIt() {
        check(MacPolicyReconciliationLogic.evaluate(true, true, false, true, "zero",
                18, 0, 18, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.RETRY_ZERO,
                "pending zero retries when router still shows the original start time");
        check(MacPolicyReconciliationLogic.evaluate(true, true, false, true, "zero",
                18, 0, 0, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.ZERO_CONFIRMED,
                "pending zero is confirmed only after a live 00:00 read");
        check(MacPolicyReconciliationLogic.evaluate(true, true, false, true, "restore",
                18, 0, 0, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.RETRY_RESTORE,
                "pending restore retries while the router still shows 00:00");
        check(MacPolicyReconciliationLogic.evaluate(true, true, false, true, "restore",
                18, 0, 18, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.RESTORE_CONFIRMED,
                "pending restore is confirmed when the original time is already present");
        check(MacPolicyReconciliationLogic.evaluate(true, true, false, true, "zero",
                18, 0, 18, 0, "2026-11-26", "2026-11-26", true)
                == MacPolicyReconciliationLogic.Decision.RESTORE_CONFIRMED,
                "a missed zero is not started after its configured end time");
    }

    private static void refusesToClaimSuccessForUnverifiedOrChangedPolicies() {
        check(MacPolicyReconciliationLogic.evaluate(false, false, true, false, "",
                18, 0, 0, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.UNVERIFIED,
                "a read error never becomes a successful zero report");
        check(MacPolicyReconciliationLogic.evaluate(true, false, true, false, "",
                18, 0, 0, 0, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.CONFLICT,
                "changed identity fields prevent a false success and protect manual edits");
        check(MacPolicyReconciliationLogic.evaluate(true, true, true, false, "",
                18, 0, 17, 30, "2026-11-26", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.CONFLICT,
                "an unexpected nonzero start time is not silently accepted");
        check(MacPolicyReconciliationLogic.evaluate(true, true, false, false, "",
                18, 0, 18, 0, "", "2026-11-26", false)
                == MacPolicyReconciliationLogic.Decision.NONE,
                "untracked unchanged policy proceeds through normal schedule evaluation");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError("FAILED: " + message);
        passed++;
        System.out.println("PASS: " + message);
    }
}
