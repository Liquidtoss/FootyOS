# Checks of the redesign on a device

Run on 1 January 2027 at commit d1b8f44, debug build, on an Android 16 (API 36) emulator with 2 cores and 4 GB of memory, animations switched off. An emulator is slower than a phone, so the times compare the two builds and say little about a real device.

## On-device tests

One line for each test of `gradle :app:connectedDebugAndroidTest`.

PASS BackAndConfirmTest.aLinkIsFollowedOnceAndWorksAgain
PASS BackAndConfirmTest.aSecondTapOnDeleteKeepsTheUndo
PASS BackAndConfirmTest.backReturnsToTodayThenLeavesTheApp
PASS BackAndConfirmTest.deletedMealComesBackWholeWithUndo
PASS BackAndConfirmTest.savingAWeightSaysSo
PASS CorrectNumbersTest.aSecondCalorieChangeInTheSameWeekIsIgnored
PASS CorrectNumbersTest.commaWeightSavesAsADecimalAndASlippedDigitIsRefused
PASS CorrectNumbersTest.emptySprintTestCannotBeSaved
PASS CorrectNumbersTest.leftAndOverAgreeOnTodayAndFood
PASS FinishScreenTest.finalStateOnFirstFrameWithAnimationsOff
PASS GeminiIntegrationTest.explicitCorrectionsRefreshTotalsAndFailurePreservesLastResult
PASS GeminiIntegrationTest.quotaAndInterruptedRequestsNeverAutomaticallyRetry
PASS GeminiIntegrationTest.rejectsInvalidRangesAndNonfood
PASS GeminiIntegrationTest.successfulAnalysisIsCachedAndLinkedOnConfirmation
PASS GeminiProtocolTest.acceptsACompleteProviderResponseAndRejectsInvalidMealData
PASS GeminiProtocolTest.identifiesTruncationBlockingAndEmptyResponses
PASS GeminiProtocolTest.separatesHttpFailuresWithoutEchoingProviderText
PASS LeaveTrainingTest.leavingTrainingWhileTheDemoPlaysKeepsTheAppAlive
PASS LooksTest.contrastAndTapSizesInLightAndDark
PASS MatchReviewTest.oldMatchOpensWithItsValues
PASS MatchReviewTest.untouchedRatingsAreStoredEmpty
PASS MovementClipsTest.aClipKeepsGoingPastItsEnd
PASS MovementClipsTest.everyClipPlaysOffline
PASS MovementClipsTest.pausingStopsThePictureAndSlowMotionKeepsItGoing
PASS MovementClipsTest.wingsMirrorThePicture
PASS NavigationSmokeTest.fourTabsAndSixLinks
PASS NavigationSmokeTest.mainScreensAndFormRemainReachable
PASS NutritionStorageTest.compressesAndExpiresPhotosWithoutTouchingRecentFiles
PASS NutritionStorageTest.migrationPreservesBaselineAndMealUpsertsDoNotDuplicate
PASS NutritionStorageTest.mismatchedPhotoDoesNotReceiveScore
PASS NutritionStorageTest.storesAgreementOnceWithoutChangingConfirmedMeal
PASS RemindersTest.refusedPermissionTurnsSwitchOff
PASS RemindersTest.saturdaySwitchSchedulesAndCancels
PASS TrainingFlowTest.failedSaveKeepsEntryAndNeverAdvances
PASS TrainingFlowTest.fourSetsThenLogThenFinish
PASS TrainingFlowTest.guidedSaveStartsNextSetupAndFinalSaveFinishesSession
PASS TrainingFlowTest.jumpingToAnotherExerciseMidwayAsksFirstAndDoesNotLog
PASS TrainingFlowTest.leavingHalfwayOffersToLogFinishedSets
PASS TrainingFlowTest.savingAwardsRecordAndAdvancesOnlyOnce
PASS TrainingFlowTest.theClipPlaysBeforeTheStartAndHoldsStillWhileCovered
PASS TrainingFlowTest.theCountdownWaitsBehindTheListOfExercises

Not run: `MovementClipsTest.everyAngleOfTheCutInsidePlaysAndKeepsTheWing` skips itself in a build without the private player clips, which are not in this repository.

`LooksTest` walks every screen in the light and the dark scheme with Android's accessibility checks for text contrast and touch target size. It does not cover the meal photo page, which needs a photo.

## Speed

Cold start by link, `am start -W`, five times each, app stopped in between. "Before" is the commit this work started from (cc3b5a1), built and measured in the same run on the same emulator. The speed was measured on 31 December 2026 with "After" at 1bff31c. The commits since then changed a few screens and no start-up code, and the speed was not measured again.

| | Before | After |
| --- | --- | --- |
| Open on Today | 1259 to 1323 ms | 1271 to 1315 ms |
| Open on Train | 1241 to 1392 ms | 1221 to 1257 ms |

Neither is slower than before by more than the runs differ among themselves.

## Used by hand

On 31 December 2026 the build at 323303f was installed fresh on the same emulator and used for 13 minutes: the four tabs, a guided session with sets, rest and finish, leaving halfway, a typed meal, going over on calories, a weigh-in, a match review, reminders on and off, wrong input, and closing and reopening. All of it worked. The small problems it showed were fixed in the two commits after it.

## Not checked on a device

- The meal photo flow, a reminder arriving, rest and match days, and "Add to calendar".

- Blur behind the glass chips over a playing clip. Those chips use a plain tint.
- Android 8 to 15. Glass is drawn solid below Android 12, by code, and was not looked at there.
- A reminder arriving while the phone lies idle. It uses the alarm that Android lets through, which may come later than its time.
