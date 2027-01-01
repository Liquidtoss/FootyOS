# Checks of the drills on the field on a device

The whole on-device suite, run for the change that put the drills on Today's field.

## How to run it

On an emulator or a phone with Android 14 or newer, in portrait:

```bash
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
gradle :app:connectedDebugAndroidTest
```

- The suite empties the app's stored data. What else it needs is in the [README](../README.md#tests).
- One class alone: add `-Pandroid.testInstrumentationRunnerArguments.class=app.footyos.ui.FieldTest`.
- It passes with and without the private clips. Without them `MovementClipsTest.everyAngleOfTheCutInsidePlaysAndKeepsTheWing` skips itself, and the Cruyff turn, the far-post finish and the first touch away are expected to have no clip. See [movement clips](movement-clips.md).

## Pictures

The pictures lie in `/data/local/tmp` on the device. They stay there when the app is removed after the suite, and are gone with an emulator that is wiped, so fetch them before it stops:

```bash
for name in first field shoot drill small-first small-field small-drill; do
  for colors in light dark; do
    adb pull "//data/local/tmp/footyos-$name-$colors.png" .
  done
done
```

- `first`, `field`, `shoot` and `drill` are Today's first screen, the whole field, the field with Shoot chosen, and Far-post finish opened.
- `small-first`, `small-field` and `small-drill` show the app at 360 x 640 dp with text at 200 %. It fills only the top of a larger screen, and the rest of the picture is empty.
- `NavigationSmokeTest` leaves one picture of each main screen beside them, such as `footyos-today.png`.

## Results

Run on 1 January 2027 at commit 5a71556, debug build with the private clips, on an Android 16 (API 36) emulator, 1080 x 2400 px. All 61 tests passed. The build without the private clips was not run on a device.

PASS BackAndConfirmTest.aLinkIsFollowedOnceAndWorksAgain
PASS BackAndConfirmTest.aSecondTapOnDeleteKeepsTheUndo
PASS BackAndConfirmTest.backReturnsToTodayThenLeavesTheApp
PASS BackAndConfirmTest.deletedMealComesBackWholeWithUndo
PASS BackAndConfirmTest.savingAWeightSaysSo
PASS CorrectNumbersTest.aSecondCalorieChangeInTheSameWeekIsIgnored
PASS CorrectNumbersTest.commaWeightSavesAsADecimalAndASlippedDigitIsRefused
PASS CorrectNumbersTest.emptySprintTestCannotBeSaved
PASS CorrectNumbersTest.leftAndOverAgreeOnTodayAndFood
PASS FieldTest.aFinishedSessionLeadsToTheFirstScreen
PASS FieldTest.aFlickFromTheEndOfASmallFirstPageReachesTheField
PASS FieldTest.aLinkToTodayShowsItsFirstScreen
PASS FieldTest.aQuickFlickTurnsThePageBothWays
PASS FieldTest.aScreenReaderFindsNothingOfTheFieldBehindADrill
PASS FieldTest.aSmallPanelScrollsUnderItsNameAndCross
PASS FieldTest.aTapRightAfterClosingADrillOpensTheNext
PASS FieldTest.backGoesDrillFieldTodayOut
PASS FieldTest.flippedToTheLeft
PASS FieldTest.lettingGoHalfwaySettlesOnTheNearerView
PASS FieldTest.noDrillOpensWhileThePagesLeaveTheField
PASS FieldTest.shootThenFarPostFinish
PASS FieldTest.smallScreenAndLargeText
PASS FieldTest.stillAtOnceWithAnimationsOff
PASS FieldTest.swipeShowsElevenDrills
PASS FieldTest.theTodayTabStartsOverAndBackFromAnotherTabDoesNot
PASS FieldTest.turningThePhoneKeepsTheClipOpen
PASS FieldTest.turningThePhoneKeepsTheDrill
PASS FieldTest.watchTheMoveOnlyWhereThereIsAClip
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
PASS MovementClipsTest.everyAngleOfTheCutInsidePlaysAndKeepsTheWing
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
