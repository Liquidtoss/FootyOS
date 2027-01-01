# Movement clips

Every exercise plays as a short silent video, 720 × 720, and so do the moves on the pitch in a build with the private clips.
New clips must play at 60 frames a second; the older ones play at 30. The clips of the exercises live in
`core/clips/src/main/res/raw`. All of them play offline.

- `Demo.kt` pairs each movement with its clip, the main muscles worked and a note. A new exercise needs an entry there.
- `DemoPlayer.kt` plays the clip in a loop. It holds a video decoder only while the app is on screen. `DemoPlayer` is the
  player with its own pause and speed buttons, used in the dialogs. `DemoDialog` is the dialog for a move on the pitch, which
  the Ball page and the field on Today share. `ExerciseClip` is the bare clip the guided player fills
  its upper half with.
- On the Ball page each move is a tile. A tap opens the move in a dialog with its clip, and the wing can be chosen there.
  Without a clip the tile is only a picture of the run.
- On Today's field, a drill with a clip has "Watch the move" on its panel, and a drill without one has no such button.
  `clipOf` in `DrillPanel.kt` says which clip belongs to which drill, so a new one is one more line there. The clip opens on
  the side the drill is shown on.
- A movement can have several angles to choose from. `Demo.angles` lists them, and the first one opens.
- Every move on the pitch can be seen on both wings: the feint, the cut inside, the stop, the Cruyff turn, the finish,
  the cross and the first touch. Their clips show the right wing, and the left wing sees them mirrored. `Demo.hasWings` marks a clip
  that is made this way, and `Demo.filmedLeft` one that shows the left wing instead.
- Playing a clip never counts reps or moves the workout timer.

## Making or replacing a clip

- Exercises repeat without a visible seam: the last frame leads into the first.
- Drills travel, so they fade in from the plain backdrop and back out to it.
- The backdrop is `#D7D7D7`, the same colour the player shows while a clip loads.
- Save H.264 in an MP4 file, with no sound and a keyframe at least every two seconds.

No coach has checked the form in the clips.

## Credit

The figure is adapted from "Male anatomy figure" by C.J..Goldman (CC BY 4.0). The app must show this credit, and
`FigureCredit.kt` does.

## Private clips

The clips of the moves on the pitch are for personal use only, so they stay out of git in `core/clips/private/res/raw`. When
that folder exists, the build uses it and `src/privateClips`, and the folder then has to hold every clip named there:

- `cut_inside_front`, `cut_inside_front_2`, `cut_inside_front_3` and `cut_inside_behind`
- `body_feint_step`, `stop_and_go` and `cruyff_turn`
- `finishing`, `crossing` and `first_touch`

Without it the build uses `src/publicClips`, and no move on the pitch has a clip: its drawing and its words stay, and the
play mark and "Watch the move" are gone. The exercises are the same in both. Never commit the private folder, and don't
share an app built with it.

## The earlier 3D figure

The live 3D viewer and its models were replaced by these clips. They remain in git: the last improved version is on the
`feat/teaching-figure` branch, and the Blender sources are still in `assets/training3d`.
