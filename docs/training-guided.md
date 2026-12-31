# Training: the gym sessions

Train has three pages, chosen with the switch at its top: Ball, Power and Upper. Each segment
names the day its session is on. Train opens on the session that comes next in the week. This
page describes the two gym sessions, Power (strength and power) and Upper (upper body). The
ball session is in [movement clips](movement-clips.md).

## The list

A gym page starts as the list of the session's exercises under its title and a line such as
"Wednesday, 1 of 8 done". Each row shows the exercise, what the plan asks for, the load it was
last done with, and a mark once it is logged today. A tap on a row opens how the exercise is
done: form cues, what to avoid, a link to the full video, and "Personal bests and history".

Two buttons start the session:

- **Start guided** opens the guided player at the first exercise not logged today.
- **Just log** opens the same exercise as a plain page, for entering numbers without the timer.

## The guided player

The player takes the whole screen: the tab bar and the Train switch are gone until it is left,
and the screen stays awake while it runs. The clip of the exercise loops in the upper half.
Below it are the exercise's name and place ("Exercise 2 of 8"), a bar with one segment for each
set, one large number, one cue and one main button.

1. A 10-second countdown to get set. It starts by itself, and "Start set 1" cuts it short. An
   exercise opened by hand from the list of exercises waits on "Start" instead.
2. The set. The number is the reps to do, or the seconds left for a carry or a hold. "Set done"
   ends it.
3. A rest of 60 seconds, or 15 seconds to change sides. It leads into the next set by itself.
   "Add 15 s" lengthens it and "Start set 2" cuts it short.
4. After the last set, the load and reps step takes the place of the number and the cue: a
   stepper for the load, one for the reps, and a slider for the effort, which may be left
   empty. The player has counted the sets itself. A line says whether the numbers beat last
   time. The main button saves and names what comes next, as in "Save, next goblet squat", or
   reads "Save and finish" on the last open exercise.

Saving stores the entry and only then moves on. The next exercise starts its countdown by
itself. If the save fails, the numbers stay and the button can be tapped again.

Three small buttons lie over the clip: close the exercise, the coach's voice on or off, and the
list of all exercises. A fourth switches the clip between normal and half speed. While seconds
are counted, a fifth pauses the timer and takes it up again. The voice
reads the cues through the phone's text-to-speech and counts the last three seconds. Every cue
is also on the screen, so nothing is lost on a phone without a voice.

A timer paused by hand stops the countdown, the clip and the voice, and the screen says
"Paused" where the cue stood. The pause ends with a tap on the same button, or with the main
button, which starts the next set or rest running. The countdown, the clip and the voice also
wait while a dialog is open and while the app is out of sight, and go on afterwards. The voice
says each line once. Closing a dialog, such as the one for typing a number, or coming back from
another app doesn't repeat it. A tap on the button that takes the timer up again does.

## Leaving early

Closing an exercise that has started, or jumping to another one from the list, asks first:

- **Log 2 sets** (with the number of sets finished) goes to the load and reps step for those
  sets. It is offered once at least one set is finished. After such a save the next exercise
  waits on "Start".
- **Leave without saving** drops the sets of this exercise.
- **Keep going** closes the question.

The exercises already logged stay saved either way. Back asks the same question. A link that
leads away while an exercise runs, such as a reminder, asks "Leave this session?" with Leave
and Stay.

## Logging without the timer

The plain page has the same steppers and slider, with one more stepper for the sets, and the
buttons "How to do it" and "All exercises". Saving moves to the next exercise not yet logged.

## The finish page

Saving the last open exercise ends the session on a summary: how many exercises were done as
one large number, one sentence, up to three results (new bests first, then the sets and the
time), a panel that leads to Food, what comes next in the week, and "Back to Today". With the
phone's animations switched off the page is drawn finished, without anything moving in.

## Records

A best is counted against the exercise's own earlier entries: a heavier load, more reps at the
same load, or more sets. A first entry sets the baseline and a tie is no best. Bests are worked
out from the stored entries, so they survive a restart. An entry holds the load, sets, reps and
effort. It doesn't hold the seconds of a hold or which side was done.

## Checks

Unit tests in `logic` cover the timer (reps, timed work, both sides before the next set, the
end of an exercise), the plans of the two sessions and the records. On a phone or emulator,
`TrainingFlowTest` runs a whole exercise to the finish page, leaves one halfway, and checks
saving, a failed save and the countdown waiting behind a dialog. `FinishScreenTest` checks
the finish page with animations off, and `LeaveTrainingTest` leaves a running exercise while
its clip plays.

## Research basis

No source shows one best design for a workout screen. These products informed this one,
without any claim that it improves how often people train:

- Fitbod puts the demonstration, the prescription and the logging in one place: https://help.fitbod.me/hc/en-us/articles/30721437384215-How-to-Navigate-the-Exercise-Details-Screen
- Fitbod rests on a timer between sets: https://help.fitbod.me/hc/en-us/articles/360006340194-Rest-Timer
- Freeletics asks for feedback after a workout: https://www.freeletics.com/en/blog/posts/what-is-the-purpose-of-the-feedback-i-am-asked-to-give-after-each-workout/
- Hevy shows the previous values while logging: https://help.hevyapp.com/hc/en-us/articles/36011896355479-How-to-Use-Previous-Workout-Values-to-Improve-Performance-in-Hevy
- Hevy keeps weight, reps and duration records apart: https://help.hevyapp.com/hc/en-us/articles/35382889578135-Exercise-Performance-Tracking-in-Library-Weight-Bodyweight-Cardio-and-Duration-Based-Exercises
- Fitbudd puts preparation time before each exercise: https://help.fitbudd.com/en/articles/7959133-how-to-enable-exercise-prep-time-for-your-workouts
